<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { BookOpen, ChevronRight, Pencil, Plus, Search, Trash2 } from '@lucide/vue'
import { api, go, toast, user } from './api'
import Modal from './Modal.vue'
import Pager from './Pager.vue'
import { currentTerm, formatTerm, type Course, type CourseForm, type Page } from './CourseModel'

const props = defineProps<{ params: Record<string, string> }>()
const admin = computed(() => user.value?.role === 'ADMIN')
const courses = ref<Course[]>([])
const terms = ref<string[]>([])
const query = ref('')
const term = ref('')
const page = ref(1)
const total = ref(0)
const size = 12
const loading = ref(false)
const error = ref('')
let request = 0

async function load(nextPage = 1) {
  const id = ++request
  loading.value = true
  error.value = ''
  try {
    const search = new URLSearchParams({ page: String(nextPage), size: String(size) })
    if (query.value.trim()) search.set('q', query.value.trim())
    if (term.value) search.set('term', term.value)
    const result = await api<Page<Course>>('/courses?' + search)
    if (request !== id) return
    if (!result.items.length && nextPage > 1) {
      await load(Math.max(1, Math.ceil(result.total / size)))
      return
    }
    courses.value = result.items
    total.value = result.total
    page.value = result.page
  } catch (e) {
    if (request === id) error.value = (e as Error).message
  } finally {
    if (request === id) loading.value = false
  }
}

async function loadTerms() {
  try {
    terms.value = await api<string[]>('/courses/terms')
    if (term.value && !terms.value.includes(term.value)) term.value = ''
  } catch (e) {
    toast((e as Error).message, 'error')
  }
}

watch(query, (_, __, cleanup) => {
  const timer = setTimeout(() => load(), 300)
  cleanup(() => clearTimeout(timer))
})
watch(term, () => load())

function reset() {
  query.value = ''
  term.value = ''
}

const editing = ref<Course | null>(null)
const form = ref<CourseForm | null>(null)
const removing = ref<Course | null>(null)
const busy = ref(false)
const warning = ref('')

function open(item?: Course) {
  if (!admin.value) return
  warning.value = ''
  editing.value = item ?? null
  form.value = item
    ? {
        code: item.code,
        name: item.name,
        term: item.term,
        teacher: item.teacher,
        credits: item.credits,
        capacity: item.capacity,
      }
    : { code: '', name: '', teacher: '', term: term.value || currentTerm(), credits: 2, capacity: 40 }
}

async function save() {
  if (busy.value || !form.value || !admin.value) return
  const [start, end] = form.value.term.split('-').map(Number)
  if (end !== start + 1) {
    warning.value = '学期的起止年份应连续，例如 2026-2027-1'
    return
  }
  busy.value = true
  warning.value = ''
  try {
    const item = editing.value
    if (item) {
      await api('/courses/' + item.id, 'PUT', { ...form.value, version: item.version })
    } else {
      await api('/courses', 'POST', form.value)
      reset()
    }
    form.value = null
    toast(item ? '已更新课程' : '已新增课程')
    await loadTerms()
    await load(item ? page.value : 1)
  } catch (e) {
    warning.value = (e as Error).message
  } finally {
    busy.value = false
  }
}

async function remove() {
  if (!removing.value || busy.value || !admin.value) return
  busy.value = true
  try {
    const item = removing.value
    await api('/courses/' + item.id + '?version=' + item.version, 'DELETE')
    removing.value = null
    toast('课程已删除')
    await loadTerms()
    await load(page.value)
  } catch (e) {
    warning.value = (e as Error).message
  } finally {
    busy.value = false
  }
}

onMounted(() => {
  loadTerms()
  load()
  if (props.params.action === 'new') open()
})

function askRemove(c: Course) {
  warning.value = ''
  removing.value = c
}
</script>

