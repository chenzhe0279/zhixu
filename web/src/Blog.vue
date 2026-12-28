<script setup lang="ts">
import { computed, defineAsyncComponent, onMounted, ref, watch, nextTick } from 'vue'
import {
  ArrowLeft,
  ArrowRight,
  BookOpenText,
  Feather,
  Grid2x2,
  LogOut,
  Moon,
  Pin,
  Search,
  Sun,
  X,
} from '@lucide/vue'
import { api, user, signOut, toast, notice } from './api'
import {
  coverUrl,
  postUrl,
  listing,
  dateText,
  type BlogProfile,
  type BlogPage,
  type BlogPost,
  type Catalog,
  type Session,
} from './blog'
import SignInBox from './SignInBox.vue'
import Prose from './Prose.vue'
import './blog.css'

const Studio = defineAsyncComponent(() => import('./Studio.vue'))
const path = location.pathname.replace(/\/$/, '')
const studio = path === '/blog/studio'
const archive = path === '/blog/archive'
const about = path === '/blog/about'
const id = path.match(/^\/blog\/post\/(\d+)$/)?.[1]
const query = new URLSearchParams(location.search)
const q = ref(query.get('q') || '')
const tag = query.get('tag') || ''
const category = query.get('category') || ''
const page = Number(query.get('page') || 1)
const filter = { q: q.value, tag, category }
const filtered = !!(tag || category || q.value)
const profile = ref<BlogProfile>()
const catalog = ref<Catalog>()
const posts = ref<BlogPage>()
const post = ref<BlogPost>()
const owner = ref(false)
const studioMounted = ref(false)
const ready = ref(false)
const failure = ref('')
const outline = ref<{ id: string; text: string }[]>([])
const dark = ref(localStorage.getItem('zx-theme') === 'night')

const featured = computed(() => (!filtered && page === 1 ? posts.value?.items[0] : undefined))
const remaining = computed(() => posts.value?.items.slice(featured.value ? 1 : 0) || [])
const years = computed(() =>
  Array.from(new Set(posts.value?.items.map((item) => item.publishedAt?.slice(0, 4)))),
)
const pages = computed(() => (posts.value ? Math.ceil(posts.value.total / posts.value.size) : 0))
const readingTime = computed(() => Math.max(1, Math.ceil((post.value?.content.length || 0) / 380)))
const title = computed(() => profile.value?.title || '个人博客')

