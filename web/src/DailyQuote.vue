<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import {
  ArrowLeft,
  CalendarDays,
  Check,
  ChevronLeft,
  ChevronRight,
  Copy,
  Download,
  Sun,
  Palette,
} from '@lucide/vue'
import { api } from './api'
import { artPath, download, poster, quadrant, styles, themes, type Quote, type Style } from './quotePoster'

const quote = ref<Quote>()
const today = ref('')
const style = ref<Style>('cartoon')
const loading = ref(false)
const rendering = ref(false)
const error = ref('')
const copied = ref(false)
const preview = ref<HTMLElement>()
const rendered = ref(false)
const key = 'zhixu.quotes.style'
const ready = computed(() => !!quote.value && !loading.value && !rendering.value && rendered.value)
const dateLabel = computed(() =>
  quote.value
    ? new Date(quote.value.day + 'T00:00:00Z').toLocaleDateString('zh-CN', {
        year: 'numeric',
        month: 'long',
        day: 'numeric',
        weekday: 'long',
        timeZone: 'UTC',
      })
    : '',
)
const text = computed(() => (quote.value ? quote.value.firstLine + quote.value.secondLine : ''))
function shift(day: string, delta: number) {
  return new Date(Date.parse(day) + delta * 86400000).toISOString().slice(0, 10)
}
const earliest = computed(() => (today.value ? shift(today.value, -30) : ''))
const position = computed(() => {
  if (!quote.value) return ''
  const { x, y } = quadrant(quote.value)
  return x * 100 + '% ' + y * 100 + '%'
})
let timer = 0
let copyTimer = 0
let renderId = 0

async function load(day?: string) {
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    const data = await api<Quote>('/quotes/daily' + (day ? '?day=' + day : ''))
    if (!day) today.value = data.day
    quote.value = data
    copied.value = false
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}

function select(id: Style) {
  style.value = id
  try {
    localStorage.setItem(key, id)
  } catch {
    /* Style selection still works in this tab. */
  }
}

watch(
  [quote, style],
  async () => {
    if (!quote.value) return
    const request = ++renderId
    rendering.value = true
    rendered.value = false
    error.value = ''
    try {
      const image = await poster(quote.value, style.value)
      if (request === renderId) {
        preview.value?.replaceChildren(image)
        rendered.value = true
      }
    } catch {
      if (request === renderId) error.value = '图片加载失败，请重试'
    } finally {
      if (request === renderId) rendering.value = false
    }
  },
  { flush: 'post' },
)

async function save() {
  const image = preview.value?.firstElementChild
  if (!ready.value || !(image instanceof HTMLCanvasElement)) return
  try {
    await download(
      image,
      '每日一笺-' + quote.value!.day + '-' + styles.find((s) => s.id === style.value)?.title,
    )
  } catch {
    error.value = '图片保存失败，请重试'
  }
}

async function copy() {
  try {
    await navigator.clipboard.writeText(text.value)
    error.value = ''
    copied.value = true
    window.clearTimeout(copyTimer)
    copyTimer = window.setTimeout(() => (copied.value = false), 2200)
  } catch {
    error.value = '无法访问剪贴板，请手动选择语录文字复制'
  }
}

onMounted(() => {
  try {
    const saved = localStorage.getItem(key)
    style.value = styles.find((s) => s.id === saved)?.id ?? 'cartoon'
  } catch {
    /* Private browsing may restrict access. */
  }
  load()
  timer = window.setInterval(() => {
    if (
      quote.value?.day === today.value &&
      new Date(Date.now() + 8 * 3600000).toISOString().slice(0, 10) > today.value
    )
      load()
  }, 60000)
})
onUnmounted(() => {
  window.clearInterval(timer)
  window.clearTimeout(copyTimer)
})
</script>

