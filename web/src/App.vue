<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch, defineAsyncComponent } from 'vue'
import {
  LayoutDashboard,
  Grid2x2,
  Users,
  School,
  LibraryBig,
  ChartNoAxesCombined,
  Logs,
  ShieldCheck,
  PanelLeft,
  Bell,
  ChevronDown,
  ChevronRight,
  Search,
  LogOut,
  KeyRound,
  CheckCircle2,
  CircleAlert,
  CircleHelp,
  BookOpenCheck,
  X,
  Menu,
} from '@lucide/vue'
import { api, go, user, roles, notice, signOut, toast, type User } from './api'
import Login from './Login.vue'
import Home from './Home.vue'
import Modal from './Modal.vue'
import './shell.css'

type NavLink = { id: string; name: string; icon: import('vue').Component; view: import('vue').Component }
const groups: { name: string; links: NavLink[] }[] = [
  { name: '常用', links: [{ id: 'home', name: '工作台', icon: LayoutDashboard, view: Home }] },
  {
    name: '教务管理',
    links: [
      {
        id: 'students',
        name: '学生管理',
        icon: Users,
        view: defineAsyncComponent(() => import('./Students.vue')),
      },
      {
        id: 'classes',
        name: '班级管理',
        icon: School,
        view: defineAsyncComponent(() => import('./Classes.vue')),
      },
      {
        id: 'courses',
        name: '课程管理',
        icon: LibraryBig,
        view: defineAsyncComponent(() => import('./Courses.vue')),
      },
      {
        id: 'grades',
        name: '成绩管理',
        icon: ChartNoAxesCombined,
        view: defineAsyncComponent(() => import('./Grades.vue')),
      },
    ],
  },
  {
    name: '系统管理',
    links: [
      {
        id: 'accounts',
        name: '账号权限',
        icon: ShieldCheck,
        view: defineAsyncComponent(() => import('./Accounts.vue')),
      },
      { id: 'audit', name: '操作日志', icon: Logs, view: defineAsyncComponent(() => import('./Audit.vue')) },
    ],
  },
]
const available = computed(() => groups.slice(0, user.value?.role === 'ADMIN' ? 3 : 2))
const boot = ref(true),
  collapsed = ref(false),
  mobile = ref(false),
  search = ref(''),
  searchInput = ref<HTMLInputElement>()
const route = ref(location.hash)
const page = computed(
  () =>
    available.value.flatMap((g) => g.links).find((it) => it.id === route.value.slice(1).split('?')[0]) ??
    groups[0].links[0],
)
const params = computed(() => Object.fromEntries(new URLSearchParams(route.value.split('?')[1] || '')))
const passwordError = ref('')
const overlay = ref(''),
  menu = ref(''),
  current = ref(''),
  password = ref(''),
  repeat = ref(''),
  busy = ref(false)
