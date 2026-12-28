import type { User } from './api'

export type Session = { user: User | null; owner: boolean }
export interface BlogForm {
  title: string
  summary: string
  category: string
  content: string
  tags: string[]
  cover: string
  pinned: boolean
  version?: number
}
export interface BlogPost extends BlogForm {
  id: number
  version: number
  status: 'DRAFT' | 'PUBLISHED' | 'CHANGED'
  publishedAt: string | null
  updatedAt: string
}
export interface BlogProfile {
  title: string
  author: string
  bio: string
  about: string
  version: number
}
export interface Facet {
  name: string
  count: number
}
export interface Catalog {
  categories: Facet[]
  tags: Facet[]
  total: number
}
export type BlogPage = { items: BlogPost[]; total: number; size: number; page: number }
export const covers = [
  { id: 'ridge', name: '落日山谷' },
  { id: 'coast', name: '海岸灯塔' },
  { id: 'forest', name: '林间清晨' },
  { id: 'night', name: '夏夜星空' },
  { id: 'campus', name: '校园时光' },
  { id: 'city', name: '城市剪影' },
]

export function coverUrl(id: string) {
  return '/covers/' + (covers.some((c) => c.id === id) ? id : 'ridge') + '.svg'
}
export function dateText(value: string | null) {
  if (!value) return ''
  return value.slice(0, 10).replaceAll('-', '.')
}
export function postUrl(id: number) {
  return '/blog/post/' + id
}
export function listing(params: Record<string, string> = {}) {
  const query = new URLSearchParams()
  for (const [k, v] of Object.entries(params)) if (v) query.set(k, v)
  return '/blog' + (query.size ? '?' + query : '')
}
