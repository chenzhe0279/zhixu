import { newQuickJSWASMModuleFromVariant } from 'quickjs-emscripten-core'
import release from '@jitl/quickjs-wasmfile-release-sync'
import type { Request, Result } from './runner'

async function compile(source: string) {
  const ts = await import('typescript')
  const result = ts.transpileModule(source, {
    compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.None },
    reportDiagnostics: true,
  })
  const diagnostic = result.diagnostics?.find((item) => item.category === ts.DiagnosticCategory.Error)
  if (diagnostic) throw new Error(ts.flattenDiagnosticMessageText(diagnostic.messageText, '\n'))
  return result.outputText
}

async function judge(request: Request): Promise<Result> {
  const { cases, language, custom } = request
  if (language === 'Python') {
    const { runLanguage } = await import('./languages')
    return runLanguage(request)
  }
  const module = await newQuickJSWASMModuleFromVariant(release)
  const source = language === 'TypeScript' ? await compile(request.source) : request.source
  const runtime = module.newRuntime()
  runtime.setMemoryLimit(32 * 1024 * 1024)
  runtime.setMaxStackSize(512 * 1024)
  const start = performance.now()
  let interrupted = false
  runtime.setInterruptHandler(() => {
    interrupted = performance.now() - start > 1500
    return interrupted
  })
  const result: Result = { verdict: 'accepted', passed: 0, total: cases.length, elapsed: 0 }
  try {
    for (const sample of cases) {
      const vm = runtime.newContext()
      result.sample = sample
      try {
        // Only JSON data crosses the boundary. No browser or host methods are exposed.
        const script = `"use strict";
          const __logs = [];
          const console = {log(...args) {
            if (__logs.length < 10) __logs.push(args.map(x => typeof x === 'string' ? x : JSON.stringify(x)).join(' ').slice(0,300));
          }};
          ${source}
          ;(() => {
            if (typeof solve !== 'function') throw new Error("请定义 solve 函数")
            const answer = solve(...${JSON.stringify(sample.args)})
            const text = JSON.stringify(answer)
            return JSON.stringify({actual:text ?? "undefined",logs:__logs})
          })()`
        const evaluated = vm.evalCode(script, 'solution.js')
        if (evaluated.error) {
          const detail = vm.dump(evaluated.error)
          evaluated.error.dispose()
          result.verdict = interrupted ? 'timeout' : 'error'
          result.message = interrupted
            ? '超过 1.5 秒，请检查循环或优化算法'
            : String(detail?.message ?? detail).slice(0, 500)
          break
        }
        const raw = vm.getString(evaluated.value)
        evaluated.value.dispose()
        const output = JSON.parse(raw)
        result.actual = String(output.actual).slice(0, 3000)
        result.logs = output.logs
        if (!custom && output.actual !== JSON.stringify(sample.expected)) {
          result.verdict = 'wrong'
          break
        }
        result.passed++
      } finally {
        vm.dispose()
      }
    }
    result.elapsed = Math.round(performance.now() - start)
    return result
  } finally {
    runtime.dispose()
  }
}

self.onmessage = async (event: MessageEvent<Request>) => {
  try {
    self.postMessage(await judge(event.data))
  } catch (e) {
    self.postMessage({
      verdict: 'error',
      passed: 0,
      total: event.data.cases.length,
      elapsed: 0,
      message: (e as Error).message,
    })
  }
}