function changeTheme() {
  dark.value = !dark.value
  localStorage.setItem('zx-theme', dark.value ? 'night' : 'day')
}
function search() {
  location.assign(listing({ q: q.value.trim() }))
}
function pageLink(value: number) {
  return archive ? '/blog/archive?page=' + value : listing({ ...filter, page: String(value) })
}
async function session() {
  const result = await api<Session>('/session')
  user.value = result.user
  owner.value = result.owner
  if (owner.value) studioMounted.value = true
}
async function logout() {
  if (document.querySelector('[data-unsaved="blog"]') && !confirm('有未保存的修改，确定退出吗？')) return
  try {
    await signOut()
    location.replace('/blog')
  } catch (err) {
    toast((err as Error).message, 'error')
  }
}
async function load() {
  try {
    const [data] = await Promise.all([api<BlogProfile>('/blog/profile'), session()])
    profile.value = data
    if (id) {
      post.value = await api<BlogPost>('/blog/posts/' + id)
    } else if (!studio && !about) {
      const params = new URLSearchParams({ page: String(page), size: archive ? '50' : '10' })
      if (archive) params.set('archive', 'true')
      else for (const [key, value] of Object.entries(filter)) if (value) params.set(key, value)
      const [result, facets] = await Promise.all([
        api<BlogPage>('/blog/posts?' + params),
        api<Catalog>('/blog/catalog'),
      ])
      posts.value = result
      catalog.value = facets
    }
  } catch (err) {
    failure.value = (err as Error).message
  } finally {
    ready.value = true
  }
}
watch(
  () => user.value,
  (value) => {
    if (!value) owner.value = false
  },
)
watch([post, profile], () => {
  document.title =
    (post.value?.title || (studio ? '内容工作室' : archive ? '归档' : about ? '关于' : '文章')) +
    ' · ' +
    title.value
})
watch(outline, async () => {
  await nextTick()
  if (/^#section-\d+$/.test(location.hash)) document.getElementById(location.hash.slice(1))?.scrollIntoView()
})
onMounted(load)
</script>

<template>
  <div class="blog" :class="{ night: dark && !studio }">
    <header class="blog-header">
      <div class="blog-nav">
        <a class="blog-logo" href="/blog">
          <BookOpenText :size="28" />
          {{ title }}
        </a>
        <nav aria-label="博客导航">
          <a href="/blog" :aria-current="!archive && !about && !studio ? 'page' : undefined">文章</a>
          <a href="/blog/archive" :aria-current="archive ? 'page' : undefined">归档</a>
          <a href="/blog/about" :aria-current="about ? 'page' : undefined">关于</a>
        </nav>
        <div class="blog-actions">
          <button
            v-if="!studio"
            class="icon-btn"
            :title="dark ? '浅色模式' : '夜间模式'"
            :aria-label="dark ? '浅色模式' : '夜间模式'"
            @click="changeTheme"
          >
            <component :is="dark ? Sun : Moon" :size="19" />
          </button>
          <a v-if="!studio" class="write-link" href="/blog/studio">
            <Feather :size="16" />
            {{ owner ? '工作室' : '写作' }}
          </a>
          <button v-else-if="user" class="icon-btn" aria-label="退出登录" title="退出登录" @click="logout">
            <LogOut :size="18" />
          </button>
          <a class="home-link" href="/" title="应用中心">
            <Grid2x2 :size="16" />
            <span>应用中心</span>
          </a>
        </div>
      </div>
    </header>
    <div v-if="!ready" class="empty" role="status">正在载入…</div>
    <div v-else-if="failure" class="empty" role="alert">
      <p>{{ failure }}</p>
      <a href="/blog" class="link">返回文章列表</a>
    </div>
    <template v-else-if="profile">
      <template v-if="studio">
        <div v-if="!owner" class="author-login">
          <h1>{{ user ? '当前账号没有写作权限' : '站长登录' }}</h1>
          <p v-if="user">请使用站长账号进入内容工作室。</p>
          <button v-if="user" class="btn" @click="logout">退出当前账号</button>
          <SignInBox v-else @signed="session" />
        </div>
        <Studio v-if="owner || studioMounted" v-show="owner" :profile="profile" @profile="profile = $event" />
      </template>
      <main v-else-if="post" class="reader">
        <a href="/blog" class="back">
          <ArrowLeft :size="16" />
          全部文章
        </a>
        <article>
          <header class="post-head">
            <a class="category" :href="listing({ category: post.category })">{{ post.category }}</a>
            <h1>{{ post.title }}</h1>
            <div class="byline">
              <a href="/blog/about">{{ profile.author }}</a>
              <time>{{ dateText(post.publishedAt) }}</time>
              <span>约 {{ readingTime }} 分钟阅读</span>
            </div>
          </header>
          <img :src="coverUrl(post.cover)" alt="" class="article-cover" />
          <div class="paper">
            <aside v-if="outline.length" class="outline" aria-label="文章目录">
              <strong>目录</strong>
              <a v-for="h in outline" :key="h.id" :href="'#' + h.id">{{ h.text }}</a>
            </aside>
            <Prose :source="post.content" @outline="outline = $event" />
          </div>
          <div class="article-end">
            <a v-for="t in post.tags" :key="t" :href="listing({ tag: t })"># {{ t }}</a>
            <a href="/blog/archive">
              查看归档
              <ArrowRight :size="15" />
            </a>
          </div>
        </article>
      </main>
      <main v-else-if="about" class="about">
        <img src="/covers/forest.svg" alt="" class="article-cover" />
        <h1>{{ profile.author }}</h1>
        <p>{{ profile.bio }}</p>
        <Prose v-if="profile.about" :source="profile.about" />
      </main>
      <main v-else-if="archive && posts" class="archive-page">
        <h1>
          文章归档
          <small>{{ posts.total }} 篇</small>
        </h1>
        <section v-for="year of years" :key="year">
          <h2>{{ year }}</h2>
          <a
            v-for="item of posts.items.filter((p) => p.publishedAt?.startsWith(year || ''))"
            :key="item.id"
            :href="postUrl(item.id)"
          >
            <time>{{ dateText(item.publishedAt).slice(5) }}</time>
            <strong>{{ item.title }}</strong>
            <span>{{ item.category }}</span>
          </a>
        </section>
      </main>
      <main v-else-if="posts && catalog" class="feed">
        <div class="filter-bar">
          <nav aria-label="文章分类">
            <a :aria-current="!category ? 'page' : undefined" href="/blog">全部</a>
            <a
              v-for="item in catalog.categories"
              :key="item.name"
              :aria-current="category === item.name ? 'page' : undefined"
              :href="listing({ category: item.name })"
            >
              {{ item.name }}
            </a>
          </nav>
          <form role="search" @submit.prevent="search">
            <button aria-label="搜索文章" type="submit"><Search :size="17" /></button>
            <input v-model="q" type="search" maxlength="100" placeholder="搜索文章" aria-label="搜索文章" />
          </form>
        </div>
        <div v-if="filtered" class="results">
          <h1>{{ [category, tag ? '# ' + tag : '', filter.q].filter(Boolean).join(' · ') }}</h1>
          <span>{{ posts.total }} 篇</span>
          <a href="/blog">
            <X :size="15" />
            清除筛选
          </a>
        </div>
        <article v-if="featured" class="featured">
          <a class="feature-cover" :href="postUrl(featured.id)" :aria-label="featured.title">
            <img :src="coverUrl(featured.cover)" alt="" />
          </a>
          <div class="feature-text">
            <div class="metadata">
              <a :href="listing({ category: featured.category })" class="category">{{ featured.category }}</a>
              <time>{{ dateText(featured.publishedAt) }}</time>
              <Pin v-if="featured.pinned" :size="14" aria-label="置顶" />
            </div>
            <h1>
              <a :href="postUrl(featured.id)">{{ featured.title }}</a>
            </h1>
            <p>{{ featured.summary }}</p>
            <a :href="postUrl(featured.id)" class="open-story">
              阅读全文
              <ArrowRight :size="17" />
            </a>
          </div>
        </article>
        <section v-if="remaining.length" class="stories">
          <article v-for="item of remaining" :key="item.id">
            <a :href="postUrl(item.id)" :aria-label="item.title" class="story-cover">
              <img :src="coverUrl(item.cover)" alt="" loading="lazy" />
            </a>
            <div class="metadata">
              <a :href="listing({ category: item.category })" class="category">{{ item.category }}</a>
              <time>{{ dateText(item.publishedAt) }}</time>
              <Pin v-if="item.pinned" :size="14" aria-label="置顶" />
            </div>
            <h2>
              <a :href="postUrl(item.id)">{{ item.title }}</a>
            </h2>
            <p>{{ item.summary }}</p>
            <div class="story-tags">
              <a v-for="t in item.tags" :key="t" :href="listing({ tag: t })"># {{ t }}</a>
            </div>
          </article>
        </section>
        <div class="empty" v-if="!posts.items.length">
          {{ filtered ? '没有找到相关文章' : '这里还没有文章' }}
        </div>
      </main>
      <nav v-if="posts && (pages > 1 || page > 1)" class="blog-pages" aria-label="文章分页">
        <a v-if="page > 1" :href="pageLink(page - 1)">上一页</a>
        <span>{{ page }} / {{ pages }}</span>
        <a v-if="page < pages" :href="pageLink(page + 1)">下一页</a>
      </nav>
      <footer v-if="!studio" class="blog-foot">
        <a href="/blog/about">{{ profile.author }}</a>
        <span>{{ profile.bio }}</span>
      </footer>
    </template>
    <div v-if="notice" role="status" class="blog-toast" :class="notice.type">{{ notice.message }}</div>
  </div>
</template>
