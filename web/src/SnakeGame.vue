<script setup lang="ts">
import { computed, ref } from 'vue'
import { ArrowUp, ArrowDown, ArrowLeft, ArrowRight, Cherry } from '@lucide/vue'
import { useClock, useKeys, swipe } from './arcadeInput'

const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const side = 16
const body = ref([136, 135, 134, 133])
const food = ref(141)
const heading = ref(1)
const queued: number[] = []
const arrows = [
  { key: 'ArrowLeft', icon: ArrowLeft, label: '左转', delta: -1 },
  { key: 'ArrowUp', icon: ArrowUp, label: '向上', delta: -side },
  { key: 'ArrowDown', icon: ArrowDown, label: '向下', delta: side },
  { key: 'ArrowRight', icon: ArrowRight, label: '右转', delta: 1 },
]
const angle = computed(() => ({ 1: 0, [-1]: 180, [side]: 90, [-side]: 270 })[heading.value])
let elapsed = 0
function turn(key: string) {
  const next = arrows.find((a) => a.key === key)
  if (!next || !props.playing) return false
  const previous = queued.at(-1) ?? heading.value
  if (queued.length < 2 && Math.abs(previous) !== Math.abs(next.delta)) queued.push(next.delta)
  return true
}
function step() {
  heading.value = queued.shift() ?? heading.value
  const head = body.value[0]
  const next = head + heading.value
  const eating = next === food.value
  const occupied = eating ? body.value : body.value.slice(0, -1)
  if (
    next < 0 ||
    next >= side * side ||
    (Math.abs(heading.value) === 1 && Math.floor(next / side) !== Math.floor(head / side)) ||
    occupied.includes(next)
  ) {
    emit('finish', '碰撞结束')
    return
  }
  body.value = [next, ...occupied]
  if (!eating) return
  emit('score', (body.value.length - 4) * 10)
  const free = Array.from({ length: side * side }, (_, i) => i).filter((i) => !body.value.includes(i))
  if (!free.length) {
    emit('finish', '填满棋盘')
    return
  }
  food.value = free[Math.floor(Math.random() * free.length)]
}
const gestures = swipe(turn)
useKeys(() => props.playing, turn)
useClock(
  () => props.playing,
  (dt) => {
    elapsed += dt
    const delay = Math.max(0.09, 0.23 - (body.value.length - 4) * 0.006)
    if (elapsed >= delay) {
      elapsed -= delay
      step()
    }
  },
)
</script>
<template>
  <div class="snake-game">
    <div class="snake-board" aria-label="贪吃蛇棋盘" v-on="gestures">
      <div v-for="i in side * side" :key="i"></div>
      <i
        v-for="(cell, index) in body"
        :key="cell"
        class="segment"
        :class="{ head: index === 0 }"
        :style="{
          gridArea: Math.floor(cell / side) + 1 + ' / ' + ((cell % side) + 1),
          transform: index === 0 ? 'rotate(' + angle + 'deg)' : '',
        }"
      ></i>
      <Cherry class="food" :style="{ gridArea: Math.floor(food / side) + 1 + ' / ' + ((food % side) + 1) }" />
    </div>
    <div class="game-pad">
      <button
        v-for="arrow in arrows"
        :key="arrow.key"
        :aria-label="arrow.label"
        :disabled="!playing"
        @click="turn(arrow.key)"
      >
        <component :is="arrow.icon" :size="20" />
      </button>
    </div>
  </div>
</template>
<style scoped>
.snake-game {
  width: min(92%, 380px);
  margin: 16px auto;
}
.snake-board {
  display: grid;
  grid-template-columns: repeat(16, 1fr);
  grid-template-rows: repeat(16, 1fr);
  aspect-ratio: 1;
  gap: 2px;
  touch-action: none;
  background: #111e2b;
  border: 5px solid #263d50;
  border-radius: 10px;
  overflow: hidden;
}
.snake-board div {
  background: #192c3e;
}
.segment {
  background: #46bd91;
  border-radius: 4px;
  box-shadow: inset 0 2px #77e5ad;
  position: relative;
}
.segment.head {
  background: #a3f979;
  border-radius: 6px 10px 10px 6px;
}
.head:before,
.head:after {
  content: '';
  position: absolute;
  background: #123022;
  right: 18%;
  width: 18%;
  height: 18%;
  border-radius: 50%;
  top: 18%;
}
.head:after {
  top: auto;
  bottom: 18%;
}
.food {
  color: #ff637e;
  width: 100%;
  height: 100%;
  fill: #fe4474;
}
</style>
