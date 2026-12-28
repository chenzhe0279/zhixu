<script setup lang="ts">
import { computed, ref, watch, nextTick } from 'vue'
import MarkdownIt from 'markdown-it'
import DOMPurify from 'dompurify'

const props = defineProps<{ source: string }>()
const emit = defineEmits<{ outline: [headings: { text: string; id: string }[]] }>()
const root = ref<HTMLElement>()
const md = new MarkdownIt({ html: false, breaks: true, linkify: false, typographer: false }).disable('image')
const result = computed(() =>
  DOMPurify.sanitize(md.render(props.source || ''), {
    ALLOWED_TAGS: [
      'p',
      'br',
      'strong',
      'em',
      'del',
      's',
      'h1',
      'h2',
      'h3',
      'h4',
      'h5',
      'h6',
      'ol',
      'ul',
      'li',
      'code',
      'pre',
      'hr',
      'blockquote',
      'a',
      'table',
      'thead',
      'tbody',
      'th',
      'tr',
      'td',
    ],
    ALLOWED_ATTR: ['href', 'title', 'start'],
    ALLOW_DATA_ATTR: false,
    ALLOW_ARIA_ATTR: false,
  }),
)
watch(
  result,
  async () => {
    await nextTick()
    if (!root.value) return
    const headings = Array.from(root.value.querySelectorAll('h1,h2,h3')).map((h, i) => {
      h.id = 'section-' + (i + 1)
      return { text: h.textContent ?? '', id: h.id }
    })
    root.value.querySelectorAll('a[href]').forEach((a) => {
      const dest = a.getAttribute('href') || ''
      if (!/^(https?:\/\/|mailto:|#|\/(?![\/\\]))/i.test(dest)) {
        a.removeAttribute('href')
        return
      }
      if (/^https?:/i.test(dest)) {
        a.setAttribute('target', '_blank')
        a.setAttribute('rel', 'noopener noreferrer nofollow')
      }
    })
    emit('outline', headings)
  },
  { immediate: true },
)
</script>
<template>
  <div class="zx-prose" ref="root" v-html="result"></div>
</template>
<style>
.zx-prose {
  color: var(--ink, #2a3838);
  line-height: 1.95;
  font-size: var(--reading-size, 16px);
  overflow-wrap: anywhere;
  letter-spacing: 0.015em;
  min-width: 0;
}
.zx-prose > :first-child {
  margin-top: 0;
}
.zx-prose :is(p, blockquote, ol, ul, pre, hr, table) {
  margin: 1em 0 1.25em;
}
.zx-prose :is(h1, h2, h3, h4, h5, h6) {
  font:
    700 1.22em/1.5 Georgia,
    'Songti SC',
    'Noto Serif SC',
    SimSun,
    serif;
  color: inherit;
  scroll-margin-top: 106px;
  margin: 1.9em 0 0.75em;
}
.zx-prose :is(h1, h2) {
  font-size: 1.48em;
}
.zx-prose ul,
.zx-prose ol {
  padding-left: 1.7em;
}
.zx-prose li {
  margin: 0.25em 0;
}
.zx-prose li::marker {
  color: var(--accent, #1f7366);
}
.zx-prose blockquote {
  background: var(--blend, #ecf3ed);
  border-left: 3px solid var(--accent, #286957);
  padding: 0.85em 1.4em;
  border-radius: 0 10px 10px 0;
}
.zx-prose blockquote p {
  margin: 0;
}
.zx-prose a {
  color: var(--accent, #216c5a);
  text-decoration: underline;
  text-underline-offset: 0.26em;
}
.zx-prose hr {
  border: 0;
  border-top: 1px solid var(--rule, #d3dcd7);
  margin: 2em auto;
  width: 30%;
}
.zx-prose code {
  font:
    0.9em/1.7 Consolas,
    monospace;
  background: var(--blend, #ecf3ed);
  padding: 0.15em 0.35em;
  border-radius: 4px;
}
.zx-prose pre {
  background: #172b2c;
  border-radius: 12px;
  padding: 18px 22px;
  color: #e1f3ea;
  overflow: auto;
  max-width: 100%;
  line-height: 1.7;
}
.zx-prose pre code {
  padding: 0;
  background: none;
}
.zx-prose table {
  display: block;
  max-width: 100%;
  overflow: auto;
  font-size: 0.9em;
}
.zx-prose :is(td, th) {
  color: inherit;
  border: 1px solid var(--rule, #d3dcd7);
  padding: 0.45em 0.9em;
}
.zx-prose tbody tr:hover,
.zx-prose th {
  background: var(--blend, #ecf3ed);
}
</style>
