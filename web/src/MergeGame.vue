<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { ArrowDown, ArrowUp, ArrowRight, ArrowLeft } from '@lucide/vue'
import { slide, stuck, addTile, type Direction } from './merge'

const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const grid = ref(Array<number>(16).fill(0))
const score = ref(0)
const moves = ref(0)
const directions = [
  { key: 'up', icon: ArrowUp, label: '上移' },
  { key: 'left', icon: ArrowLeft, label: '左移' },
  { key: 'down', icon: ArrowDown, label: '下移' },
  { key: 'right', icon: ArrowRight, label: '右移' },
] as const
const palette = [
  '#373263',
  '#5153a7',
  '#684fd1',
  '#a751c3',
  '#df518e',
  '#ef7467',
  '#ff9c4d',
  '#f3b64d',
  '#f4ca67',
  '#6ad1e9',
  '#06baac',
  '#39edb6',
]
addTile(grid.value)
addTile(grid.value)

function move(direction: Direction) {
  if (!props.playing) return
  const result = slide(grid.value, direction)
  if (!result.changed) return
  grid.value = result.grid
  score.value += result.points
  moves.value++
  emit('score', score.value)
  addTile(grid.value)
  if (grid.value.includes(2048)) emit('finish', '合成 2048 成功')
  else if (stuck(grid.value)) emit('finish', '棋盘已满')
}
function key(event: KeyboardEvent) {
  if (!props.playing || event.ctrlKey || event.altKey || event.metaKey) return
  const direction = directions.find((d) => event.key === 'Arrow' + d.key[0].toUpperCase() + d.key.slice(1))
  if (!direction) return
  event.preventDefault()
  move(direction.key)
}
let start: { x: number; y: number } | undefined
function down(e: PointerEvent) {
  if (!props.playing) return
  start = { x: e.clientX, y: e.clientY }
  ;(e.currentTarget as HTMLElement).setPointerCapture(e.pointerId)
}
function up(e: PointerEvent) {
  if (!start) return
  const x = e.clientX - start.x,
    y = e.clientY - start.y
  start = undefined
  if (Math.max(Math.abs(x), Math.abs(y)) < 16) return
  move(Math.abs(x) > Math.abs(y) ? (x > 0 ? 'right' : 'left') : y > 0 ? 'down' : 'up')
}
onMounted(() => window.addEventListener('keydown', key))
onUnmounted(() => window.removeEventListener('keydown', key))
</script>
<template>
  <div class="puzzle merge">
    <div class="stats">
      最大数字 {{ Math.max(...grid) }}
      <span>移动 {{ moves }} 次</span>
    </div>
    <div
      class="board"
      aria-label="数字棋盘"
      @pointerdown="down"
      @pointerup="up"
      @pointercancel="start = undefined"
    >
      <div v-for="(value, i) in grid" :key="i" :style="{ background: palette[value ? Math.log2(value) : 0] }">
        {{ value || '' }}
      </div>
    </div>
    <div class="direction">
      <button
        v-for="d in directions"
        :key="d.key"
        :disabled="!playing"
        :aria-label="d.label"
        @click="move(d.key)"
      >
        <component :is="d.icon" :size="19" />
      </button>
    </div>
  </div>
</template>
<style scoped>
.board {
  touch-action: none;
  user-select: none;
}
.board > div {
  display: grid;
  place-items: center;
  border-radius: 11px;
  aspect-ratio: 1;
  font-size: clamp(19px, 3.4vw, 32px);
  font-weight: 750;
}
.direction {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 15px;
}
.direction button {
  background: #3d3964;
  border-radius: 10px;
  width: 46px;
  height: 37px;
}
.direction button:hover:not(:disabled) {
  background: #645fa2;
}
</style>
