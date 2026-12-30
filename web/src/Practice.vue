<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import {
  ArrowLeft,
  BookOpen,
  Check,
  ChevronLeft,
  ChevronRight,
  CircleCheck,
  CodeXml,
  Lightbulb,
  ListFilter,
  LogIn,
  LogOut,
  NotebookPen,
  Play,
  RotateCcw,
  Search,
  Send,
  Star,
  Square,
  Terminal,
  TriangleAlert,
} from '@lucide/vue'
import { api, user, signOut } from './api'
import type { Session } from './blog'
import { problems, starter, type Language, type Case, type Problem } from './practice/problems'
import { reference } from './practice/templates'
import { execute, type Result, type Verdict } from './practice/runner'
import CodeEditor from './CodeEditor.vue'
import Modal from './Modal.vue'
import SignInBox from './SignInBox.vue'

type Progress = { problemId: string; favorite: boolean; notes: string; solved: boolean }
type Submission = {
  language: Language
  source: string
  verdict: Verdict
  passed: number
  total: number
  submittedAt: string
}
const labels = { accepted: '通过', wrong: '答案错误', timeout: '运行超时', error: '运行错误' }
const tabs = ['题目描述', '提示', '题解', '笔记', '提交记录'] as const
const tab = ref<(typeof tabs)[number]>('题目描述')
const modal = ref<'题库' | '登录' | '重置代码'>()
const index = ref(
  Math.max(
    0,
    problems.findIndex((p) => p.id === location.hash.slice(1)),
  ),
)
const problem = computed(() => problems[index.value])
const language = ref<Language>('JavaScript')
const code = ref('')
const notes = ref('')
const progress = ref<Record<string, Progress>>({})
const submissions = ref<Submission[]>([])
const result = ref<Result>()
const selectedCase = ref(0)
const custom = ref('')
const hint = ref(0)
const revealed = ref(false)
const error = ref('')
const status = ref('')
const running = ref(false)
const syncing = ref(false)
const loading = ref(true)
const query = ref('')
const topic = ref('')
const level = ref('')
const filter = ref('全部')
const topics = [...new Set(problems.map((p) => p.topic))]
const storageKey = computed(() => 'zhixu.practice.v1.' + (user.value?.id ?? 'guest'))
const item = computed(
  () =>
    progress.value[problem.value.id] ?? {
      problemId: problem.value.id,
      favorite: false,
      notes: '',
      solved: false,
    },
)
const done = computed(() => problems.filter((p) => progress.value[p.id]?.solved).length)
const filtered = computed(() =>
  problems.filter((p) => {
    const state = progress.value[p.id]
    return (
      (!topic.value || p.topic === topic.value) &&
      (!level.value || p.level === level.value) &&
      (p.title + p.topic).toLowerCase().includes(query.value.trim().toLowerCase()) &&
      (filter.value === '全部' ||
        (filter.value === '已通过'
          ? state?.solved
          : filter.value === '收藏'
            ? state?.favorite
            : !state?.solved))
    )
  }),
)
const customMode = computed(() => selectedCase.value === 2)
const example = computed(() => problem.value.cases[selectedCase.value] ?? problem.value.cases[0])
const sampleText = (c: Case) => JSON.stringify(c.args)
const draftKey = computed(() => storageKey.value + '.draft.' + problem.value.id + '.' + language.value)
const solution = computed(() => reference(problem.value, language.value))
let controller: AbortController | undefined
let requestId = 0

