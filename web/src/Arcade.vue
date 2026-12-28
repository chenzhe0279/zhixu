<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, type Component } from 'vue'
import {
  ArrowLeft,
  Gamepad2,
  Rocket,
  Brain,
  Blocks,
  Worm,
  Bomb,
  Layers,
  Grid2x2,
  BrickWall,
  Trophy,
  Play,
  Pause,
  RotateCcw,
  UserRound,
  LogIn,
} from '@lucide/vue'
import { api, user } from './api'
import type { Session } from './blog'
import Modal from './Modal.vue'
import SignInBox from './SignInBox.vue'
import OrbitGame from './OrbitGame.vue'
import MemoryGame from './MemoryGame.vue'
import MergeGame from './MergeGame.vue'
import SnakeGame from './SnakeGame.vue'
import MinesGame from './MinesGame.vue'
import StackGame from './StackGame.vue'
import BreakoutGame from './BreakoutGame.vue'
import BlocksGame from './BlocksGame.vue'
import './arcade.css'

type Game = 'orbit' | 'memory' | 'merge' | 'snake' | 'mines' | 'stack' | 'breakout' | 'blocks'
type Scores = Partial<Record<Game, number>>
type Stage = 'ready' | 'playing' | 'paused' | 'finished'
const games: { id: Game; name: string; info: string; icon: Component; view: Component; color: string }[] = [
  {
    id: 'orbit',
    name: '星港快递',
    info: '左右移动飞船，收集星星，每颗 10 分。避开陨石，撑过 60 秒。',
    icon: Rocket,
    view: OrbitGame,
    color: '#ff8eb7',
  },
  {
    id: 'memory',
    name: '记忆翻牌',
    info: '翻开两张相同的图案即可配对。用尽量少的次数找齐 8 对。',
    icon: Brain,
    view: MemoryGame,
    color: '#beadff',
  },
  {
    id: 'merge',
    name: '数字合成',
    info: '用方向键或滑动棋盘，合并相同的数字，目标是 2048。',
    icon: Blocks,
    view: MergeGame,
    color: '#65ead6',
  },
  {
    id: 'snake',
    name: '贪吃蛇',
    info: '用方向键或滑动转向，吃樱桃得 10 分。避开墙壁和自己的身体。',
    icon: Worm,
    view: SnakeGame,
    color: '#9ef479',
  },
  {
    id: 'mines',
    name: '扫雷',
    info: '首格安全。数字表示周围的雷数，右键或插旗模式标记地雷。',
    icon: Bomb,
    view: MinesGame,
    color: '#ff9a81',
  },
  {
    id: 'stack',
    name: '叠高塔',
    info: '点击画面或按回车落下方块，重叠部分会保留，精准对齐可得额外分数。',
    icon: Layers,
    view: StackGame,
    color: '#ffd875',
  },
  {
    id: 'breakout',
    name: '打砖块',
    info: '移动挡板反弹小球，消除全部砖块。方向键、鼠标或触屏均可操作。',
    icon: BrickWall,
    view: BreakoutGame,
    color: '#72c5ff',
  },
  {
    id: 'blocks',
    name: '落块消行',
    info: '左右移动，上键旋转，下键加速。按回车直落，填满一行即可消除。',
    icon: Grid2x2,
    view: BlocksGame,
    color: '#dd98fa',
  },
]
const current = ref<Game>('orbit')
const game = computed(() => games.find((item) => item.id === current.value)!)
const phase = ref<Stage>('ready')
const score = ref(0)
const best = ref<Scores>({})
const run = ref(0)
const result = ref('')
const login = ref(false)
const ready = ref(false)
const saving = ref(false)
const message = ref('')
const scoreKey = 'zhixu:arcade:guest'
const playing = computed(() => phase.value === 'playing')
const record = computed(() => best.value[current.value] || 0)
const buttonText = computed(
  () => ({ ready: '开始游戏', playing: '暂停', paused: '继续游戏', finished: '再玩一局' })[phase.value],
)

async function loadRecords() {
  message.value = ''
  try {
    if (user.value) best.value = await api<Scores>('/arcade/best')
    else {
      const saved = JSON.parse(localStorage.getItem(scoreKey) || '{}')
      best.value = Object.fromEntries(
        games.map(({ id }) => [id, Number.isSafeInteger(saved[id]) && saved[id] > 0 ? saved[id] : 0]),
      )
    }
  } catch {
    message.value = '暂时无法读取纪录'
    best.value = {}
  }
}

