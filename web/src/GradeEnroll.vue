<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { Search, X } from '@lucide/vue'
import { api, toast } from './api'
import Modal from './Modal.vue'
import Pager from './Pager.vue'
import type { Course, Enrollment, Page } from './CourseModel'

interface Student {
  id: number
  name: string
  studentNo: string
  className: string
}
const props = defineProps<{ course: Course; roster: Enrollment[] }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const existing = computed(() => new Set(props.roster.map((item) => item.studentId)))
const free = computed(() => props.course.capacity - existing.value.size)
const selected = ref(new Map<number, Student>())
const query = ref('')
const page = ref(1)
const size = 8
const total = ref(0)
const students = ref<Student[]>([])
const error = ref('')
const warning = ref('')
const loading = ref(false)
const saving = ref(false)
let request = 0

const eligible = computed(() => students.value.filter((s) => !existing.value.has(s.id)))
const all = computed(() => !!eligible.value.length && eligible.value.every((s) => selected.value.has(s.id)))
const some = computed(() => !all.value && eligible.value.some((s) => selected.value.has(s.id)))

function selectOne(student: Student) {
  if (selected.value.has(student.id)) selected.value.delete(student.id)
  else if (selected.value.size < free.value) selected.value.set(student.id, student)
}

function selectPage() {
  const remove = all.value
  for (const student of eligible.value) {
    if (remove) selected.value.delete(student.id)
    else if (selected.value.size < free.value) selected.value.set(student.id, student)
  }
}

async function load(nextPage = 1) {
  const id = ++request
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams({
      page: String(nextPage),
      size: String(size),
      status: '在读',
      q: query.value.trim(),
    })
    const result = await api<Page<Student>>('/students?' + params)
    if (id !== request) return
    students.value = result.items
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

async function submit() {
  if (saving.value || !selected.value.size) return
  warning.value = ''
  saving.value = true
  try {
    await api('/enrollments', 'POST', { courseId: props.course.id, studentIds: [...selected.value.keys()] })
    toast('已为 ' + selected.value.size + ' 名学生选课')
    emit('saved')
  } catch (e) {
    warning.value = (e as Error).message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Modal title="批量选课" :width="700" @close="!saving && emit('close')">
    <div class="enroll-head">
      <strong>{{ course.name }}</strong>
      <span class="muted">剩余 {{ free }} 个名额</span>
    </div>
    <label class="enroll-search">
      <Search :size="16" />
      <input
        v-model="query"
        maxlength="60"
        type="search"
        aria-label="搜索在读学生"
        placeholder="搜索在读学生的姓名、学号或班级"
      />
    </label>
    <div v-if="selected.size" class="selections">
      <button
        v-for="[, s] of selected"
        :key="s.id"
        class="badge blue"
        :disabled="saving"
        :title="s.studentNo + ' 取消选择'"
        @click="selected.delete(s.id)"
      >
        {{ s.name }}
        <X :size="13" />
      </button>
    </div>
    <div v-if="error" class="empty">
      {{ error }}
      <button class="link" @click="load()">重试</button>
    </div>
    <div v-else-if="loading || !students.length" class="empty">
      {{ loading ? '正在查询…' : '没有匹配的在读学生' }}
    </div>
    <template v-else>
      <label class="selector select-all">
        <input
          type="checkbox"
          :checked="all"
          :indeterminate="some"
          :disabled="saving || !eligible.length || (!all && selected.size >= free)"
          @change="selectPage"
        />
        本页全选（按剩余名额）
      </label>
      <label
        v-for="s in students"
        :key="s.id"
        class="selector"
        :class="{ checked: selected.has(s.id), enrolled: existing.has(s.id) }"
      >
        <input
          type="checkbox"
          :checked="selected.has(s.id) || existing.has(s.id)"
          :disabled="saving || existing.has(s.id) || (!selected.has(s.id) && selected.size >= free)"
          @change="selectOne(s)"
        />
        <span class="student">
          <strong>{{ s.name }}</strong>
          <span>{{ s.studentNo }}</span>
        </span>
        <span class="muted group">{{ s.className }}</span>
        <span v-if="existing.has(s.id)" class="badge gray">已选课</span>
      </label>
      <Pager :page="page" :size="size" :total="total" @change="load" />
    </template>
    <p v-if="warning" class="warning" role="alert">{{ warning }}</p>
    <template #footer>
      <button class="btn" :disabled="saving" @click="emit('close')">取消</button>
      <button class="btn primary" :disabled="saving || !selected.size" @click="submit">
        {{ saving ? '正在选课…' : '确认选课（' + selected.size + ' 人）' }}
      </button>
    </template>
  </Modal>
</template>

<style scoped>
.enroll-head,
.selector,
.selections,
.student {
  display: flex;
  align-items: center;
  gap: 10px;
}
.enroll-head {
  justify-content: space-between;
  flex-wrap: wrap;
  font-size: 14px;
  overflow-wrap: anywhere;
}
.enroll-search {
  position: relative;
  display: block;
  margin: 12px 0;
}
.enroll-search svg {
  position: absolute;
  top: 11px;
  left: 12px;
  color: var(--muted);
}
.enroll-search input {
  width: 100%;
  padding-left: 36px;
}
.selections {
  flex-wrap: wrap;
  margin-bottom: 8px;
  max-height: 62px;
  overflow-y: auto;
  gap: 6px;
}
.selections button {
  border: none;
}
.selector {
  padding: 8px 10px;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
  font-size: 13px;
  overflow-wrap: anywhere;
}
.selector input {
  width: 16px;
  height: 16px;
  flex: none;
  accent-color: var(--primary);
  cursor: inherit;
}
.selector:hover,
.selector.checked {
  background: #f0f6ff;
}
.selector.enrolled {
  color: var(--muted);
  cursor: not-allowed;
}
.selector .badge {
  flex: none;
}
.select-all {
  color: var(--muted);
  background: #f7f9fc;
}
.student {
  width: 45%;
}
.student strong {
  font-weight: 500;
  min-width: 70px;
}
.group {
  flex: 1;
}
.warning {
  color: #bb3029;
  font-size: 13px;
}
@media (max-width: 580px) {
  .student {
    flex-direction: column;
    align-items: flex-start;
    gap: 3px;
  }
  .student strong {
    min-width: 0;
  }
  .selector {
    gap: 8px;
    padding: 8px 2px;
    font-size: 12px;
  }
}
</style>
