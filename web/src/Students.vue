<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { Download, Pencil, Plus, RotateCcw, Search, Trash2, Upload } from '@lucide/vue'
import { api, go, toast } from './api'
import {
  allPages,
  canManage,
  message,
  statusColors,
  statuses,
  useList,
  type Group,
  type Student,
} from './StudentData'
import { downloadRoster } from './StudentCsv'
import Modal from './Modal.vue'
import Pager from './Pager.vue'
import StudentForm from './StudentForm.vue'
import StudentImport from './StudentImport.vue'
import StudentProfile from './StudentProfile.vue'

const props = defineProps<{ params: Record<string, string> }>()
const param = props.params
const query = ref((param.q || '').slice(0, 100))
const grade = ref<number | ''>(Number(param.grade) || '')
const classId = ref<number | ''>(Number(param.classId) || '')
const status = ref(statuses.includes(param.status) ? param.status : '')
const groups = ref<Group[]>([])
const classError = ref('')
const classLoading = ref(true)
const grades = computed(() => Array.from(new Set(groups.value.map((g) => g.grade))).sort((a, b) => b - a))
const options = computed(() => groups.value.filter((g) => !grade.value || g.grade === grade.value))
const active = computed(() => !!(query.value.trim() || classId.value || grade.value || status.value))

function path() {
  const p = new URLSearchParams({ q: query.value.trim() })
  if (grade.value) p.set('grade', String(grade.value))
  if (classId.value) p.set('classId', String(classId.value))
  if (status.value) p.set('status', status.value)
  return '/students?' + p
}

const { items, page, size, total, error, loading, load } = useList<Student>(path)
const pending = ref(false)
let timer: number | undefined

function search(next = 1) {
  window.clearTimeout(timer)
  pending.value = false
  return load(next)
}

watch(
  query,
  () => {
    pending.value = true
    window.clearTimeout(timer)
    timer = window.setTimeout(() => search(), 280)
  },
  { flush: 'sync' },
)
onUnmounted(() => window.clearTimeout(timer))

function changeGrade() {
  if (!options.value.some((g) => g.id === classId.value)) classId.value = ''
  search()
}

function reset() {
  query.value = ''
  grade.value = ''
  classId.value = ''
  status.value = ''
  search()
}

const dialog = ref<'form' | 'import' | 'remove' | 'export' | null>(null)
const selected = ref<Student>()
const profileId = ref<number>()
const saving = ref(false)
const warning = ref('')
const canExport = computed(() => !loading.value && !pending.value && !error.value && total.value > 0)
const canEdit = computed(() => !classLoading.value && !classError.value && canManage.value)

function open(kind: NonNullable<typeof dialog.value>, item?: Student) {
  if (!canManage.value) return
  if ((kind === 'form' || kind === 'import') && !canEdit.value) {
    toast(classError.value || '正在加载班级，请稍后再试', 'error')
    return
  }
  profileId.value = undefined
  warning.value = ''
  selected.value = item
  dialog.value = kind === 'import' && !groups.value.length ? 'form' : kind
}

async function loadClasses() {
  classError.value = ''
  classLoading.value = true
  try {
    groups.value = await allPages<Group>('/classes?q=')
  } catch (e) {
    classError.value = message(e)
  } finally {
    classLoading.value = false
  }
}

onMounted(async () => {
  search()
  if (Number(param.id) > 0) profileId.value = Number(param.id)
  await loadClasses()
  if (!param.id && canEdit.value) {
    if (param.action === 'new') open('form')
    else if (param.action === 'import') open('import')
  }
})

function done() {
  const edited = !!selected.value
  dialog.value = null
  if (edited) search(page.value)
  else reset()
}

async function removeStudent() {
  if (!canManage.value || !selected.value || saving.value) return
  saving.value = true
  warning.value = ''
  try {
    const s = selected.value
    await api('/students/' + s.id + '?version=' + s.version, 'DELETE')
    toast('已删除学生档案')
    done()
  } catch (e) {
    warning.value = message(e)
  } finally {
    saving.value = false
  }
}

