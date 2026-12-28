<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowLeft, ArrowRight, ArrowDown, RotateCw, ChevronsDown } from '@lucide/vue'
import { useClock, useKeys, swipe } from './arcadeInput'

const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const width = 10,
  height = 18
const colors = ['#333253', '#58dfff', '#fdd36a', '#ab78ff', '#65e499', '#ff6c8a', '#fa9845', '#639eff']
const patterns = [
  [
    [0, 1],
    [1, 1],
    [2, 1],
    [3, 1],
  ],
  [
    [0, 0],
    [1, 0],
    [0, 1],
    [1, 1],
  ],
  [
    [1, 0],
    [0, 1],
    [1, 1],
    [2, 1],
  ],
  [
    [1, 0],
    [2, 0],
    [0, 1],
    [1, 1],
  ],
  [
    [0, 0],
    [1, 0],
    [1, 1],
    [2, 1],
  ],
  [
    [2, 0],
    [0, 1],
    [1, 1],
    [2, 1],
  ],
  [
    [0, 0],
    [0, 1],
    [1, 1],
    [2, 1],
  ],
]
const empty = () => Array<number>(width).fill(0)
const grid = ref(Array.from({ length: height }, empty))
const bag: number[] = []
function pick() {
  if (!bag.length) bag.push(1, 2, 3, 4, 5, 6, 7)
  return bag.splice(Math.floor(Math.random() * bag.length), 1)[0]
}
const next = ref(pick())
const lines = ref(0)
const piece = ref({ x: 3, y: 0, id: pick(), shape: patterns[0] })
piece.value.shape = patterns[piece.value.id - 1]
let elapsed = 0,
  score = 0,
  over = false
function valid(x: number, y: number, shape = piece.value.shape) {
  return shape.every(
    ([u, v]) => x + u >= 0 && x + u < width && y + v >= 0 && y + v < height && !grid.value[y + v][x + u],
  )
}
const landing = computed(() => {
  let y = piece.value.y
  while (valid(piece.value.x, y + 1)) y++
  return y
})
const cells = computed(() => {
  const flat = grid.value.flat()
  const { x, y, id, shape } = piece.value
  for (const [u, v] of shape) {
    flat[(landing.value + v) * width + x + u] = -id
    flat[(y + v) * width + x + u] = id
  }
  return flat
})
function lock() {
  const { x, y, shape, id } = piece.value
  for (const [u, v] of shape) grid.value[y + v][x + u] = id
  grid.value = grid.value.filter((row) => row.some((n) => !n))
  const cleared = height - grid.value.length
  for (let i = 0; i < cleared; i++) grid.value.unshift(empty())
  lines.value += cleared
  score += 5 + [0, 100, 300, 500, 800][cleared]
  emit('score', score)
  const fresh = next.value
  piece.value = { x: 3, y: 0, id: fresh, shape: patterns[fresh - 1] }
  next.value = pick()
  elapsed = 0
  if (!valid(3, 0)) {
    over = true
    emit('finish', '方块到顶')
  }
}
function move(key: string) {
  if (!props.playing || over) return false
  const p = piece.value
  if (key === 'ArrowLeft' || key === 'ArrowRight') {
    const x = p.x + (key === 'ArrowLeft' ? -1 : 1)
    if (valid(x, p.y)) p.x = x
  } else if (key === 'ArrowUp') {
    if (p.id === 2) return true
    const shape = p.shape.map(([x, y]) => [(p.id === 1 ? 3 : 2) - y, x])
    for (const offset of [0, -1, 1, -2, 2]) {
      if (valid(p.x + offset, p.y, shape)) {
        p.x += offset
        p.shape = shape
        break
      }
    }
  } else if (key === 'ArrowDown') {
    if (valid(p.x, p.y + 1)) p.y++
    else lock()
    elapsed = 0
  } else if (key === 'Enter') {
    p.y = landing.value
    lock()
  } else return false
  return true
}
const gestures = swipe(move)
useKeys(() => props.playing, move)
useClock(
  () => props.playing,
  (dt) => {
    elapsed += dt
    if (elapsed >= Math.max(0.15, 0.65 - lines.value * 0.015)) move('ArrowDown')
  },
)
const controls = [
  { key: 'ArrowLeft', name: '左移', icon: ArrowLeft },
  { key: 'ArrowUp', name: '旋转', icon: RotateCw },
  { key: 'ArrowDown', name: '下移', icon: ArrowDown },
  { key: 'ArrowRight', name: '右移', icon: ArrowRight },
  { key: 'Enter', name: '直落', icon: ChevronsDown },
]
</script>
<template>
  <section class="falling">
    <div class="stats">
      消除 {{ lines }} 行
      <span>
        下一块
        <b :style="{ color: colors[next] }">
          {{ ['', '长条', '方块', 'T 形', 'S 形', 'Z 形', 'L 形', 'J 形'][next] }}
        </b>
      </span>
    </div>
    <div class="well" aria-label="落块棋盘" v-on="gestures">
      <div
        v-for="(n, i) in cells"
        :key="i"
        :class="{ ghost: n < 0, solid: n > 0 }"
        :style="{ '--tile': colors[Math.abs(n)] }"
      ></div>
    </div>
    <div class="game-pad">
      <button
        v-for="c in controls"
        :key="c.key"
        :aria-label="c.name"
        :title="c.name"
        :disabled="!playing"
        @click="move(c.key)"
      >
        <component :is="c.icon" :size="18" />
      </button>
    </div>
  </section>
</template>
<style scoped>
.falling {
  width: min(96%, 264px);
  margin: 14px auto;
}
.well {
  display: grid;
  grid-template-columns: repeat(10, 1fr);
  gap: 2px;
  background: #12132b;
  border: 4px solid #39385c;
  border-radius: 8px;
  touch-action: none;
}
.well div {
  aspect-ratio: 1;
  background: #20213f;
  border-radius: 3px;
}
.well .solid {
  background: var(--tile);
  box-shadow:
    inset 0 3px #ffffff48,
    inset 0 -3px #0002;
}
.well .ghost {
  border: 1px solid var(--tile);
  opacity: 0.55;
}
.stats {
  margin-bottom: 9px;
}
.game-pad button {
  min-width: 38px;
}
</style>