<template>
  <section class="page">
    <div class="page-head">
      <div>
        <h1>课程管理</h1>
        <p>查询开课信息，查看选课人数与成绩录入进度</p>
      </div>
      <div v-if="admin" class="actions">
        <button class="btn primary" @click="open()">
          <Plus :size="17" />
          新增课程
        </button>
      </div>
    </div>
    <div class="panel">
      <div class="toolbar course-tools">
        <label class="course-search">
          <Search :size="17" />
          <input
            v-model="query"
            aria-label="搜索课程"
            type="search"
            maxlength="60"
            placeholder="搜索课程名称、代码或教师"
          />
        </label>
        <select v-model="term" aria-label="学期">
          <option value="">全部学期</option>
          <option v-for="t in terms" :key="t" :value="t">{{ formatTerm(t) }}</option>
        </select>
        <button v-if="term || query" class="link" @click="reset">重置</button>
        <span class="muted course-count" aria-live="polite">
          {{ loading ? '查询中…' : '共 ' + total + ' 门课程' }}
        </span>
      </div>

      <div v-if="error" class="empty">
        {{ error }}
        <button class="link" @click="load()">重试</button>
      </div>
      <div v-else-if="!courses.length" class="empty">
        {{ loading ? '正在加载课程…' : term || query ? '没有符合条件的课程' : '暂无课程' }}
        <button v-if="!loading && (term || query)" class="link" @click="reset">清除筛选</button>
        <button v-else-if="admin && !loading" class="link" @click="open()">新增课程</button>
      </div>
      <template v-else>
        <div class="table-wrap" :aria-busy="loading">
          <table class="course-table">
            <thead>
              <tr>
                <th>课程信息</th>
                <th>开课学期</th>
                <th>授课教师</th>
                <th>选课人数</th>
                <th>已评分</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="c in courses" :key="c.id">
                <td>
                  <div class="course-name">
                    <span class="book"><BookOpen :size="19" /></span>
                    <div>
                      <button class="link course-title" @click="go('grades', { courseId: c.id })">
                        {{ c.name }}
                      </button>
                      <div class="course-sub">{{ c.code }} · {{ c.credits }} 学分</div>
                    </div>
                  </div>
                </td>
                <td data-label="学期">{{ formatTerm(c.term) }}</td>
                <td data-label="教师" class="teacher">{{ c.teacher }}</td>
                <td data-label="选课">
                  <div class="capacity" :class="{ full: c.studentCount >= c.capacity }">
                    {{ c.studentCount }}
                    <span class="muted">/ {{ c.capacity }}</span>
                    <span v-if="c.studentCount >= c.capacity" class="full-label">已满</span>
                    <div class="meter">
                      <div :style="{ width: (c.studentCount / c.capacity) * 100 + '%' }"></div>
                    </div>
                  </div>
                </td>
                <td data-label="已评分">
                  <span
                    class="badge"
                    :class="!c.studentCount ? 'gray' : c.gradedCount === c.studentCount ? 'green' : 'blue'"
                  >
                    {{ c.studentCount ? c.gradedCount + ' / ' + c.studentCount : '待选课' }}
                  </span>
                </td>
                <td>
                  <div class="course-actions">
                    <button class="link" @click="go('grades', { courseId: c.id })">
                      成绩单
                      <ChevronRight :size="15" />
                    </button>
                    <template v-if="admin">
                      <button
                        class="icon-btn"
                        :aria-label="'编辑' + c.name"
                        title="编辑课程"
                        @click="open(c)"
                      >
                        <Pencil :size="16" />
                      </button>
                      <button
                        class="icon-btn remove"
                        :disabled="!!c.studentCount"
                        :aria-label="'删除' + c.name"
                        :title="c.studentCount ? '已有选课记录，不能删除' : '删除课程'"
                        @click="askRemove(c)"
                      >
                        <Trash2 :size="16" />
                      </button>
                    </template>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <Pager :page="page" :size="size" :total="total" @change="load" />
      </template>
    </div>

    <Modal
      v-if="form"
      :title="editing ? '编辑课程' : '新增课程'"
      :width="570"
      @close="!busy && (form = null)"
    >
      <form id="course-form" class="form-grid" @submit.prevent="save">
        <label class="field wide">
          课程名称
          <input v-model.trim="form.name" required maxlength="60" placeholder="例如 数据结构与算法" />
        </label>
        <label class="field">
          课程代码
          <input
            v-model.trim="form.code"
            required
            maxlength="24"
            pattern="[A-Za-z0-9][A-Za-z0-9_\-]*"
            title="字母或数字开头，支持字母、数字、下划线和短横线"
            placeholder="例如 CS201"
          />
        </label>
        <label class="field">
          授课教师
          <input v-model.trim="form.teacher" required maxlength="40" placeholder="教师姓名" />
        </label>
        <label class="field wide">
          开课学期
          <input
            v-model.trim="form.term"
            list="course-terms"
            required
            maxlength="11"
            pattern="\d{4}-\d{4}-[12]"
            title="连续学年和学期，例如 2026-2027-1"
            placeholder="2026-2027-1"
          />
          <datalist id="course-terms">
            <option v-for="t in terms" :key="t" :value="t">{{ formatTerm(t) }}</option>
          </datalist>
          <span class="course-hint">例如 2026-2027-1，末位为 1 或 2。同一学期课程代码须唯一。</span>
        </label>
        <label class="field">
          学分
          <input v-model.number="form.credits" required type="number" min="0.1" max="99.9" step="0.1" />
        </label>
        <label class="field">
          课程容量（人）
          <input
            v-model.number="form.capacity"
            required
            type="number"
            :min="editing?.studentCount || 1"
            max="500"
          />
        </label>
        <div v-if="warning" role="alert" class="wide course-error">{{ warning }}</div>
      </form>
      <template #footer>
        <button class="btn" :disabled="busy" @click="form = null">取消</button>
        <button class="btn primary" form="course-form" type="submit" :disabled="busy">
          {{ busy ? '正在保存…' : '保存课程' }}
        </button>
      </template>
    </Modal>

    <Modal v-if="removing" title="删除课程" :width="420" @close="!busy && (removing = null)">
      <p>确定删除「{{ removing.name }}」（{{ removing.code }}）吗？删除后无法恢复。</p>
      <p v-if="warning" class="course-error" role="alert">{{ warning }}</p>
      <template #footer>
        <button class="btn" :disabled="busy" @click="removing = null">取消</button>
        <button class="btn danger" :disabled="busy" @click="remove">
          {{ busy ? '正在删除…' : '确认删除' }}
        </button>
      </template>
    </Modal>
  </section>