async function exportCsv() {
  if (!canManage.value || !canExport.value || saving.value) return
  saving.value = true
  warning.value = ''
  try {
    const rows = await allPages<Student>(path(), total.value)
    await api('/students/export-log', 'POST', { count: rows.length })
    downloadRoster(rows)
    toast('已生成 ' + rows.length + ' 人的学生名册')
    dialog.value = null
  } catch (e) {
    warning.value = message(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="page students">
    <div class="page-head">
      <div>
        <h1>学生管理</h1>
        <p>查询学生档案、学籍状态与个人成绩</p>
      </div>
      <div v-if="canManage" class="actions">
        <button class="btn" :disabled="!canEdit" @click="open('import')">
          <Upload :size="16" />
          批量导入
        </button>
        <button class="btn" :disabled="!canExport" @click="open('export')">
          <Download :size="16" />
          导出名册
        </button>
        <button class="btn primary" :disabled="!canEdit" @click="open('form')">
          <Plus :size="17" />
          新增学生
        </button>
      </div>
    </div>
    <section class="panel">
      <form class="toolbar" role="search" @submit.prevent="search()">
        <div class="query">
          <Search :size="17" />
          <input
            v-model="query"
            type="search"
            maxlength="100"
            placeholder="搜索姓名、学号、班级或专业"
            aria-label="搜索姓名、学号、班级或专业"
          />
        </div>
        <select
          v-model="grade"
          aria-label="年级"
          :disabled="classLoading || !!classError"
          @change="changeGrade"
        >
          <option value="">全部年级</option>
          <option v-for="year in grades" :key="year" :value="year">{{ year }} 级</option>
        </select>
        <select
          v-model="classId"
          aria-label="班级"
          class="class-filter"
          :disabled="classLoading || !!classError"
          @change="search()"
        >
          <option value="">全部班级</option>
          <option v-if="classId && !options.some((g) => g.id === classId)" :value="classId">
            {{ classLoading ? '加载中…' : '班级不可用' }}
          </option>
          <option v-for="g in options" :key="g.id" :value="g.id">{{ g.name }}</option>
        </select>
        <select v-model="status" aria-label="学籍状态" @change="search()">
          <option value="">全部状态</option>
          <option v-for="value in statuses" :key="value">{{ value }}</option>
        </select>
        <button type="button" class="link reset" :disabled="!active" @click="reset">
          <RotateCcw :size="14" />
          重置
        </button>
        <span class="muted count" aria-live="polite">
          {{ loading || pending ? '查询中…' : error ? '' : '共 ' + total.toLocaleString() + ' 人' }}
        </span>
      </form>
      <div v-if="classError" role="alert" class="class-alert">
        班级加载失败，{{ classError }}
        <button class="link" @click="loadClasses">重试</button>
      </div>
      <div v-if="error" role="alert" class="empty">
        {{ error }}
        <button class="link" @click="search()">重试</button>
      </div>
      <div v-else-if="!items.length && loading" class="empty" role="status">正在加载学生名册…</div>
      <div v-else-if="!items.length" class="empty">
        <template v-if="active">
          没有找到符合条件的学生
          <button class="link" @click="reset">清空筛选</button>
        </template>
        <template v-else>
          还没有学生档案
          <button v-if="canEdit" class="link" @click="open('form')">新增学生</button>
        </template>
      </div>
      <div v-else class="table-wrap" :aria-busy="loading">
        <table>
          <thead>
            <tr>
              <th>学生 / 学号</th>
              <th class="gender">性别</th>
              <th class="group">班级 / 专业</th>
              <th class="year">年级</th>
              <th>学籍状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="s in items" :key="s.id">
              <td>
                <button class="person" :aria-label="'查看' + s.name + '的档案'" @click="profileId = s.id">
                  <span class="avatar" :class="'tone-' + (s.id % 5)">{{ s.name.slice(0, 1) }}</span>
                  <span class="details">
                    <strong>{{ s.name }}</strong>
                    <small>{{ s.studentNo }}</small>
                    <small class="mobile-group">{{ s.className }}</small>
                  </span>
                </button>
              </td>
              <td class="gender">{{ s.gender }}</td>
              <td class="group">
                <div class="details">
                  <span>{{ s.className }}</span>
                  <small>{{ s.major }}</small>
                </div>
              </td>
              <td class="year">{{ s.grade }} 级</td>
              <td>
                <span class="badge" :class="statusColors[s.status]">{{ s.status }}</span>
              </td>
              <td>
                <div class="actions">
                  <button class="link" @click="profileId = s.id">档案</button>
                  <template v-if="canManage">
                    <button
                      class="icon-btn"
                      title="编辑档案"
                      :aria-label="'编辑' + s.name"
                      :disabled="!canEdit"
                      @click="open('form', s)"
                    >
                      <Pencil :size="16" />
                    </button>
                    <button
                      class="icon-btn remove"
                      title="删除档案"
                      :aria-label="'删除' + s.name"
                      @click="open('remove', s)"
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
      <Pager v-if="total > 0 && !error" :page="page" :size="size" :total="total" @change="search" />
    </section>
    <StudentProfile
      v-if="profileId"
      :id="profileId"
      @edit="open('form', $event)"
      @close="profileId = undefined"
    />
    <StudentForm
      v-if="dialog === 'form'"
      :student="selected"
      :active-class="groups.find((g) => g.id === classId)?.id"
      :groups="groups"
      @new-class="go('classes', { action: 'new' })"
      @done="done"
      @close="dialog = null"
    />
    <StudentImport v-if="dialog === 'import'" :groups="groups" @done="done" @close="dialog = null" />
    <Modal
      v-if="dialog === 'remove' && selected"
      title="删除学生档案"
      :width="440"
      @close="!saving && (dialog = null)"
    >
      <div class="description">
        <strong>{{ selected.name }}（{{ selected.studentNo }}）</strong>
        <p>删除后无法恢复。有选课或成绩记录的学生不能删除，如已离校，请修改学籍状态。</p>
        <p v-if="warning" role="alert">{{ warning }}</p>
      </div>
      <template #footer>
        <button class="btn" :disabled="saving" @click="dialog = null">取消</button>
        <button class="btn danger" :disabled="saving" @click="removeStudent">
          {{ saving ? '删除中…' : '确认删除' }}
        </button>
      </template>
    </Modal>
    <Modal v-if="dialog === 'export'" title="导出学生名册" :width="440" @close="!saving && (dialog = null)">
      <div class="description">
        <strong>导出{{ active ? '筛选结果中的' : '全部' }} {{ total.toLocaleString() }} 名学生</strong>
        <p>CSV 文件含学号、班级、学籍状态和联系方式。请妥善保管，导出操作会写入审计日志。</p>
        <p v-if="warning" role="alert">{{ warning }}</p>
      </div>
      <template #footer>
        <button class="btn" :disabled="saving" @click="dialog = null">取消</button>
        <button class="btn primary" :disabled="saving" @click="exportCsv">
          {{ saving ? '正在生成…' : '确认导出' }}
        </button>
      </template>
    </Modal>
  </div>
</template>

<style scoped>
.students .query {
  position: relative;
  flex: 1 1 220px;
  max-width: 350px;
  min-width: 0;
}
.query svg {
  position: absolute;
  top: 50%;
  left: 12px;
  transform: translateY(-50%);
  color: var(--muted);
}
.query input {
  width: 100%;
  padding-left: 37px;
}
.students select {
  min-width: 106px;
}
.students select.class-filter {
  flex: 1 1 140px;
  max-width: 205px;
  text-overflow: ellipsis;
}
.reset {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}
.reset:disabled {
  color: var(--muted);
}
.count {
  margin-left: auto;
  font-size: 13px;
}
.table-wrap[aria-busy='true'] {
  opacity: 0.55;
}
.students td .actions {
  gap: 7px;
  flex-wrap: nowrap;
}
.students .remove:hover,
.students [role='alert'],
.description [role='alert'] {
  color: #b3313d;
}
.class-alert {
  font-size: 14px;
  padding: 0 20px 16px;
}
.person {
  display: flex;
  align-items: center;
  gap: 12px;
  width: fit-content;
  background: transparent;
  color: inherit;
  border: 0;
  padding: 0;
  text-align: left;
  font: inherit;
}
.person:hover strong {
  color: var(--primary);
}
.details {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  max-width: 220px;
  white-space: normal;
  overflow-wrap: anywhere;
  line-height: 1.45;
}
.details small {
  color: var(--muted);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}
.students .avatar {
  border-radius: 50%;
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  background: #e6f0ff;
  color: #235fc3;
  flex-shrink: 0;
  font-weight: 600;
}
.students .tone-1 {
  background: #e4f7f3;
  color: #147460;
}
.students .tone-2 {
  background: #f1eaff;
  color: #7145ba;
}
.students .tone-3 {
  background: #fff0de;
  color: #a45519;
}
.students .tone-4 {
  background: #ffeaef;
  color: #b23762;
}
.mobile-group {
  display: none;
}
.description {
  font-size: 14px;
  line-height: 1.75;
  overflow-wrap: anywhere;
}
.description p {
  margin: 8px 0 0;
}
@media (max-width: 1120px) {
  .students .count {
    display: none;
  }
  .students .gender {
    display: none;
  }
  .students th,
  .students td {
    padding: 13px 12px;
  }
}
@media (max-width: 760px) {
  .students .year {
    display: none;
  }
  .students .page-head .actions {
    gap: 6px;
    flex-wrap: wrap;
  }
  .students .page-head .btn {
    font-size: 13px;
    padding: 0 10px;
    gap: 4px;
  }
  .students .toolbar {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 9px;
    padding: 14px;
  }
  .students .query {
    grid-column: 1/-1;
    max-width: none;
  }
  .students .toolbar select {
    min-width: 0;
    width: 100%;
    max-width: none;
  }
  .students .reset {
    justify-content: center;
    min-height: 38px;
  }
}
@media (max-width: 600px) {
  .students .group {
    display: none;
  }
  .mobile-group {
    display: block;
  }
  .students .person {
    gap: 7px;
  }
  .students .avatar {
    width: 30px;
    height: 30px;
  }
  .students th,
  .students td {
    padding: 12px 6px;
    white-space: nowrap;
  }
  .students th:first-child,
  .students td:first-child {
    padding-left: 12px;
  }
  .students td .actions {
    gap: 2px;
  }
  .students th:last-child,
  .students td:last-child {
    text-align: right;
    padding-right: 10px;
  }
  .students td .actions {
    justify-content: flex-end;
  }
  .students .details {
    max-width: 30vw;
  }
  .students .details small {
    font-size: 11px;
  }
  .students .icon-btn {
    width: 32px;
    height: 36px;
  }
}
@media (max-width: 410px) {
  .students .page-head .btn {
    padding: 0 8px;
  }
  .students .page-head .btn svg {
    display: none;
  }
  .students .avatar {
    display: none;
  }
}
</style>
