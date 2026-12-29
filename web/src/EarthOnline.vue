<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import {
  ArrowLeft,
  ArrowRight,
  BookOpen,
  BriefcaseBusiness,
  Check,
  ChevronRight,
  Coins,
  Dices,
  Earth,
  Feather,
  Heart,
  History,
  LogIn,
  LogOut,
  MapPin,
  Mountain,
  RotateCcw,
  Sparkles,
  Sun,
  Trophy,
  Users,
  Waves,
  Building2,
} from '@lucide/vue'
import { api, user, signOut } from './api'
import type { Session } from './blog'
import Modal from './Modal.vue'
import SignInBox from './SignInBox.vue'

type Run = { name: string; home: string; talent: string; choices: number[] }
type Stats = { health: number; knowledge: number; bonds: number; creativity: number; funds: number }
type Memory = { age: number; title: string; choice: string; change: Stats }
type Game = {
  run: Run
  stats: Stats
  career: string
  memories: Memory[]
  ending: string | null
  epilogue: string
  achievements: string[]
  event: {
    age: number
    title: string
    story: string
    options: { label: string; change: Stats; locked: string | null }[]
  } | null
}
type Save = { id: number; name: string; home: string; talent: string; choices: string }
type Saved = { id: number; game: Game }
const homes = [
  { name: '海边小镇', bonus: '人缘 +8', icon: Waves },
  { name: '山谷村落', bonus: '体力 +8', icon: Mountain },
  { name: '城市街区', bonus: '智识 +8', icon: Building2 },
]
const traits = [
  { name: '好奇心', bonus: '智识 +12', icon: BookOpen },
  { name: '运动天赋', bonus: '体力 +12', icon: Heart },
  { name: '共情力', bonus: '人缘 +12', icon: Users },
  { name: '想象力', bonus: '创意 +12', icon: Feather },
]
const stats = [
  { key: 'health', name: '体力', color: '#ed7e75', icon: Heart },
  { key: 'knowledge', name: '智识', color: '#5988ef', icon: BookOpen },
  { key: 'bonds', name: '人缘', color: '#e7a733', icon: Users },
  { key: 'creativity', name: '创意', color: '#a37be6', icon: Feather },
  { key: 'funds', name: '储蓄', color: '#c38826', icon: Coins },
] as const
const stages = ['童年', '求学', '成年', '晚年']
const ages = [0, 5, 8, 12, 15, 18, 20, 22, 25, 28, 32, 35, 38, 42, 46, 50, 55, 60, 67, 75, 82]
const key = 'zhixu.earth.v1'
const saves = ref<Save[]>([])
const current = ref<Saved>()
const game = computed(() => current.value?.game)
const event = computed(() => game.value?.event)
const age = computed(() => event.value?.age ?? 82)
const chapter = computed(() => (age.value < 12 ? 0 : age.value < 25 ? 1 : age.value < 60 ? 2 : 3))
const step = computed(() => game.value?.run.choices.length ?? 0)
const last = computed(() => game.value?.memories.at(-1))
const modal = ref<'存档' | '人生回忆' | '登录' | '新人生'>()
const form = ref({ name: '', home: homes[0].name, talent: traits[0].name })
const busy = ref(false)
const loading = ref(true)
const error = ref('')
const warning = ref('')
const recent = computed(() => game.value?.memories.slice(-3).reverse() ?? [])
function changes(change: Stats) {
  return stats.filter((s) => change[s.key] !== 0).map((s) => ({ name: s.name, value: change[s.key] }))
}
function pickName() {
  const names = ['林小川', '许星禾', '江望舒', '夏知远', '周小满', '沈听雨', '陆青野', '苏月白']
  form.value.name = names[Math.floor(Math.random() * names.length)]
}
function open(kind?: typeof modal.value) {
  error.value = ''
  modal.value = kind
}
async function run(fn: () => Promise<void>) {
  if (busy.value) return
  const wasSignedIn = !!user.value
  busy.value = true
  error.value = ''
  try {
    await fn()
  } catch (e) {
    error.value = (e as Error).message
    if (wasSignedIn && !user.value) {
      current.value = undefined
      saves.value = []
      modal.value = undefined
    }
  } finally {
    busy.value = false
    loading.value = false
  }
}
function readLocal() {
  try {
    const parsed = JSON.parse(localStorage.getItem(key) ?? '[]')
    if (Array.isArray(parsed))
      saves.value = parsed.filter(
        (item: Save) =>
          item &&
          Number.isSafeInteger(item.id) &&
          typeof item.name === 'string' &&
          typeof item.choices === 'string' &&
          /^[012]{0,21}$/.test(item.choices),
      )
  } catch {
    warning.value = '浏览器存储不可用，刷新前请留意存档状态。'
  }
}
function store(saved: Saved) {
  const { name, home, talent, choices } = saved.game.run
  const entry = { id: saved.id, name, home, talent, choices: choices.join('') }
  saves.value = [entry, ...saves.value.filter((item) => item.id !== entry.id)]
  if (!user.value) {
    saves.value = saves.value.slice(0, 12)
    try {
      localStorage.setItem(key, JSON.stringify(saves.value))
    } catch {
      warning.value = '无法写入浏览器存储，本次进度仅在当前页面有效。'
    }
  }
}
async function resume(entry: Save) {
  if (user.value) current.value = await api<Saved>('/earth/saves/' + entry.id)
  else {
    const { name, home, talent, choices } = entry
    const result = await api<Game>('/earth/play', 'POST', {
      name,
      home,
      talent,
      choices: choices.split('').map(Number),
    })
    current.value = { id: entry.id, game: result }
  }
  open()
}
async function start() {
  await run(async () => {
    user.value = (await api<Session>('/session')).user
    current.value = undefined
    saves.value = []
    if (user.value) saves.value = await api<Save[]>('/earth/saves')
    else readLocal()
    if (saves.value.length) await resume(saves.value[0])
  })
}
onMounted(start)
async function play(input: Run, id?: number) {
  await run(async () => {
    const saved = user.value
      ? await api<Saved>('/earth/saves' + (id ? '/' + id : ''), id ? 'PUT' : 'POST', input)
      : { id: id ?? Date.now(), game: await api<Game>('/earth/play', 'POST', input) }
    current.value = saved
    store(saved)
    open()
    window.scrollTo({ top: 0 })
  })
}
function choose(index: number) {
  if (!current.value || !event.value || event.value.options[index].locked) return
  const input = current.value.game.run
  play({ ...input, choices: [...input.choices, index] }, current.value.id)
}
function restart() {
  current.value = undefined
  form.value = { name: '', home: homes[0].name, talent: traits[0].name }
  open()
}
function logout() {
  return run(async () => {
    await signOut()
    window.location.reload()
  })
}
function signed() {
  open()
  start()
}
</script>

