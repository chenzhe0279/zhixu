<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { ArrowLeftRight, BookOpen, Download, RefreshCw, Save, Search, Undo2, UserPlus } from '@lucide/vue'
import { api, go, toast, user } from './api'
import GradeCourses from './GradeCourses.vue'
import GradeEnroll from './GradeEnroll.vue'
import Modal from './Modal.vue'
import Pager from './Pager.vue'
import {
  exportRoster,
  formatTerm,
  scoreText,
  summarize,
  validScore,
  type Course,
  type Enrollment,
  type Page,
} from './CourseModel'

const props = defineProps<{ params: Record<string, string> }>()
const editable = computed(() => ['STAFF', 'ADMIN'].includes(user.value?.role ?? ''))
const course = ref<Course>()
const roster = ref<Enrollment[]>([])
const switching = ref(false)
const adding = ref(false)
const removing = ref<Enrollment>()
const reviewing = ref(false)
const loading = ref(true)
const busy = ref(false)
const error = ref('')
const warning = ref('')
const query = ref('')
const filter = ref('')
const page = ref(1)
const size = 15
const drafts = ref<Record<number, string>>({})
const stats = computed(() => summarize(roster.value))

// Filter on saved grades to keep a row in place while the user types.
const filtered = computed(() => {
  const term = query.value.trim().toLowerCase()
  return roster.value.filter((item) => {
    if (filter.value === 'pending' && item.score !== null) return false
    if (filter.value === 'failed' && (item.score === null || item.score >= 60)) return false
    if (filter.value === 'graded' && item.score === null) return false
    if (filter.value === 'top' && (item.score === null || item.score < 90)) return false
    return (
      !term ||
      [item.studentName, item.studentNo, item.className].some((value) => value.toLowerCase().includes(term))
    )
  })
})
const rows = computed(() => filtered.value.slice((page.value - 1) * size, page.value * size))
watch([query, filter], () => {
  page.value = 1
})

function score(row: Enrollment) {
  const raw = drafts.value[row.id]
  return raw == null ? row.score : raw === '' ? null : Number(raw)
}
function statusColor(value: number | null) {
  return value === null ? 'gray' : value < 60 ? 'red' : value >= 90 ? 'blue' : 'green'
}
function invalid(row: Enrollment) {
  return !validScore(drafts.value[row.id] ?? '')
}
function changed(row: Enrollment) {
  return invalid(row) || score(row) !== row.score
}
const changes = computed(() => roster.value.filter(changed))
const mistakes = computed(() => changes.value.filter(invalid))
const clearing = computed(() => changes.value.filter((row) => score(row) === null).length)
const dirty = computed(() => changes.value.length > 0)

function clearFilter() {
  query.value = ''
  filter.value = ''
  page.value = 1
}

