<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { KeyRound, Pencil, Plus, Search, ShieldCheck, UserCheck, UserX } from '@lucide/vue'
import { api, toast, user, roles as labels, type User } from './api'
import { message, useKeywordList } from './PagedList'
import Modal from './Modal.vue'
import Pager from './Pager.vue'

const props = defineProps<{ params: Record<string, string> }>()
const roles = {
  VIEWER: { color: 'gray', description: '查看学生、班级、课程和成绩，无法修改数据。' },
  STAFF: { color: 'green', description: '可办理选课与退选，录入、修改和导出成绩。' },
  ADMIN: { color: 'blue', description: '可管理全部业务数据、导出学生联系方式、维护账号并查看审计日志。' },
}
type Role = User['role']
type Account = User
type Action = 'create' | 'edit' | 'password' | 'state'
const admin = computed(() => user.value?.role === 'ADMIN')
const { q, items, page, size, total, search, error, loading } = useKeywordList<Account>(
  '/accounts',
  props.params.q,
)
const mode = ref<Action>()
const selected = ref<Account>()
const form = reactive({
  username: '',
  displayName: '',
  role: 'VIEWER' as Role,
  password: '',
  repeat: '',
  enabled: true,
})
const saving = ref(false)
const warning = ref('')
const title = computed(() => {
  if (mode.value === 'create') return '新增账号'
  if (mode.value === 'edit') return '编辑账号'
  if (mode.value === 'password') return '重置密码'
  return (form.enabled ? '启用' : '停用') + '账号'
})
const unchanged = computed(
  () =>
    mode.value === 'edit' &&
    form.displayName === selected.value?.displayName &&
    form.role === selected.value?.role,
)

onMounted(() => {
  if (admin.value) search()
})

function open(action: Action, account?: Account) {
  if (!admin.value || account?.id === user.value?.id) return
  selected.value = account
  form.username = account?.username ?? ''
  form.displayName = account?.displayName ?? ''
  form.role = account?.role ?? 'VIEWER'
  form.enabled = action === 'state' ? !account?.enabled : (account?.enabled ?? true)
  form.password = ''
  form.repeat = ''
  warning.value = ''
  mode.value = action
}

function close() {
  mode.value = undefined
  form.password = ''
  form.repeat = ''
}