<template>
  <div class="earth">
    <nav>
      <a href="/">
        <ArrowLeft :size="16" />
        应用中心
      </a>
      <strong>
        <Earth :size="24" />
        地球Online
      </strong>
      <div class="nav-actions">
        <button @click="open('存档')" :disabled="busy">
          <History :size="17" />
          存档
        </button>
        <button v-if="!user" @click="open('登录')" :disabled="busy">
          <LogIn :size="17" />
          登录
        </button>
        <button v-else aria-label="退出登录" title="退出登录" :disabled="busy" @click="logout">
          <LogOut :size="17" />
          <span>{{ user.displayName }}</span>
        </button>
      </div>
    </nav>
    <main>
      <p v-if="warning" role="status" class="notice">{{ warning }}</p>
      <p v-if="error && !modal" role="alert" class="notice">
        {{ error }}
        <button @click="start">重新读取</button>
      </p>
      <div v-if="loading" class="loading">正在读取人生存档…</div>
      <template v-else>
        <div class="layout" :class="{ intro: !game }">
          <section class="story">
            <div class="scene" :class="'scene-' + chapter" role="img" :aria-label="stages[chapter] + '场景'">
              <span v-if="game" class="age">{{ age }} 岁 · {{ stages[chapter] }}</span>
              <div v-else class="cover-copy">
                <h1>你的人生，由你选择</h1>
                <p>从出生到晚年，走过 21 个关键时刻</p>
              </div>
            </div>
            <div v-if="!game" class="intro-copy">
              <div>
                <Sun :size="22" />
                <span>童年</span>
              </div>
              <ChevronRight :size="17" />
              <div>
                <BookOpen :size="22" />
                <span>求学</span>
              </div>
              <ChevronRight :size="17" />
              <div>
                <BriefcaseBusiness :size="22" />
                <span>成年</span>
              </div>
              <ChevronRight :size="17" />
              <div>
                <Feather :size="22" />
                <span>晚年</span>
              </div>
            </div>
            <template v-else-if="event">
              <div class="event">
                <div class="event-head">
                  <h1>{{ event.title }}</h1>
                  <span>{{ step + 1 }} / {{ ages.length }}</span>
                </div>
                <p>{{ event.story }}</p>
                <div class="choices">
                  <button
                    v-for="(option, index) in event.options"
                    :key="index"
                    :disabled="busy || !!option.locked"
                    @click="choose(index)"
                  >
                    <span class="letter">{{ ['A', 'B', 'C'][index] }}</span>
                    <span class="choice-text">
                      {{ option.label }}
                      <small v-if="option.locked">{{ option.locked }}</small>
                      <small v-else>
                        <span
                          v-for="item in changes(option.change)"
                          :key="item.name"
                          :class="{ negative: item.value < 0 }"
                        >
                          {{ item.name }} {{ item.value > 0 ? '+' : '' }}{{ item.value }}
                        </span>
                      </small>
                    </span>
                    <ArrowRight :size="18" />
                  </button>
                </div>
              </div>
            </template>
            <div v-else class="ending">
              <Trophy :size="31" />
              <h1>{{ game.ending }}</h1>
              <p>{{ game.epilogue }}</p>
              <div class="badges">
                <span v-for="badge in game.achievements" :key="badge">
                  <Sparkles :size="14" />
                  {{ badge }}
                </span>
              </div>
              <button class="primary-action" @click="open('新人生')">
                开启新人生
                <ArrowRight :size="17" />
              </button>
            </div>
          </section>

          <form v-if="!game" class="setup" @submit.prevent="play({ ...form, choices: [] })">
            <h2>创建角色</h2>
            <label class="field">
              角色名称
              <div class="name">
                <input v-model.trim="form.name" required maxlength="16" placeholder="给自己起个名字" />
                <button type="button" @click="pickName" aria-label="随机名字" title="随机名字">
                  <Dices :size="19" />
                </button>
              </div>
            </label>
            <fieldset>
              <legend>出生地</legend>
              <div class="home-options">
                <button
                  v-for="home in homes"
                  :key="home.name"
                  type="button"
                  :aria-pressed="home.name === form.home"
                  @click="form.home = home.name"
                >
                  <component :is="home.icon" :size="22" />
                  <b>{{ home.name }}</b>
                  <small>{{ home.bonus }}</small>
                </button>
              </div>
            </fieldset>
            <fieldset>
              <legend>初始天赋</legend>
              <div class="trait-options">
                <button
                  v-for="trait in traits"
                  :key="trait.name"
                  type="button"
                  :aria-pressed="trait.name === form.talent"
                  @click="form.talent = trait.name"
                >
                  <component :is="trait.icon" :size="17" />
                  <b>{{ trait.name }}</b>
                  <small>{{ trait.bonus }}</small>
                </button>
              </div>
            </fieldset>
            <button class="primary-action" :disabled="busy || !form.name">
              开始人生
              <ArrowRight :size="18" />
            </button>
            <p class="save-info">{{ user ? '进度自动保存到账号' : '游客进度保存在当前浏览器' }}</p>
          </form>
          <aside v-else>
            <section class="profile">
              <div class="profile-title">
                <h2>{{ game.run.name }}</h2>
                <button class="icon" aria-label="新人生" title="新人生" @click="open('新人生')">
                  <RotateCcw :size="17" />
                </button>
              </div>
              <p class="meta">
                <MapPin :size="15" />
                {{ game.run.home }}
                <Sparkles :size="15" />
                {{ game.run.talent }}
              </p>
              <p class="meta">
                <BriefcaseBusiness :size="15" />
                {{ game.career }}
              </p>
              <div class="stats">
                <div v-for="item in stats" :key="item.key" :style="{ '--stat': item.color }" class="stat">
                  <component :is="item.icon" :size="17" />
                  {{ item.name }}
                  <span v-if="item.key !== 'funds'" class="track">
                    <i :style="{ width: game.stats[item.key] + '%' }" />
                  </span>
                  <b>{{ game.stats[item.key] }}{{ item.key === 'funds' ? ' 点' : '' }}</b>
                </div>
              </div>
              <div class="steps">
                <span
                  v-for="(stage, i) in stages"
                  :key="stage"
                  :class="{ active: i === chapter, passed: i < chapter }"
                >
                  {{ stage }}
                </span>
              </div>
            </section>
            <section class="memories">
              <div class="profile-title">
                <h2>人生回忆</h2>
                <button @click="open('人生回忆')">
                  全部
                  <ChevronRight :size="16" />
                </button>
              </div>
              <p v-if="!last" class="save-info">你的第一个选择会记录在这里</p>
              <div v-for="item in recent" :key="item.age" class="memory">
                <b>{{ item.age }} 岁</b>
                <span>{{ item.choice }}</span>
              </div>
            </section>
          </aside>
        </div>
        <p class="footnote" v-if="game && !warning">
          <Check :size="14" />
          {{ user ? '已保存至账号' : '已保存至当前浏览器' }} · {{ step }} 次选择
        </p>
      </template>
    </main>
    <Modal v-if="modal" :title="modal" :width="modal === '人生回忆' ? 560 : 440" @close="open()">
      <div class="earth-dialog">
        <p v-if="error" class="notice" role="alert">{{ error }}</p>
        <template v-if="modal === '登录'">
          <p>登录后读取账号存档。游客存档仍保留在当前浏览器，退出登录后可继续。</p>
          <SignInBox @signed="signed" />
        </template>
        <template v-else-if="modal === '存档'">
          <p>{{ user ? '账号存档' : '浏览器存档 · 保留最近 12 局' }}</p>
          <p v-if="!saves.length">还没有存档</p>
          <button
            v-for="item in saves"
            :key="item.id"
            class="save-row"
            :disabled="busy"
            @click="run(() => resume(item))"
          >
            <strong>{{ item.name }}</strong>
            <span>{{ item.choices.length === 21 ? '已完结' : ages[item.choices.length] + ' 岁' }}</span>
            <ChevronRight :size="16" />
          </button>
        </template>
        <template v-else-if="modal === '人生回忆'">
          <p v-if="!game?.memories.length">还没有记录</p>
          <div v-for="item in game?.memories" :key="item.age" class="memory-row">
            <strong>{{ item.age }} 岁 · {{ item.title }}</strong>
            <p>{{ item.choice }}</p>
            <small v-for="change in changes(item.change)" :key="change.name">
              {{ change.name }} {{ change.value > 0 ? '+' : '' }}{{ change.value }}
            </small>
          </div>
        </template>
        <template v-else>
          <p>这段人生会保留在存档中。你可以创建另一位角色，重新选择出生地和天赋。</p>
          <button class="primary-action" @click="restart">
            创建新角色
            <ArrowRight :size="17" />
          </button>
        </template>
      </div>
    </Modal>
  </div>
</template>
<style scoped src="./earth.css"></style>