async function load(id = course.value?.id ?? Number(props.params.courseId || 0)) {
  loading.value = true
  error.value = ''
  warning.value = ''
  try {
    const selected = id
      ? await api<Course>('/courses/' + id)
      : (await api<Page<Course>>('/courses?size=1')).items[0]
    course.value = selected
    if (!selected) return
    // The backend caps course capacity at 500. Fetch the entire list for consistent stats and export.
    const result = await api<Page<Enrollment>>('/enrollments?courseId=' + selected.id + '&size=500')
    if (result.items.length !== result.total) throw new Error('选课名单不完整，请刷新重试')
    roster.value = result.items
    drafts.value = Object.fromEntries(roster.value.map((row) => [row.id, String(row.score ?? '')]))
    page.value = Math.max(1, Math.min(page.value, Math.ceil(filtered.value.length / size)))
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function reset() {
  if (dirty.value && !window.confirm('要放弃所有未保存的成绩吗？')) return false
  drafts.value = Object.fromEntries(roster.value.map((row) => [row.id, String(row.score ?? '')]))
  warning.value = ''
  return true
}
function choose(id: number) {
  switching.value = false
  if (course.value?.id === id && !error.value) return
  if (props.params.courseId === String(id)) void load(id)
  else go('grades', { courseId: id })
}
function enrolled() {
  adding.value = false
  clearFilter()
  void load()
}

async function drop() {
  if (!editable.value || !removing.value || busy.value || dirty.value) return
  busy.value = true
  warning.value = ''
  try {
    await api('/enrollments/' + removing.value.id + '?version=' + removing.value.version, 'DELETE')
    toast('已为 ' + removing.value.studentName + ' 退课')
    removing.value = undefined
    await load()
  } catch (e) {
    warning.value = (e as Error).message
  } finally {
    busy.value = false
  }
}

async function save(confirmed = false) {
  if (!editable.value || !course.value || !dirty.value || busy.value || loading.value) return
  if (mistakes.value.length) {
    await locateError()
    return
  }
  const items = changes.value.map((row) => ({ id: row.id, version: row.version, score: score(row) }))
  if (clearing.value && !confirmed) {
    reviewing.value = true
    return
  }
  reviewing.value = false
  warning.value = ''
  busy.value = true
  try {
    await api('/enrollments/scores', 'PUT', { courseId: course.value.id, items })
    toast('已保存 ' + items.length + ' 条成绩')
    drafts.value = {}
    await load()
  } catch (e) {
    warning.value = (e as Error).message
  } finally {
    busy.value = false
  }
}

async function download() {
  if (!course.value || !editable.value || busy.value || dirty.value || !roster.value.length) return
  if (
    !window.confirm(
      '将导出本课程全部 ' + roster.value.length + ' 人的学号、姓名、班级与成绩。请妥善保管文件。',
    )
  )
    return
  busy.value = true
  try {
    await api('/enrollments/export-log', 'POST', { courseId: course.value.id, count: roster.value.length })
    exportRoster(course.value, roster.value)
  } catch (e) {
    toast((e as Error).message, 'error')
  } finally {
    busy.value = false
  }
}

async function focusRow(index: number) {
  if (index < 0 || index >= filtered.value.length) return
  page.value = Math.floor(index / size) + 1
  const id = filtered.value[index].id
  await nextTick()
  const field = document.getElementById('score-' + id) as HTMLInputElement | null
  field?.focus()
  field?.select()
}
async function locateError() {
  const first = mistakes.value[0]
  if (!first) return
  clearFilter()
  await nextTick()
  await focusRow(roster.value.findIndex((row) => row.id === first.id))
}
function advance(event: KeyboardEvent, index: number) {
  if (event.isComposing || !rows.value[index] || invalid(rows.value[index])) return
  void focusRow((page.value - 1) * size + index + (event.shiftKey ? -1 : 1))
}
function beforeLeave(event: BeforeUnloadEvent) {
  if (!dirty.value) return
  event.preventDefault()
  event.returnValue = true
}
function shortcut(event: KeyboardEvent) {
  if (!editable.value || !(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 's') return
  event.preventDefault()
  if (!switching.value && !adding.value && !removing.value && !reviewing.value) void save()
}

onMounted(() => {
  window.addEventListener('beforeunload', beforeLeave)
  window.addEventListener('keydown', shortcut)
  void load()
})
onUnmounted(() => {
  window.removeEventListener('beforeunload', beforeLeave)
  window.removeEventListener('keydown', shortcut)
})

function askDrop(row: Enrollment) {
  warning.value = ''
  removing.value = row
}
</script>

<template>
  <section class="page grade-page" :data-unsaved="dirty ? 'scores' : undefined">
    <div class="page-head">
      <div>
        <h1>成绩管理</h1>
        <p>按课程查看选课名单、评分进度与成绩统计</p>
      </div>
      <div class="actions">
        <button v-if="!loading && (course || error)" class="btn" :disabled="busy" @click="switching = true">
          <ArrowLeftRight :size="16" />
          切换课程
        </button>
        <template v-if="course && !loading && !error && editable">
          <button
            class="btn"
            :disabled="busy || dirty || !roster.length"
            :title="dirty ? '请先保存或撤销成绩修改' : '导出本课程全部成绩'"
            @click="download"
          >
            <Download :size="16" />
            导出成绩
          </button>
          <button
            class="btn primary"
            :disabled="busy || dirty || roster.length >= course.capacity"
            :title="dirty ? '请先保存或撤销成绩修改' : ''"
            @click="adding = true"
          >
            <UserPlus :size="16" />
            {{ roster.length >= course.capacity ? '名额已满' : '批量选课' }}
          </button>
        </template>
      </div>
    </div>

    <div v-if="loading" class="panel empty" role="status">正在加载成绩单…</div>
    <div v-else-if="error" class="panel empty" role="alert">
      {{ error }}
      <button class="link" @click="load()">重试</button>
    </div>
    <div v-else-if="!course" class="panel empty">
      暂无课程
      <button v-if="user?.role === 'ADMIN'" class="link" @click="go('courses', { action: 'new' })">
        新增课程
      </button>
    </div>

    <template v-else>
      <section class="panel grade-overview">
        <div class="course-name">
          <span class="book"><BookOpen :size="22" /></span>
          <div>
            <h2>{{ course.name }}</h2>
            <p>
              {{ course.code }} · {{ formatTerm(course.term) }} · {{ course.teacher }} ·
              {{ course.credits }} 学分
            </p>
          </div>
          <button
            class="icon-btn"
            aria-label="刷新成绩单"
            title="刷新成绩单"
            :disabled="busy"
            @click="reset() && load()"
          >
            <RefreshCw :size="17" />
          </button>
        </div>
        <div class="grade-figures">
          <div class="completion">
            <div>
              已评分
              <b>{{ stats.count }}</b>
              / {{ roster.length }} 人
            </div>
            <div class="meter">
              <div :style="{ width: (roster.length ? (100 * stats.count) / roster.length : 0) + '%' }"></div>
            </div>
          </div>
          <div>
            <span>平均分</span>
            <strong>{{ stats.average }}</strong>
          </div>
          <div>
            <span>最高分</span>
            <strong>{{ stats.highest }}</strong>
          </div>
          <div>
            <span>通过率</span>
            <strong>{{ stats.pass }}</strong>
          </div>
          <div>
            <span>未通过人数</span>
            <strong :class="{ low: stats.failing }">{{ stats.failing }}</strong>
          </div>
        </div>
      </section>

      <div class="panel">
        <div class="toolbar grade-tools">
          <label class="roster-search">
            <Search :size="16" />
            <input
              v-model="query"
              aria-label="搜索选课名单"
              placeholder="搜索姓名、学号或班级"
              type="search"
              maxlength="60"
            />
          </label>
          <select v-model="filter" aria-label="按已保存成绩筛选">
            <option value="">全部学生（{{ roster.length }}）</option>
            <option value="pending">未评分（{{ roster.length - stats.count }}）</option>
            <option value="graded">已评分（{{ stats.count }}）</option>
            <option value="failed">未通过（{{ stats.failing }}）</option>
            <option value="top">优秀（{{ stats.outstanding }}）</option>
          </select>
          <button v-if="query || filter" class="link" @click="clearFilter">重置</button>
          <span class="grade-hint muted">
            {{ editable ? '回车跳到下一人，Ctrl + S 保存' : '当前账号仅可查看成绩' }}
          </span>
        </div>
        <div v-if="!roster.length" class="empty">
          还没有学生选修这门课
          <button v-if="editable" class="link" :disabled="busy" @click="adding = true">添加选课学生</button>
        </div>
        <div v-else-if="!rows.length" class="empty">
          没有匹配的学生
          <button class="link" @click="clearFilter">清除筛选</button>
        </div>
        <template v-else>
          <div class="table-wrap">
            <table class="grade-table">
              <thead>
                <tr>
                  <th>姓名</th>
                  <th>学号</th>
                  <th>班级</th>
                  <th>成绩（百分制）</th>
                  <th>评定</th>
                  <th v-if="editable">操作</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(row, i) in rows" :key="row.id" :class="{ modified: changed(row) }">
                  <td class="student">
                    <button class="link" @click="go('students', { id: row.studentId })">
                      {{ row.studentName }}
                    </button>
                  </td>
                  <td class="student-no">{{ row.studentNo }}</td>
                  <td class="student-class">{{ row.className }}</td>
                  <td class="grade-input">
                    <template v-if="editable">
                      <input
                        :id="'score-' + row.id"
                        v-model="drafts[row.id]"
                        type="text"
                        inputmode="decimal"
                        autocomplete="off"
                        maxlength="10"
                        placeholder="未评分"
                        :disabled="busy"
                        :aria-label="row.studentName + '的成绩'"
                        :aria-invalid="invalid(row)"
                        @keydown.enter.prevent="advance($event, i)"
                        @keydown.esc="drafts[row.id] = String(row.score ?? '')"
                      />
                      <small v-if="invalid(row)" class="low">0–100 分，最多一位小数</small>
                      <small v-else-if="changed(row)">原成绩 {{ row.score ?? '未评分' }}</small>
                    </template>
                    <strong v-else>{{ row.score ?? '—' }}</strong>
                  </td>
                  <td class="grade-status">
                    <span v-if="invalid(row)" class="badge red">请检查</span>
                    <span v-else class="badge" :class="statusColor(score(row))">
                      {{ scoreText(score(row)) }}
                    </span>
                  </td>
                  <td v-if="editable" class="grade-actions">
                    <button
                      v-if="changed(row)"
                      class="link"
                      :disabled="busy"
                      @click="drafts[row.id] = String(row.score ?? '')"
                    >
                      撤销
                    </button>
                    <button
                      v-else
                      class="link drop"
                      :disabled="busy || dirty || row.score !== null"
                      :title="
                        row.score !== null ? '已有成绩，不能退课' : dirty ? '请先保存或撤销成绩修改' : '退课'
                      "
                      @click="askDrop(row)"
                    >
                      退课
                    </button>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <Pager :page="page" :size="size" :total="filtered.length" @change="page = $event" />
        </template>
      </div>
      <p class="grade-note">
        统计和筛选以已保存成绩为准。通过率仅统计已评分学生，60 分及以上为通过，90 分及以上为优秀。
      </p>
      <div v-if="dirty" class="panel save-grades">
        <div aria-live="polite">
          <strong>已修改 {{ changes.length }} 条成绩</strong>
          <button v-if="mistakes.length" class="link low" @click="locateError">
            {{ mistakes.length }} 处格式有误，点击定位
          </button>
          <button v-else class="link" :disabled="busy" @click="reviewing = true">核对修改</button>
          <small v-if="warning" class="low" role="alert">{{ warning }}</small>
        </div>
        <div class="actions">
          <button class="btn" :disabled="busy" @click="reset">
            <Undo2 :size="16" />
            全部撤销
          </button>
          <button class="btn primary" :disabled="busy || !!mistakes.length" @click="save()">
            <Save :size="16" />
            {{ busy ? '正在保存…' : '保存成绩' }}
          </button>
        </div>
      </div>
    </template>

    <GradeCourses
      v-if="switching"
      :current-id="course?.id ?? 0"
      @close="switching = false"
      @choose="choose"
    />
    <GradeEnroll
      v-if="adding && course"
      :course="course"
      :roster="roster"
      @close="adding = false"
      @saved="enrolled"
    />
    <Modal v-if="reviewing && course" title="核对成绩修改" :width="620" @close="reviewing = false">
      <div class="review">
        <strong>{{ course.name }} · 本次将修改 {{ changes.length }} 人的成绩</strong>
        <p v-if="clearing" class="low" role="alert">
          其中 {{ clearing }} 人的已有成绩将被清空，请确认后提交。
        </p>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>姓名</th>
                <th>学号</th>
                <th>原成绩</th>
                <th>新成绩</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in changes" :key="item.id">
                <td>{{ item.studentName }}</td>
                <td>{{ item.studentNo }}</td>
                <td>{{ item.score ?? '未评分' }}</td>
                <td>
                  <strong :class="{ low: score(item) === null }">{{ score(item) ?? '清空' }}</strong>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
      <template #footer>
        <button class="btn" @click="reviewing = false">继续编辑</button>
        <button class="btn" :class="clearing ? 'danger' : 'primary'" @click="save(true)">
          {{ clearing ? '确认清空并保存' : '确认保存' }}
        </button>
      </template>
    </Modal>
    <Modal v-if="removing && course" title="确认退课" :width="430" @close="!busy && (removing = undefined)">
      <p>确定为 {{ removing.studentName }}（{{ removing.studentNo }}）退选「{{ course.name }}」吗？</p>
      <p v-if="warning" role="alert" class="low">{{ warning }}</p>
      <template #footer>
        <button class="btn" :disabled="busy" @click="removing = undefined">取消</button>
        <button class="btn danger" :disabled="busy" @click="drop">
          {{ busy ? '正在退课…' : '确认退课' }}
        </button>
      </template>
    </Modal>
  </section>
</template>

<style scoped>
.review {
  overflow-wrap: anywhere;
}
.review .table-wrap {
  margin-top: 14px;
  max-height: 50vh;
}
.review th,
.review td {
  padding: 10px 12px;
  white-space: nowrap;
}
.review th {
  position: sticky;
  top: 0;
  background: #f6f8fd;
}
.review .low {
  color: #ba332c;
}
.grade-page {
  font-variant-numeric: tabular-nums;
}
.grade-page .actions {
  flex-wrap: wrap;
}
.grade-overview {
  padding: 22px 24px;
}
.course-name {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--line);
}
.course-name h2 {
  font-size: 18px;
  margin: 0 0 4px;
  overflow-wrap: anywhere;
}
.course-name p {
  margin: 0;
  color: var(--muted);
  font-size: 13px;
  overflow-wrap: anywhere;
}
.course-name .icon-btn {
  margin-left: auto;
  flex: none;
}
.book {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: none;
  border-radius: 12px;
  color: var(--primary);
  background: #eaf2ff;
}
.grade-figures {
  display: grid;
  grid-template-columns: 1.5fr repeat(4, 1fr);
  margin-top: 18px;
  align-items: center;
  font-size: 13px;
  color: var(--muted);
}
.grade-figures > div + div {
  padding-left: clamp(15px, 3vw, 46px);
  border-left: 1px solid var(--line);
}
.grade-figures strong,
.completion b {
  color: var(--text);
  font-size: 23px;
  font-weight: 600;
}
.grade-figures strong {
  display: block;
  margin-top: 6px;
  line-height: 1.1;
}
.grade-page .low {
  color: #ba332c;
}
.completion b {
  margin-left: 4px;
  font-size: 20px;
}
.meter {
  width: 78%;
  height: 6px;
  border-radius: 8px;
  margin-top: 10px;
  background: #eaf0f7;
  overflow: hidden;
}
.meter div {
  height: 100%;
  background: var(--primary);
  border-radius: inherit;
}
.roster-search {
  position: relative;
  width: min(275px, 100%);
}
.roster-search svg {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  left: 12px;
  color: var(--muted);
}
.roster-search input {
  width: 100%;
  padding-left: 36px;
}
.grade-tools select {
  width: auto;
}
.grade-hint,
.grade-note {
  font-size: 12px;
}
.grade-hint {
  margin-left: auto;
}
.grade-note {
  color: var(--muted);
  margin: -6px 2px 0;
}
.grade-table td {
  padding-top: 11px;
  padding-bottom: 11px;
}
.grade-table .student,
.student-class {
  max-width: 230px;
  overflow-wrap: anywhere;
  white-space: normal;
}
.student .link {
  white-space: normal;
  font-weight: 600;
  text-align: left;
}
.grade-input input {
  width: 90px;
  height: 36px;
  text-align: center;
  scroll-margin: 110px 0 160px;
}
.grade-input small,
.save-grades small {
  display: block;
  font-size: 12px;
  margin-top: 4px;
  color: var(--muted);
}
.grade-table tr.modified {
  background: #f6f9ff;
}
.modified .grade-input input {
  border-color: var(--primary);
}
.grade-input input[aria-invalid='true'] {
  border-color: #ba332c;
  background: #fff6f5;
}
.grade-actions .drop {
  color: #b93530;
}
.grade-actions .drop:disabled {
  color: var(--muted);
  opacity: 0.65;
  cursor: not-allowed;
}
.save-grades {
  position: sticky;
  bottom: 12px;
  z-index: 3;
  background: #fff;
  border: 1px solid #c6d7ff;
  padding: 14px 20px;
  box-shadow: 0 4px 18px #284e8f1c;
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
}
.save-grades strong {
  margin-right: 14px;
  font-weight: 600;
}
@media (max-width: 870px) {
  .grade-overview {
    padding: 17px;
  }
  .grade-figures {
    grid-template-columns: repeat(4, 1fr);
    gap: 16px 0;
    font-size: 12px;
  }
  .grade-figures strong {
    font-size: clamp(17px, 4vw, 21px);
  }
  .grade-figures > div + div {
    padding-left: 8px;
  }
  .grade-figures > div:nth-child(2) {
    padding: 0;
    border: 0;
  }
  .completion {
    grid-column: 1/-1;
    display: flex;
    gap: 14px;
    align-items: center;
  }
  .completion b {
    font-size: 16px;
  }
  .meter {
    flex: 1;
    margin: 0;
  }
  .grade-hint {
    display: none;
  }
  .grade-table,
  .grade-table tbody {
    display: block;
  }
  .grade-table thead {
    display: none;
  }
  .grade-table tr {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto auto;
    align-items: center;
    gap: 8px 14px;
    border-top: 1px solid var(--line);
    padding: 15px 18px;
  }
  .grade-table td {
    border: 0;
    padding: 0;
    display: block;
    max-width: none;
    min-width: 0;
  }
  .student {
    align-self: end;
  }
  .student-no,
  .student-class {
    color: var(--muted);
    font-size: 12px;
    grid-column: 1;
    overflow-wrap: anywhere;
    white-space: normal;
  }
  .grade-table .grade-input {
    grid-column: 2;
    grid-row: 1/4;
    text-align: center;
    max-width: 95px;
    white-space: normal;
  }
  .grade-status {
    grid-column: 3;
    grid-row: 1/3;
  }
  .grade-actions {
    grid-column: 3;
    grid-row: 3;
    text-align: center;
    font-size: 13px;
  }
  .save-grades {
    padding: 14px;
  }
  .save-grades .actions {
    margin-left: auto;
  }
}
@media (max-width: 550px) {
  .roster-search {
    width: 100%;
  }
  .grade-page .page-head .btn {
    padding: 0 10px;
    font-size: 13px;
    gap: 5px;
  }
  .grade-page .page-head .actions {
    gap: 7px;
  }
  .grade-table tr {
    gap: 6px 10px;
    padding: 13px;
  }
  .grade-input input {
    width: 78px;
  }
  .save-grades .actions {
    width: 100%;
  }
  .save-grades .btn {
    flex: 1;
    padding: 0 8px;
  }
}
</style>
