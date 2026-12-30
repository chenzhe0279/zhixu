import { runLanguage } from './languages'
import type { Request } from './runner'

self.onmessage = async (event: MessageEvent<Request>) => {
  try {
    self.postMessage(await runLanguage(event.data))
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
