<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ArrowLeft, ArrowUpRight, Check, CircleCheck, Image, Pin, Save, Send, X } from '@lucide/vue'
import { api, toast } from './api'
import { covers, coverUrl, type BlogForm, type BlogPost } from './blog'
import { localTime, states, toForm, useSaveShortcut } from './StudioModel'
import { message } from './PagedList'
import Modal from './Modal.vue'
import StudioMarkdown from './StudioMarkdown.vue'

const props = defineProps<{ id?: number }>()
const emit = defineEmits<{ back: []; saved: [post: BlogPost] }>()
const source = ref<BlogPost>()
const form = ref<BlogForm>({
  title: '',
  summary: '',
  content: '',
  category: '随笔',
  tags: [],
  cover: 'ridge',
  pinned: false,
})
const tagText = ref('')
const snapshot = ref(JSON.stringify(form.value))
const dirty = computed(() => !!tagText.value.trim() || JSON.stringify(form.value) !== snapshot.value)
const saving = ref(false)
const loading = ref(!!props.id)
const publishDialog = ref(false)
const error = ref('')
const loadError = ref('')
const tagError = ref('')
const published = computed(() => !!source.value && source.value.status !== 'DRAFT')
const cannotSave = computed(() => saving.value || loading.value || !!loadError.value)
const title = computed(() => (published.value ? '发布更新' : '发布文章'))
let active = true
onUnmounted(() => (active = false))

function apply(post: BlogPost) {
  source.value = post
  form.value = toForm(post)
  snapshot.value = JSON.stringify(form.value)
  tagText.value = ''
}

async function load() {
  if (!props.id) return
  loading.value = true
  loadError.value = ''
  try {
    apply(await api<BlogPost>('/blog/admin/posts/' + props.id))
  } catch (e) {
    loadError.value = message(e)
  } finally {
    loading.value = false
  }
}
onMounted(load)

function commitTags() {
  const added = tagText.value
    .split(/[,，、]/)
    .map((t) => t.trim())
    .filter(Boolean)
  const next = Array.from(new Set(form.value.tags.concat(added)))
  tagError.value =
    next.length > 6
      ? '每篇文章最多 6 个标签。'
      : next.some((t) => t.length > 16)
        ? '单个标签不能超过 16 个字符。'
        : ''
  if (tagError.value) return false
  if (added.length) form.value.tags = next
  tagText.value = ''
  return true
}

function removeTag(index: number) {
  form.value.tags.splice(index, 1)
  tagError.value = ''
}

function commitSeparated() {
  tagError.value = ''
  if (/[,，、]$/.test(tagText.value)) commitTags()
}

function validate(publish: boolean) {
  error.value = ''
  if (!commitTags()) error.value = tagError.value
  else if (!form.value.title.trim()) error.value = '请为文章填写标题。'
  else if (!form.value.category.trim()) error.value = '请填写文章分类。'
  else if (publish && !form.value.content.trim()) error.value = '请填写正文后再发布。'
  return !error.value
}

function askPublish() {
  if (!cannotSave.value && validate(true)) publishDialog.value = true
}

async function save(publish: boolean) {
  if (cannotSave.value || !validate(publish)) return
  if (!publish && !dirty.value && source.value) return
  saving.value = true
  try {
    const id = source.value?.id
    const path = '/blog/admin/posts' + (id ? '/' + id : '') + '?publish=' + publish
    const post = await api<BlogPost>(path, id ? 'PUT' : 'POST', {
      ...form.value,
      title: form.value.title.trim(),
      category: form.value.category.trim(),
      summary: form.value.summary.trim(),
    })
    if (!active) return
    apply(post)
    publishDialog.value = false
    emit('saved', post)
    toast(publish ? '文章已发布' : post.status === 'CHANGED' ? '修改已保存，公开版本保持不变' : '草稿已保存')
  } catch (e) {
    error.value = message(e)
  } finally {
    saving.value = false
  }
}

