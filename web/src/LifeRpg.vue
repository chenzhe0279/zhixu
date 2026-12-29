<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import {
  ArrowLeft,
  Check,
  ChevronLeft,
  ChevronRight,
  Flag,
  Flame,
  LogOut,
  Map,
  Pencil,
  Plus,
  ScrollText,
  Swords,
  Target,
  Trophy,
} from '@lucide/vue'
import { api, user, signOut } from './api'
import type { Session } from './blog'
import SignInBox from './SignInBox.vue'
import Modal from './Modal.vue'

type Entry = { id: number; title: string }
type Hero = { id: number; name: string; vision: string }
type Stage = Entry & { bossId: number }
type Task = Entry & {
  stageId: number
  category: string
  important: boolean
  urgent: boolean
  dueDate: string | null
  version: number
  priority: number
  done: boolean
}
type Habit = Entry & { category: string; checked: boolean; days: number; archivedOn: string | null }
type Notes = { keepText: string; improveText: string; stopText: string; startText: string }
type Board = {
  today: string
  characters: Hero[]
  character: Hero
  bosses: Entry[]
  stages: Stage[]
  tasks: Task[]
  habits: Habit[]
  availableTasks: Entry[]
  availableHabits: Entry[]
  reviews: (Notes & { weekStart: string })[]
  xp: number
  attributes: Record<string, number>
}
type Dialog =
  | '创建角色'
  | '编辑角色'
  | '新建目标'
  | '新建关卡'
  | '新建任务'
  | '编辑任务'
  | '新建习惯'
  | '每周复盘'
  | '成长规则'

