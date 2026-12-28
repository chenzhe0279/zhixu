<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { X } from '@lucide/vue'
defineProps<{ title: string; width?: number }>()
defineEmits<{ close: [] }>()
const dialog = ref<HTMLDialogElement>()
const oldOverflow = document.body.style.overflow
onMounted(() => {
  dialog.value?.showModal()
  document.body.style.overflow = 'hidden'
})
onBeforeUnmount(() => {
  dialog.value?.close()
  document.body.style.overflow = oldOverflow
})
</script>

<template>
  <Teleport to="body">
    <dialog
      ref="dialog"
      class="modal"
      :aria-label="title"
      :style="{ width: (width || 520) + 'px' }"
      @cancel.prevent="$emit('close')"
    >
      <div class="modal-head">
        <h2>{{ title }}</h2>
        <button type="button" class="icon-btn" aria-label="关闭" @click="$emit('close')">
          <X :size="19" />
        </button>
      </div>
      <div class="modal-body"><slot /></div>
      <div v-if="$slots.footer" class="modal-footer"><slot name="footer" /></div>
    </dialog>
  </Teleport>
</template>