async function saveRecord() {
  if (score.value <= record.value || (current.value === 'memory' && phase.value !== 'finished')) return
  const id = current.value
  const account = user.value?.id
  const points = score.value
  message.value = ''
  try {
    if (!account) {
      localStorage.setItem(scoreKey, JSON.stringify({ ...best.value, [id]: points }))
      best.value[id] = points
    } else {
      const saved = await api<Scores>('/arcade/best', 'PUT', { game: id, score: points })
      if (user.value?.id === account) best.value[id] = Math.max(best.value[id] || 0, saved[id] || 0)
    }
  } catch {
    message.value = '纪录保存失败，请检查登录状态'
  }
}
function reset(next: Game, start: boolean) {
  if (saving.value) return
  if (phase.value === 'paused' || playing.value) {
    if (!confirm('本局尚未结束，确定放弃这局吗？')) return
    void saveRecord()
  }
  current.value = next
  run.value++
  score.value = 0
  result.value = ''
  phase.value = start ? 'playing' : 'ready'
}
function finish(text: string) {
  result.value = text
  phase.value = 'finished'
  void saveRecord()
}
function pause() {
  if (playing.value) {
    phase.value = 'paused'
    void saveRecord()
  }
}
function toggle() {
  if (!ready.value || saving.value) return
  if (playing.value) pause()
  else if (phase.value === 'finished') reset(current.value, true)
  else phase.value = 'playing'
}
function key(e: KeyboardEvent) {
  if (login.value || saving.value || e.repeat || e.ctrlKey || e.metaKey || e.altKey) return
  if (e.key === 'Escape') pause()
  if (
    e.code === 'Space' &&
    playing.value &&
    (current.value === 'mines' || current.value === 'memory') &&
    e.target instanceof HTMLButtonElement &&
    e.target.closest('.screen')
  )
    return
  if (e.code === 'Space' && !(e.target instanceof HTMLButtonElement && e.target.matches(':focus-visible'))) {
    e.preventDefault()
    toggle()
  }
}
function visibility() {
  if (document.hidden) pause()
}
async function returnHome() {
  if (saving.value) return
  saving.value = true
  if (playing.value) phase.value = 'paused'
  await saveRecord()
  if (!message.value || confirm('成绩未能保存，仍要返回应用中心吗？')) location.assign('/')
  else saving.value = false
}
async function signedIn() {
  login.value = false
  ready.value = false
  await loadRecords()
  ready.value = true
}
onMounted(async () => {
  document.title = '摸鱼街机 · 知序空间'
  window.addEventListener('keydown', key)
  window.addEventListener('blur', pause)
  document.addEventListener('visibilitychange', visibility)
  try {
    user.value = (await api<Session>('/session')).user
  } catch {
    user.value = null
  }
  await loadRecords()
  ready.value = true
})
onUnmounted(() => {
  window.removeEventListener('keydown', key)
  window.removeEventListener('blur', pause)
  document.removeEventListener('visibilitychange', visibility)
})
</script>
<template>
  <main class="arcade">
    <header class="arcade-nav">
      <a href="/" @click.prevent="returnHome">
        <ArrowLeft :size="17" />
        应用中心
      </a>
      <h1>
        <Gamepad2 :size="28" />
        摸鱼街机
      </h1>
      <span v-if="user" class="player">
        <UserRound :size="16" />
        {{ user.displayName }}
      </span>
      <button v-else-if="phase === 'ready'" :disabled="!ready" @click="login = true">
        <LogIn :size="16" />
        登录
      </button>
      <span v-else class="player">游客</span>
    </header>
    <div class="arcade-layout">
      <aside class="arcade-menu">
        <h2>选择游戏</h2>
        <button
          v-for="item in games"
          :key="item.id"
          :style="{ '--color': item.color }"
          :aria-pressed="item.id === current"
          @click="item.id !== current && reset(item.id, false)"
        >
          <span class="symbol"><component :is="item.icon" :size="23" /></span>
          <span>
            {{ item.name }}
            <small>最佳 {{ best[item.id] || 0 }}</small>
          </span>
        </button>
        <p>{{ user ? '最高分已关联当前账号' : '游客纪录保存在此浏览器' }}</p>
      </aside>
      <section class="console">
        <header class="console-header">
          <h2>{{ game.name }}</h2>
          <div class="readout">
            <span>本局</span>
            <strong>{{ score }}</strong>
          </div>
          <div class="readout">
            <Trophy :size="16" />
            <span>最佳</span>
            <strong>{{ current === 'memory' ? record : Math.max(record, score) }}</strong>
          </div>
        </header>
        <div class="screen">
          <component :is="game.view" :key="run" :playing="playing" @score="score = $event" @finish="finish" />
          <div v-if="phase === 'paused' || phase === 'finished'" class="overlay">
            <h2>{{ phase === 'paused' ? '已暂停' : result }}</h2>
            <span>本局得分 {{ score }}</span>
            <button class="start" :disabled="!ready || saving" @click="toggle">{{ buttonText }}</button>
          </div>
        </div>
        <div class="console-bottom">
          <p>
            {{ game.info }}
            <span v-if="current === 'orbit'">鼠标或触屏也能操控。</span>
          </p>
          <div class="controls">
            <button
              v-if="phase !== 'ready'"
              class="restart"
              aria-label="重新开始"
              title="重新开始"
              @click="reset(current, true)"
            >
              <RotateCcw :size="18" />
            </button>
            <button class="start" :disabled="!ready || saving" @click="toggle">
              <component :is="playing ? Pause : Play" :size="17" fill="currentColor" />
              {{ buttonText }}
            </button>
          </div>
        </div>
        <p v-if="message" role="alert" class="arcade-error">{{ message }}</p>
      </section>
    </div>
    <footer>
      <span>空格键开始或暂停</span>
      <span>Esc 暂停</span>
      <span>切换窗口自动暂停</span>
    </footer>
    <Modal v-if="login" title="登录知序空间" :width="410" @close="login = false">
      <SignInBox @signed="signedIn" />
    </Modal>
  </main>
</template>
