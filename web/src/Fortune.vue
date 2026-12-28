<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import {
  ArrowLeft,
  CalendarDays,
  Check,
  ChevronDown,
  CircleCheck,
  CircleMinus,
  History,
  MoonStar,
  Sparkles,
  Stars,
  X,
} from '@lucide/vue'
import { api } from './api'
import FortuneCard from './FortuneCard.vue'

const signs = [
  ['aries', '白羊座', '♈', '03.21 – 04.19'],
  ['taurus', '金牛座', '♉', '04.20 – 05.20'],
  ['gemini', '双子座', '♊', '05.21 – 06.21'],
  ['cancer', '巨蟹座', '♋', '06.22 – 07.22'],
  ['leo', '狮子座', '♌', '07.23 – 08.22'],
  ['virgo', '处女座', '♍', '08.23 – 09.22'],
  ['libra', '天秤座', '♎', '09.23 – 10.23'],
  ['scorpio', '天蝎座', '♏', '10.24 – 11.22'],
  ['sagittarius', '射手座', '♐', '11.23 – 12.21'],
  ['capricorn', '摩羯座', '♑', '12.22 – 01.19'],
  ['aquarius', '水瓶座', '♒', '01.20 – 02.18'],
  ['pisces', '双鱼座', '♓', '02.19 – 03.20'],
] as const
type Sign = (typeof signs)[number][0]
type Card = {
  id: number
  title: string
  reversed: boolean
  reading: string
  action: string
  caution: string
  index: number
  scores: number[]
}
type Forecast = {
  day: string
  sign: Sign
  theme: string
  zodiacIndex: number
  reading: string
  actions: string[]
  cautions: string[]
  cards: Card[]
}
type RecordEntry = { day: string; sign: Sign; slot: number; title: string }
const categories = ['学习', '社交', '灵感', '活力']
const colors = ['#e7bb7a', '#b29aee', '#82d9cb', '#f39d9b']
const key = 'zhixu.fortune.v1'
const forecast = ref<Forecast>()
const busy = ref(false)
const error = ref('')
const dialog = ref<HTMLDialogElement>()
const panel = ref<'sign' | 'history'>('sign')
const records = ref<RecordEntry[]>([])
const selected = ref<Sign>('aries')
const today = ref('')
const storageFailed = ref(false)
function signInfo(id: Sign) {
  return signs.find((item) => item[0] === id)!
}
const sign = computed(() => signInfo(forecast.value?.sign ?? selected.value))
const past = computed(() => !!forecast.value && forecast.value.day !== today.value)
const current = computed(() =>
  records.value.find((entry) => entry.sign === forecast.value?.sign && entry.day === forecast.value.day),
)
const card = computed(() => current.value && forecast.value?.cards[current.value.slot])
const shares = computed(() => {
  const scores = card.value?.scores ?? []
  const total = scores.reduce((a, b) => a + b, 0)
  const raw = scores.map((value) => (value * 100) / total)
  const result = raw.map(Math.floor)
  // Allocate the remaining points to the largest fractional parts.
  const order = raw
    .map((value, i) => ({ i, fraction: value - result[i] }))
    .sort((a, b) => b.fraction - a.fraction)
  const left = 100 - result.reduce((a, b) => a + b, 0)
  for (const item of order.slice(0, left)) result[item.i]++
  return result
})
const ring = computed(() => {
  let start = 0
  const stops = shares.value.map((n, i) => {
    const segment = colors[i] + ' ' + start + '% ' + (start + n) + '%'
    start += n
    return segment
  })
  return 'conic-gradient(' + stops.join(',') + ')'
})
function dateText(day: string) {
  return new Date(day + 'T00:00:00Z').toLocaleDateString('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'long',
    timeZone: 'UTC',
  })
}
function readStorage() {
  try {
    const saved = JSON.parse(localStorage.getItem(key) ?? '{}')
    if (signs.some((s) => s[0] === saved.sign)) selected.value = saved.sign
    if (Array.isArray(saved.records))
      records.value = saved.records.filter(
        (r: RecordEntry) =>
          r &&
          signs.some((s) => s[0] === r.sign) &&
          typeof r.day === 'string' &&
          /^\d{4}-\d{2}-\d{2}$/.test(r.day) &&
          Number.isInteger(r.slot) &&
          r.slot >= 0 &&
          r.slot < 3 &&
          typeof r.title === 'string',
      )
  } catch {
    storageFailed.value = true
  }
}
function store() {
  try {
    localStorage.setItem(key, JSON.stringify({ sign: selected.value, records: records.value }))
  } catch {
    storageFailed.value = true
  }
}
async function load(id: Sign, day?: string) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  dialog.value?.close()
  try {
    const data = await api<Forecast>('/fortune/' + id + (day ? '?day=' + day : ''))
    if (!day) {
      selected.value = id
      today.value = data.day
      const limit = new Date(Date.parse(today.value) - 30 * 86400000).toISOString().slice(0, 10)
      records.value = records.value.filter((item) => item.day >= limit && item.day <= today.value)
      store()
    }
    forecast.value = data
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    busy.value = false
  }
}
function draw(slot: number) {
  if (!forecast.value || current.value || busy.value || past.value) return
  const { day, sign, cards } = forecast.value
  records.value.unshift({ day, sign, slot, title: cards[slot].title })
  store()
}
function open(name: typeof panel.value) {
  panel.value = name
  dialog.value?.showModal()
}
function sync(event: StorageEvent) {
  if (event.key === key) readStorage()
}
let timer = 0
onMounted(() => {
  readStorage()
  load(selected.value)
  window.addEventListener('storage', sync)
  timer = window.setInterval(() => {
    if (
      !past.value &&
      today.value &&
      new Date(Date.now() + 8 * 3600000).toISOString().slice(0, 10) > today.value
    )
      load(selected.value)
  }, 60000)
})
onUnmounted(() => {
  window.removeEventListener('storage', sync)
  window.clearInterval(timer)
})
</script>

