import type { Request, Result } from './runner'
import type { PyodideInterface } from 'pyodide'
import { javaType } from './templates'

type Execute = (index: number) => Promise<string>
type Diagnostic = { severity: string; message: string; lineNumber: number; fileName: string }
type Compiler = {
  setSdk: (data: Int8Array) => void
  setTeaVMClasslib: (data: Int8Array) => void
  onDiagnostic: (callback: (d: Diagnostic) => void) => void
  addSourceFile: (name: string, source: string) => void
  compile: () => boolean
  generateWebAssembly: (options: {
    outputName: string
    mainClass: string
    asyncEnabled: boolean
  }) => Promise<boolean>
  getWebAssemblyOutputFile: (name: string) => Int8Array
}

async function python(request: Request, log: (text: string) => void): Promise<Execute> {
  const base = new URL('/practice-runtime/python/', self.location.href).href
  const { loadPyodide } = await import(/* @vite-ignore */ base + 'pyodide.mjs')
  const runtime: PyodideInterface = await loadPyodide({
    indexURL: base,
    jsglobals: Object.create(null),
    stdout: log,
    stderr: log,
  })
  const source = JSON.stringify(request.source)
  runtime.runPython('import json\n__code = compile(' + source + ', "solution.py", "exec")')
  return async (index) => {
    const args = JSON.stringify(JSON.stringify(request.cases[index].args))
    return runtime.runPython(`
__scope = {"__name__": "__main__"}
exec(__code, __scope)
__answer = __scope["solve"](*json.loads(${args}))
json.dumps(__answer, separators=(",", ":"), allow_nan=False)
`) as string
  }
}

function literal(value: unknown, type: string): string {
  if (type.endsWith('[]')) {
    if (!Array.isArray(value)) throw new Error('数组参数格式不正确')
    return 'new ' + type + '{' + value.map((item) => literal(item, type.slice(0, -2))).join(',') + '}'
  }
  if (type === 'String' && typeof value === 'string') return JSON.stringify(value)
  if (
    type === 'int' &&
    typeof value === 'number' &&
    Number.isInteger(value) &&
    value >= -2147483648 &&
    value <= 2147483647
  )
    return String(value)
  throw new Error('参数类型与题目不匹配')
}

function mainSource(request: Request) {
  const types = request.params.split(', ').map((param) => javaType(param.split(': ')[1]))
  const output = javaType(request.returns)
  const lines = request.cases.map((sample, i) => {
    const args = sample.args.map((value, j) => literal(value, types[j])).join(',')
    const call = 'new Solution().solve(' + args + ')'
    const expression =
      output === 'int[][]'
        ? 'Arrays.deepToString(' + call + ')'
        : output === 'int[]'
          ? 'Arrays.toString(' + call + ')'
          : 'String.valueOf(' + call + ')'
    return 'case ' + i + ': answer = ' + expression + '; break;'
  })
  return `import java.util.Arrays;
public class Main {
  public static void main(String[] args) {
    String answer;
    switch(Integer.parseInt(args[0])) {
      ${lines.join('\n')}
      default: throw new IllegalArgumentException();
    }
    System.out.println("RESULT=" + answer);
  }
}`
}

async function java(request: Request, log: (text: string) => void): Promise<Execute> {
  const base = new URL('/practice-runtime/teavm/', self.location.href).href
  const { load } = await import(/* @vite-ignore */ base + 'compiler.wasm-runtime.js')
  const read = async (name: string) => {
    const response = await fetch(base + name)
    if (!response.ok) throw new Error('Java 运行库加载失败')
    return new Int8Array(await response.arrayBuffer())
  }
  const [library, sdk, classes] = await Promise.all([
    load(base + 'compiler.wasm'),
    read('compile-classlib-teavm.bin'),
    read('runtime-classlib-teavm.bin'),
  ])
  const compiler: Compiler = library.exports.createCompiler()
  compiler.setSdk(sdk)
  compiler.setTeaVMClasslib(classes)
  const diagnostics: string[] = []
  compiler.onDiagnostic((d) => {
    if (d.severity === 'error') diagnostics.push(d.fileName + ' 第 ' + d.lineNumber + ' 行 ' + d.message)
  })
  compiler.addSourceFile('Solution.java', request.source)
  compiler.addSourceFile('Main.java', mainSource(request))
  if (
    !compiler.compile() ||
    !(await compiler.generateWebAssembly({ mainClass: 'Main', outputName: 'app', asyncEnabled: false }))
  )
    throw new Error(diagnostics.join('\n').slice(0, 700) || 'Java 编译失败，请检查 Solution 类和 solve 方法')
  const bytes = compiler.getWebAssemblyOutputFile('app.wasm')
  return async (index) => {
    const app = await load(bytes)
    let text = ''
    const original = console.log
    console.log = (line: string) => {
      if (line.startsWith('RESULT=')) text = line.slice(7)
      else log(line)
    }
    try {
      await app.exports.main([String(index)])
    } finally {
      console.log = original
    }
    if (!text) throw new Error('请通过 solve 方法返回答案')
    return JSON.stringify(JSON.parse(text))
  }
}

export async function runLanguage(request: Request): Promise<Result> {
  const logs: string[] = []
  const log = (text: string) => {
    if (logs.length < 10) logs.push(text.slice(0, 300))
  }
  const run = request.language === 'Python' ? await python(request, log) : await java(request, log)
  self.postMessage({ ready: true })
  const start = performance.now()
  const result: Result = { verdict: 'accepted', passed: 0, total: request.cases.length, elapsed: 0 }
  for (const [i, sample] of request.cases.entries()) {
    logs.length = 0
    result.sample = sample
    result.actual = undefined
    try {
      const output = await run(i)
      result.actual = output.slice(0, 3000)
      result.logs = [...logs]
      if (!request.custom && output !== JSON.stringify(sample.expected)) {
        result.verdict = 'wrong'
        break
      }
      result.passed++
    } catch (e) {
      result.verdict = 'error'
      result.message = String((e as Error).message ?? e).slice(-700)
      break
    }
  }
  result.elapsed = Math.round(performance.now() - start)
  return result
}
