<script setup lang="ts">
import { ref, computed } from 'vue'
import { useClock, useKeys } from './arcadeInput'
const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const floors = ref([{ left: 25, width: 50 }])
const top = computed(() => floors.value.at(-1)!)
const moving = ref(0)
const combo = ref(0)
const flash = ref('')
const colors = ['#48dfc7', '#53b7f1', '#8c96ff', '#b686fd', '#ff85bf', '#ff886e', '#ffc94f']
let direction = 1
let points = 0
let feedback = 0
function drop() {
  if (!props.playing) return
  const distance = Math.abs(top.value.left - moving.value)
  const perfect = distance <= 1.7
  const width = perfect ? top.value.width : top.value.width - distance
  if (width <= 0) {
    emit('finish', '高塔倒塌')
    return
  }
  const left = perfect ? top.value.left : Math.max(top.value.left, moving.value)
  floors.value.push({ width, left })
  combo.value = perfect ? combo.value + 1 : 0
  const gain = 10 + combo.value * 5
  points += gain
  emit('score', points)
  flash.value = perfect ? '精准 ×' + combo.value + '  +' + gain : '+' + gain
  feedback = 0.65
  direction = floors.value.length % 2 === 0 ? -1 : 1
  moving.value = direction === 1 ? 0 : 100 - width
}
useClock(
  () => props.playing,
  (dt) => {
    const range = 100 - top.value.width
    moving.value += direction * dt * Math.min(78, 33 + floors.value.length * 1.9)
    if (moving.value >= range || moving.value <= 0) {
      moving.value = Math.max(0, Math.min(range, moving.value))
      direction *= -1
    }
    feedback -= dt
    if (feedback < 0) flash.value = ''
  },
)
useKeys(
  () => props.playing,
  (key) => {
    if (key !== 'Enter') return false
    drop()
    return true
  },
)
const visible = computed(() => floors.value.slice(-10))
</script>
<template>
  <div class="stack">
    <div class="stats">
      高度 {{ floors.length - 1 }} 层
      <span>{{ flash }}</span>
    </div>
    <button class="tower" aria-label="放下方块" :disabled="!playing" @click="drop">
      <i
        v-for="(floor, i) of visible"
        :key="i"
        :style="{
          left: floor.left + '%',
          width: floor.width + '%',
          bottom: i * 8 + '%',
          background: colors[(floors.length - visible.length + i) % colors.length],
        }"
      ></i>
      <i
        class="moving"
        :style="{
          left: moving + '%',
          width: top.width + '%',
          bottom: visible.length * 8 + '%',
          background: colors[floors.length % colors.length],
        }"
      ></i>
    </button>
  </div>
</template>
<style scoped>
.stack {
  width: min(92%, 450px);
  margin: 16px auto;
}
.tower {
  display: block;
  width: 100%;
  aspect-ratio: 1.1;
  background:
    linear-gradient(#15173533, #252144aa),
    url('/covers/arcade.png') center/cover;
  border-radius: 13px;
  position: relative;
  overflow: hidden;
  touch-action: manipulation;
  opacity: 1;
}
.tower i {
  position: absolute;
  height: 8%;
  border-radius: 4px;
  box-shadow:
    inset 0 3px #ffffff54,
    inset 0 -3px #0003;
}
.moving {
  outline: 2px solid white;
  outline-offset: -2px;
}
.stats span {
  color: #ffe09d;
}
</style>