useSaveShortcut(() => save(false))
</script>
<template>
  <section class="studio-editor" :data-unsaved="dirty || saving ? 'blog' : undefined">
    <header class="studio-head">
      <div class="studio-back">
        <button type="button" :disabled="saving" @click="emit('back')">
          <ArrowLeft :size="17" />
          文章管理
        </button>
        <span v-if="source" class="studio-state" :class="source.status">{{ states[source.status] }}</span>
        <span v-else-if="!loading && !loadError">新文章</span>
      </div>
      <div v-if="!loading && !loadError" class="studio-actions">
        <span class="studio-saved" role="status">
          <template v-if="saving">正在保存…</template>
          <template v-else-if="dirty">尚未保存</template>
          <template v-else-if="source">
            <CircleCheck :size="14" />
            已保存 {{ localTime(source.updatedAt).slice(-5) }}
          </template>
        </span>
        <a
          v-if="source && published"
          class="studio-btn studio-public"
          :href="'/blog/post/' + source.id"
          target="_blank"
          rel="noopener"
        >
          公开版
          <ArrowUpRight :size="15" />
        </a>
        <button
          class="studio-btn"
          :disabled="cannotSave || !dirty"
          title="保存草稿 (Ctrl+S)"
          @click="save(false)"
        >
          <Save :size="15" />
          保存草稿
        </button>
        <button
          class="studio-btn primary"
          :disabled="cannotSave || (source?.status === 'PUBLISHED' && !dirty)"
          @click="askPublish"
        >
          <Send :size="15" />
          {{ title }}
        </button>
      </div>
    </header>
    <div v-if="loading" class="studio-card empty" role="status">正在读取文章…</div>
    <div v-else-if="loadError" class="studio-card empty" role="alert">
      {{ loadError }}
      <button class="link" @click="load">重试</button>
    </div>
    <template v-else>
      <p v-if="error && !publishDialog" class="studio-error" role="alert">{{ error }}</p>
      <div class="studio-compose">
        <div class="studio-card studio-paper">
          <input
            v-model="form.title"
            :disabled="saving"
            aria-label="文章标题"
            class="studio-title"
            type="text"
            required
            maxlength="100"
            placeholder="输入文章标题"
          />
          <StudioMarkdown v-model="form.content" label="文章正文" :limit="60000" :disabled="saving" />
        </div>
        <div class="studio-card studio-sidebar">
          <div class="studio-options-heading">
            <h2>
              <Image :size="16" />
              文章封面
            </h2>
            <span>{{ covers.find((c) => c.id === form.cover)?.name }}</span>
          </div>
          <div class="studio-covers" role="group" aria-label="文章封面">
            <button
              v-for="cover in covers"
              :key="cover.id"
              :aria-label="cover.name"
              :title="cover.name"
              :aria-pressed="cover.id === form.cover"
              :disabled="saving"
              @click="form.cover = cover.id"
            >
              <img :src="coverUrl(cover.id)" alt="" />
              <span v-if="cover.id === form.cover"><Check :size="12" /></span>
            </button>
          </div>
          <label class="studio-field">
            <span>
              摘要
              <small>{{ form.summary.length }} / 240</small>
            </span>
            <textarea
              v-model="form.summary"
              maxlength="240"
              placeholder="用几句话介绍这篇文章"
              :disabled="saving"
            />
          </label>
          <label class="studio-field">
            <span>分类</span>
            <input
              v-model="form.category"
              required
              maxlength="24"
              placeholder="例如，读书笔记"
              :disabled="saving"
            />
          </label>
          <div class="studio-field">
            <label for="studio-tags">
              标签
              <small>{{ form.tags.length }} / 6</small>
            </label>
            <div v-if="form.tags.length" class="studio-tags">
              <button
                v-for="(tag, index) in form.tags"
                :key="tag"
                :aria-label="'移除标签 ' + tag"
                :disabled="saving"
                @click="removeTag(index)"
              >
                {{ tag }}
                <X :size="13" />
              </button>
            </div>
            <input
              id="studio-tags"
              v-model="tagText"
              type="text"
              placeholder="按回车或逗号添加"
              maxlength="120"
              :disabled="saving"
              @input="commitSeparated"
              @keydown.enter.prevent="!$event.isComposing && commitTags()"
              @blur="commitTags"
            />
            <small v-if="tagError" class="studio-inline-error" role="alert">{{ tagError }}</small>
          </div>
          <label class="studio-pinned">
            <Pin :size="15" />
            置顶文章
            <input v-model="form.pinned" type="checkbox" :disabled="saving" />
          </label>
          <p class="studio-note">
            {{
              published ? '草稿仅自己可见，发布更新后才会替换公开版本。' : '按 Ctrl + S 或 ⌘ + S 保存草稿。'
            }}
          </p>
        </div>
      </div>
    </template>
    <Modal v-if="publishDialog" :title="title" :width="440" @close="!saving && (publishDialog = false)">
      <div class="studio-confirm">
        <strong>{{ form.title }}</strong>
        <p>
          {{
            published
              ? '当前修改将替换公开版本，读者可立即查看更新。'
              : '发布后，所有访问博客的人都可以阅读这篇文章。'
          }}
        </p>
        <p v-if="error" role="alert">{{ error }}</p>
      </div>
      <template #footer>
        <button class="studio-btn" :disabled="saving" @click="publishDialog = false">继续编辑</button>
        <button class="studio-btn primary" :disabled="saving" @click="save(true)">
          {{ saving ? '正在发布…' : '确认发布' }}
        </button>
      </template>
    </Modal>
  </section>
</template>