function read<T>(key: string, fallback: T): T {
  try {
    return JSON.parse(localStorage.getItem(key) ?? 'null') ?? fallback
  } catch {
    return fallback
  }
}
function store(key: string, value: unknown) {
  try {
    localStorage.setItem(key, JSON.stringify(value))
  } catch {
    error.value = '浏览器存储不可用，无法保存到本机'
  }
}
function open(kind?: typeof modal.value) {
  modal.value = kind
  error.value = ''
}
async function history() {
  const id = problem.value.id
  const request = ++requestId
  try {
    const history = user.value
      ? await api<Submission[]>('/practice/' + id + '/submissions')
      : read<Submission[]>(storageKey.value + '.history.' + id, [])
    if (request === requestId) submissions.value = history
  } catch (e) {
    if (request === requestId) error.value = (e as Error).message
  }
}
function switchSample(i: number) {
  selectedCase.value = i
  result.value = undefined
}
function resetCode() {
  code.value = starter(problem.value, language.value)
  open()
}
function restore() {
  code.value = read(draftKey.value, starter(problem.value, language.value))
  result.value = undefined
  status.value = ''
}
function select(p: Problem) {
  if (running.value || syncing.value) return
  index.value = problems.indexOf(p)
  window.history.replaceState(null, '', '#' + p.id)
  tab.value = '题目描述'
  selectedCase.value = 0
  custom.value = sampleText(p.cases[0])
  hint.value = 0
  revealed.value = false
  notes.value = item.value.notes
  submissions.value = []
  open()
  restore()
  history()
  window.scrollTo({ top: 0 })
}
async function load() {
  loading.value = true
  try {
    user.value = (await api<Session>('/session')).user
    progress.value = user.value
      ? Object.fromEntries((await api<Progress[]>('/practice')).map((p) => [p.problemId, p]))
      : read(storageKey.value + '.progress', {})
    language.value = read(storageKey.value + '.language', 'JavaScript')
    select(problem.value)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}
function signed() {
  open()
  load()
}
async function logout() {
  await signOut()
  window.location.reload()
}
watch(
  code,
  (value) => {
    if (!loading.value) store(draftKey.value, value)
  },
  { flush: 'sync' },
)
watch(language, (lang) => {
  store(storageKey.value + '.language', lang)
  restore()
})
async function settings(favorite: boolean, saveNotes = false) {
  if (syncing.value) return
  syncing.value = true
  const data = { ...item.value, favorite, notes: saveNotes ? notes.value : item.value.notes }
  try {
    if (user.value) await api('/practice/' + problem.value.id, 'PUT', { favorite, notes: data.notes })
    progress.value[problem.value.id] = data
    if (!user.value) store(storageKey.value + '.progress', progress.value)
    status.value = saveNotes ? '笔记已保存' : favorite ? '已收藏' : '已取消收藏'
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    syncing.value = false
  }
}
async function record(source: string, output: Result) {
  const id = problem.value.id
  const data = {
    source,
    language: language.value,
    verdict: output.verdict,
    passed: output.passed,
    total: output.total,
  }
  if (user.value) {
    await api('/practice/' + id + '/submissions', 'POST', data)
    await history()
  } else {
    submissions.value = [{ ...data, submittedAt: new Date().toISOString() }, ...submissions.value].slice(
      0,
      20,
    )
    store(storageKey.value + '.history.' + id, submissions.value)
  }
  progress.value[id] = { ...item.value, solved: item.value.solved || output.verdict === 'accepted' }
  if (!user.value) store(storageKey.value + '.progress', progress.value)
}
async function run(submit: boolean) {
  if (running.value || syncing.value || loading.value || modal.value) return
  error.value = ''
  status.value = ''
  result.value = undefined
  if (!code.value.trim() || code.value.length > 12000) {
    error.value = '代码长度应为 1 到 12 000 个字符'
    return
  }
  let cases = submit ? problem.value.cases : [example.value]
  if (!submit && customMode.value) {
    try {
      const args = JSON.parse(custom.value)
      if (!Array.isArray(args) || args.length !== problem.value.params.split(',').length) throw new Error()
      cases = [{ args, expected: null }]
    } catch {
      error.value = '请用 JSON 数组填写参数，格式如 ' + sampleText(problem.value.cases[0])
      return
    }
  }
  const source = code.value
  const signedIn = !!user.value
  running.value = true
  controller = new AbortController()
  try {
    const output = await execute(
      {
        language: language.value,
        source,
        cases,
        custom: !submit && customMode.value,
        params: problem.value.params,
        returns: problem.value.returns,
      },
      controller.signal,
    )
    if (controller.signal.aborted) return
    result.value = output
    if (submit) await record(source, output)
  } catch (e) {
    error.value = (e as Error).message
    if (!user.value && signedIn) {
      progress.value = {}
      submissions.value = []
      code.value = starter(problem.value, language.value)
      notes.value = ''
      error.value = '登录已过期，请重新登录'
    }
  } finally {
    running.value = false
  }
}
function shortcuts(e: KeyboardEvent) {
  if (e.key === 'Enter' && (e.ctrlKey || e.metaKey) && !modal.value) {
    e.preventDefault()
    run(e.shiftKey)
  }
}
async function restoreSubmission(row: Submission) {
  language.value = row.language
  await nextTick()
  code.value = row.source
  result.value = undefined
  status.value = '已载入历史代码'
}
onMounted(() => {
  load()
  window.addEventListener('keydown', shortcuts)
})
onUnmounted(() => {
  controller?.abort()
  window.removeEventListener('keydown', shortcuts)
})
</script>

<template>
  <div class="practice">
    <nav>
      <a href="/">
        <ArrowLeft :size="16" />
        应用中心
      </a>
      <strong>
        <CodeXml :size="23" />
        算法练习场
      </strong>
      <div class="navigation">
        <button class="list" :disabled="running || syncing" @click="open('题库')">
          <ListFilter :size="17" />
          题库
        </button>
        <button
          aria-label="上一题"
          :disabled="index === 0 || running || syncing"
          @click="select(problems[index - 1])"
        >
          <ChevronLeft :size="17" />
        </button>
        <span>{{ index + 1 }} / {{ problems.length }}</span>
        <button
          aria-label="下一题"
          :disabled="index === problems.length - 1 || running || syncing"
          @click="select(problems[index + 1])"
        >
          <ChevronRight :size="17" />
        </button>
      </div>
      <div class="session">
        <span class="progress">
          <CircleCheck :size="16" />
          已通过 {{ done }} / {{ problems.length }}
        </span>
        <button v-if="!user" :disabled="running" @click="open('登录')">
          <LogIn :size="16" />
          登录
        </button>
        <button v-else aria-label="退出登录" :disabled="running" @click="logout">
          <LogOut :size="16" />
          <span>{{ user.displayName }}</span>
        </button>
      </div>
    </nav>
    <main>
      <p v-if="loading">正在加载练习记录…</p>
      <template v-else>
        <div class="question card">
          <header class="tabs">
            <button v-for="name in tabs" :key="name" :aria-pressed="tab === name" @click="tab = name">
              {{ name }}
            </button>
            <button
              class="star"
              aria-label="收藏题目"
              :aria-pressed="item.favorite"
              :disabled="syncing || running"
              @click="settings(!item.favorite)"
            >
              <Star :size="18" :fill="item.favorite ? 'currentColor' : 'none'" />
            </button>
          </header>
          <article>
            <div class="title">
              <h1>{{ index + 1 }}. {{ problem.title }}</h1>
              <CircleCheck v-if="item.solved" :size="20" />
            </div>
            <div class="tags">
              <b :class="problem.level">{{ problem.level }}</b>
              <span>{{ problem.topic }}</span>
            </div>
            <template v-if="tab === '题目描述'">
              <p>{{ problem.description }}</p>
              <div v-for="(sample, i) in problem.cases.slice(0, 2)" :key="i" class="sample">
                <h3>示例 {{ i + 1 }}</h3>
                <div class="sample-body">
                  <div>
                    <b>输入</b>
                    <code>{{ sampleText(sample) }}</code>
                  </div>
                  <div>
                    <b>输出</b>
                    <code>{{ JSON.stringify(sample.expected) }}</code>
                  </div>
                </div>
              </div>
              <h3>输入范围</h3>
              <p>{{ problem.limits }}</p>
              <p class="subtle">按参数顺序传入 JSON 数组。请在 solve 函数中返回结果。</p>
            </template>
            <template v-else-if="tab === '提示'">
              <p v-for="(line, i) in problem.hints.slice(0, hint)" :key="i" class="hint">
                <Lightbulb :size="17" />
                {{ line }}
              </p>
              <button v-if="hint < problem.hints.length" class="outline" @click="hint++">
                查看提示 {{ hint + 1 }}
              </button>
              <button v-else class="outline" @click="tab = '题解'">查看题解</button>
            </template>
            <template v-else-if="tab === '题解'">
              <button v-if="!revealed" class="outline" @click="revealed = true">
                <BookOpen :size="16" />
                展开参考解法
              </button>
              <template v-else>
                <p>{{ problem.explanation }}</p>
                <p class="complexity">{{ problem.complexity }}</p>
                <pre>{{ solution }}</pre>
                <button class="outline" @click="code = solution">载入编辑器</button>
              </template>
            </template>
            <template v-else-if="tab === '笔记'">
              <textarea
                v-model="notes"
                maxlength="4000"
                aria-label="解题笔记"
                placeholder="写下思路、踩过的坑或下次复习的重点…"
              />
              <button class="outline" :disabled="syncing || running" @click="settings(item.favorite, true)">
                <NotebookPen :size="16" />
                保存笔记
              </button>
            </template>
            <template v-else>
              <p v-if="!submissions.length" class="subtle">暂无提交记录</p>
              <div v-for="(row, i) in submissions" :key="i" class="submission">
                <div>
                  <strong :class="row.verdict">
                    {{ labels[row.verdict] }} · {{ row.passed }} / {{ row.total }}
                  </strong>
                  <small>{{ row.language }} · {{ row.submittedAt.slice(0, 16).replace('T', ' ') }}</small>
                </div>
                <button class="outline" @click="restoreSubmission(row)">载入代码</button>
              </div>
            </template>
          </article>
        </div>
        <section class="workspace">
          <div class="coding card">
            <header>
              <select v-model="language" aria-label="编程语言" :disabled="running">
                <option>JavaScript</option>
                <option>TypeScript</option>
                <option>Python</option>
                <option>Java</option>
              </select>
              <button
                class="reset"
                title="重置代码"
                aria-label="重置代码"
                :disabled="running"
                @click="open('重置代码')"
              >
                <RotateCcw :size="16" />
              </button>
              <button v-if="running" class="run" @click="controller?.abort()">
                <Square :size="15" />
                停止
              </button>
              <button v-else class="run" title="Ctrl + Enter" :disabled="syncing" @click="run(false)">
                <Play :size="15" />
                运行
              </button>
              <button
                class="submit"
                title="Ctrl + Shift + Enter"
                :disabled="running || syncing"
                @click="run(true)"
              >
                <Send :size="15" />
                提交
              </button>
            </header>
            <CodeEditor v-model="code" :key="problem.id + language" :language="language" />
          </div>
          <section class="console card">
            <header>
              <h2>
                <Terminal :size="17" />
                测试用例
              </h2>
              <button
                v-for="(name, i) in ['样例 1', '样例 2', '自定义']"
                :key="name"
                :aria-pressed="selectedCase === i"
                :disabled="running"
                @click="switchSample(i)"
              >
                {{ name }}
              </button>
            </header>
            <div class="output">
              <p v-if="error && !modal" role="alert" class="error">{{ error }}</p>
              <p v-if="status" role="status" class="status">{{ status }}</p>
              <p v-if="running">正在运行…</p>
              <template v-else-if="result">
                <div class="verdict" :class="result.verdict">
                  <component :is="result.verdict === 'accepted' ? CircleCheck : TriangleAlert" :size="18" />
                  <strong>
                    {{
                      customMode && result.sample?.expected === null && result.verdict === 'accepted'
                        ? '运行完成'
                        : labels[result.verdict]
                    }}
                  </strong>
                  <span>{{ result.passed }} / {{ result.total }} · {{ result.elapsed }} ms</span>
                </div>
                <p v-if="result.message" class="error">{{ result.message }}</p>
                <div v-if="result.sample" class="values">
                  <div>
                    <b>输入</b>
                    <code>{{ sampleText(result.sample) }}</code>
                  </div>
                  <div v-if="result.sample.expected !== null">
                    <b>预期输出</b>
                    <code>{{ JSON.stringify(result.sample.expected) }}</code>
                  </div>
                  <div v-if="result.actual !== undefined">
                    <b>实际输出</b>
                    <code>{{ result.actual }}</code>
                  </div>
                  <div v-if="result.logs?.length">
                    <b>日志</b>
                    <code>{{ result.logs.join('\n') }}</code>
                  </div>
                </div>
              </template>
              <template v-else-if="customMode">
                <textarea aria-label="自定义输入" v-model="custom" maxlength="10000" />
                <p class="subtle">按顺序填写参数数组，点击「运行」查看输出。</p>
              </template>
              <div v-else class="values">
                <div>
                  <b>输入</b>
                  <code>{{ sampleText(example) }}</code>
                </div>
                <div>
                  <b>预期输出</b>
                  <code>{{ JSON.stringify(example.expected) }}</code>
                </div>
              </div>
            </div>
          </section>
        </section>
      </template>
    </main>
    <Modal v-if="modal" :title="modal" :width="modal === '题库' ? 730 : 420" @close="open()">
      <div class="practice-dialog">
        <template v-if="modal === '题库'">
          <div class="filters">
            <label>
              <Search :size="16" />
              <input v-model="query" type="search" placeholder="搜索题目或专题" aria-label="搜索题目" />
            </label>
            <select v-model="topic" aria-label="专题">
              <option value="">全部专题</option>
              <option v-for="t in topics" :key="t">{{ t }}</option>
            </select>
            <select v-model="level" aria-label="难度">
              <option value="">全部难度</option>
              <option>入门</option>
              <option>进阶</option>
              <option>挑战</option>
            </select>
            <select v-model="filter" aria-label="练习状态">
              <option>全部</option>
              <option>未通过</option>
              <option>已通过</option>
              <option>收藏</option>
            </select>
          </div>
          <p v-if="!filtered.length">没有匹配的题目</p>
          <button
            v-for="p in filtered"
            :key="p.id"
            class="problem-row"
            :aria-current="p === problem"
            @click="select(p)"
          >
            <Check v-if="progress[p.id]?.solved" :size="16" />
            <span v-else class="dot" />
            <strong>{{ problems.indexOf(p) + 1 }}. {{ p.title }}</strong>
            <Star v-if="progress[p.id]?.favorite" :size="14" fill="currentColor" />
            <span>{{ p.topic }}</span>
            <b :class="p.level">{{ p.level }}</b>
          </button>
        </template>
        <template v-else-if="modal === '登录'">
          <p>登录后同步已提交的代码、收藏和笔记。游客进度保留在当前浏览器，退出后可继续。</p>
          <SignInBox @signed="signed" />
        </template>
        <template v-else>
          <p>将当前语言的代码恢复为初始模板。</p>
          <button class="btn primary" @click="resetCode">确认重置</button>
        </template>
      </div>
    </Modal>
  </div>
</template>
<style scoped src="./practice.css"></style>