const categories = ['事业', '财富', '健康', '关系', '娱乐', '创造', '学习', '生活']
const quadrants = [
  { title: '重要且紧急', tip: '立即处理', important: true, urgent: true },
  { title: '重要不紧急', tip: '安排时间', important: true, urgent: false },
  { title: '紧急不重要', tip: '尽快处理', important: false, urgent: true },
  { title: '不重要不紧急', tip: '有空再做', important: false, urgent: false },
]
const fields = [
  ['keepText', 'Keep · 保持', '哪些做法值得继续？'],
  ['improveText', 'Improve · 改进', '哪里可以做得更好？'],
  ['stopText', 'Stop · 停止', '哪些事情可以放下？'],
  ['startText', 'Start · 开始', '下周想尝试什么？'],
] as const
const board = ref<Board>()
const busy = ref(false)
const error = ref('')
const message = ref('')
const modal = ref<Dialog>()
const stageId = ref(0)
const bossId = ref(0)
const profile = ref({ name: '', vision: '', starter: false })
const title = ref('')
const form = ref({ id: 0, stageId: 0, plannerId: 0, category: '学习', quadrant: 0, dueDate: '', version: 0 })
const week = ref('')
const notes = ref<Notes>({ keepText: '', improveText: '', stopText: '', startText: '' })
const showDone = ref(false)
const hero = computed(() => board.value?.character)
const path = computed(() => '/rpg/characters/' + hero.value?.id)
const habits = computed(() => board.value?.habits.filter((h) => !h.archivedOn) ?? [])
const tasks = computed(
  () => board.value?.tasks.filter((t) => !stageId.value || t.stageId === stageId.value) ?? [],
)
const groups = computed(() =>
  quadrants.map((q) => ({
    ...q,
    items: tasks.value.filter(
      (t) => t.important === q.important && t.urgent === q.urgent && (showDone.value || !t.done),
    ),
  })),
)
const complete = computed(() => tasks.value.filter((t) => t.done).length)
const choices = computed(() =>
  modal.value === '新建习惯' ? board.value?.availableHabits : board.value?.availableTasks,
)
const monday = computed(() => {
  if (!board.value) return ''
  const date = new Date(board.value.today + 'T00:00:00Z')
  return shift(board.value.today, -((date.getUTCDay() + 6) % 7))
})
function shift(day: string, count: number) {
  return new Date(Date.parse(day) + count * 86400000).toISOString().slice(0, 10)
}
function stageProgress(id: number) {
  const rows = board.value?.tasks.filter((t) => t.stageId === id) ?? []
  return {
    done: rows.filter((t) => t.done).length,
    total: rows.length,
    cleared: rows.length > 0 && rows.every((t) => t.done),
  }
}
function bossProgress(id: number) {
  const stages = board.value?.stages.filter((s) => s.bossId === id) ?? []
  return { done: stages.filter((s) => stageProgress(s.id).cleared).length, total: stages.length }
}
function open(kind?: Dialog) {
  error.value = ''
  modal.value = kind
}
function editHero(create: boolean) {
  profile.value = {
    name: create ? '' : hero.value!.name,
    vision: create ? '' : hero.value!.vision,
    starter: false,
  }
  open(create ? '创建角色' : '编辑角色')
}
function editTitle(kind: '新建目标' | '新建关卡', id = 0) {
  title.value = ''
  bossId.value = id
  open(kind)
}
function editItem(kind: '新建任务' | '新建习惯' | '编辑任务', item?: Task, quadrant = 0) {
  title.value = item?.title ?? ''
  form.value = {
    id: item?.id ?? 0,
    stageId: item?.stageId || stageId.value || board.value?.stages[0]?.id || 0,
    plannerId: 0,
    category: item?.category ?? (kind === '新建习惯' ? '健康' : '学习'),
    dueDate: item?.dueDate ?? '',
    version: item?.version ?? 0,
    quadrant: item
      ? quadrants.findIndex((q) => q.important === item.important && q.urgent === item.urgent)
      : quadrant,
  }
  open(kind)
}
function review(start: string) {
  week.value = start
  const saved = board.value?.reviews.find((r) => r.weekStart === start)
  notes.value = {
    keepText: saved?.keepText ?? '',
    improveText: saved?.improveText ?? '',
    stopText: saved?.stopText ?? '',
    startText: saved?.startText ?? '',
  }
  open('每周复盘')
}
async function run(action: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  message.value = ''
  error.value = ''
  try {
    await action()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    busy.value = false
  }
}
async function load(id?: number) {
  const selected = id ?? hero.value?.id ?? (await api<Hero[]>('/rpg/characters'))[0]?.id
  if (!selected) {
    editHero(true)
    return
  }
  const data = await api<Board>('/rpg/characters/' + selected)
  if (hero.value?.id !== selected) {
    stageId.value = 0
    showDone.value = false
  }
  board.value = data
}
function start() {
  return run(async () => {
    user.value = (await api<Session>('/session')).user
    if (user.value) await load()
  })
}
onMounted(start)
watch(user, (account) => {
  if (!account) {
    board.value = undefined
    open()
    message.value = ''
  } else if (!busy.value) run(() => load())
})
function save() {
  return run(async () => {
    const kind = modal.value
    const f = form.value
    let id = hero.value?.id
    if (kind === '创建角色') id = (await api<{ id: number }>('/rpg/characters', 'POST', profile.value)).id
    if (kind === '编辑角色') await api(path.value, 'PUT', profile.value)
    if (kind === '新建目标') await api(path.value + '/bosses', 'POST', { title: title.value })
    if (kind === '新建关卡') {
      const result = await api<{ id: number }>('/rpg/bosses/' + bossId.value + '/stages', 'POST', {
        title: title.value,
      })
      stageId.value = result.id
    }
    if (kind === '新建任务' || kind === '编辑任务') {
      const q = quadrants[f.quadrant]
      await api('/rpg/tasks' + (f.id ? '/' + f.id : ''), f.id ? 'PUT' : 'POST', {
        title: title.value,
        stageId: f.stageId,
        category: f.category,
        important: q.important,
        urgent: q.urgent,
        dueDate: f.dueDate || null,
        plannerId: f.plannerId || null,
        version: f.version,
      })
      stageId.value = f.stageId
    }
    if (kind === '新建习惯')
      await api(path.value + '/habits', 'POST', {
        title: title.value,
        category: f.category,
        plannerId: f.plannerId || null,
      })
    if (kind === '每周复盘') await api(path.value + '/reviews/' + week.value, 'PUT', notes.value)
    open()
    await load(id)
    message.value = kind === '每周复盘' ? '复盘已保存' : '已保存'
  })
}
function toggle(item: Task | Habit) {
  return run(async () => {
    const xp = board.value!.xp
    if ('done' in item) {
      const { title, dueDate, priority, version, done } = item
      await api('/planner/tasks/' + item.id, 'PUT', { title, dueDate, priority, version, done: !done })
    } else
      await api('/planner/habits/' + item.id + '/checks/' + board.value!.today, 'PUT', {
        done: !item.checked,
      })
    await load()
    const gained = board.value!.xp - xp
    message.value =
      (gained > 0 ? '+' : '') +
      gained +
      ' XP' +
      (Math.floor(board.value!.xp / 100) > Math.floor(xp / 100) ? ' · 升级了！' : '')
  })
}
</script>

