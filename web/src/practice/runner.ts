import type { Case, Language } from './problems'

export type Verdict = 'accepted' | 'wrong' | 'error' | 'timeout'
export type Result = {
  verdict: Verdict
  passed: number
  total: number
  elapsed: number
  message?: string
  sample?: Case
  actual?: string
  logs?: string[]
}
export type Request = {
  language: Language
  source: string
  cases: Case[]
  custom: boolean
  params: string
  returns: string
}

export function execute(request: Request, signal: AbortSignal): Promise<Result> {
  return new Promise((resolve) => {
    const worker =
      request.language === 'Java'
        ? new Worker(new URL('./java-judge.ts', import.meta.url), { type: 'module' })
        : new Worker(new URL('./judge.ts', import.meta.url), { type: 'module' })
    const fail = (verdict: Verdict, message: string): Result => ({
      verdict,
      message,
      passed: 0,
      total: request.cases.length,
      elapsed: 0,
    })
    const finish = (result: Result) => {
      window.clearTimeout(timer)
      signal.removeEventListener('abort', stop)
      worker.terminate()
      resolve(result)
    }
    const stop = () => finish(fail('error', '已停止运行'))
    let timer = window.setTimeout(() => finish(fail('timeout', '运行超时，已终止本次执行')), 25000)
    signal.addEventListener('abort', stop, { once: true })
    worker.onmessage = (event) => {
      if (event.data.ready) {
        window.clearTimeout(timer)
        timer = window.setTimeout(() => finish(fail('timeout', '运行超时，已终止本次执行')), 2500)
      } else finish(event.data)
    }
    worker.onerror = () => finish(fail('error', '运行环境加载失败，请刷新后重试'))
    worker.postMessage(request)
  })
}