<template>
  <div class="daily">
    <nav>
      <a href="/">
        <ArrowLeft :size="17" />
        应用中心
      </a>
      <span class="separator" />
      <strong>
        <Sun :size="22" />
        每日一笺
      </strong>
      <button v-if="quote && quote.day !== today" class="today" :disabled="loading" @click="load()">
        回到今天
      </button>
    </nav>
    <main>
      <div v-if="error" role="alert" class="error">
        {{ error }}
        <button @click="load(quote?.day)">重试</button>
      </div>
      <p v-if="!quote && loading" class="loading">正在准备今日语录…</p>
      <template v-if="quote">
        <section class="intro">
          <div class="date">
            <CalendarDays :size="16" />
            <time :datetime="quote.day">{{ dateLabel }}</time>
            <div class="arrows">
              <button
                :disabled="loading || quote.day <= earliest"
                aria-label="前一天"
                @click="load(shift(quote.day, -1))"
              >
                <ChevronLeft :size="18" />
              </button>
              <button
                :disabled="loading || quote.day >= today"
                aria-label="后一天"
                @click="load(shift(quote.day, 1))"
              >
                <ChevronRight :size="18" />
              </button>
            </div>
          </div>
          <h1>{{ quote.day === today ? '今日语录' : '往日语录' }}</h1>
          <blockquote aria-live="polite">
            {{ quote.firstLine }}
            <br />
            {{ quote.secondLine }}
          </blockquote>
        </section>
        <div class="art" :aria-busy="rendering">
          <div
            ref="preview"
            class="preview"
            :class="{ pending: rendering }"
            role="img"
            :aria-label="
              themes[quote.theme] + '主题' + styles.find((s) => s.id === style)?.title + '海报，' + text
            "
          />
        </div>
        <section class="tools">
          <h2>
            <Palette :size="19" />
            图片风格
          </h2>
          <div class="styles">
            <button
              v-for="item in styles"
              :key="item.id"
              :aria-pressed="item.id === style"
              @click="select(item.id)"
            >
              <span
                class="thumb"
                :style="{ backgroundImage: 'url(' + artPath(item.id) + ')', backgroundPosition: position }"
              >
                <Check v-if="style === item.id" :size="15" />
              </span>
              {{ item.title }}
            </button>
          </div>
          <div class="actions">
            <button class="save" :disabled="!ready" @click="save">
              <Download :size="18" />
              保存海报
            </button>
            <button class="copy" :disabled="loading" @click="copy">
              <Check v-if="copied" :size="18" />
              <Copy v-else :size="18" />
              {{ copied ? '已复制' : '复制语录' }}
            </button>
          </div>
          <p class="hint">PNG · 1080 × 1350 像素</p>
        </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.daily {
  min-height: 100dvh;
  color: #252e29;
  background: radial-gradient(ellipse at 16% 70%, #eddcc5aa, transparent 55%), #faf8f2;
}
nav,
main {
  width: min(1040px, 91%);
  margin: auto;
}
nav,
nav a,
nav strong,
.date,
.arrows,
h2,
.actions,
button {
  display: flex;
  align-items: center;
  gap: 9px;
}
nav {
  height: 76px;
  border-bottom: 1px solid #dedcd4;
}
nav a,
.date,
.hint,
.today {
  color: #606960;
}
nav a:hover,
.today:hover {
  color: #9b4a14;
}
nav strong {
  font-size: 19px;
  letter-spacing: 1px;
}
nav strong svg {
  color: #c37329;
}
.separator {
  height: 19px;
  width: 1px;
  background: #d5d4ca;
  margin: 0 10px;
}
.today {
  margin-left: auto;
  text-decoration: underline;
  text-underline-offset: 4px;
}
main {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  grid-template-areas: 'art intro' 'art controls';
  column-gap: clamp(40px, 7vw, 104px);
  align-content: center;
  padding: clamp(35px, 7vh, 95px) 0;
}
.intro {
  grid-area: intro;
  align-self: end;
}
.date {
  font-size: 14px;
}
.arrows {
  margin-left: 12px;
  gap: 6px;
}
.arrows button {
  width: 31px;
  height: 31px;
  border: 1px solid #dadbd3;
  border-radius: 50%;
  justify-content: center;
}
.arrows button:enabled:hover {
  color: #224537;
  background: #e4e9df;
}
h1 {
  margin-top: 25px;
  font-size: clamp(29px, 3.4vw, 42px);
  color: #253d31;
  font-weight: 620;
  letter-spacing: 2px;
}
blockquote {
  margin: 18px 0 0;
  font-family: 'Songti SC', 'STSong', 'SimSun', serif;
  font-size: clamp(21px, 2vw, 27px);
  line-height: 1.9;
  letter-spacing: 0.03em;
  color: #324038;
}
.art {
  grid-area: art;
  align-self: center;
}
.preview {
  aspect-ratio: 4/5;
  background: #eee8de;
  border-radius: 18px;
  overflow: hidden;
  box-shadow:
    0 24px 60px #58432724,
    0 4px 8px #65532612;
}
.preview :deep(canvas) {
  width: 100%;
  display: block;
}
.preview.pending :deep(canvas) {
  opacity: 0.55;
}
.tools {
  grid-area: controls;
  align-self: start;
  margin-top: 36px;
  border-top: 1px solid #dcded6;
  padding-top: 27px;
}
h2 {
  font-size: 17px;
  color: #374239;
  font-weight: 600;
}
.styles {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 14px;
  margin-top: 19px;
}
.styles button {
  flex-direction: column;
  gap: 10px;
  color: #657268;
  min-width: 0;
}
.thumb {
  width: 100%;
  aspect-ratio: 4/5;
  background-size: 200% 200%;
  border-radius: 12px;
  position: relative;
  transition: transform 0.2s;
}
.thumb svg {
  position: absolute;
  bottom: 6px;
  right: 6px;
  background: #28503b;
  color: white;
  border-radius: 50%;
  width: 21px;
  height: 21px;
  padding: 3px;
}
.styles button[aria-pressed='true'] {
  color: #214f39;
  font-weight: 650;
}
.styles button[aria-pressed='true'] .thumb {
  outline: 2px solid #2b563b;
  outline-offset: 3px;
}
.styles button:hover .thumb {
  transform: translateY(-2px);
}
.actions {
  margin-top: 32px;
  gap: 15px;
}
.actions button {
  height: 49px;
  justify-content: center;
  border-radius: 12px;
  font-weight: 550;
  font-size: 15px;
}
.save {
  background: #264e3c;
  color: white;
  flex: 1.2;
}
.save:hover:enabled {
  background: #193d2c;
}
.copy {
  border: 1px solid #c6cec3;
  color: #294c3b;
  flex: 1;
}
.copy:hover:enabled {
  background: #e9eee7;
}
.hint {
  font-size: 12px;
  text-align: center;
  margin-top: 13px;
}
.loading,
.error {
  grid-column: 1/-1;
  justify-self: center;
}
.error {
  margin: 0 auto 20px;
  color: #8f3425;
  display: flex;
  gap: 10px;
}
.error button {
  text-decoration: underline;
}
@media (max-width: 860px) {
  main {
    column-gap: 34px;
  }
  .styles {
    gap: 10px;
  }
  .tools {
    margin-top: 22px;
    padding-top: 18px;
  }
  .actions {
    margin-top: 20px;
  }
  h1 {
    margin-top: 12px;
  }
  blockquote {
    margin-top: 10px;
  }
}
@media (max-width: 700px) {
  nav {
    height: 59px;
  }
  nav a,
  .today {
    font-size: 13px;
  }
  nav strong {
    font-size: 16px;
  }
  .separator {
    margin: 0 2px;
  }
  main {
    width: min(430px, 90%);
    grid-template-columns: minmax(0, 1fr);
    grid-template-areas: 'intro' 'art' 'controls';
    padding: 19px 0 30px;
  }
  .date {
    justify-content: space-between;
    font-size: 13px;
    margin-bottom: 16px;
  }
  .arrows {
    margin-left: auto;
  }
  .arrows button {
    width: 34px;
    height: 34px;
  }
  h1,
  blockquote {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
  }
  .preview {
    border-radius: 14px;
  }
  .tools {
    border: none;
    margin-top: 0;
    padding-top: 22px;
  }
  .styles {
    gap: 12px;
  }
  .styles button {
    font-size: 13px;
  }
  .thumb {
    border-radius: 9px;
  }
  .actions {
    gap: 10px;
  }
  .actions button {
    font-size: 14px;
    height: 45px;
  }
}
</style>
