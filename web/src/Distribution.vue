<script setup lang="ts">
import { computed, ref } from 'vue'
import { formatTerm } from './CourseModel'
const props = defineProps<{ terms: { term: string; counts: number[] }[] }>()
const selection = ref(0),
  hover = ref(-1)
const labels = ['<60', '60–64', '65–69', '70–74', '75–79', '80–84', '85–89', '90–94', '95–100']
const ranges = [
  '低于 60',
  '60 至不足 65',
  '65 至不足 70',
  '70 至不足 75',
  '75 至不足 80',
  '80 至不足 85',
  '85 至不足 90',
  '90 至不足 95',
  '95 至 100',
]
const groups = computed(() => props.terms.slice(selection.value, selection.value + 2))
const max = computed(() => Math.max(0, ...groups.value.flatMap((s) => s.counts)))
const step = computed(() => {
  const raw = Math.max(1, max.value / 4)
  const factor = 10 ** Math.floor(Math.log10(raw))
  return Math.ceil((Math.ceil((raw / factor) * 2) * factor) / 2)
})
const series = computed(() =>
  groups.value.map((s, i) => {
    const points = s.counts.map((n, index) => [index * 75, 184 - (180 * n) / (step.value * 4)])
    // Horizontal control handles ensure the curve stays between adjacent observations.
    let d = 'M' + points[0].join(' ')
    for (let j = 1; j < points.length; j++) {
      const [x, y] = points[j],
        last = points[j - 1]
      d += ' C' + (last[0] + 32) + ' ' + last[1] + ' ' + (x - 32) + ' ' + y + ' ' + x + ' ' + y
    }
    return {
      points,
      d,
      counts: s.counts,
      color: i ? '#28b89e' : '#346ff0',
      text: i ? '上一开课学期' : '所选学期',
      term: s.term,
    }
  }),
)
function track(event: PointerEvent) {
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  hover.value = Math.min(8, Math.max(0, Math.round(((event.clientX - rect.left) / rect.width) * 8)))
}
</script>

<template>
  <article class="panel distribution">
    <div class="card-heading">
      <h2>成绩分布</h2>
      <select v-if="terms.length" v-model="selection" aria-label="选择成绩学期" @change="hover = -1">
        <option v-for="(t, i) in terms" :key="t.term" :value="i">{{ formatTerm(t.term) }}</option>
      </select>
    </div>
    <template v-if="max > 0">
      <div class="line-legend">
        <span v-for="s in series" :key="s.term" :title="formatTerm(s.term)">
          <i :style="{ background: s.color }"></i>
          {{ s.text }}
        </span>
        <small>单位 · 人次</small>
      </div>
      <div class="plot" @pointermove="track" @pointerleave="hover = -1">
        <div class="gridline" v-for="i in 5" :key="i" :style="{ bottom: (i - 1) * 25 + '%' }">
          <span>{{ (i - 1) * step }}</span>
        </div>
        <svg viewBox="0 0 600 184" preserveAspectRatio="none" aria-hidden="true">
          <defs>
            <linearGradient id="area" x2="0" y2="1">
              <stop stop-color="#4685ff" stop-opacity=".22" />
              <stop offset="1" stop-color="#4685ff" stop-opacity=".015" />
            </linearGradient>
          </defs>
          <path :d="series[0].d + ' L600 184H0Z'" fill="url(#area)" />
          <path
            v-for="s in series"
            :key="s.term"
            :d="s.d"
            :stroke="s.color"
            stroke-width="2.6"
            vector-effect="non-scaling-stroke"
            fill="none"
            stroke-linecap="round"
          />
        </svg>
        <button
          v-for="(l, k) in labels"
          :key="l"
          :style="{ left: k * 12.5 + '%' }"
          :aria-label="ranges[k] + ' 分 ' + series.map((s) => s.text + s.counts[k] + '人次').join('，')"
          @focus="hover = k"
          @blur="hover = -1"
          @click="hover = k"
        >
          <i
            v-for="s in series"
            :key="s.term"
            :style="{ borderColor: s.color, top: (s.points[k][1] / 184) * 100 + '%' }"
            :class="{ hi: hover === k }"
          ></i>
          <span>{{ l }}</span>
        </button>
        <div
          class="plot-tip"
          v-if="hover >= 0"
          :style="{ left: Math.min(72, Math.max(3, hover * 12.5 - 14)) + '%' }"
        >
          <b>{{ ranges[hover] }} 分</b>
          <p v-for="s in series" :key="s.term">{{ s.text }}　{{ s.counts[hover] }} 人次</p>
        </div>
      </div>
    </template>
    <div class="empty" v-else>暂无已录入的成绩</div>
  </article>
</template>
