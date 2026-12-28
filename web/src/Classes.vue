<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ArrowUpRight, BookOpen, Pencil, Plus, Search, Trash2 } from '@lucide/vue'
import { api, go, toast } from './api'
import { canManage, type Group } from './StudentData'
import { message, useKeywordList } from './PagedList'
import Modal from './Modal.vue'
import Pager from './Pager.vue'

const props = defineProps<{ params: Record<string, string> }>()
const { q, items, total, page, size, search, loading, error } = useKeywordList<Group>(
  '/classes',
  props.params.q,
)
const dialog = ref<'form' | 'remove' | null>(null)
const selected = ref<Group>()
const form = reactive({ name: '', major: '', grade: new Date().getFullYear(), advisor: '' })
const saving = ref(false)
const formError = ref('')

onMounted(() => {
  if (props.params.action === 'new' && canManage.value) open('form')
  search()
})

function open(kind: 'form' | 'remove', group?: Group) {
  selected.value = group
  form.name = group?.name || ''
  form.major = group?.major || ''
  form.grade = group?.grade ?? new Date().getFullYear()
  form.advisor = group?.advisor || ''
  formError.value = ''
  dialog.value = kind
}

async function save() {
  if (!canManage.value || saving.value) return
  const removing = dialog.value === 'remove'
  const group = selected.value
  saving.value = true
  formError.value = ''
  try {
    if (removing) {
      if (!group) return
      await api('/classes/' + group.id + '?version=' + group.version, 'DELETE')
    } else {
      if (!form.name || !form.major || !form.advisor) throw new Error('班级名称、专业和辅导员不能为空。')
      if (group) await api('/classes/' + group.id, 'PUT', { ...form, version: group.version })
      else await api('/classes', 'POST', { ...form })
    }
    toast(removing ? '已删除班级' : group ? '已保存班级信息' : '已新增班级')
    dialog.value = null
    if (!group) q.value = form.name
    await search(group ? page.value : 1)
  } catch (e) {
    formError.value = message(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="page class-page">
    <div class="page-head">
      <div>
        <h1>班级管理</h1>
        <p>维护年级、专业与辅导员信息，查看各班学生名册</p>
      </div>
      <div v-if="canManage" class="actions">
        <button class="btn primary" @click="open('form')">
          <Plus :size="17" />
          新增班级
        </button>
      </div>
    </div>
    <section class="panel">
      <div class="toolbar">
        <form class="class-search" role="search" @submit.prevent="search()">
          <Search :size="17" />
          <input
            v-model="q"
            maxlength="60"
            type="search"
            aria-label="搜索班级、专业或辅导员"
            placeholder="搜索班级、专业或辅导员"
          />
        </form>
        <button v-if="q" class="link" @click="q = ''">清空</button>
        <span class="muted class-total" aria-live="polite">共 {{ total }} 个班级</span>
      </div>
      <div v-if="error" class="empty" role="alert">
        {{ error }}
        <button class="link" @click="search(page)">重试</button>
      </div>
      <div v-else-if="loading && !items.length" class="empty" role="status">正在加载班级…</div>
      <div v-else-if="!items.length" class="empty">
        {{ q ? '没有匹配的班级' : '暂时没有班级' }}
        <button v-if="q" class="link" @click="q = ''">查看全部</button>
        <button v-else-if="canManage" class="link" @click="open('form')">新增班级</button>
      </div>
      <div v-else class="table-wrap" :aria-busy="loading">
        <table>
          <thead>
            <tr>
              <th>班级名称</th>
              <th>年级</th>
              <th>专业</th>
              <th>辅导员</th>
              <th>学生人数</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="group in items" :key="group.id">
              <td>
                <button class="class-name" @click="go('students', { classId: group.id })">
                  <span><BookOpen :size="17" /></span>
                  {{ group.name }}
                </button>
              </td>
              <td>
                <span class="badge blue">{{ group.grade }} 级</span>
              </td>
              <td class="major">{{ group.major }}</td>
              <td class="advisor">{{ group.advisor }}</td>
              <td class="headcount">{{ group.studentCount }} 人</td>
              <td>
                <div class="actions">
                  <button class="link roster" @click="go('students', { classId: group.id })">
                    查看学生
                    <ArrowUpRight :size="14" />
                  </button>
                  <template v-if="canManage">
                    <button
                      class="icon-btn"
                      :aria-label="'编辑' + group.name"
                      title="编辑班级"
                      @click="open('form', group)"
                    >
                      <Pencil :size="16" />
                    </button>
                    <button
                      class="icon-btn remove"
                      :aria-label="'删除' + group.name"
                      title="删除班级"
                      @click="open('remove', group)"
                    >
                      <Trash2 :size="16" />
                    </button>
                  </template>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <Pager v-if="total > 0 && !error" :total="total" :page="page" :size="size" @change="search" />
    </section>
    <Modal
      v-if="dialog === 'form'"
      :title="selected ? '编辑班级' : '新增班级'"
      @close="!saving && (dialog = null)"
    >
      <form id="class-form" class="form-grid" @submit.prevent="save">
        <div class="field wide">
          <label for="class-name">班级名称</label>
          <input
            id="class-name"
            v-model.trim="form.name"
            required
            maxlength="60"
            placeholder="例如，软件工程 2026 级 1 班"
          />
        </div>
        <div class="field wide">
          <label for="class-major">专业</label>
          <input
            id="class-major"
            v-model.trim="form.major"
            required
            maxlength="60"
            placeholder="请输入专业全称"
          />
        </div>
        <div class="field">
          <label for="class-grade">年级</label>
          <input id="class-grade" v-model.number="form.grade" type="number" required min="1900" max="2199" />
        </div>
        <div class="field">
          <label for="class-advisor">辅导员</label>
          <input
            id="class-advisor"
            v-model.trim="form.advisor"
            required
            maxlength="40"
            placeholder="请输入姓名"
          />
        </div>
        <p v-if="formError" class="wide class-error" role="alert">{{ formError }}</p>
      </form>
      <template #footer>
        <button class="btn" :disabled="saving" @click="dialog = null">取消</button>
        <button form="class-form" class="btn primary" :disabled="saving">
          {{ saving ? '保存中…' : '保存班级' }}
        </button>
      </template>
    </Modal>
    <Modal
      v-if="dialog === 'remove' && selected"
      title="删除班级"
      :width="430"
      @close="!saving && (dialog = null)"
    >
      <div class="class-description">
        <strong>{{ selected.name }}</strong>
        <p v-if="selected.studentCount">
          班内还有 {{ selected.studentCount }} 名学生。请先将学生转至其他班级，再删除此班。
        </p>
        <p v-else>删除后将无法恢复该班级，是否继续？</p>
        <p v-if="formError" class="class-error" role="alert">{{ formError }}</p>
      </div>
      <template #footer>
        <button class="btn" :disabled="saving" @click="dialog = null">取消</button>
        <button
          v-if="selected.studentCount"
          class="btn primary"
          @click="go('students', { classId: selected.id })"
        >
          查看班内学生
        </button>
        <button v-else class="btn danger" :disabled="saving" @click="save">
          {{ saving ? '删除中…' : '确认删除' }}
        </button>
      </template>
    </Modal>
  </div>
</template>

<style scoped>
.class-search {
  position: relative;
  width: min(100%, 320px);
}
.class-search svg {
  position: absolute;
  left: 12px;
  top: 50%;
  transform: translateY(-50%);
  color: var(--muted);
}
.class-search input {
  width: 100%;
  padding-left: 38px;
}
.class-total {
  margin-left: auto;
  font-size: 13px;
}
.class-name,
.roster {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.class-name {
  background: transparent;
  padding: 0;
  border: 0;
  color: var(--text);
  font: inherit;
  font-weight: 600;
  gap: 10px;
  text-align: left;
  max-width: 260px;
  white-space: normal;
  overflow-wrap: anywhere;
}
.class-name span {
  display: grid;
  place-items: center;
  background: #eef4ff;
  border-radius: 9px;
  color: var(--primary);
  width: 34px;
  height: 34px;
  flex-shrink: 0;
}
.class-name:hover {
  color: var(--primary);
}
.class-page td .actions {
  flex-wrap: nowrap;
  gap: 6px;
}
.class-page .remove:hover,
.class-error {
  color: #ba3241;
}
.class-page .table-wrap[aria-busy='true'] {
  opacity: 0.55;
}
.class-description {
  line-height: 1.7;
  overflow-wrap: anywhere;
}
.class-error {
  font-size: 14px;
}
.class-page td.major,
.class-page td.advisor {
  max-width: 240px;
  white-space: normal;
  overflow-wrap: anywhere;
}
@media (max-width: 820px) {
  .class-page table,
  .class-page tbody {
    display: block;
    width: 100%;
    min-width: 0;
  }
  .class-page thead {
    display: none;
  }
  .class-page tbody tr {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    align-items: center;
    gap: 8px;
    padding: 15px;
    border-top: 1px solid var(--line);
  }
  .class-page tbody td {
    border: 0;
    padding: 0;
  }
  .class-page td.major {
    grid-column: 1/-1;
    max-width: none;
    color: var(--muted);
  }
  .class-page td.advisor {
    font-size: 13px;
  }
  .class-page td.advisor:before {
    content: '辅导员 ';
    color: var(--muted);
  }
  .class-page td.headcount {
    text-align: right;
  }
  .class-page td:last-child {
    grid-column: 1/-1;
  }
  .class-page .roster {
    min-height: 34px;
    margin-right: auto;
  }
}
</style>