<template>
  <div class="rpg">
    <nav>
      <a href="/">
        <ArrowLeft :size="16" />
        应用中心
      </a>
      <strong>
        <Swords :size="21" />
        人生 RPG
      </strong>
      <div v-if="user" class="account">
        <span>{{ user.displayName }}</span>
        <button title="退出登录" aria-label="退出登录" :disabled="busy" @click="run(signOut)">
          <LogOut :size="17" />
        </button>
      </div>
    </nav>
    <main>
      <p v-if="error && !modal" role="alert" class="alert">
        {{ error }}
        <button @click="start">重新加载</button>
      </p>
      <div v-if="!user && !busy" class="welcome">
        <section class="login">
          <h1>登录人生 RPG</h1>
          <SignInBox />
        </section>
      </div>
      <div v-else-if="!board" class="welcome">
        <section class="login">
          <h1>开启你的冒险</h1>
          <button class="add" @click="editHero(true)">创建角色</button>
        </section>
      </div>
      <template v-else>
        <section class="hero">
          <div class="hero-info">
            <div class="hero-title">
              <span class="badge-level">Lv. {{ Math.floor(board.xp / 100) + 1 }}</span>
              <h1>{{ board.character.name }}</h1>
              <button aria-label="编辑角色" @click="editHero(false)"><Pencil :size="17" /></button>
            </div>
            <p class="vision">{{ board.character.vision || '写下你想成为怎样的人' }}</p>
            <div class="xp">
              <span>{{ board.xp % 100 }} / 100 XP</span>
              <button @click="open('成长规则')">成长规则</button>
            </div>
            <div class="bar"><i :style="{ width: (board.xp % 100) + '%' }" /></div>
            <div class="hero-options">
              <select
                aria-label="切换角色"
                :value="board.character.id"
                :disabled="busy"
                @change="run(() => load(Number(($event.target as HTMLSelectElement).value)))"
              >
                <option v-for="item in board.characters" :key="item.id" :value="item.id">
                  {{ item.name }}
                </option>
              </select>
              <button @click="editHero(true)">
                <Plus :size="16" />
                创建角色
              </button>
            </div>
          </div>
          <div class="attributes">
            <div v-for="(value, label) in board.attributes" :key="label">
              <span>{{ label }}</span>
              <b>{{ value }}</b>
            </div>
          </div>
        </section>
        <div class="dashboard">
          <section class="tasks panel-rpg">
            <header>
              <h2>
                <Swords :size="20" />
                任务看板
              </h2>
              <button class="add" :disabled="!board.stages.length" @click="editItem('新建任务')">
                <Plus :size="16" />
                新建任务
              </button>
            </header>
            <div class="filters">
              <select v-model.number="stageId" aria-label="筛选关卡">
                <option :value="0">全部关卡</option>
                <option v-for="s in board.stages" :key="s.id" :value="s.id">{{ s.title }}</option>
              </select>
              <span>{{ complete }} / {{ tasks.length }} 已完成</span>
              <label>
                <input type="checkbox" v-model="showDone" />
                显示已完成
              </label>
            </div>
            <div v-if="!board.stages.length" class="empty-board">
              <Flag :size="30" />
              <p>
                {{
                  board.bosses.length ? '为目标添加第一关，开始安排任务' : '先创建一个目标，再把它拆成关卡'
                }}
              </p>
              <button
                class="add"
                @click="
                  board.bosses.length ? editTitle('新建关卡', board.bosses[0].id) : editTitle('新建目标')
                "
              >
                {{ board.bosses.length ? '新建关卡' : '新建目标' }}
              </button>
            </div>
            <div v-else class="quadrants">
              <section v-for="(group, index) in groups" :key="group.title" :class="'q' + index">
                <header>
                  <h3>{{ group.title }}</h3>
                  <span>{{ group.tip }}</span>
                  <button
                    :aria-label="'添加' + group.title + '任务'"
                    @click="editItem('新建任务', undefined, index)"
                  >
                    <Plus :size="16" />
                  </button>
                </header>
                <div v-for="item in group.items" :key="item.id" class="row" :class="{ done: item.done }">
                  <button
                    class="tick"
                    :aria-pressed="item.done"
                    :disabled="busy"
                    :aria-label="item.title + ' 完成状态'"
                    @click="toggle(item)"
                  >
                    <Check v-if="item.done" :size="15" />
                  </button>
                  <div class="details">
                    <strong>{{ item.title }}</strong>
                    <small>
                      {{ item.category }} · {{ board.stages.find((s) => s.id === item.stageId)?.title }}
                      <span v-if="item.dueDate" :class="{ late: item.dueDate < board.today && !item.done }">
                        {{ item.dueDate === board.today ? '今天' : item.dueDate }}
                      </span>
                    </small>
                  </div>
                  <button :aria-label="'编辑任务 ' + item.title" @click="editItem('编辑任务', item)">
                    <Pencil :size="15" />
                  </button>
                </div>
                <p v-if="!group.items.length" class="empty-row">暂无任务</p>
              </section>
            </div>
            <footer>
              <a href="/apps/planner">查看待办与打卡</a>
              <span role="status">{{ message }}</span>
            </footer>
          </section>
          <aside>
            <section class="panel-rpg">
              <header>
                <h2>
                  <Map :size="20" />
                  目标地图
                </h2>
                <button class="link-add" @click="editTitle('新建目标')">
                  <Plus :size="15" />
                  新建目标
                </button>
              </header>
              <p v-if="!board.bosses.length" class="empty-row">给自己设定一个想挑战的目标</p>
              <div v-for="boss in board.bosses" :key="boss.id" class="boss">
                <div class="boss-line">
                  <Target :size="17" />
                  <strong>{{ boss.title }}</strong>
                  <span>{{ bossProgress(boss.id).done }} / {{ bossProgress(boss.id).total }} 关</span>
                  <button
                    :aria-label="'新建关卡 ' + boss.title"
                    title="新建关卡"
                    @click="editTitle('新建关卡', boss.id)"
                  >
                    <Plus :size="17" />
                  </button>
                </div>
                <button
                  v-for="stage in board.stages.filter((s) => s.bossId === boss.id)"
                  :key="stage.id"
                  class="stage"
                  :aria-pressed="stageId === stage.id"
                  @click="stageId = stageId === stage.id ? 0 : stage.id"
                >
                  <Trophy v-if="stageProgress(stage.id).cleared" :size="16" />
                  <Flag v-else :size="16" />
                  <span>{{ stage.title }}</span>
                  <b>{{ stageProgress(stage.id).done }} / {{ stageProgress(stage.id).total }}</b>
                </button>
              </div>
            </section>
            <section class="panel-rpg">
              <header>
                <h2>
                  <Flame :size="20" />
                  每日习惯
                </h2>
                <button class="link-add" @click="editItem('新建习惯')">
                  <Plus :size="15" />
                  新建习惯
                </button>
              </header>
              <div v-for="item in habits" :key="item.id" class="row">
                <button
                  class="tick round"
                  :aria-pressed="item.checked"
                  :aria-label="item.title + ' 今日打卡'"
                  :disabled="busy"
                  @click="toggle(item)"
                >
                  <Check v-if="item.checked" :size="15" />
                </button>
                <div class="details">
                  <strong>{{ item.title }}</strong>
                  <small>{{ item.category }} · 累计 {{ item.days }} 天</small>
                </div>
                <span class="points">+5 XP</span>
              </div>
              <p v-if="!habits.length" class="empty-row">添加一个想坚持的习惯</p>
            </section>
            <section class="panel-rpg review">
              <h2>
                <ScrollText :size="20" />
                每周复盘
              </h2>
              <button class="link-add" @click="review(monday)">
                {{ board.reviews.some((r) => r.weekStart === monday) ? '查看本周' : '写本周复盘' }}
                <ChevronRight :size="16" />
              </button>
            </section>
          </aside>
        </div>
      </template>
    </main>
    <Modal v-if="modal" :title="modal" :width="modal === '每周复盘' ? 580 : 460" @close="open()">
      <form class="rpg-form" @submit.prevent="save">
        <p v-if="error" class="alert" role="alert">{{ error }}</p>
        <template v-if="modal === '创建角色' || modal === '编辑角色'">
          <label class="field">
            角色名称
            <input
              required
              autofocus
              maxlength="24"
              v-model.trim="profile.name"
              placeholder="给角色起个名字"
            />
          </label>
          <label class="field">
            人生愿景
            <textarea maxlength="240" v-model.trim="profile.vision" placeholder="你想成为怎样的人？" />
          </label>
          <label v-if="modal === '创建角色'" class="starter">
            <input type="checkbox" v-model="profile.starter" />
            加入新手路线（学习目标、2 个任务、1 个习惯）
          </label>
        </template>
        <template v-else-if="modal === '新建目标' || modal === '新建关卡'">
          <label class="field">
            {{ modal === '新建目标' ? '目标名称' : '关卡名称' }}
            <input
              required
              autofocus
              maxlength="80"
              v-model.trim="title"
              :placeholder="modal === '新建目标' ? '例如 完成一个个人项目' : '例如 做出第一个原型'"
            />
          </label>
        </template>
        <template v-else-if="modal === '新建任务' || modal === '编辑任务' || modal === '新建习惯'">
          <label v-if="modal !== '编辑任务' && choices?.length" class="field">
            从待办与打卡导入
            <select v-model.number="form.plannerId">
              <option :value="0">新建事项</option>
              <option v-for="item in choices" :key="item.id" :value="item.id">{{ item.title }}</option>
            </select>
          </label>
          <label v-if="!form.plannerId" class="field">
            {{ modal === '新建习惯' ? '习惯名称' : '任务名称' }}
            <input required autofocus :maxlength="modal === '新建习惯' ? 60 : 120" v-model.trim="title" />
          </label>
          <label class="field">
            类型
            <select v-model="form.category">
              <option v-for="cat in categories" :key="cat">{{ cat }}</option>
            </select>
          </label>
          <template v-if="modal !== '新建习惯'">
            <label class="field">
              所属关卡
              <select v-model.number="form.stageId">
                <option v-for="stage in board?.stages" :key="stage.id" :value="stage.id">
                  {{ board?.bosses.find((b) => b.id === stage.bossId)?.title }} · {{ stage.title }}
                </option>
              </select>
            </label>
            <label class="field">
              重要与紧急程度
              <select v-model.number="form.quadrant">
                <option v-for="(q, index) in quadrants" :key="q.title" :value="index">{{ q.title }}</option>
              </select>
            </label>
            <label v-if="!form.plannerId" class="field">
              截止日期
              <input type="date" min="1900-01-01" max="9999-12-31" v-model="form.dueDate" />
            </label>
          </template>
        </template>
        <template v-else-if="modal === '每周复盘'">
          <div class="week">
            <button type="button" aria-label="上一周" @click="review(shift(week, -7))">
              <ChevronLeft :size="17" />
            </button>
            <strong>{{ week }} — {{ shift(week, 6) }}</strong>
            <button
              type="button"
              aria-label="下一周"
              :disabled="week >= monday"
              @click="review(shift(week, 7))"
            >
              <ChevronRight :size="17" />
            </button>
          </div>
          <label v-for="[key, name, hint] in fields" :key="key" class="field">
            {{ name }}
            <textarea maxlength="1000" v-model="notes[key]" :placeholder="hint" />
          </label>
        </template>
        <template v-else>
          <p>
            角色从 1 级开始，每 100 XP 升一级。完成任务获得 20 XP 和 2 点属性，习惯每天打卡获得 5 XP 和 1
            点属性。
          </p>
          <p>完成关卡中的全部任务即可通关。目标下的所有关卡都通过，目标即达成。</p>
          <p>
            健康提升体魄，学习提升智识，关系提升魅力，创造与娱乐提升创造，事业与生活提升意志，财富提升财商。
          </p>
          <p>经验和属性随待办与打卡同步更新。撤销完成或删除记录会扣回对应奖励，导入习惯会计入已有打卡。</p>
        </template>
        <button v-if="modal !== '成长规则'" class="btn primary" :disabled="busy">
          {{ modal === '创建角色' ? '创建角色' : '保存' }}
        </button>
      </form>
    </Modal>
  </div>
</template>
<style scoped src="./rpg.css"></style>
