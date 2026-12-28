<script setup lang="ts">
import { computed, ref } from 'vue'
import { Bomb, Flag, MousePointer2 } from '@lucide/vue'

const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const size = 9
const count = 10
const cells = Array.from({ length: size * size }, (_, i) => i)
const mines = ref(new Set<number>())
const exposed = ref(new Set<number>())
const flags = ref(new Set<number>())
const flagMode = ref(false)
const lost = ref(-1)
const colors = ['', '#8abaff', '#4de4b4', '#fe806d', '#c5aafc', '#f7bf52', '#6cebfc', '#ff92c1', '#eee']
const neighbors = cells.map((i) =>
  cells.filter(
    (j) =>
      i !== j &&
      Math.abs((i % size) - (j % size)) <= 1 &&
      Math.abs(Math.floor(i / size) - Math.floor(j / size)) <= 1,
  ),
)
const numbers = computed(() => neighbors.map((list) => list.filter((n) => mines.value.has(n)).length))
const board = ref<HTMLElement>()
function plant(first: number) {
  const candidates = cells.filter((i) => i !== first && !neighbors[first].includes(i))
  while (mines.value.size < count) {
    const index = Math.floor(Math.random() * candidates.length)
    mines.value.add(candidates.splice(index, 1)[0])
  }
}
function mark(i: number) {
  if (!props.playing || exposed.value.has(i) || lost.value !== -1) return
  if (flags.value.has(i)) flags.value.delete(i)
  else if (flags.value.size < count) flags.value.add(i)
}
function open(i: number) {
  if (!props.playing || lost.value !== -1 || exposed.value.has(i) || flags.value.has(i)) return
  if (!mines.value.size) plant(i)
  if (mines.value.has(i)) {
    lost.value = i
    emit('finish', '踩到地雷')
    return
  }
  const queue = [i]
  while (queue.length) {
    const n = queue.pop()!
    if (exposed.value.has(n) || flags.value.has(n)) continue
    exposed.value.add(n)
    if (!numbers.value[n]) queue.push(...neighbors[n])
  }
  emit('score', exposed.value.size * 10)
  if (exposed.value.size === cells.length - count) {
    flags.value = new Set(mines.value)
    emit('score', 1000)
    emit('finish', '排雷成功')
  }
}
function key(event: KeyboardEvent, i: number) {
  if (!props.playing) return
  if (event.key.toLowerCase() === 'f') {
    mark(i)
    return
  }
  const shift: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -size, ArrowDown: size }
  const delta = shift[event.key]
  if (!delta) return
  event.preventDefault()
  if (Math.abs(delta) === 1 && Math.floor((i + delta) / size) !== Math.floor(i / size)) return
  board.value?.querySelectorAll('button')[i + delta]?.focus()
}
</script>
<template>
  <section class="mines">
    <div class="stats">
      <span>剩余雷数 {{ count - flags.size }}</span>
      <span>已打开 {{ exposed.size }} / 71</span>
    </div>
    <div class="mine-board" ref="board">
      <button
        v-for="i in cells"
        :key="i"
        :disabled="!playing"
        :class="{ open: exposed.has(i), hit: lost === i }"
        :aria-label="
          '第' + (i + 1) + '格 ' + (flags.has(i) ? '旗帜' : exposed.has(i) ? numbers[i] : '未打开')
        "
        @click="flagMode ? mark(i) : open(i)"
        @contextmenu.prevent="mark(i)"
        @keydown="key($event, i)"
      >
        <Bomb v-if="lost >= 0 && mines.has(i)" :size="18" />
        <Flag v-else-if="flags.has(i)" :size="17" fill="currentColor" />
        <span v-else-if="exposed.has(i)" :style="{ color: colors[numbers[i]] }">{{ numbers[i] || '' }}</span>
      </button>
    </div>
    <div class="game-pad">
      <button :aria-pressed="!flagMode" @click="flagMode = false">
        <MousePointer2 :size="16" />
        打开
      </button>
      <button :aria-pressed="flagMode" @click="flagMode = true">
        <Flag :size="16" />
        插旗
      </button>
    </div>
  </section>
</template>
<style scoped>
.mines {
  width: min(94%, 385px);
  margin: 16px auto;
}
.mine-board {
  display: grid;
  grid-template-columns: repeat(9, 1fr);
  gap: 3px;
}
.mine-board button {
  display: grid;
  place-items: center;
  aspect-ratio: 1;
  background: #414374;
  border-radius: 5px;
  box-shadow:
    inset 0 2px #555c91,
    0 2px #111128;
  font-weight: 700;
  font-size: 17px;
  color: #ffcf60;
  opacity: 1;
  touch-action: manipulation;
}
.mine-board button:hover:not(:disabled) {
  background: #585993;
}
.mine-board button.open {
  background: #20233f;
  box-shadow: none;
}
.mine-board button.hit {
  background: #a94561;
}
</style>
