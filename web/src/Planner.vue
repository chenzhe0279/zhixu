<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import {
  ArrowLeft,
  ListChecks,
  Plus,
  Pencil,
  Archive,
  Flame,
  Check,
  LogOut,
  Search,
  RotateCcw,
  CircleCheck,
  CalendarClock,
  Trash2,
  Sun,
} from '@lucide/vue'
import { api, signOut, user } from './api'
import type { Session } from './blog'
import Modal from './Modal.vue'
import SignInBox from './SignInBox.vue'
import CheckCalendar from './CheckCalendar.vue'

type Task = {
  id: number
  title: string
  dueDate: string | null
  priority: number
  done: boolean
  version: number
}
type Habit = { id: number; title: string; startDate: string; archivedOn: string | null; streak: number }
type Board = {
  today: string
  year: number
  tasks: Task[]
  habits: Habit[]
  todayChecks: number[]
  checks: { habitId: number; day: string }[]
}
const board = ref<Board>()
const busy = ref(false)
const error = ref('')
const modal = ref<'task' | 'habit' | 'history' | 'archive' | 'delete'>()
const task = ref<Task>()
const habit = ref<Habit>()
const day = ref('')
const filter = ref('未完成')
const query = ref('')
const priorities = ['', '低', '普通', '高']
const today = computed(() => board.value?.today ?? '')
const tasks = computed(() => board.value?.tasks ?? [])
const active = computed(() => board.value?.habits.filter((h) => !h.archivedOn) ?? [])
const archived = computed(() => board.value?.habits.filter((h) => h.archivedOn) ?? [])
const pending = computed(() => tasks.value.filter((t) => !t.done))
const visible = computed(() =>
  tasks.value.filter((t) => {
    if (!t.title.toLowerCase().includes(query.value.trim().toLowerCase())) return false
    if (filter.value === '全部') return true
    if (filter.value === '已完成') return t.done
    if (filter.value === '今天') return !t.done && t.dueDate === today.value
    return !t.done
  }),
)
const checks = computed(() => {
  const days = new Map<string, Set<number>>()
  for (const item of board.value?.checks ?? []) {
    if (!days.has(item.day)) days.set(item.day, new Set())
    days.get(item.day)!.add(item.habitId)
  }
  return days
})
const counts = computed(() => new Map([...checks.value].map(([date, ids]) => [date, ids.size])))
const todayIds = computed(() => new Set(board.value?.todayChecks))
const checkedToday = computed(() => active.value.filter((h) => todayIds.value.has(h.id)).length)
const history = computed(
  () =>
    board.value?.habits.filter(
      (h) =>
        h.startDate <= day.value &&
        (!h.archivedOn || h.archivedOn > day.value || checks.value.get(day.value)?.has(h.id)),
    ) ?? [],
)
const title = computed(() => {
  if (modal.value === 'task') return task.value?.id ? '编辑待办' : '添加待办'
  if (modal.value === 'habit') return habit.value?.id ? '编辑每日事项' : '添加每日事项'
  if (modal.value === 'history') return day.value + ' · 打卡记录'
  if (modal.value === 'archive') return '已归档事项'
  return '删除待办'
})
const dateTitle = computed(() =>
  new Date(today.value + 'T00:00:00Z').toLocaleDateString('zh-CN', {
    timeZone: 'UTC',
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'long',
  }),
)

async function load(year?: number) {
  board.value = await api<Board>('/planner' + (year ? '?year=' + year : ''))
}
async function run(action: () => Promise<void>) {
  if (busy.value) return
  error.value = ''
  busy.value = true
  try {
    await action()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    busy.value = false
  }
}
async function start() {
  await run(async () => {
    user.value = (await api<Session>('/session')).user
    if (user.value) await load()
  })
}
onMounted(start)
watch(user, (account) => {
  if (account && !busy.value) run(() => load())
  if (!account) {
    board.value = undefined
    modal.value = undefined
    query.value = ''
    filter.value = '未完成'
  }
})
function open(kind: typeof modal.value) {
  error.value = ''
  modal.value = kind
}
function editTask(item?: Task) {
  task.value = item ? { ...item } : { id: 0, title: '', dueDate: null, priority: 2, done: false, version: 0 }
  open('task')
}
function editHabit(item?: Habit) {
  habit.value = item ? { ...item } : { id: 0, title: '', startDate: today.value, archivedOn: null, streak: 0 }
  open('habit')
}
function saveTask(item: Task) {
  return run(async () => {
    const { id, title, priority, done, version } = item
    await api('/planner/tasks' + (id ? '/' + id : ''), id ? 'PUT' : 'POST', {
      title,
      priority,
      done,
      version,
      dueDate: item.dueDate || null,
    })
    if (!id) {
      filter.value = '未完成'
      query.value = ''
    }
    modal.value = undefined
    await load(board.value?.year)
  })
}
function deleteTask() {
  return run(async () => {
    await api('/planner/tasks/' + task.value!.id + '?version=' + task.value!.version, 'DELETE')
    modal.value = undefined
    await load(board.value?.year)
  })
}
function saveHabit() {
  return run(async () => {
    const { id, title, startDate } = habit.value!
    await api('/planner/habits' + (id ? '/' + id : ''), id ? 'PUT' : 'POST', { title, startDate })
    modal.value = undefined
    await load(board.value?.year)
  })
}
function archive(item: Habit) {
  return run(async () => {
    await api('/planner/habits/' + item.id + '/archive', 'PUT', { done: !item.archivedOn })
    modal.value = undefined
    await load(board.value?.year)
  })
}
function toggle(item: Habit, date: string) {
  return run(async () => {
    const done = !(date === today.value ? todayIds.value : checks.value.get(date))?.has(item.id)
    await api('/planner/habits/' + item.id + '/checks/' + date, 'PUT', { done })
    await load(board.value?.year)
  })
}
function showDay(date: string) {
  day.value = date
  open('history')
}
</script>

