<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowLeft, Save } from '@lucide/vue'
import { api, toast } from './api'
import type { BlogProfile } from './blog'
import { message } from './PagedList'
import { useSaveShortcut } from './StudioModel'
import StudioMarkdown from './StudioMarkdown.vue'

const props = defineProps<{ profile: BlogProfile }>()
const emit = defineEmits<{ back: []; saved: [profile: BlogProfile] }>()
const fields = ref({ ...props.profile })
const snapshot = ref(JSON.stringify(fields.value))
const dirty = computed(() => JSON.stringify(fields.value) !== snapshot.value)
const saving = ref(false)
const error = ref('')
async function save() {
  if (saving.value || !dirty.value) return
  if (!fields.value.title.trim() || !fields.value.author.trim()) {
    error.value = '请填写博客名称和作者名。'
    return
  }
  saving.value = true
  error.value = ''
  try {
    const next = await api<BlogProfile>('/blog/admin/profile', 'PUT', {
      ...fields.value,
      title: fields.value.title.trim(),
      author: fields.value.author.trim(),
      bio: fields.value.bio.trim(),
    })
    fields.value = { ...next }
    snapshot.value = JSON.stringify(next)
    emit('saved', next)
    toast('站点设置已更新')
  } catch (e) {
    error.value = message(e)
  } finally {
    saving.value = false
  }
}
useSaveShortcut(save)
</script>
<template>
  <form class="studio-settings" :data-unsaved="dirty || saving ? 'blog' : undefined" @submit.prevent="save">
    <div class="studio-head">
      <div class="studio-back">
        <button type="button" :disabled="saving" @click="emit('back')">
          <ArrowLeft :size="17" />
          文章管理
        </button>
        <span>站点设置</span>
      </div>
      <button class="studio-btn primary" type="submit" :disabled="!dirty || saving">
        <Save :size="15" />
        {{ saving ? '保存中…' : '保存设置' }}
      </button>
    </div>
    <p v-if="error" role="alert" class="studio-error">{{ error }}</p>
    <div class="studio-compose">
      <div class="studio-card studio-sidebar">
        <h2>基本信息</h2>
        <label class="studio-field">
          <span>博客名称</span>
          <input v-model="fields.title" maxlength="30" required :disabled="saving" />
        </label>
        <label class="studio-field">
          <span>作者名</span>
          <input v-model="fields.author" maxlength="30" required :disabled="saving" />
        </label>
        <label class="studio-field">
          <span>
            个人简介
            <small>{{ fields.bio.length }} / 100</small>
          </span>
          <textarea
            v-model="fields.bio"
            maxlength="100"
            :disabled="saving"
            placeholder="用一两句话介绍自己…"
          />
        </label>
        <p class="studio-note">这些信息会展示在公开博客中。请勿填写敏感的个人信息。</p>
      </div>
      <div class="studio-card studio-paper">
        <h2>关于我</h2>
        <StudioMarkdown v-model="fields.about" label="关于我" :limit="8000" :disabled="saving" compact />
      </div>
    </div>
  </form>
</template>
