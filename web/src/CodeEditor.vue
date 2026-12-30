<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { basicSetup } from 'codemirror'
import { EditorView, keymap } from '@codemirror/view'
import { indentWithTab } from '@codemirror/commands'
import { javascript } from '@codemirror/lang-javascript'
import { python } from '@codemirror/lang-python'
import { java } from '@codemirror/lang-java'
import { oneDark } from '@codemirror/theme-one-dark'
import type { Language } from './practice/problems'
const props = defineProps<{ language: Language }>()
const code = defineModel<string>({ required: true })
const host = ref<HTMLElement>()
let editor: EditorView
onMounted(() => {
  editor = new EditorView({
    parent: host.value,
    doc: code.value,
    extensions: [
      basicSetup,
      oneDark,
      props.language === 'Python'
        ? python()
        : props.language === 'Java'
          ? java()
          : javascript({ typescript: props.language === 'TypeScript' }),
      keymap.of([indentWithTab]),
      EditorView.contentAttributes.of({ 'aria-label': '代码编辑器' }),
      EditorView.updateListener.of((update) => {
        if (update.docChanged) code.value = update.state.doc.toString()
      }),
    ],
  })
})
watch(code, (text) => {
  if (editor && text !== editor.state.doc.toString())
    editor.dispatch({ changes: { from: 0, to: editor.state.doc.length, insert: text } })
})
onUnmounted(() => editor?.destroy())
</script>
<template><div ref="host" class="editor" /></template>
<style scoped>
.editor {
  min-height: 0;
  flex: 1;
  overflow: hidden;
}
.editor :deep(.cm-editor) {
  height: 100%;
  font-size: 14px;
}
.editor :deep(.cm-scroller) {
  font-family: Consolas, 'Cascadia Code', monospace;
  line-height: 1.7;
  overflow: auto;
}
.editor :deep(.cm-content),
.editor :deep(.cm-gutter) {
  padding-top: 15px;
}
.editor :deep(.cm-line) {
  padding-left: 13px;
}
.editor :deep(.cm-focused) {
  outline: none;
}
</style>
