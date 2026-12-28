<script setup lang="ts">
import { computed } from 'vue'
import { ChevronLeft, ChevronRight } from '@lucide/vue'
const props = defineProps<{ page: number; size: number; total: number }>()
defineEmits<{ change: [page: number] }>()
const count = computed(() => Math.max(1, Math.ceil(props.total / props.size)))
const pages = computed(() => {
  const first = Math.max(1, Math.min(props.page - 2, count.value - 4))
  return Array.from({ length: Math.min(5, count.value) }, (_, i) => i + first)
})
</script>

<template>
  <nav class="pager" aria-label="分页">
    <span>共 {{ total.toLocaleString() }} 条</span>
    <button class="icon-btn" aria-label="上一页" :disabled="page <= 1" @click="$emit('change', page - 1)">
      <ChevronLeft :size="16" />
    </button>
    <button
      v-for="i in pages"
      :key="i"
      class="icon-btn"
      :aria-current="page === i ? 'page' : undefined"
      @click="$emit('change', i)"
    >
      {{ i }}
    </button>
    <button class="icon-btn" aria-label="下一页" :disabled="page >= count" @click="$emit('change', page + 1)">
      <ChevronRight :size="16" />
    </button>
  </nav>
</template>