</template>

<style scoped>
.course-search {
  position: relative;
  width: min(320px, 100%);
}
.course-search svg {
  position: absolute;
  top: 50%;
  left: 12px;
  transform: translateY(-50%);
  color: var(--muted);
}
.course-search input {
  width: 100%;
  padding-left: 38px;
}
.course-tools select {
  width: auto;
  min-width: 150px;
}
.course-count {
  margin-left: auto;
  font-size: 13px;
}
.course-name,
.course-actions,
.course-actions .link {
  display: flex;
  align-items: center;
}
.course-name {
  gap: 12px;
  min-width: 145px;
  white-space: normal;
  overflow-wrap: anywhere;
}
.course-title {
  text-align: left;
  font-weight: 600;
  color: var(--text);
  white-space: normal;
}
.course-title:hover {
  color: var(--primary);
}
.book {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  flex: none;
  border-radius: 10px;
  color: var(--primary);
  background: #ecf3ff;
}
.course-sub {
  color: var(--muted);
  font-size: 12px;
  margin-top: 5px;
}
.teacher {
  max-width: 180px;
  white-space: normal;
  overflow-wrap: anywhere;
  min-width: 92px;
}
.capacity {
  min-width: 90px;
  font-variant-numeric: tabular-nums;
}
.full-label {
  color: #ad5915;
  font-size: 11px;
  margin-left: 5px;
}
.meter {
  width: 86px;
  height: 4px;
  margin-top: 6px;
  border-radius: 4px;
  overflow: hidden;
  background: #e9eef6;
}
.meter div {
  background: #5388ee;
  height: 100%;
}
.full .meter div {
  background: #e99c32;
}
.course-actions {
  gap: 4px;
}
.course-actions .link {
  gap: 1px;
  margin-right: 4px;
  white-space: nowrap;
}
.remove:enabled:hover,
.course-error {
  color: #bb3029;
}
.remove:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}
.course-hint {
  font-weight: 400;
  color: var(--muted);
  font-size: 12px;
}
@media (max-width: 820px) {
  .course-search {
    width: 100%;
  }
  .course-table,
  .course-table tbody {
    display: block;
  }
  .course-table thead {
    display: none;
  }
  .course-table tr {
    display: grid;
    grid-template-columns: 1.3fr 1fr;
    gap: 13px;
    padding: 18px;
    border-top: 1px solid var(--line);
  }
  .course-table td {
    display: block;
    border: 0;
    padding: 0;
    min-width: 0;
    white-space: normal;
  }
  .course-table td:first-child,
  .course-table td:last-child {
    grid-column: 1 / -1;
  }
  .course-table td[data-label]::before {
    content: attr(data-label);
    color: var(--muted);
    display: block;
    margin-bottom: 4px;
    font-size: 12px;
  }
  .course-actions {
    justify-content: flex-end;
    gap: 12px;
  }
}
</style>
