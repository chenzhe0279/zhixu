<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import {
  UserRoundPlus,
  CalendarDays,
  Upload,
  ArrowRight,
  Users,
  School,
  LibraryBig,
  GraduationCap,
  ChevronRight,
  NotebookPen,
} from '@lucide/vue'
import { api, go, user } from './api'
import { formatTerm, currentTerm } from './CourseModel'
import { type Student, type Page, statusColors } from './StudentData'
import Distribution from './Distribution.vue'
import './home.css'

defineProps<{ params: Record<string, string> }>()
interface Overview {
  students: number
  active: number
  classes: number
  majors: number
  courses: number
  graded: number
  passed: number
  pending: number
  byMajor: { label: string; count: number }[]
  byGrade: { label: string; count: number }[]
  terms: { term: string; counts: number[] }[]
}
const data = ref<Overview>(),
  recent = ref<Student[]>([]),
  error = ref('')
const now = new Date()
const today = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long',
}).format(now)
const greeting =
  now.getHours() < 6
    ? '夜深了'
    : now.getHours() < 12
      ? '上午好'
      : now.getHours() < 14
        ? '中午好'
        : now.getHours() < 18
          ? '下午好'
          : '晚上好'
const admin = computed(() => user.value?.role === 'ADMIN')
const active = ref('专业')
const chips = ['专业', '年级']
const colors = ['#3774ee', '#35bfad', '#8d7be9', '#f7b44c', '#68bded', '#f38d88', '#b7c5dd']
const slices = computed(() => {
  if (!data.value) return []
  const original = active.value === '专业' ? data.value.byMajor : data.value.byGrade
  const list = original.slice(0, 6)
  if (original.length > 6)
    list.push({ label: '其他', count: original.slice(6).reduce((sum, x) => sum + x.count, 0) })
  let start = 0
  return list.map((s, i) => {
    const percent = (s.count * 100) / data.value!.students
    const offset = start
    start += percent
    return { ...s, percent, offset, color: colors[i] }
  })
})
const hover = ref(-1)
const cards = computed(() => {
  const d = data.value!
  return [
    {
      label: '学生总数',
      number: d.students.toLocaleString(),
      sub: '在读 ' + d.active.toLocaleString() + ' 人',
      icon: Users,
      page: 'students',
      tone: 'blue',
    },
    {
      label: '班级总数',
      number: d.classes.toLocaleString(),
      sub: '覆盖 ' + d.majors + ' 个专业',
      icon: School,
      page: 'classes',
      tone: 'mint',
    },
    {
      label: '开课总数',
      number: d.courses.toLocaleString(),
      sub: '共 ' + (d.graded + d.pending).toLocaleString() + ' 人次选课',
      icon: LibraryBig,
      page: 'courses',
      tone: 'purple',
    },
    {
      label: '成绩通过率',
      number: d.graded ? ((100 * d.passed) / d.graded).toFixed(1) + '%' : '—',
      sub: '已评 ' + d.graded.toLocaleString() + ' 人次',
      icon: GraduationCap,
      page: 'grades',
      tone: 'orange',
    },
  ]
})
async function load() {
  error.value = ''
  try {
    const [d, s] = await Promise.all([api<Overview>('/overview'), api<Page<Student>>('/students?size=5')])
    data.value = d
    recent.value = s.items
  } catch (e) {
    error.value = (e as Error).message
  }
}
onMounted(load)

function chooseGroup(group: string) {
  active.value = group
  hover.value = -1
}
</script>