<template>
  <div class="fortune">
    <nav>
      <a href="/">
        <ArrowLeft :size="17" />
        应用中心
      </a>
      <span class="separator" />
      <strong>
        <MoonStar :size="22" />
        星月占卜
      </strong>
      <button class="sign-button" :disabled="busy" @click="open('sign')" aria-label="选择星座">
        <span class="glyph">{{ sign[2] }}</span>
        {{ sign[1] }}
        <ChevronDown :size="16" />
      </button>
      <button class="history-button" @click="open('history')" aria-label="抽牌记录" :disabled="busy">
        <History :size="18" />
        <span>抽牌记录</span>
      </button>
    </nav>
    <main>
      <p class="error" v-if="error" role="alert">
        {{ error }}
        <button @click="load(selected)">重试</button>
      </p>
      <p class="loading" v-if="!forecast && busy">正在翻阅星图…</p>
      <template v-if="forecast">
        <div class="heading">
          <div class="date">
            <CalendarDays :size="15" />
            {{ dateText(forecast.day) }}
          </div>
          <h1>
            <span>✦</span>
            {{ past ? '往日塔罗' : '今日塔罗' }}
            <span>✦</span>
          </h1>
          <button class="return" v-if="past" @click="load(selected)">回到今日</button>
          <p v-else-if="!card">凭直觉选择一张牌，查看你的今日运势</p>
          <p v-else>
            {{ sign[1] }} · {{ forecast.theme }} · {{ card.title }} {{ card.reversed ? '逆位' : '正位' }}
          </p>
        </div>
        <div v-if="!card" class="deck">
          <button
            v-for="n in 3"
            :key="n"
            :aria-label="'抽取第 ' + n + ' 张牌'"
            :disabled="busy"
            @click="draw(n - 1)"
          >
            <FortuneCard :slot-number="n" />
          </button>
        </div>
        <section v-else class="result" aria-label="塔罗解读" aria-live="polite">
          <div class="revealed-card"><FortuneCard :slot-number="current!.slot + 1" :card="card" /></div>
          <div class="meaning">
            <div class="card-name">
              <h2>{{ card.title }}</h2>
              <span>{{ card.reversed ? '逆位' : '正位' }}</span>
            </div>
            <p>{{ card.reading }}</p>
          </div>
          <div class="distribution">
            <h2>运势占比</h2>
            <div class="chart">
              <div class="ring" :style="{ background: ring }">
                <div>
                  <strong>{{ card.index }}%</strong>
                  综合指数
                </div>
              </div>
              <ul>
                <li v-for="(name, i) in categories" :key="name">
                  <i :style="{ background: colors[i] }" />
                  {{ name }}
                  <b>{{ shares[i] }}%</b>
                </li>
              </ul>
            </div>
          </div>
        </section>
        <div class="details">
          <section class="zodiac">
            <header>
              <span class="glyph">{{ sign[2] }}</span>
              <h2>{{ sign[1] }}运势</h2>
              <b>{{ forecast.zodiacIndex }}%</b>
            </header>
            <p>{{ forecast.reading }}</p>
            <div class="theme">
              <Sparkles :size="15" />
              今日关键词 · {{ forecast.theme }}
            </div>
          </section>
          <section class="advice">
            <header>
              <CircleCheck :size="20" />
              <h2>今日宜</h2>
            </header>
            <ul>
              <li v-for="item in forecast.actions" :key="item">{{ item }}</li>
              <li v-if="card">{{ card.action }}</li>
            </ul>
          </section>
          <section class="advice avoid">
            <header>
              <CircleMinus :size="20" />
              <h2>今日忌</h2>
            </header>
            <ul>
              <li v-for="item in forecast.cautions" :key="item">{{ item }}</li>
              <li v-if="card">{{ card.caution }}</li>
            </ul>
          </section>
        </div>
        <footer>
          <p>运势指数与宜忌仅供娱乐 · 每个星座每天可抽一张牌 · 北京时间更新</p>
          <p v-if="storageFailed">浏览器存储不可用，刷新后可能丢失抽牌记录。</p>
        </footer>
      </template>
    </main>
    <dialog ref="dialog" :aria-label="panel === 'sign' ? '选择星座' : '抽牌记录'">
      <header>
        <h2>{{ panel === 'sign' ? '选择星座' : '抽牌记录' }}</h2>
        <button aria-label="关闭" @click="dialog?.close()"><X :size="20" /></button>
      </header>
      <div v-if="panel === 'sign'" class="signs">
        <button
          v-for="item in signs"
          :key="item[0]"
          :aria-pressed="item[0] === sign[0]"
          @click="load(item[0])"
        >
          <span class="glyph">{{ item[2] }}</span>
          <strong>{{ item[1] }}</strong>
          <small>{{ item[3] }}</small>
          <Check v-if="item[0] === sign[0]" :size="15" />
        </button>
      </div>
      <div v-else class="records">
        <p>最近 30 天的记录保存在当前浏览器</p>
        <div class="empty-history" v-if="!records.length">
          <Stars :size="25" />
          还没有抽牌记录
        </div>
        <button v-for="entry in records" :key="entry.day + entry.sign" @click="load(entry.sign, entry.day)">
          <span>{{ entry.day }}</span>
          <b>{{ signInfo(entry.sign)[1] }}</b>
          {{ entry.title }}
        </button>
      </div>
    </dialog>
  </div>
</template>
<style scoped src="./fortune.css"></style>