const tasks = ref<{ pending: number; active: number; students: number }>()
const refreshTasks = async () => {
  if (!user.value) return
  try {
    tasks.value = await api('/overview')
  } catch {
    tasks.value = undefined
  }
}
function navigate() {
  if (document.querySelector('[data-unsaved]') && !confirm('成绩尚未保存，确定离开吗？')) {
    history.replaceState(null, '', location.pathname + location.search + route.value)
    return
  }
  route.value = location.hash
  menu.value = ''
  mobile.value = false
  window.scrollTo(0, 0)
}
function jump(id: string) {
  mobile.value = false
  menu.value = ''
  go(id)
}
function submitSearch() {
  if (search.value.trim()) go('students', { q: search.value.trim() })
  search.value = ''
  overlay.value = ''
}
function keydown(e: KeyboardEvent) {
  if (e.key === 'Escape') {
    mobile.value = false
    menu.value = ''
  }
  if (
    (e.ctrlKey || e.metaKey) &&
    e.key.toLowerCase() === 'k' &&
    user.value &&
    !overlay.value &&
    !document.querySelector('dialog[open]')
  ) {
    e.preventDefault()
    if (window.innerWidth < 740) overlay.value = 'search'
    else searchInput.value?.focus()
  }
}
function editPassword() {
  current.value = password.value = repeat.value = ''
  menu.value = ''
  passwordError.value = ''
  overlay.value = 'password'
}
async function changePassword() {
  if (password.value !== repeat.value) {
    passwordError.value = '两次输入的密码不同'
    return
  }
  busy.value = true
  try {
    await api('/password', 'PUT', { current: current.value, password: password.value })
    current.value = password.value = repeat.value = ''
    await signOut()
    overlay.value = ''
    toast('密码已更新，请重新登录')
  } catch (e) {
    passwordError.value = (e as Error).message
  } finally {
    busy.value = false
  }
}
async function leave() {
  if (document.querySelector('[data-unsaved]') && !confirm('成绩尚未保存，确定退出吗？')) return
  try {
    await signOut()
  } catch (e) {
    toast((e as Error).message, 'error')
  }
}
function clickAway(e: MouseEvent) {
  if (!(e.target as HTMLElement).closest('.popup-host')) menu.value = ''
}
function openBell() {
  menu.value = menu.value === 'bell' ? '' : 'bell'
  if (menu.value) refreshTasks()
}
watch(user, (u) => {
  if (u) refreshTasks()
  else {
    overlay.value = menu.value = ''
    mobile.value = false
    tasks.value = undefined
    search.value = ''
  }
})
watch(page, (p) => (document.title = p.name + ' · 知序教务'), { immediate: true })
onMounted(async () => {
  window.addEventListener('hashchange', navigate)
  document.addEventListener('keydown', keydown)
  document.addEventListener('click', clickAway)
  try {
    user.value = await api<User>('/me')
  } catch {
    user.value = null
  } finally {
    boot.value = false
  }
})
onUnmounted(() => {
  window.removeEventListener('hashchange', navigate)
  document.removeEventListener('keydown', keydown)
  document.removeEventListener('click', clickAway)
})