async function save() {
  const account = selected.value
  const action = mode.value
  if (!action || saving.value || !admin.value || unchanged.value || account?.id === user.value?.id) return
  saving.value = true
  warning.value = ''
  try {
    if (!/^[a-zA-Z][a-zA-Z0-9_]{2,31}$/.test(form.username))
      throw new Error('用户名须为 3 至 32 位字母、数字或下划线，以字母开头。')
    if (!form.displayName) throw new Error('请填写显示姓名。')
    const needsPassword = action === 'password' || action === 'create'
    if (needsPassword) {
      if (
        !form.password.trim() ||
        form.password.length < 12 ||
        new TextEncoder().encode(form.password).length > 72
      ) {
        throw new Error('密码至少 12 个字符，最多 72 字节。')
      }
      if (form.password !== form.repeat) throw new Error('两次输入的密码不一致。')
    }
    const body = {
      username: form.username,
      displayName: form.displayName,
      role: form.role,
      enabled: form.enabled,
      password: needsPassword ? form.password : undefined,
      version: account?.version,
    }
    if (account) await api('/accounts/' + account.id, 'PUT', body)
    else await api('/accounts', 'POST', body)
    toast(
      action === 'state'
        ? form.enabled
          ? '已启用账号'
          : '已停用账号'
        : action === 'password'
          ? '已重置密码，原有会话已失效'
          : action === 'edit'
            ? '已更新账号'
            : '已创建账号 ' + form.username,
    )
    close()
    if (!account) q.value = form.username
    await search(account ? page.value : 1)
  } catch (e) {
    warning.value = message(e)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div v-if="admin" class="page accounts">
    <div class="page-head">
      <div>
        <h1>账号权限</h1>
        <p>分配教务权限，管理登录账号与访问状态</p>
      </div>
      <button class="btn primary" @click="open('create')">
        <Plus :size="17" />
        新增账号
      </button>
    </div>
    <section class="panel">
      <div class="toolbar">
        <form class="account-query" role="search" @submit.prevent="search()">
          <Search :size="17" />
          <input
            v-model="q"
            maxlength="100"
            type="search"
            aria-label="搜索用户名或姓名"
            placeholder="搜索用户名或姓名"
          />
        </form>
        <button v-if="q" class="link" @click="q = ''">清空</button>
        <span class="muted account-total" aria-live="polite">
          {{ loading ? '查询中…' : '共 ' + total + ' 个账号' }}
        </span>
      </div>
      <div v-if="error" class="empty" role="alert">
        {{ error }}
        <button class="link" @click="search()">重试</button>
      </div>
      <div v-else-if="loading && !items.length" class="empty" role="status">正在加载账号…</div>
      <div v-else-if="!items.length" class="empty">
        没有匹配的账号
        <button v-if="q" class="link" @click="q = ''">查看全部</button>
      </div>
      <div v-else class="table-wrap" :aria-busy="loading">
        <table>
          <thead>
            <tr>
              <th>姓名 / 用户名</th>
              <th>角色</th>
              <th>账号状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in items" :key="row.id">
              <td>
                <div class="account-title">
                  <div>
                    <strong>{{ row.displayName }}</strong>
                    <small class="muted">{{ row.username }}</small>
                  </div>
                  <span v-if="row.id === user?.id" class="badge blue">本人</span>
                </div>
              </td>
              <td>
                <span class="badge" :class="roles[row.role].color">{{ labels[row.role] }}</span>
              </td>
              <td>
                <span class="account-state" :class="{ inactive: !row.enabled }">
                  {{ row.enabled ? '已启用' : '已停用' }}
                </span>
              </td>
              <td class="controls">
                <small v-if="row.id === user?.id" class="muted">请从个人菜单修改密码</small>
                <div v-else class="actions">
                  <button class="link" :aria-label="'编辑' + row.username" @click="open('edit', row)">
                    <Pencil :size="14" />
                    编辑
                  </button>
                  <button
                    class="link"
                    :aria-label="'重置' + row.username + '的密码'"
                    @click="open('password', row)"
                  >
                    <KeyRound :size="14" />
                    重置密码
                  </button>
                  <button
                    class="link"
                    :class="{ deactivate: row.enabled }"
                    :aria-label="(row.enabled ? '停用' : '启用') + row.username"
                    @click="open('state', row)"
                  >
                    <UserX v-if="row.enabled" :size="15" />
                    <UserCheck v-else :size="15" />
                    {{ row.enabled ? '停用' : '启用' }}
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <Pager v-if="total > 0 && !error" :page="page" :size="size" :total="total" @change="search" />
    </section>

    <Modal v-if="mode" :title="title" :width="mode === 'state' ? 430 : 520" @close="!saving && close()">
      <form id="account-form" class="form-grid" @submit.prevent="save">
        <template v-if="mode === 'create' || mode === 'edit'">
          <div class="field">
            <label for="account-name">用户名</label>
            <input
              id="account-name"
              v-model.trim="form.username"
              :disabled="mode === 'edit'"
              autocomplete="off"
              required
              minlength="3"
              maxlength="32"
              placeholder="字母开头，3 至 32 位"
            />
          </div>
          <div class="field">
            <label for="display-name">显示姓名</label>
            <input
              id="display-name"
              v-model.trim="form.displayName"
              autocomplete="off"
              required
              maxlength="40"
              placeholder="请输入姓名"
            />
          </div>
          <div class="field wide">
            <label for="account-role">账号角色</label>
            <select id="account-role" v-model="form.role" required>
              <option v-for="(r, key) in labels" :key="key" :value="key">{{ r }}</option>
            </select>
          </div>
          <div class="wide permissions">
            <ShieldCheck :size="18" />
            {{ roles[form.role].description }}
          </div>
          <label v-if="form.role === 'ADMIN' && selected?.role !== 'ADMIN'" class="wide grant">
            <input type="checkbox" required />
            确认授予管理员权限
          </label>
        </template>
        <template v-else>
          <strong class="wide">{{ form.displayName }}（{{ form.username }}）</strong>
          <p v-if="mode === 'state'" class="wide">
            {{
              form.enabled
                ? '启用后，该账号可使用现有密码登录并恢复原有权限。'
                : '停用后，该账号的现有会话将失效，且无法再次登录。'
            }}
          </p>
        </template>
        <template v-if="mode === 'password' || mode === 'create'">
          <div class="field wide">
            <label for="account-password">{{ mode === 'password' ? '新密码' : '初始密码' }}</label>
            <input
              id="account-password"
              v-model="form.password"
              type="password"
              required
              minlength="12"
              maxlength="72"
              autocomplete="new-password"
              placeholder="至少 12 个字符，最多 72 字节"
            />
          </div>
          <div class="field wide">
            <label for="account-repeat">确认密码</label>
            <input
              id="account-repeat"
              v-model="form.repeat"
              type="password"
              required
              minlength="12"
              maxlength="72"
              autocomplete="new-password"
              placeholder="请再次输入密码"
            />
          </div>
        </template>
        <small v-if="mode === 'edit' || mode === 'password'" class="muted wide">
          保存后，该账号需要重新登录。
        </small>
        <p v-if="warning" class="wide" role="alert">{{ warning }}</p>
      </form>
      <template #footer>
        <button class="btn" :disabled="saving" @click="close">取消</button>
        <button
          class="btn"
          :class="mode === 'state' && !form.enabled ? 'danger' : 'primary'"
          form="account-form"
          :disabled="saving || unchanged"
        >
          {{
            saving
              ? '处理中…'
              : mode === 'state'
                ? form.enabled
                  ? '确认启用'
                  : '确认停用'
                : mode === 'password'
                  ? '确认重置'
                  : '保存账号'
          }}
        </button>
      </template>
    </Modal>
  </div>
</template>

<style scoped>
.account-query {
  position: relative;
  max-width: 340px;
  flex: 1 1 210px;
}
.account-query svg {
  position: absolute;
  left: 12px;
  top: 50%;
  transform: translateY(-50%);
  color: var(--muted);
}
.account-query input {
  width: 100%;
  padding-left: 38px;
}
.account-total {
  margin-left: auto;
  font-size: 13px;
}
.accounts .table-wrap[aria-busy='true'] {
  opacity: 0.55;
}
.account-title {
  display: flex;
  align-items: center;
  gap: 10px;
  overflow-wrap: anywhere;
  white-space: normal;
}
.account-title small {
  display: block;
  margin-top: 4px;
  font-size: 12px;
}
.account-title .badge {
  flex-shrink: 0;
}
.account-state,
.controls .link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  white-space: nowrap;
}
.account-state:before {
  content: '';
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #20936b;
}
.account-state.inactive:before {
  background: #8997aa;
}
.accounts .deactivate,
#account-form [role='alert'] {
  color: #bb3344;
}
.controls .actions {
  flex-wrap: nowrap;
  gap: 18px;
}
.controls {
  width: 30%;
}
#account-form {
  line-height: 1.6;
  overflow-wrap: anywhere;
}
#account-form p {
  margin: 0;
}
.permissions {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  color: #385488;
  padding: 12px;
  background: #f1f6ff;
  font-size: 13px;
  border-radius: 10px;
}
.permissions svg {
  margin-top: 1px;
  flex-shrink: 0;
}
.grant {
  display: flex;
  align-items: center;
  gap: 9px;
  cursor: pointer;
}
.grant input {
  width: 16px;
  height: 16px;
  accent-color: var(--primary);
}
@media (max-width: 820px) {
  .accounts table,
  .accounts tbody {
    display: block;
    width: 100%;
    min-width: 0;
  }
  .accounts thead {
    display: none;
  }
  .accounts tbody tr {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto auto;
    gap: 10px;
    align-items: center;
    border-top: 1px solid var(--line);
    padding: 16px;
  }
  .accounts tbody td {
    border: 0;
    padding: 0;
  }
  .accounts .controls {
    width: auto;
    grid-column: 1/-1;
  }
  .account-title {
    flex-wrap: wrap;
    gap: 6px;
  }
  .controls .link {
    min-height: 32px;
  }
}
</style>
