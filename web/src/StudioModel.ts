import { onMounted, onUnmounted } from 'vue'
import type { BlogForm, BlogPost } from './blog'

export type PostRow = Omit<BlogPost, 'content'>
export const states = { DRAFT: '草稿', PUBLISHED: '已发布', CHANGED: '待更新' }
export function localTime(date: string) {
  return date.slice(0, 16).replace('T', ' ')
}

// Keep server metadata out of the write payload.
export function toForm(post: BlogPost): BlogForm {
  return {
    title: post.title,
    summary: post.summary ?? '',
    content: post.content ?? '',
    category: post.category,
    tags: [...post.tags],
    cover: post.cover,
    pinned: post.pinned,
    version: post.version,
  }
}

export function useSaveShortcut(save: () => void) {
  function shortcut(e: KeyboardEvent) {
    if (!(e.ctrlKey || e.metaKey) || e.key.toLowerCase() !== 's' || e.altKey || e.isComposing) return
    e.preventDefault()
    if (!e.repeat && !document.querySelector('dialog[open]')) save()
  }
  onMounted(() => window.addEventListener('keydown', shortcut))
  onUnmounted(() => window.removeEventListener('keydown', shortcut))
}