<template>
  <div class="planner">
    <header class="bar">
      <nav>
        <a href="/">
          <ArrowLeft :size="17" />
          应用中心
        </a>
        <span class="divider" />
        <strong>
          <ListChecks :size="22" />
          待办与打卡
        </strong>
        <div v-if="user" class="account">
          <span>{{ user.displayName }}</span>
          <button aria-label="退出登录" title="退出登录" :disabled="busy" @click="run(signOut)">
            <LogOut :size="17" />
          </button>
        </div>
      </nav>
    </header>
    <main>
      <div v-if="error && !modal" role="alert" class="error">
        {{ error }}
        <button @click="start">重新加载</button>
      </div>
      <section v-if="!user && !busy" class="login">
        <h1>登录个人清单</h1>
        <SignInBox />
      </section>
      <p v-else-if="!board" class="loading">{{ busy ? '正在读取清单…' : '请重新加载' }}</p>
      <template v-else>
        <div class="day-heading">
          <div>
            <h1>我的一天</h1>
            <p>{{ dateTitle }}</p>
          </div>
          <div class="summary">
            <div>
              <ListChecks :size="20" />
              <b>{{ pending.length }}</b>
              项待完成
            </div>
            <div>
              <CircleCheck :size="19" />
              <b>{{ checkedToday }} / {{ active.length }}</b>
              今日打卡
            </div>
          </div>
        </div>
        <div class="panels">
          <section class="box">
            <header>
              <h2>
                <ListChecks :size="21" />
                待办清单
              </h2>
              <button class="new" @click="editTask()">
                <Plus :size="17" />
                添加待办
              </button>
            </header>
            <div class="filters">
              <button
                v-for="label in ['未完成', '今天', '已完成', '全部']"
                :key="label"
                :aria-pressed="filter === label"
                @click="filter = label"
              >
                {{ label }}
              </button>
              <label class="search">
                <Search :size="15" />
                <input type="search" aria-label="搜索待办" placeholder="搜索" v-model="query" />
              </label>
            </div>
            <div class="items">
              <div v-for="item in visible" :key="item.id" class="row" :class="{ done: item.done }">
                <button
                  class="tick"
                  :aria-label="item.title + ' 完成状态'"
                  :aria-pressed="item.done"
                  :disabled="busy"
                  @click="saveTask({ ...item, done: !item.done })"
                >
                  <Check v-if="item.done" :size="15" />
                </button>
                <div class="info">
                  <strong>{{ item.title }}</strong>
                  <small>
                    <span :class="'priority p' + item.priority">{{ priorities[item.priority] }}优先级</span>
                    <span v-if="item.dueDate" :class="{ late: !item.done && item.dueDate < today }">
                      <CalendarClock :size="13" />
                      {{ item.dueDate === today ? '今天' : item.dueDate }}
                      {{ !item.done && item.dueDate < today ? '已逾期' : '' }}
                    </span>
                  </small>
                </div>
                <button class="icon" :aria-label="'编辑待办 ' + item.title" @click="editTask(item)">
                  <Pencil :size="16" />
                </button>
              </div>
              <div v-if="!visible.length" class="empty">
                <ListChecks :size="27" />
                <p>
                  {{
                    !tasks.length
                      ? '添加第一项待办'
                      : query
                        ? '没有匹配的待办'
                        : filter === '未完成'
                          ? '所有待办已完成'
                          : '这里还没有待办'
                  }}
                </p>
              </div>
            </div>
          </section>
          <section class="box habits">
            <header>
              <h2>
                <Sun :size="21" />
                每日事项
              </h2>
              <button class="icon" aria-label="已归档事项" title="已归档事项" @click="open('archive')">
                <Archive :size="17" />
              </button>
              <button class="new" @click="editHabit()">
                <Plus :size="17" />
                添加事项
              </button>
            </header>
            <div class="progress">
              <div>
                <i :style="{ width: (active.length ? (checkedToday / active.length) * 100 : 0) + '%' }" />
              </div>
              {{ active.length ? Math.round((checkedToday / active.length) * 100) : 0 }}%
            </div>
            <div class="items">
              <div v-for="item in active" :key="item.id" class="row">
                <button
                  class="tick round"
                  :aria-label="item.title + ' 今日打卡'"
                  :aria-pressed="todayIds.has(item.id) ?? false"
                  :disabled="busy"
                  @click="toggle(item, today)"
                >
                  <Check v-if="todayIds.has(item.id)" :size="15" />
                </button>
                <div class="info">
                  <strong>{{ item.title }}</strong>
                  <small>
                    <span :class="{ streak: item.streak }">
                      <Flame :size="14" />
                      连续 {{ item.streak }} 天
                    </span>
                  </small>
                </div>
                <button class="icon" :aria-label="'编辑事项 ' + item.title" @click="editHabit(item)">
                  <Pencil :size="16" />
                </button>
              </div>
              <div v-if="!active.length" class="empty">
                <Sun :size="26" />
                <p>添加一项每天想坚持的事</p>
              </div>
            </div>
          </section>
        </div>
        <CheckCalendar
          :today="today"
          :year="board.year"
          :counts="counts"
          :busy="busy"
          @select="showDay"
          @year="(year) => run(() => load(year))"
        />
      </template>
    </main>
    <Modal v-if="modal" :title="title" :width="440" @close="open(undefined)">
      <div class="planner-dialog">
        <div v-if="error" role="alert" class="error">{{ error }}</div>
        <form v-if="modal === 'task' && task" @submit.prevent="saveTask(task)">
          <label class="field">
            待办名称
            <input v-model.trim="task.title" autofocus required maxlength="120" placeholder="要做什么？" />
          </label>
          <label class="field">
            截止日期
            <input type="date" v-model="task.dueDate" min="1900-01-01" max="9999-12-31" />
          </label>
          <label class="field">
            优先级
            <select v-model.number="task.priority">
              <option v-for="i in [3, 2, 1]" :key="i" :value="i">{{ priorities[i] }}</option>
            </select>
          </label>
          <div class="actions">
            <button v-if="task.id" type="button" class="btn danger" @click="open('delete')">
              <Trash2 :size="15" />
              删除
            </button>
            <button class="btn primary" :disabled="busy || !task.title">保存待办</button>
          </div>
        </form>
        <form v-else-if="modal === 'habit' && habit" @submit.prevent="saveHabit">
          <label class="field">
            事项名称
            <input
              v-model.trim="habit.title"
              autofocus
              required
              maxlength="60"
              placeholder="例如 阅读 20 分钟"
            />
          </label>
          <label class="field">
            开始日期
            <input
              type="date"
              required
              v-model="habit.startDate"
              :disabled="!!habit.id"
              min="1900-01-01"
              :max="today"
            />
          </label>
          <p v-if="habit.id">归档后从每日事项中移除，保留历史打卡记录。</p>
          <div class="actions">
            <button v-if="habit.id" type="button" class="btn" :disabled="busy" @click="archive(habit)">
              <Archive :size="15" />
              归档
            </button>
            <button class="btn primary" :disabled="busy || !habit.title">保存事项</button>
          </div>
        </form>
        <template v-else-if="modal === 'delete'">
          <p>确定删除「{{ task?.title }}」？</p>
          <div class="actions">
            <button class="btn" @click="open('task')">取消</button>
            <button class="btn danger" :disabled="busy" @click="deleteTask">确认删除</button>
          </div>
        </template>
        <template v-else-if="modal === 'archive'">
          <p v-if="!archived.length">暂无归档事项</p>
          <div v-for="item in archived" :key="item.id" class="row">
            <div class="info">
              <strong>{{ item.title }}</strong>
              <small>{{ item.archivedOn }} 归档</small>
            </div>
            <button class="btn small" :disabled="busy" @click="archive(item)">
              <RotateCcw :size="15" />
              恢复
            </button>
          </div>
        </template>
        <template v-else-if="modal === 'history'">
          <p v-if="!history.length">当天没有安排每日事项</p>
          <div v-for="item in history" :key="item.id" class="row">
            <div class="info">
              <strong>{{ item.title }}</strong>
            </div>
            <span v-if="item.archivedOn && item.archivedOn <= day">已打卡 · 已归档</span>
            <button
              v-else
              class="btn small"
              :class="{ primary: !checks.get(day)?.has(item.id) }"
              :disabled="busy"
              @click="toggle(item, day)"
            >
              {{ checks.get(day)?.has(item.id) ? '撤销打卡' : '打卡' }}
            </button>
          </div>
        </template>
      </div>
    </Modal>
  </div>
</template>
<style scoped src="./planner.css"></style>
