import { ref } from 'vue'

export interface User {
  id: number
  username: string
  displayName: string
  role: 'ADMIN' | 'STAFF' | 'VIEWER'
  enabled: boolean
  version: number
}
export const user = ref<User | null>(null)
export const roles = { ADMIN: '管理员', STAFF: '教务员', VIEWER: '只读用户' }
export const notice = ref<{ message: string; type: 'success' | 'error' }>()
let timeout = 0

export function toast(message: string, type: 'success' | 'error' = 'success') {
  notice.value = { message, type }
  window.clearTimeout(timeout)
  timeout = window.setTimeout(() => (notice.value = undefined), 3600)
}

export function go(page: string, params: Record<string, string | number> = {}) {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) query.set(key, String(value))
  location.hash = page + (query.size ? '?' + query : '')
}

let csrf = ''
export async function api<T = void>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const headers: Record<string, string> = {}
  if (method !== 'GET') {
    if (!csrf) csrf = (await api<{ token: string }>('/csrf')).token
    headers['X-CSRF-TOKEN'] = csrf
    if (body !== undefined && !(body instanceof URLSearchParams)) headers['Content-Type'] = 'application/json'
  }
  let response: Response
  try {
    response = await fetch('/api' + path, {
      method,
      headers,
      credentials: 'same-origin',
      cache: 'no-store',
      body: body instanceof URLSearchParams ? body : JSON.stringify(body),
    })
  } catch {
    throw new Error('暂时无法连接服务器，请检查网络后重试')
  }
  if (path === '/login' || path === '/logout' || [401, 403].includes(response.status)) csrf = ''
  if (!response.ok) {
    if (response.status === 401 && path !== '/login') user.value = null
    if (response.status === 403 && path !== '/me') {
      const stillActive = await fetch('/api/me', { cache: 'no-store' }).catch(() => null)
      if (stillActive?.status === 401) user.value = null
    }
    const data = await response.json().catch(() => null)
    throw new Error(
      data?.message || (response.status >= 500 ? '服务暂时不可用，请稍后重试' : '请求失败，请刷新重试'),
    )
  }
  if (response.status === 204) return undefined as T
  return await response.json()
}

export async function signIn(username: string, password: string) {
  await api('/login', 'POST', new URLSearchParams({ username, password }))
  user.value = await api<User>('/me')
}

export async function signOut() {
  try {
    await api('/logout', 'POST')
  } catch (e) {
    if (user.value) throw e
  }
  user.value = null
  if (location.pathname.startsWith('/campus')) go('home')
}