function openHelp() {
  overlay.value = 'help'
  mobile.value = false
}
</script>
<template>
  <div v-if="boot" class="empty">正在载入工作台…</div>
  <Login v-else-if="!user" />
  <div v-else class="shell" :class="{ compact: collapsed, expanded: mobile }">
    <div v-if="mobile" class="shade" @click="mobile = false"></div>
    <aside class="sidebar">
      <button class="brand" aria-label="返回工作台" @click="jump('home')">
        <img src="/favicon.svg" alt="" />
        <strong>知序教务</strong>
      </button>
      <button class="icon-btn nav-close" aria-label="收起菜单" @click="mobile = false">
        <X :size="20" />
      </button>
      <nav aria-label="主导航" class="side-nav">
        <section v-for="group in available" :key="group.name">
          <p>{{ group.name }}</p>
          <a
            v-for="link in group.links"
            :key="link.id"
            :href="'#' + link.id"
            :title="link.name"
            :aria-current="page.id === link.id ? 'page' : undefined"
            @click="mobile = false"
          >
            <component :is="link.icon" :size="19" />
            <span>{{ link.name }}</span>
          </a>
        </section>
      </nav>
      <div class="side-foot">
        <a href="/" title="应用中心" class="space-return">
          <Grid2x2 :size="18" /><span>应用中心</span>
        </a>
        <button
          @click="openHelp"
          title="使用帮助"
        >
          <CircleHelp :size="18" />
          <span>使用帮助</span>
        </button>
        <button @click="leave" title="退出登录">
          <LogOut :size="18" />
          <span>退出登录</span>
        </button>
      </div>
    </aside>
    <section class="desk">
      <header class="topbar">
        <button class="icon-btn nav-switch" aria-label="折叠导航" @click="collapsed = !collapsed">
          <PanelLeft :size="19" />
        </button>
        <button class="icon-btn nav-open" aria-label="打开菜单" @click="mobile = true">
          <Menu :size="21" />
        </button>
        <div class="crumb">
          <span>学生管理系统</span>
          <ChevronRight :size="14" />
          <strong>{{ page.name }}</strong>
        </div>
        <div class="bar-right">
          <form class="quick-search" @submit.prevent="submitSearch">
            <Search :size="17" />
            <input
              v-model="search"
              ref="searchInput"
              placeholder="搜索姓名或学号"
              aria-label="搜索学生"
              maxlength="100"
            />
            <kbd>Ctrl K</kbd>
          </form>
          <button class="icon-btn mobile-search" aria-label="搜索学生" @click="overlay = 'search'">
            <Search :size="19" />
          </button>
          <div class="popup-host">
            <button
              class="icon-btn bell"
              :class="{ dot: tasks?.pending }"
              aria-label="教务提醒"
              @click="openBell"
            >
              <Bell :size="20" />
            </button>
            <div v-if="menu === 'bell'" class="popover summary-pop">
              <h3>教务提醒</h3>
              <template v-if="tasks">
                <button @click="jump('grades')">
                  <BookOpenCheck :size="18" />
                  待录入成绩
                  <b>{{ tasks.pending }} 项</b>
                </button>
                <button @click="jump('students')">
                  <Users :size="18" />
                  查看学生名册
                  <b>{{ tasks.students }} 人</b>
                </button>
              </template>
              <button v-else @click="refreshTasks">重新加载</button>
            </div>
          </div>
          <div class="popup-host identity">
            <button class="who" aria-label="个人菜单" @click="menu = menu === 'user' ? '' : 'user'">
              <span class="avatar">{{ user.displayName[0] }}</span>
              <span class="who-text">
                <b>{{ user.displayName }}</b>
                <small>{{ roles[user.role] }}</small>
              </span>
              <ChevronDown :size="15" />
            </button>
            <div v-if="menu === 'user'" class="popover">
              <p>{{ user.username }} · {{ roles[user.role] }}</p>
              <button @click="editPassword">
                <KeyRound :size="16" />
                修改密码
              </button>
              <button @click="leave">
                <LogOut :size="16" />
                退出登录
              </button>
            </div>
          </div>
        </div>
      </header>
      <main><component :is="page.view" :key="route" :params="params" /></main>
    </section>
    <Modal v-if="overlay === 'password'" title="修改密码" :width="440" @close="overlay = ''">
      <form id="change" class="account-change" @submit.prevent="changePassword">
        <label class="field">
          原密码
          <input type="password" v-model="current" autocomplete="current-password" required />
        </label>
        <label class="field">
          新密码
          <input
            type="password"
            v-model="password"
            minlength="12"
            autocomplete="new-password"
            required
            placeholder="至少 12 个字符，最多 72 字节"
          />
        </label>
        <label class="field">
          确认新密码
          <input type="password" v-model="repeat" minlength="12" autocomplete="new-password" required />
        </label>
        <p v-if="passwordError" role="alert" style="color: #b21c39">{{ passwordError }}</p>
        <p class="muted">修改成功后，所有设备都需要重新登录。</p>
      </form>
      <template #footer>
        <button class="btn" @click="overlay = ''">取消</button>
        <button class="btn primary" form="change" :disabled="busy">保存密码</button>
      </template>
    </Modal>
    <Modal v-if="overlay === 'search'" title="查找学生" @close="overlay = ''">
      <form class="actions" @submit.prevent="submitSearch">
        <input
          type="search"
          style="flex: 1"
          placeholder="姓名或学号"
          v-model="search"
          autofocus
          maxlength="100"
          required
        />
        <button class="btn primary">搜索</button>
      </form>
    </Modal>
    <Modal v-if="overlay === 'help'" title="使用帮助" @close="overlay = ''">
      <div class="account-change">
        <section>
          <h3>建立学籍档案</h3>
          <p>
            先在班级管理中添加专业、入学年份和班级，再到学生管理新增学生，或下载 CSV 模板批量导入。每次最多
            500 人。
          </p>
        </section>
        <section>
          <h3>选课与成绩</h3>
          <p>
            在课程管理建立学期课程，到成绩管理中选择课程并添加在读学生。成绩支持一位小数，空白为未评分，60
            分及以上为通过。
          </p>
        </section>
        <section>
          <h3>数据权限</h3>
          <p>
            管理员可以维护全部档案与账号。教务员可选课、退课和登分。只读用户可查看教学数据。联系方式仅管理员可见。
          </p>
        </section>
        <p class="muted">按 Ctrl + K 可以快速按姓名或学号查找学生。</p>
      </div>
    </Modal>
  </div>
  <Teleport to="body">
    <div v-if="notice" class="toast" :class="notice.type" role="status">
      <component :is="notice.type === 'error' ? CircleAlert : CheckCircle2" :size="18" />
      {{ notice.message }}
    </div>
  </Teleport>
</template>
