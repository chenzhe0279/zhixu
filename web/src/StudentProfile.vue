<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Pencil } from '@lucide/vue'
import Modal from './Modal.vue'
import { api } from './api'
import { formatTerm } from './CourseModel'
import { allPages, canManage, message, statusColors, type Enrollment, type Student } from './StudentData'

const props = defineProps<{ id: number }>()
const emit = defineEmits<{ close: []; edit: [student: Student] }>()
const student = ref<Student>()
const courses = ref<Enrollment[]>([])
const loading = ref(true)
const error = ref('')
const stats = computed(() => {
  let weight = 0
  let points = 0
  let earned = 0
  let pending = 0
  for (const row of courses.value) {
    if (row.score == null) {
      pending++
      continue
    }
    weight += row.credits
    points += row.score * row.credits
    if (row.score >= 60) earned += row.credits
  }
  return { earned: Number(earned.toFixed(1)), average: weight ? (points / weight).toFixed(1) : '—', pending }
})

async function load() {
  error.value = ''
  loading.value = true
  try {
    const [detail, roster] = await Promise.all([
      api<Student>('/students/' + props.id),
      allPages<Enrollment>('/enrollments?studentId=' + props.id),
    ])
    student.value = detail
    courses.value = roster
  } catch (e) {
    error.value = message(e)
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<template>
  <Modal title="学生档案" :width="690" @close="emit('close')">
    <div v-if="loading" class="empty" role="status">正在加载档案…</div>
    <div v-else-if="error" class="empty" role="alert">
      {{ error }}
      <button class="link" @click="load">重试</button>
    </div>
    <div v-else-if="student" class="profile">
      <div class="identity">
        <span class="initial">{{ student.name.slice(0, 1) }}</span>
        <div>
          <div class="identity-name">
            <strong>{{ student.name }}</strong>
            <span class="badge" :class="statusColors[student.status]">{{ student.status }}</span>
          </div>
          <span class="muted">{{ student.studentNo }} · {{ student.gender }}</span>
        </div>
      </div>
      <dl>
        <div>
          <dt>班级</dt>
          <dd>{{ student.className }}</dd>
        </div>
        <div>
          <dt>年级与专业</dt>
          <dd>{{ student.grade }} 级 · {{ student.major }}</dd>
        </div>
        <div v-if="canManage">
          <dt>联系电话</dt>
          <dd>{{ student.phone || '未填写' }}</dd>
        </div>
        <div v-if="canManage">
          <dt>电子邮箱</dt>
          <dd>{{ student.email || '未填写' }}</dd>
        </div>
      </dl>
      <div class="stats">
        <div>
          <span>选课数</span>
          <strong>{{ courses.length }}</strong>
        </div>
        <div>
          <span>已获学分</span>
          <strong>{{ stats.earned }}</strong>
        </div>
        <div>
          <span>加权均分</span>
          <strong>{{ stats.average }}</strong>
        </div>
        <div>
          <span>待评分</span>
          <strong>{{ stats.pending }}</strong>
        </div>
      </div>
      <strong>选课与成绩</strong>
      <div v-if="!courses.length" class="empty">还没有选课记录</div>
      <template v-else>
        <div class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>课程</th>
                <th>学期</th>
                <th>学分</th>
                <th>成绩</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="c in courses" :key="c.id">
                <td>{{ c.courseName }}</td>
                <td>{{ formatTerm(c.term) }}</td>
                <td>{{ c.credits }}</td>
                <td>
                  <span class="badge" :class="c.score == null ? 'gray' : c.score >= 60 ? 'green' : 'red'">
                    {{ c.score ?? '待评分' }}
                  </span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <small class="muted">均分按已评分课程的学分加权计算，成绩达到 60 分计入已获学分。</small>
      </template>
    </div>
    <template #footer>
      <button class="btn" @click="emit('close')">关闭</button>
      <button v-if="student && canManage" class="btn primary" @click="emit('edit', student)">
        <Pencil :size="16" />
        编辑档案
      </button>
    </template>
  </Modal>
</template>

<style scoped>
.profile {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
  overflow-wrap: anywhere;
  font-size: 14px;
}
.identity,
.identity-name {
  display: flex;
  align-items: center;
  gap: 14px;
}
.identity-name {
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 4px;
  font-size: 18px;
}
.initial {
  width: 55px;
  height: 55px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  background: #e7efff;
  color: #315dce;
  font-weight: 600;
  font-size: 23px;
  border-radius: 50%;
}
.profile dl {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin: 0;
}
.profile dt,
.stats span {
  color: var(--muted);
  font-size: 13px;
}
.profile dd {
  margin: 5px 0 0;
}
.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  padding: 14px 0;
  background: #f3f7fd;
  border-radius: 12px;
  text-align: center;
  margin: 4px 0 6px;
}
.stats strong {
  display: block;
  font-size: 21px;
  margin-top: 4px;
}
.stats div + div {
  border-left: 1px solid var(--line);
}
.profile th,
.profile td {
  padding: 11px 12px;
  white-space: nowrap;
}
.profile .table-wrap {
  max-height: 280px;
}
.profile th {
  position: sticky;
  top: 0;
  background: #f7f9fc;
  z-index: 1;
}
@media (max-width: 450px) {
  .stats {
    grid-template-columns: repeat(2, 1fr);
    gap: 12px 0;
  }
  .stats div:nth-child(3) {
    border-left: 0;
  }
  .profile dl {
    grid-template-columns: 1fr;
    gap: 10px;
  }
}
</style>
