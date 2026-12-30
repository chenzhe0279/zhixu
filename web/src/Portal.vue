<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import {
  ArrowUpRight,
  LockKeyhole,
  Globe2,
  LogOut,
  UserRound,
  Search,
  X,
  LayoutGrid,
  List,
  CalendarDays,
  ChevronDown,
  Check,
} from '@lucide/vue'
import { modules } from './modules'
import { api, user, signOut, roles } from './api'
import type { Session } from './blog'
import Modal from './Modal.vue'
import SignInBox from './SignInBox.vue'

const login = ref(false),
  menu = ref(false),
  query = ref(''),
  search = ref<HTMLInputElement>(),
  list = ref(false),
  error = ref('')
const apps = computed(() =>
  modules.filter((app) =>
    (app.title + app.description + app.id).toLowerCase().includes(query.value.trim().toLowerCase()),
  ),
)
const today = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long',
}).format(new Date())
function onKey(e: KeyboardEvent) {
  if (login.value) return
  if (e.key === 'Escape') {
    menu.value = false
    query.value = ''
    search.value?.blur()
  }
  if (
    (e.key === '/' && e.target !== search.value) ||
    ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k')
  ) {
    e.preventDefault()
    search.value?.focus()
  }
}
async function exit() {
  try {
    await signOut()
    menu.value = false
  } catch (e) {
    error.value = (e as Error).message
  }
}
function openFirst() {
  if (apps.value.length === 1) location.assign(apps.value[0].path)
}
onMounted(async () => {
  document.title = '应用中心 · 知序空间'
  window.addEventListener('keydown', onKey)
  try {
    user.value = (await api<Session>('/session')).user
  } catch {
    user.value = null
  }
})
onUnmounted(() => window.removeEventListener('keydown', onKey))
</script>
<template>
  <div class="portal" @click="menu = false">
    <header class="portal-top">
      <div class="portal-header">
        <a class="space-logo" href="/">
          <img src="/space.svg" alt="" />
          知序空间
        </a>
        <div class="portal-tools">
          <span class="portal-date">
            <CalendarDays :size="16" />
            {{ today }}
          </span>
          <button v-if="!user" class="login-link" @click="login = true">
            <UserRound :size="16" />
            登录
          </button>
          <div v-else class="portal-account" @click.stop>
            <button @click="menu = !menu" :aria-expanded="menu">
              <strong>{{ user.displayName[0] }}</strong>
              <span>{{ user.displayName }}</span>
              <ChevronDown :size="14" />
            </button>
            <div v-if="menu" class="panel">
              <span>{{ user.username }} · {{ roles[user.role] }}</span>
              <button @click="exit">
                <LogOut :size="15" />
                退出登录
              </button>
              <small v-if="error">{{ error }}</small>
            </div>
          </div>
        </div>
      </div>
    </header>
    <main class="launcher">
      <div class="launcher-heading">
        <div>
          <h1>应用中心</h1>
          <p>{{ user ? user.displayName + '，欢迎回来' : '欢迎来到知序空间' }}，选择一个应用开始使用。</p>
        </div>
        <div class="display-controls">
          <form role="search" @submit.prevent="openFirst">
            <Search :size="17" />
            <input aria-label="搜索应用" placeholder="搜索应用" v-model="query" ref="search" maxlength="50" />
            <button v-if="query" type="button" aria-label="清空搜索" @click="query = ''">
              <X :size="16" />
            </button>
            <kbd v-else>/</kbd>
          </form>
          <div class="lay-switch">
            <button aria-label="卡片视图" :aria-pressed="!list" @click="list = false">
              <LayoutGrid :size="17" />
            </button>
            <button aria-label="列表视图" :aria-pressed="list" @click="list = true">
              <List :size="18" />
            </button>
          </div>
        </div>
      </div>
      <section class="app-grid" :class="{ rows: list }" aria-label="应用列表">
        <a
          v-for="app of apps"
          :key="app.id"
          class="app-tile"
          :href="app.path"
          :style="{ '--app': app.accent }"
        >
          <div class="app-scene">
            <img :src="app.image" alt="" />
            <span class="scope">
              <component :is="app.access === 'public' ? Globe2 : user ? Check : LockKeyhole" :size="13" />
              {{ app.access === 'public' ? '公开访问' : user ? '已登录' : '需登录' }}
            </span>
          </div>
          <div class="tile-line">
            <div class="tile-icon"><component :is="app.icon" :size="26" /></div>
            <div class="tile-text">
              <h2>{{ app.title }}</h2>
              <p>{{ app.description }}</p>
            </div>
            <div class="tile-arrow"><ArrowUpRight :size="20" /></div>
          </div>
        </a>
      </section>
      <div v-if="!apps.length" class="no-app panel">
        <Search :size="25" />
        <p>没有匹配的应用</p>
        <button class="link" @click="query = ''">查看所有应用</button>
      </div>
    </main>
    <footer class="portal-foot">知序空间</footer>
    <Modal v-if="login" title="登录知序空间" :width="410" @close="login = false">
      <SignInBox @signed="login = false" />
    </Modal>
  </div>
