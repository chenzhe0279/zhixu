import { onUnmounted, ref, shallowRef, watch } from 'vue'
import { api } from './api'

export type Page<T> = { items: T[]; total: number; page: number; size: number }

export function message(error: unknown) {
  return error instanceof Error ? error.message : '操作未完成，请稍后再试'
}

export function useList<T>(path: () => string) {
  const items = shallowRef<T[]>([])
  const page = ref(1)
  const size = 12
  const total = ref(0)
  const loading = ref(false)
  const error = ref('')
  let request = 0

  async function load(next = 1) {
    const current = ++request
    const query = path()
    error.value = ''
    loading.value = true
    try {
      const result = await api<Page<T>>(query + '&size=' + size + '&page=' + next)
      if (current !== request) return
      const last = Math.max(1, Math.ceil(result.total / size))
      if (next > last) {
        await load(last)
        return
      }
      items.value = result.items
      total.value = result.total
      page.value = next
    } catch (e) {
      if (current === request) error.value = message(e)
    } finally {
      if (current === request) loading.value = false
    }
  }

  return { items, page, size, total, loading, error, load }
}

// Reject a changing result set instead of saving an incomplete or duplicated roster.
export async function allPages<T extends { id: number }>(query: string, expected?: number) {
  const records: T[] = []
  const seen = new Set<number>()
  for (let page = 1; ; page++) {
    const { items, total } = await api<Page<T>>(query + '&size=500&page=' + page)
    if (expected === undefined) expected = total
    for (const item of items) seen.add(item.id)
    records.push(...items)
    if (
      total !== expected ||
      records.length > total ||
      seen.size !== records.length ||
      (!items.length && records.length !== total)
    ) {
      throw new Error('查询期间数据已变更，请刷新后重试')
    }
    if (records.length === total) return records
  }
}

export function useKeywordList<T>(endpoint: string, keyword = '') {
  const q = ref(keyword.slice(0, 100))
  const list = useList<T>(() => endpoint + '?q=' + encodeURIComponent(q.value.trim()))
  let timer: number | undefined
  function search(page = 1) {
    window.clearTimeout(timer)
    return list.load(page)
  }
  watch(
    q,
    () => {
      window.clearTimeout(timer)
      timer = window.setTimeout(() => search(), 280)
    },
    { flush: 'sync' },
  )
  onUnmounted(() => window.clearTimeout(timer))
  return { ...list, q, search }
}