<template>
  <div class="home page">
    <section class="welcome">
      <div class="welcome-text">
        <h1>{{ greeting }}，{{ user?.displayName }}</h1>
        <p>
          <CalendarDays :size="15" />
          {{ today }}
          <i></i>
          {{ formatTerm(currentTerm()) }}
        </p>
        <div class="actions" v-if="admin">
          <button class="btn primary" @click="go('students', { action: 'new' })">
            <UserRoundPlus :size="16" />
            新增学生
          </button>
          <button class="btn" @click="go('students', { action: 'import' })">
            <Upload :size="16" />
            批量导入
          </button>
        </div>
        <div v-else class="actions">
          <button class="btn primary" @click="go('students')">
            <Users :size="16" />
            查询学生
          </button>
          <button class="btn" @click="go('grades')">
            <NotebookPen :size="16" />
            课程成绩
          </button>
        </div>
      </div>
    </section>
    <div class="panel empty" v-if="error">
      {{ error }}
      <button class="link" @click="load">重试</button>
    </div>
    <template v-else-if="data">
      <section class="metrics" aria-label="全校数据">
        <button v-for="item in cards" :key="item.page" class="panel metric" @click="go(item.page)">
          <div>
            <span>{{ item.label }}</span>
            <strong>{{ item.number }}</strong>
            <small>{{ item.sub }}</small>
          </div>
          <div class="stat-symbol" :class="item.tone"><component :is="item.icon" :size="23" /></div>
        </button>
      </section>
      <section class="graphs">
        <Distribution :terms="data.terms" />
        <article class="panel structure">
          <div class="card-heading">
            <h2>学生构成</h2>
            <div class="switch">
              <button
                v-for="s in chips"
                :key="s"
                :aria-pressed="active === s"
                @click="chooseGroup(s)"
              >
                {{ s }}
              </button>
            </div>
          </div>
          <div v-if="!slices.length" class="empty">新增学生后可查看构成</div>
          <div v-else class="composition">
            <div class="donut">
              <svg viewBox="0 0 120 120" role="img" :aria-label="'学生按' + active + '分布'">
                <circle
                  v-for="(item, i) in slices"
                  :key="item.label"
                  cx="60"
                  cy="60"
                  r="48"
                  pathLength="100"
                  :stroke="item.color"
                  :stroke-width="hover === i ? 18 : 15"
                  fill="none"
                  transform="rotate(-90 60 60)"
                  :stroke-dasharray="Math.max(0.01, item.percent - (slices.length === 1 ? 0 : 0.48)) + ' 100'"
                  :stroke-dashoffset="-item.offset"
                  @mouseenter="hover = i"
                  @mouseleave="hover = -1"
                />
              </svg>
              <div>
                <strong>
                  {{
                    slices[hover] ? slices[hover].percent.toFixed(1) + '%' : data.students.toLocaleString()
                  }}
                </strong>
                <span>{{ slices[hover]?.label || '学生总数' }}</span>
              </div>
            </div>
            <ul class="legend-list">
              <li
                v-for="(item, i) in slices"
                :key="item.label"
                @mouseenter="hover = i"
                @mouseleave="hover = -1"
              >
                <i :style="{ background: item.color }"></i>
                <span :title="item.label">{{ item.label }}</span>
                <b>{{ item.count }}</b>
              </li>
            </ul>
          </div>
        </article>
      </section>
      <section class="panel latest">
        <div class="card-heading">
          <h2>最近新增学生</h2>
          <button class="link" @click="go('students')">
            查看全部
            <ArrowRight :size="15" />
          </button>
        </div>
        <div v-if="!recent.length" class="empty">还没有学生档案</div>
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>学生姓名</th>
                <th>学号</th>
                <th>专业</th>
                <th>所属班级</th>
                <th>学籍状态</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(s, i) in recent" :key="s.id" @click="go('students', { id: s.id })">
                <td>
                  <button class="student-link">
                    <span :style="{ background: colors[i] + '18', color: colors[i] }">{{ s.name[0] }}</span>
                    {{ s.name }}
                  </button>
                </td>
                <td>{{ s.studentNo }}</td>
                <td>{{ s.major }}</td>
                <td>{{ s.className }}</td>
                <td>
                  <span :class="['badge', statusColors[s.status]]">{{ s.status }}</span>
                </td>
                <td><ChevronRight :size="15" class="muted" /></td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </template>
    <div v-else class="panel empty">正在汇总教务数据…</div>
  </div>
</template>
