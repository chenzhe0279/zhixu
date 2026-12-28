<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { Bold, Code, Columns2, Eye, Heading2, Italic, Link2, List, PenLine, Quote } from '@lucide/vue'
import Prose from './Prose.vue'
import { formatMarkdown, type Format } from './StudioMarkup'

const props = defineProps<{ label: string; limit: number; disabled: boolean; compact?: boolean }>()
const value = defineModel<string>({ required: true })
const field = ref<HTMLTextAreaElement>()
const preview = ref(value.value)
type Mode = 'write' | 'split' | 'preview'
const choice = ref<Mode>(props.compact ? 'write' : 'split')
const narrow = window.matchMedia('(max-width: 1020px)')
const small = ref(narrow.matches)
const mode = computed(() => (choice.value === 'split' && small.value ? 'write' : choice.value))
const modes = [
  { id: 'write', label: '编辑', icon: PenLine },
  { id: 'split', label: '分栏', icon: Columns2 },
  { id: 'preview', label: '预览', icon: Eye },
] as const
const formats = [
  { id: 'title', label: '二级标题', icon: Heading2 },
  { id: 'bold', label: '加粗 (Ctrl+B)', icon: Bold },
  { id: 'italic', label: '斜体 (Ctrl+I)', icon: Italic },
  { id: 'quote', label: '引用', icon: Quote },
  { id: 'list', label: '无序列表', icon: List },
  { id: 'link', label: '插入链接 (Ctrl+K)', icon: Link2 },
  { id: 'code', label: '代码', icon: Code },
] as const

function resize() {
  small.value = narrow.matches
}
onMounted(() => narrow.addEventListener('change', resize))
onUnmounted(() => narrow.removeEventListener('change', resize))
watch([value, mode], ([source, layout], previous, clean) => {
  if (layout === 'write') return
  if (layout !== previous[1] || source.length < 3000) preview.value = source
  else {
    const timer = setTimeout(() => (preview.value = source), 150)
    clean(() => clearTimeout(timer))
  }
})

const warning = ref('')
async function format(kind: Format) {
  const el = field.value
  if (!el || props.disabled) return
  const edit = formatMarkdown(el.value, el.selectionStart, el.selectionEnd, kind)
  if (el.value.length - (edit.to - edit.from) + edit.replacement.length > props.limit) {
    warning.value = '剩余字符不足，无法插入格式。'
    return
  }
  const scroll = el.scrollTop
  el.setRangeText(edit.replacement, edit.from, edit.to)
  value.value = el.value
  await nextTick()
  el.focus({ preventScroll: true })
  el.setSelectionRange(edit.anchor, edit.focus)
  el.scrollTop = scroll
}

function shortcut(e: KeyboardEvent) {
  if (!(e.ctrlKey || e.metaKey) || e.isComposing || e.altKey || e.shiftKey) return
  const key = e.key.toLowerCase()
  if (key === 'b' || key === 'i' || key === 'k') {
    e.preventDefault()
    format(key === 'b' ? 'bold' : key === 'i' ? 'italic' : 'link')
  }
}
</script>
<template>
  <div class="studio-md" :class="{ compact }">
    <div class="studio-tools">
      <div v-if="mode !== 'preview'" class="studio-markers" role="group" aria-label="Markdown 格式">
        <button
          v-for="op in formats"
          :key="op.id"
          type="button"
          :title="op.label"
          :aria-label="op.label"
          :disabled="disabled"
          @mousedown.prevent
          @click="format(op.id)"
        >
          <component :is="op.icon" :size="16" />
        </button>
      </div>
      <span class="studio-preview-label" v-else>阅读预览</span>
      <div class="studio-toggle" role="group" aria-label="编辑视图">
        <template v-for="view in modes" :key="view.id">
          <button
            v-if="view.id !== 'split' || (!small && !compact)"
            type="button"
            :aria-pressed="mode === view.id"
            @click="choice = view.id"
          >
            <component :is="view.icon" :size="14" />
            {{ view.label }}
          </button>
        </template>
      </div>
    </div>
    <div class="studio-pane" :class="{ split: mode === 'split' }">
      <textarea
        v-show="mode !== 'preview'"
        v-model="value"
        ref="field"
        :aria-label="label"
        spellcheck="false"
        :placeholder="compact ? '写下你的经历、兴趣与联系方式…' : '从这里开始写作，支持 Markdown 排版…'"
        :maxlength="limit"
        :readonly="disabled"
        @keydown="shortcut"
        @input="warning = ''"
      ></textarea>
      <div v-if="mode !== 'write'" class="studio-reading" aria-label="Markdown 预览" tabindex="0">
        <Prose v-if="preview.trim()" :source="preview" />
        <span v-else>正文预览将在这里显示</span>
      </div>
    </div>
    <div class="studio-length">
      <span v-if="warning" role="alert">{{ warning }}</span>
      <span v-else>Markdown</span>
      <span>{{ value.length.toLocaleString() }} / {{ limit.toLocaleString() }} 字符</span>
    </div>
  </div>
</template>
