<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ChevronLeft, ChevronRight, CalendarDays } from '@lucide/vue'

const props = defineProps<{ year: number; today: string; counts: Map<string, number>; busy: boolean }>()
const emit = defineEmits<{ year: [year: number]; select: [day: string] }>()
const scroll = ref<HTMLElement>()
const hovered = ref('')
const cursor = ref(0)
const lastIndex = computed(() => calendar.value.days.filter((cell) => cell.day <= props.today).length - 1)
const calendar = computed(() => {
  const first = Date.UTC(props.year, 0, 1)
  const length = (Date.UTC(props.year + 1, 0, 1) - first) / 86400000
  const offset = new Date(first).getUTCDay()
  const months: number[] = []
  const days = Array.from({ length }, (_, index) => {
    const date = new Date(first + index * 86400000)
    const day = date.toISOString().slice(0, 10)
    const column = Math.floor((offset + index) / 7) + 1
    if (date.getUTCDate() === 1) months.push(column)
    const count = props.counts.get(day) ?? 0
    return {
      day,
      column,
      row: date.getUTCDay() + 1,
      level: Math.min(count, 4),
      label: day + (day > props.today ? ' · 未到日期' : ' · ' + count + ' 项打卡'),
    }
  })
  return { days, months, weeks: days[days.length - 1].column }
})
watch(
  [() => props.year, scroll],
  () => {
    const area = scroll.value
    cursor.value = props.today.startsWith(String(props.year)) ? lastIndex.value : 0
    if (area) {
      const cell = area.querySelectorAll('button')[cursor.value]
      if (cell) area.scrollLeft = cell.offsetLeft - area.clientWidth / 2
    }
    hovered.value = ''
  },
  { flush: 'post' },
)
function focusDay(index: number, label: string) {
  cursor.value = index
  hovered.value = label
}
function navigate(event: KeyboardEvent) {
  const offsets: Record<string, number> = { ArrowUp: -1, ArrowDown: 1, ArrowLeft: -7, ArrowRight: 7 }
  const offset = offsets[event.key]
  if (!offset) return
  event.preventDefault()
  const index = cursor.value + offset
  if (index >= 0 && index <= lastIndex.value) scroll.value?.querySelectorAll('button')[index]?.focus()
}
</script>

<template>
  <section class="calendar" aria-label="年度打卡热力图">
    <header>
      <h2>
        <CalendarDays :size="20" />
        年度打卡
      </h2>
      <div class="stats">
        <b>{{ counts.size }}</b>
        天
        <span>·</span>
        <b>{{ [...counts.values()].reduce((a, b) => a + b, 0) }}</b>
        次
      </div>
      <div class="years">
        <button aria-label="上一年" :disabled="year <= 1900 || busy" @click="emit('year', year - 1)">
          <ChevronLeft :size="17" />
        </button>
        <strong>{{ year }} 年</strong>
        <button
          aria-label="下一年"
          :disabled="year >= Number(today.slice(0, 4)) || busy"
          @click="emit('year', year + 1)"
        >
          <ChevronRight :size="17" />
        </button>
      </div>
    </header>
    <div ref="scroll" class="scroll" @mouseleave="hovered = ''" @keydown="navigate">
      <div class="matrix" :style="{ gridTemplateColumns: 'repeat(' + calendar.weeks + ',minmax(0,1fr))' }">
        <button
          v-for="(cell, index) in calendar.days"
          :tabindex="index === cursor ? 0 : -1"
          :key="cell.day"
          :data-date="cell.day"
          :data-level="cell.level"
          :class="{ today: cell.day === today }"
          :style="{ gridRow: cell.row, gridColumn: cell.column }"
          :aria-label="cell.label"
          :title="cell.label"
          :disabled="cell.day > today || busy"
          @mouseenter="hovered = cell.label"
          @focus="focusDay(index, cell.label)"
          @blur="hovered = ''"
          @click="emit('select', cell.day)"
        />
        <span
          v-for="(column, index) in calendar.months"
          :key="column"
          :style="{ gridColumn: column, gridRow: 8 }"
        >
          {{ index + 1 }}月
        </span>
      </div>
    </div>
    <footer>
      <span>{{ hovered || '点击方格查看当天记录' }}</span>
      <div class="legend">
        少
        <i
          v-for="level in [0, 1, 2, 3, 4]"
          :key="level"
          :data-level="level"
          :title="level === 4 ? '4 项及以上' : level + ' 项'"
        />
        多
      </div>
    </footer>
  </section>
</template>

<style scoped>
.calendar {
  background: #191a1d;
  border: 1px solid #303238;
  padding: 23px 26px 19px;
  border-radius: 18px;
  color: #a7abb5;
}
header,
footer,
h2,
.years,
.legend {
  display: flex;
  align-items: center;
  gap: 10px;
}
header {
  margin-bottom: 21px;
}
h2,
strong,
b {
  color: #f4f6fb;
}
h2 svg {
  color: #69baff;
}
.stats {
  margin-left: 7px;
  font-size: 13px;
}
.stats span {
  margin: 0 4px;
}
.years {
  margin-left: auto;
  gap: 12px;
}
.years button {
  display: grid;
  place-items: center;
  background: #282b31;
  border-radius: 8px;
  width: 30px;
  height: 30px;
}
.years button:hover:enabled {
  color: white;
  background: #363c48;
}
.scroll {
  position: relative;
  overflow-x: auto;
  scrollbar-width: thin;
  scrollbar-color: #484b53 transparent;
  padding: 3px;
}
.matrix {
  display: grid;
  gap: 4px;
  min-width: 900px;
}
.matrix button,
.legend i {
  min-width: 0;
  background: #323335;
  aspect-ratio: 1;
  border-radius: 29%;
  width: 100%;
}
.matrix button:disabled {
  opacity: 1;
  cursor: default;
}
.matrix button:enabled:hover,
.today {
  outline: 2px solid #a1d3ff;
  outline-offset: 1px;
}
.matrix button:focus-visible {
  outline: 2px solid white;
  outline-offset: 1px;
}
.matrix span {
  min-width: 0;
  white-space: nowrap;
  margin-top: 7px;
  color: #a3a6ae;
  font-size: 14px;
}
[data-level='1'] {
  background: #063d71 !important;
}
[data-level='2'] {
  background: #085da8 !important;
}
[data-level='3'] {
  background: #0988ed !important;
}
[data-level='4'] {
  background: #76bdff !important;
}
footer {
  margin-top: 12px;
  justify-content: space-between;
  font-size: 12px;
}
.legend {
  gap: 5px;
}
.legend i {
  width: 13px;
}
@media (max-width: 650px) {
  .calendar {
    padding: 17px 14px;
  }
  header {
    flex-wrap: wrap;
    margin-bottom: 12px;
  }
  .stats {
    order: 3;
    width: 100%;
    margin: 0;
  }
  .years {
    gap: 6px;
  }
  .legend {
    gap: 3px;
  }
  .legend i {
    width: 11px;
  }
  .matrix {
    min-width: 1000px;
  }
}
</style>
