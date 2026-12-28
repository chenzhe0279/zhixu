<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { RefreshCw, Search, UserRound } from '@lucide/vue'
import { user } from './api'
import { useKeywordList } from './PagedList'
import Pager from './Pager.vue'

const props = defineProps<{ params: Record<string, string> }>()
type Event = { id: number; actor: string; action: string; detail: string; createdAt: string }
const admin = computed(() => user.value?.role === 'ADMIN')
const { items, page, size, q, total, loading, error, search } = useKeywordList<Event>(
  '/audit',
  props.params.q,
)

function color(action: string) {
  if (/删除|退选/.test(action)) return 'red'
  if (/导出|密码|账号/.test(action)) return 'orange'
  if (/新增|选课|导入/.test(action)) return 'green'
  if (/登录/.test(action)) return 'gray'
  return 'blue'
}

function filter(keyword: string) {
  q.value = keyword
  search()
}

onMounted(() => {
  if (admin.value) search()
})
</script>

<template>
  <div v-if="admin" class="page audit">
    <div class="page-head">
      <div>
        <h1>操作日志</h1>
        <p>按时间倒序查看登录、数据变更及导出申请</p>
      </div>
      <button class="btn" :disabled="loading" @click="search()">
        <RefreshCw :size="16" />
        刷新日志
      </button>
    </div>
    <section class="panel">
      <div class="toolbar">
        <form class="audit-search" role="search" @submit.prevent="search()">
          <Search :size="17" />
          <input
            v-model="q"
            type="search"
            maxlength="100"
            aria-label="搜索操作人、操作或详情"
            placeholder="搜索操作人、操作或详情"
          />
        </form>
        <button v-if="q" class="link" @click="filter('')">清空</button>
        <span class="muted audit-total" aria-live="polite">
          {{ loading ? '查询中…' : '共 ' + total.toLocaleString() + ' 条记录' }}
        </span>
      </div>
      <div v-if="error" role="alert" class="empty">
        {{ error }}
        <button class="link" @click="search()">重试</button>
      </div>
      <div v-else-if="loading && !items.length" class="empty" role="status">正在读取日志…</div>
      <div v-else-if="!items.length" class="empty">
        {{ q ? '没有匹配的记录' : '暂无日志' }}
        <button v-if="q" class="link" @click="filter('')">查看全部</button>
      </div>
      <div v-else class="table-wrap" :aria-busy="loading">
        <table>
          <thead>
            <tr>
              <th>操作时间</th>
              <th>操作人</th>
              <th>操作</th>
              <th>详情</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="entry in items" :key="entry.id">
              <td class="when">
                <time :datetime="entry.createdAt">{{ entry.createdAt.slice(0, 19).replace('T', ' ') }}</time>
              </td>
              <td class="who">
                <button class="actor" :title="'搜索 ' + entry.actor" @click="filter(entry.actor)">
                  <UserRound :size="15" />
                  {{ entry.actor }}
                </button>
              </td>
              <td class="what">
                <button
                  class="badge"
                  :class="color(entry.action)"
                  :title="'搜索 ' + entry.action"
                  @click="filter(entry.action)"
                >
                  {{ entry.action }}
                </button>
              </td>
              <td class="detail">{{ entry.detail }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <Pager v-if="total && !error" :page="page" :size="size" :total="total" @change="search" />
    </section>
  </div>
</template>

<style scoped>
.audit-search {
  position: relative;
  max-width: 360px;
  flex: 1 1 235px;
}
.audit-search svg {
  position: absolute;
  top: 50%;
  left: 12px;
  color: var(--muted);
  transform: translateY(-50%);
}
.audit-search input {
  width: 100%;
  padding-left: 38px;
}
.audit-total {
  margin-left: auto;
  font-size: 13px;
}
.audit .table-wrap[aria-busy='true'] {
  opacity: 0.55;
}
.audit .when {
  width: 20%;
  color: var(--muted);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
.audit .who {
  width: 18%;
  white-space: normal;
}
.audit .what {
  width: 16%;
}
.audit .detail {
  line-height: 1.6;
  white-space: normal;
  overflow-wrap: anywhere;
}
.actor {
  border: 0;
  padding: 0;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  background: transparent;
  color: var(--text);
  font: inherit;
  overflow-wrap: anywhere;
}
.actor svg {
  color: var(--muted);
  flex-shrink: 0;
}
.actor:hover {
  color: var(--primary);
}
.audit button.badge {
  border: 0;
}
.audit button.badge:hover {
  text-decoration: underline;
  text-underline-offset: 3px;
}
@media (max-width: 870px) {
  .audit table,
  .audit tbody {
    display: block;
    min-width: 0;
    width: 100%;
  }
  .audit thead {
    display: none;
  }
  .audit tbody tr {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 10px;
    align-items: center;
    padding: 16px;
    border-top: 1px solid var(--line);
  }
  .audit tbody td {
    padding: 0;
    border: 0;
    width: auto;
  }
  .audit .when {
    font-size: 12px;
    grid-row: 3;
    grid-column: 1/-1;
  }
  .audit .detail {
    grid-column: 1/-1;
  }
}
</style>
