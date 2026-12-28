<script setup lang="ts">
import { computed, ref } from 'vue'
import { Download, FileSpreadsheet, Upload } from '@lucide/vue'
import Modal from './Modal.vue'
import { api, toast } from './api'
import { canManage, message, type Group, type StudentFields } from './StudentData'
import { downloadRoster, parseRoster } from './StudentCsv'

const props = defineProps<{ groups: Group[] }>()
const emit = defineEmits<{ close: []; done: [] }>()
const saving = ref(false)
const reading = ref(false)
const rows = ref<StudentFields[]>([])
const issues = ref<string[]>([])
const error = ref('')
const filename = ref('')
const classes = computed(() => new Map(props.groups.map((group) => [group.id, group.name])))

async function chooseFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  filename.value = file.name
  input.value = ''
  rows.value = []
  issues.value = []
  error.value = ''
  reading.value = true
  try {
    if (!/\.csv$/i.test(file.name)) throw new Error('请选择 .csv 格式文件。')
    if (file.size > 1024 * 1024) throw new Error('文件超过 1 MB，请拆分后上传。')
    const parsed = parseRoster(await file.text(), props.groups)
    rows.value = parsed.items
    issues.value = parsed.issues
  } catch (e) {
    error.value = message(e)
  } finally {
    reading.value = false
  }
}

async function submit() {
  if (!canManage.value || saving.value || reading.value || !rows.value.length || issues.value.length) return
  saving.value = true
  error.value = ''
  try {
    await api('/students/import', 'POST', { items: rows.value })
    toast('已导入 ' + rows.value.length + ' 名学生')
    emit('done')
  } catch (e) {
    error.value = message(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <Modal title="批量导入学生" :width="610" @close="!saving && emit('close')">
    <div class="import-body">
      <div class="template">
        <strong>按模板填写学生信息</strong>
        <button class="btn small" @click="downloadRoster()">
          <Download :size="15" />
          下载模板
        </button>
      </div>
      <p class="muted">
        使用已有班级全名，学籍状态填写在读、休学、毕业或退学。电话和邮箱可留空。请将学号列设为文本，以保留前导零。
      </p>
      <label class="upload">
        <FileSpreadsheet :size="30" />
        <strong>{{ reading ? '正在校验…' : filename || '选择 CSV 文件' }}</strong>
        <small>{{ filename ? '点击重新选择 · ' : '' }}UTF-8 编码，每次最多 500 人，文件不超过 1 MB</small>
        <input
          type="file"
          aria-label="选择学生 CSV 文件"
          accept=".csv,text/csv"
          :disabled="saving || reading"
          @change="chooseFile"
        />
      </label>
      <p v-if="error" role="alert" class="error">{{ error }}</p>
      <div v-if="issues.length" role="alert" class="error">
        <strong>有 {{ issues.length }} 条记录需要修正，尚未导入</strong>
        <p v-for="issue in issues.slice(0, 6)" :key="issue">{{ issue }}</p>
        <p v-if="issues.length > 6">仅显示前 6 条问题</p>
      </div>
      <template v-else-if="rows.length">
        <strong>预览 {{ Math.min(5, rows.length) }} 条，共 {{ rows.length }} 条</strong>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>学号</th>
                <th>姓名</th>
                <th>班级</th>
                <th>状态</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in rows.slice(0, 5)" :key="row.studentNo">
                <td>{{ row.studentNo }}</td>
                <td>{{ row.name }}</td>
                <td>{{ classes.get(row.classId) }}</td>
                <td>{{ row.status }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>
      <small class="muted">只新增学生。遇到重复学号或数据错误，整批取消，不会覆盖已有档案。</small>
    </div>
    <template #footer>
      <button class="btn" :disabled="saving" @click="emit('close')">取消</button>
      <button
        class="btn primary"
        :disabled="saving || reading || !rows.length || !!issues.length"
        @click="submit"
      >
        <Upload :size="16" />
        {{ saving ? '正在导入…' : '确认导入' }}
      </button>
    </template>
  </Modal>
</template>

<style scoped>
.import-body {
  display: grid;
  gap: 14px;
  font-size: 14px;
  line-height: 1.7;
  grid-template-columns: minmax(0, 1fr);
}
.template {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.upload {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 24px 16px;
  background: #f5f9ff;
  border: 1px dashed #98b8ea;
  border-radius: 12px;
  color: var(--primary);
  text-align: center;
  overflow-wrap: anywhere;
}
.upload:focus-within {
  outline: 2px solid var(--primary);
}
.upload input {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  opacity: 0;
  cursor: pointer;
}
.upload small {
  color: var(--muted);
}
.error {
  color: #b52836;
  background: #fff4f3;
  padding: 12px;
  border-radius: 8px;
}
.import-body p {
  margin: 0;
}
</style>
