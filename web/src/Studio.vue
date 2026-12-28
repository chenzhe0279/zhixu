<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { ArrowUpRight, FilePenLine, NotebookPen, Pin, Plus, Search, Settings2, Trash2 } from '@lucide/vue'
import { api, toast } from './api'
import { coverUrl, type BlogPost, type BlogProfile } from './blog'
import { message, useList } from './PagedList'
import { localTime, states, toForm, type PostRow } from './StudioModel'
import StudioEditor from './StudioEditor.vue'
import StudioSettings from './StudioSettings.vue'
import Modal from './Modal.vue'
import Pager from './Pager.vue'
import './studio.css'

defineProps<{ profile: BlogProfile }>()
const emit = defineEmits<{ profile: [profile: BlogProfile] }>()
const shell = ref<HTMLElement>()
const route = ref(location.hash)
const editorKey = ref(0)
const editId = computed(() => Number(/^#edit\/(\d+)$/.exec(route.value)?.[1]) || undefined)
const inEditor = computed(() => route.value === '#new' || !!editId.value)
const inList = computed(() => !inEditor.value && route.value !== '#settings')
const query = ref('')
const status = ref<BlogPost['status'] | ''>('')
const searchUrl = () =>
  '/blog/admin/posts?q=' + encodeURIComponent(query.value.trim()) + '&status=' + status.value
const { items, page, size, total, loading, error, load } = useList<PostRow>(searchUrl)
let timer: number | undefined

function search(next = 1) {
  window.clearTimeout(timer)
  load(next)
}
watch(
  query,
  () => {
    window.clearTimeout(timer)
    timer = window.setTimeout(() => search(), 280)
  },
  { flush: 'sync' },
)
function setStatus(value: BlogPost['status'] | '') {
  status.value = value
  search()
}
function reset() {
  query.value = ''
  status.value = ''
  search()
}
function hasChanges() {
  return !!shell.value?.querySelector('[data-unsaved="blog"]')
}
function leavePage(event: BeforeUnloadEvent) {
  if (!hasChanges()) return
  event.preventDefault()
  event.returnValue = true
}
function changeRoute() {
  if (location.hash === route.value) return
  if (hasChanges() && !window.confirm('修改尚未保存，确定放弃并离开吗？')) {
    history.replaceState(null, '', location.pathname + location.search + route.value)
    return
  }
  operation.value = undefined
  route.value = location.hash
  editorKey.value++
  window.scrollTo(0, 0)
  if (inList.value) search(page.value)
}
function back() {
  location.hash = ''
}
function saved(post: BlogPost) {
  if (route.value !== '#new') return
  route.value = '#edit/' + post.id
  history.replaceState(null, '', location.pathname + location.search + route.value)
  page.value = 1
}
onMounted(() => {
  window.addEventListener('hashchange', changeRoute)
  window.addEventListener('beforeunload', leavePage)
  if (inList.value) search()
})
onUnmounted(() => {
  window.clearTimeout(timer)
  window.removeEventListener('hashchange', changeRoute)
  window.removeEventListener('beforeunload', leavePage)
})

const operations = {
  delete: { title: '删除草稿', text: '这篇草稿将被永久删除，删除后无法恢复。', confirm: '确认删除' },
  publish: {
    title: '发布文章',
    text: '最新保存的内容将公开，所有访问博客的人都能阅读。',
    confirm: '确认发布',
  },
  withdraw: {
    title: '撤回文章',
    text: '公开链接将失效，文章最新的编辑内容会保留为草稿。',
    confirm: '确认撤回',
  },
}
type Operation = keyof typeof operations
const operation = ref<{ post: PostRow; action: Operation }>()
const saving = ref(false)
const warning = ref('')

function ask(post: PostRow, action: Operation) {
  warning.value = ''
  operation.value = { post, action }
}

async function confirmAction() {
  if (!operation.value || saving.value) return
  const { post, action } = operation.value
  saving.value = true
  warning.value = ''
  const path = '/blog/admin/posts/' + post.id
  try {
    if (action === 'delete') {
      await api(path + '?version=' + post.version, 'DELETE')
    } else if (action === 'withdraw') {
      await api(path + '/withdraw?version=' + post.version, 'POST')
    } else {
      const current = await api<BlogPost>(path)
      if (current.version !== post.version) throw new Error('文章已有更新，请刷新后检查最新内容。')
      await api(path + '?publish=true', 'PUT', toForm(current))
    }
    operation.value = undefined
    toast(action === 'delete' ? '草稿已删除' : action === 'withdraw' ? '文章已撤回至草稿' : '文章已发布')
    search(page.value)
  } catch (e) {
    warning.value = message(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div ref="shell" class="studio">
    <StudioEditor v-if="inEditor" :key="editorKey" :id="editId" @back="back" @saved="saved" />
    <StudioSettings
      v-else-if="route === '#settings'"
      :profile="profile"
      @back="back"
      @saved="emit('profile', $event)"
    />
    <template v-else>
      <header class="studio-head">
        <h1>内容工作室</h1>
        <div class="studio-actions">
          <a class="studio-btn" href="#settings">
            <Settings2 :size="16" />
            站点设置
          </a>
          <a class="studio-btn primary" href="#new">
            <Plus :size="18" />
            写文章
          </a>
        </div>
      </header>
      <section class="studio-card studio-library" aria-label="文章管理">
        <div class="studio-filters">
          <div role="group" aria-label="按文章状态筛选" class="studio-tabs">
            <button
              :aria-pressed="!status"
              @click="setStatus('')"
            >
              全部文章
            </button>
            <button
              v-for="(name, key) in states"
              :key="key"
              :aria-pressed="status === key"
              @click="setStatus(key)"
            >
              {{ name }}
            </button>
          </div>
          <form role="search" class="studio-search" @submit.prevent="search()">
            <Search :size="16" />
            <input
              v-model="query"
              type="search"
              placeholder="搜索文章"
              maxlength="100"
              aria-label="搜索文章"
            />
          </form>
        </div>
        <div v-if="error" class="empty" role="alert">
          {{ error }}
          <button class="link" @click="search(page)">重试</button>
        </div>
        <div v-else-if="loading && !items.length" class="empty" role="status">正在读取文章…</div>
        <div v-else-if="!items.length" class="empty">
          <NotebookPen :size="32" />
          <p>{{ query || status ? '没有符合条件的文章' : '还没有文章，写下第一篇吧。' }}</p>
          <button v-if="query || status" class="studio-btn" @click="reset">清空筛选</button>
          <a v-else href="#new" class="studio-btn primary">写文章</a>
        </div>
        <div v-else class="studio-rows" :aria-busy="loading">
          <div class="studio-row studio-columns">
            <span>文章</span>
            <span>分类</span>
            <span>状态</span>
            <span>最近编辑</span>
            <span>操作</span>
          </div>
          <article class="studio-row" v-for="row in items" :key="row.id">
            <a class="studio-name" :href="'#edit/' + row.id">
              <img :src="coverUrl(row.cover)" loading="lazy" alt="" />
              <span>
                <strong>
                  <Pin v-if="row.pinned" :size="14" aria-label="置顶" />
                  {{ row.title }}
                </strong>
                <small v-if="row.tags?.length">{{ row.tags.map((tag) => '#' + tag).join('　') }}</small>
              </span>
            </a>
            <span class="studio-category" :title="row.category">{{ row.category }}</span>
            <span class="studio-state" :class="row.status">{{ states[row.status] }}</span>
            <time :datetime="row.updatedAt">{{ localTime(row.updatedAt) }}</time>
            <div class="studio-row-actions">
              <a
                v-if="row.status !== 'DRAFT'"
                class="studio-external"
                :href="'/blog/post/' + row.id"
                target="_blank"
                rel="noopener"
                aria-label="查看公开版本"
                title="查看公开版本"
              >
                <ArrowUpRight :size="16" />
              </a>
              <a :href="'#edit/' + row.id">
                <FilePenLine :size="15" />
                编辑
              </a>
              <button v-if="row.status !== 'PUBLISHED'" @click="ask(row, 'publish')">
                {{ row.status === 'CHANGED' ? '发布更新' : '发布' }}
              </button>
              <button v-if="row.status !== 'DRAFT'" class="studio-quiet" @click="ask(row, 'withdraw')">
                撤回
              </button>
              <button
                v-else
                class="studio-delete"
                aria-label="删除草稿"
                title="删除草稿"
                @click="ask(row, 'delete')"
              >
                <Trash2 :size="15" />
              </button>
            </div>
          </article>
        </div>
        <Pager v-if="!error && total" :page="page" :size="size" :total="total" @change="search" />
      </section>
    </template>
    <Modal
      v-if="operation"
      :title="operations[operation.action].title"
      :width="430"
      @close="!saving && (operation = undefined)"
    >
      <div class="studio-confirm">
        <strong>{{ operation.post.title }}</strong>
        <p>{{ operations[operation.action].text }}</p>
        <p v-if="warning" role="alert">{{ warning }}</p>
      </div>
      <template #footer>
        <button class="studio-btn" :disabled="saving" @click="operation = undefined">取消</button>
        <button
          class="studio-btn"
          :class="operation.action === 'publish' ? 'primary' : 'danger'"
          :disabled="saving"
          @click="confirmAction"
        >
          {{ saving ? '处理中…' : operations[operation.action].confirm }}
        </button>
      </template>
    </Modal>
  </div>
</template>
