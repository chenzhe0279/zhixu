<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { Check, ChevronRight, Search } from '@lucide/vue'
import { api } from './api'
import Modal from './Modal.vue'
import Pager from './Pager.vue'
import { formatTerm, type Course, type Page } from './CourseModel'

defineProps<{ currentId: number }>()
const emit = defineEmits<{ close: []; choose: [id: number] }>()
const query = ref('')
const page = ref(1)
const size = 8
const total = ref(0)
const courses = ref<Course[]>([])
const error = ref('')
const loading = ref(false)
let request = 0

async function load(nextPage = 1) {
  const id = ++request
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({ page: String(nextPage), size: String(size), q: query.value.trim() })
    const result = await api<Page<Course>>('/courses?' + params)
    if (id !== request) return
    courses.value = result.items
    total.value = result.total
    page.value = result.page
  } catch (e) {
    if (id === request) error.value = (e as Error).message
  } finally {
    if (id === request) loading.value = false
  }
}

watch(query, (_, __, cleanup) => {
  const timer = setTimeout(() => load(), 300)
  cleanup(() => clearTimeout(timer))
})
onMounted(() => load())
</script>

<template>
  <Modal title="切换课程" :width="610" @close="emit('close')">
    <label class="course-search">
      <Search :size="16" />
      <input
        v-model="query"
        type="search"
        maxlength="60"
        aria-label="搜索课程"
        placeholder="搜索课程、代码、教师或学期"
      />
    </label>
    <div v-if="error" class="empty">
      {{ error }}
      <button class="link" @click="load()">重试</button>
    </div>
    <div v-else-if="loading || !courses.length" class="empty">
      {{ loading ? '正在查询…' : '没有匹配的课程' }}
    </div>
    <template v-else>
      <button
        v-for="c in courses"
        :key="c.id"
        class="choice"
        :class="{ active: c.id === currentId }"
        @click="emit('choose', c.id)"
      >
        <span>
          <strong>{{ c.name }}</strong>
          <small>{{ c.code }} · {{ c.teacher }} · {{ formatTerm(c.term) }}</small>
        </span>
        <Check v-if="c.id === currentId" :size="17" />
        <ChevronRight v-else :size="17" />
      </button>
      <Pager :page="page" :size="size" :total="total" @change="load" />
    </template>
  </Modal>
</template>

<style scoped>
.course-search {
  position: relative;
  display: block;
  margin-bottom: 12px;
}
.course-search svg {
  position: absolute;
  top: 11px;
  left: 12px;
  color: var(--muted);
}
.course-search input {
  width: 100%;
  padding-left: 36px;
}
.choice {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 11px 12px;
  width: 100%;
  gap: 8px;
  border: none;
  border-bottom: 1px solid var(--line);
  text-align: left;
  color: var(--text);
  background: transparent;
}
.choice span {
  overflow-wrap: anywhere;
}
.choice strong {
  font-size: 14px;
  font-weight: 600;
}
.choice small {
  display: block;
  margin-top: 4px;
  color: var(--muted);
  font-size: 12px;
}
.choice:hover,
.choice.active {
  color: var(--primary);
  background: #f0f6ff;
}
.choice svg {
  flex: none;
}
</style>
