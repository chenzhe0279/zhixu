<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import Modal from './Modal.vue'
import { api, toast } from './api'
import {
  canManage,
  message,
  numberPattern,
  phonePattern,
  statuses,
  type Group,
  type Student,
} from './StudentData'

const props = defineProps<{ groups: Group[]; student?: Student; activeClass?: number }>()
const emit = defineEmits<{ close: []; done: []; newClass: [] }>()
const initial = props.student
const data = reactive({
  studentNo: initial?.studentNo || '',
  name: initial?.name || '',
  gender: initial?.gender || '',
  classId: initial?.classId || props.activeClass || '',
  status: initial?.status || '在读',
  phone: initial?.phone || '',
  email: initial?.email || '',
})
const selected = computed(() => props.groups.find((g) => g.id === data.classId))
const saving = ref(false)
const error = ref('')

async function submit() {
  if (!canManage.value || saving.value) return
  error.value = ''
  saving.value = true
  try {
    if (!numberPattern.test(data.studentNo))
      throw new Error('学号须为 2 至 24 位字母、数字、下划线或短横线，并以字母或数字开头。')
    if (!data.name) throw new Error('请输入姓名。')
    if (!selected.value) throw new Error('请选择班级。')
    if (data.phone && !phonePattern.test(data.phone))
      throw new Error('联系电话至少需含 5 位数字，允许加号、空格、短横线和圆括号。')
    const payload = { ...data, phone: data.phone || null, email: data.email || null }
    if (initial) await api('/students/' + initial.id, 'PUT', { ...payload, version: initial.version })
    else await api('/students', 'POST', payload)
    toast(initial ? '学生档案已保存' : '已新增学生 ' + data.name)
    emit('done')
  } catch (e) {
    error.value = message(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Modal :title="initial ? '编辑学生档案' : '新增学生'" :width="580" @close="!saving && emit('close')">
    <div v-if="!groups.length" class="empty">需要先建立班级，才能录入学生。</div>
    <form v-else id="student-form" class="form-grid" @submit.prevent="submit">
      <div class="field">
        <label for="student-no">学号</label>
        <input
          id="student-no"
          v-model.trim="data.studentNo"
          required
          minlength="2"
          maxlength="24"
          autocomplete="off"
          placeholder="请输入学号"
        />
      </div>
      <div class="field">
        <label for="student-name">姓名</label>
        <input
          id="student-name"
          v-model.trim="data.name"
          required
          maxlength="40"
          autocomplete="off"
          placeholder="请输入姓名"
        />
      </div>
      <div class="field">
        <label for="student-gender">性别</label>
        <select id="student-gender" v-model="data.gender" required>
          <option value="" disabled>请选择性别</option>
          <option>男</option>
          <option>女</option>
        </select>
      </div>
      <div class="field">
        <label for="student-status">学籍状态</label>
        <select id="student-status" v-model="data.status" required>
          <option v-for="item in statuses" :key="item">{{ item }}</option>
        </select>
      </div>
      <div class="field wide">
        <label for="student-group">所属班级</label>
        <select id="student-group" v-model="data.classId" required>
          <option value="" disabled>请选择班级</option>
          <option v-for="group in groups" :key="group.id" :value="group.id">{{ group.name }}</option>
        </select>
        <small v-if="selected" class="muted">
          {{ selected.grade }} 级 · {{ selected.major }} · 辅导员 {{ selected.advisor }}
        </small>
      </div>
      <div class="field">
        <label for="student-phone">
          联系电话
          <small class="muted">选填</small>
        </label>
        <input
          id="student-phone"
          v-model.trim="data.phone"
          type="tel"
          maxlength="20"
          autocomplete="off"
          placeholder="请输入联系电话"
        />
      </div>
      <div class="field">
        <label for="student-email">
          电子邮箱
          <small class="muted">选填</small>
        </label>
        <input
          id="student-email"
          v-model.trim="data.email"
          type="email"
          maxlength="100"
          autocomplete="off"
          placeholder="请输入电子邮箱"
        />
      </div>
      <p v-if="error" class="wide" role="alert">{{ error }}</p>
    </form>
    <template #footer>
      <button class="btn" :disabled="saving" @click="emit('close')">取消</button>
      <button v-if="!groups.length" class="btn primary" @click="emit('newClass')">新增班级</button>
      <button v-else form="student-form" class="btn primary" :disabled="saving">
        {{ saving ? '保存中…' : '保存档案' }}
      </button>
    </template>
  </Modal>
</template>

<style scoped>
#student-form [role='alert'] {
  color: #ba3241;
  font-size: 14px;
  line-height: 1.55;
}
#student-form .field {
  min-width: 0;
  overflow-wrap: anywhere;
}
#student-form select {
  width: 100%;
  min-width: 0;
}
</style>