</template>
<style scoped>
.portal {
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  background:
    radial-gradient(ellipse at 15% 28%, #e7f0ff77, transparent 51%),
    radial-gradient(ellipse at 88% 84%, #e9f5f877, transparent 48%), #f6f8fc;
  color: #152746;
}
.portal-top {
  background: #ffffffde;
  border-bottom: 1px solid #e7ebf2;
}
.portal-header,
.launcher-heading,
.portal-tools,
.display-controls,
.lay-switch,
.portal-date,
.space-logo,
.login-link,
.portal-account button,
.portal-foot,
.tile-line,
.tile-icon,
.scope,
.tile-arrow,
form {
  display: flex;
  align-items: center;
}
.portal-header {
  height: 78px;
  max-width: 1440px;
  margin: auto;
  padding: 0 clamp(24px, 5vw, 78px);
  justify-content: space-between;
}
.space-logo {
  gap: 10px;
  font-size: 21px;
  letter-spacing: 1px;
  font-weight: 720;
}
.space-logo img {
  width: 40px;
  height: 40px;
}
.portal-tools {
  gap: 26px;
}
.portal-date {
  gap: 9px;
  font-size: 13px;
  color: #65738a;
}
.login-link {
  padding: 0 19px;
  gap: 8px;
  height: 37px;
  border: 1px solid #d4dff3;
  background: #fff;
  border-radius: 10px;
  color: #285bbc;
  font-weight: 550;
}
.login-link:hover {
  border-color: #2f63db;
  background: #edf4ff;
}
.portal-account {
  position: relative;
  z-index: 4;
}
.portal-account button {
  gap: 9px;
  font-weight: 550;
}
.portal-account button span {
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.portal-account strong {
  background: #3567e1;
  color: white;
  border-radius: 50%;
  width: 35px;
  line-height: 35px;
}
.portal-account .panel {
  position: absolute;
  right: 0;
  top: 47px;
  padding: 14px;
  width: 190px;
  box-shadow: 0 10px 25px #17294018;
  font-size: 13px;
  overflow-wrap: anywhere;
  color: #62728c;
}
.portal-account .panel button {
  padding: 10px 0 0;
  border-top: 1px solid var(--line);
  margin-top: 12px;
  width: 100%;
  color: #284064;
}
.launcher {
  margin: auto;
  width: min(1096px, 90%);
  padding: clamp(50px, 9vh, 115px) 0 clamp(70px, 15vh, 180px);
}
.launcher-heading {
  justify-content: space-between;
  gap: 22px;
  margin-bottom: 32px;
  align-items: flex-end;
}
.launcher h1 {
  font-size: clamp(30px, 2.55vw, 38px);
  font-weight: 730;
  letter-spacing: 0.02em;
  line-height: 1.25;
}
.launcher-heading p {
  color: #64758e;
  font-size: 15px;
  margin-top: 13px;
}
.display-controls {
  gap: 13px;
}
form,
.lay-switch {
  border-radius: 12px;
  height: 43px;
  border: 1px solid #dfe6ef;
  box-shadow: 0 2px 6px #304c7205;
  background: white;
  color: #6b7e98;
}
form {
  max-width: 245px;
  padding: 0 13px;
  gap: 10px;
}
form:focus-within {
  border-color: #7c9ef0;
  box-shadow: 0 0 0 3px #618af414;
}
form input,
form input:focus {
  width: 100%;
  box-shadow: none;
  padding: 0;
  border: none;
  color: var(--text);
}
kbd {
  background: #f4f6fa;
  border: 1px solid #e0e6ee;
  min-width: 21px;
  line-height: 20px;
  text-align: center;
  border-radius: 5px;
  font-size: 12px;
}
.lay-switch {
  padding: 4px;
  gap: 3px;
}
.lay-switch button {
  height: 33px;
  width: 35px;
  display: grid;
  place-items: center;
  border-radius: 8px;
}
.lay-switch button:hover {
  color: #255fdd;
}
.lay-switch [aria-pressed='true'] {
  color: #2867e9;
  background: #eaf1ff;
}
.app-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}
.app-tile {
  background: white;
  border-radius: 24px;
  padding: 8px;
  border: 1px solid #dfe6f0;
  box-shadow:
    0 16px 32px -12px #32507b12,
    0 4px 10px #283b5b05;
  transition:
    box-shadow 0.25s,
    border-color 0.25s,
    transform 0.25s;
  min-width: 0;
}
.app-scene {
  position: relative;
  border-radius: 17px;
  aspect-ratio: 2.09;
  overflow: hidden;
  background: #d8e6ff;
}
.app-scene img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
  transition: transform 0.5s ease;
}
.scope {
  position: absolute;
  left: 17px;
  top: 17px;
  gap: 6px;
  padding: 6px 11px;
  border-radius: 24px;
  line-height: 1.35;
  font-weight: 500;
  color: #233754;
  font-size: 12px;
  background: #fffffff2;
  box-shadow: 0 1px 5px #2949730c;
}
.tile-line {
  gap: 12px;
  padding: 20px 14px 16px;
}
.tile-icon,
.tile-arrow {
  justify-content: center;
  border-radius: 15px;
  color: var(--app);
  background: color-mix(in srgb, var(--app) 10%, white);
  width: 51px;
  height: 51px;
  flex: none;
}
.tile-text h2 {
  font-size: 19px;
  font-weight: 680;
  letter-spacing: 0.02em;
}
.tile-text p {
  margin-top: 6px;
  font-size: 13px;
  color: #6b7a90;
}
.tile-arrow {
  margin-left: auto;
  border: 1px solid #dfe5ee;
  background: #fff;
  color: #344457;
  border-radius: 50%;
  width: 40px;
  height: 40px;
  transition: 0.2s;
}
.app-tile:hover,
.app-tile:focus-visible {
  border-color: color-mix(in srgb, var(--app) 38%, white);
  box-shadow: 0 18px 38px -11px #233e7126;
  transform: translateY(-3px);
}
.app-tile:hover .tile-arrow,
.app-tile:focus-visible .tile-arrow {
  background: var(--app);
  color: #fff;
  border-color: var(--app);
}
.app-tile:hover .app-scene img {
  transform: scale(1.035);
}
.rows {
  grid-template-columns: 1fr;
  gap: 15px;
}
.rows .app-tile {
  display: flex;
  align-items: center;
  border-radius: 18px;
}
.rows .app-scene {
  width: 24%;
  max-width: 192px;
  border-radius: 12px;
}
.rows .scope {
  display: none;
}
.rows .tile-line {
  padding: 12px 26px;
  flex: 1;
}
.rows .tile-icon {
  display: none;
}
.no-app {
  padding: 70px;
  text-align: center;
  color: #687990;
}
.no-app p {
  margin: 10px;
}
.portal-foot {
  gap: 11px;
  justify-content: center;
  font-size: 12px;
  color: #77879e;
  height: 68px;
  letter-spacing: 0.04em;
}

@media (max-width: 1120px) {
  .app-grid:not(.rows) .tile-icon {
    display: none;
  }
}
@media (min-width: 741px) and (max-width: 1120px) {
  .app-grid:not(.rows) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 980px) {
  .app-grid {
    gap: 16px;
  }
  .tile-line {
    gap: 11px;
    padding: 20px 12px 13px;
  }
  .tile-icon {
    width: 41px;
    height: 41px;
    border-radius: 12px;
  }
  .tile-text h2 {
    font-size: 18px;
  }
  .tile-text p {
    font-size: 12px;
  }
  .tile-arrow {
    width: 35px;
    height: 35px;
  }
  .launcher {
    width: 93%;
  }
  .app-tile {
    border-radius: 20px;
  }
  .launcher-heading p {
    font-size: 14px;
  }
}
@media (max-width: 740px) {
  .app-grid:not(.rows) .tile-icon {
    display: flex;
  }
  .portal-header {
    height: 64px;
    padding: 0 18px;
  }
  .space-logo {
    font-size: 19px;
    gap: 7px;
  }
  .space-logo img {
    width: 34px;
    height: 34px;
  }
  .portal-date {
    display: none;
  }
  .login-link {
    height: 34px;
    padding: 0 14px;
  }
  .launcher {
    width: min(91%, 520px);
    padding: 38px 0 20px;
  }
  .launcher-heading {
    display: block;
    margin: 0 0 20px;
  }
  .launcher-heading p {
    margin-top: 8px;
    font-size: 13px;
  }
  .launcher h1 {
    font-size: 27px;
  }
  .display-controls {
    margin-top: 19px;
    gap: 10px;
  }
  .display-controls form {
    max-width: none;
    flex: 1;
  }
  .display-controls kbd {
    display: none;
  }
  .app-grid {
    grid-template-columns: 1fr;
    gap: 19px;
  }
  .scope {
    top: 12px;
    left: 12px;
    padding: 5px 9px;
  }
  .tile-line {
    padding: 16px 8px 10px;
  }
  .rows .tile-line {
    padding: 8px 5px 8px 12px;
  }
  .rows .app-scene {
    width: 28%;
    aspect-ratio: 1.35;
  }
  .rows .tile-text h2 {
    font-size: 16px;
  }
  .rows .tile-text p {
    font-size: 11px;
  }
  .rows .tile-arrow {
    width: 26px;
    height: 26px;
  }
  .rows .tile-arrow svg {
    width: 14px;
  }
  .portal-account button span {
    max-width: 110px;
  }
}
@media (max-width: 380px) {
  .app-grid:not(.rows) .tile-icon {
    display: none;
  }
  .tile-icon {
    display: none;
  }
  .tile-text p {
    font-size: 12px;
  }
  .tile-text h2 {
    font-size: 17px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .app-tile:hover,
  .app-tile:hover .app-scene img {
    transform: none;
  }
}
</style>
