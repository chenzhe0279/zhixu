<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { Heart } from '@lucide/vue'
import { useClock } from './arcadeInput'

const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const field = ref<HTMLCanvasElement>()
const lives = ref(3)
const colors = ['#ef6591', '#ffa961', '#f8da64', '#69e9c8', '#7c9eff']
const bricks = Array.from({ length: 40 }, (_, i) => ({
  x: 14 + (i % 8) * 52,
  y: 22 + Math.floor(i / 8) * 24,
  color: colors[Math.floor(i / 8)],
}))
const width = 440,
  height = 300,
  radius = 6,
  paddleY = 277
let ctx: CanvasRenderingContext2D
let paddle = 220
let dx = 0
let x = 220,
  y = 255,
  vx = 100,
  vy = -170
let wait = 0
const clamp = (v: number) => Math.max(40, Math.min(width - 40, v))

function draw() {
  ctx.clearRect(0, 0, width, height)
  for (const brick of bricks) {
    ctx.fillStyle = brick.color
    ctx.fillRect(brick.x, brick.y, 48, 19)
    ctx.fillStyle = '#ffffff55'
    ctx.fillRect(brick.x, brick.y, 48, 3)
  }
  ctx.fillStyle = '#6deed8'
  ctx.fillRect(paddle - 40, paddleY, 80, 9)
  ctx.fillStyle = '#eaffff'
  ctx.fillRect(paddle - 36, paddleY, 72, 2)
  ctx.beginPath()
  ctx.arc(x, y, radius, 0, Math.PI * 2)
  ctx.fillStyle = 'white'
  ctx.fill()
}
function advance(dt: number) {
  const previousX = x,
    previousY = y
  x += vx * dt
  y += vy * dt
  if (x < radius || x > width - radius) {
    x = Math.max(radius, Math.min(width - radius, x))
    vx = -vx
  }
  if (y < radius) {
    y = radius
    vy = Math.abs(vy)
  }
  if (
    vy > 0 &&
    previousY + radius <= paddleY &&
    y + radius >= paddleY &&
    Math.abs(paddle - x) < 40 + radius
  ) {
    const angle = ((x - paddle) / 46) * 1.12
    const speed = Math.min(325, Math.hypot(vx, vy) + 4)
    vx = speed * Math.sin(angle)
    vy = -speed * Math.cos(angle)
    y = paddleY - radius
  }
  const index = bricks.findIndex(
    (b) => x + radius >= b.x && x - radius <= b.x + 48 && y + radius >= b.y && y - radius <= b.y + 19,
  )
  if (index >= 0) {
    const [brick] = bricks.splice(index, 1)
    if (previousX + radius <= brick.x || previousX - radius >= brick.x + 48) vx = -vx
    else vy = -vy
    emit('score', (40 - bricks.length) * 10)
    if (!bricks.length) {
      emit('finish', '全部击破')
      return false
    }
  }
  if (y > height + radius) {
    lives.value--
    if (!lives.value) {
      emit('finish', '小球用尽')
      return false
    }
    wait = 0.7
    x = paddle
    y = 255
    vx = lives.value === 2 ? -110 : 110
    vy = -170
    return false
  }
  return true
}
useClock(
  () => props.playing,
  (dt) => {
    paddle = clamp(paddle + dx * 320 * dt)
    if (wait > 0) {
      wait -= dt
      x = paddle
    } else {
      // Substeps keep a fast ball from jumping over a brick or the paddle.
      const steps = Math.ceil(dt * 180)
      for (let i = 0; i < steps; i++) if (!advance(dt / steps)) break
    }
    draw()
  },
)
function move(e: PointerEvent) {
  if (!props.playing || !field.value) return
  const rect = field.value.getBoundingClientRect()
  paddle = clamp(((e.clientX - rect.left) * width) / rect.width)
}
function keys(e: KeyboardEvent) {
  if (!props.playing || !['ArrowLeft', 'ArrowRight'].includes(e.key)) return
  e.preventDefault()
  dx = e.type === 'keyup' ? 0 : e.key === 'ArrowLeft' ? -1 : 1
}
watch(
  () => props.playing,
  () => {
    dx = 0
  },
)
onMounted(() => {
  ctx = field.value!.getContext('2d')!
  draw()
  window.addEventListener('keydown', keys)
  window.addEventListener('keyup', keys)
})
onUnmounted(() => {
  window.removeEventListener('keydown', keys)
  window.removeEventListener('keyup', keys)
})
</script>
<template>
  <div class="breakout">
    <div class="stats">
      <span>剩余砖块 {{ bricks.length }}</span>
      <span><Heart v-for="i in 3" :key="i" :size="18" :fill="i <= lives ? 'currentColor' : 'none'" /></span>
    </div>
    <canvas
      ref="field"
      :width="width"
      :height="height"
      aria-label="打砖块球场"
      @pointermove="move"
      @pointerdown="move"
    ></canvas>
  </div>
</template>
<style scoped>
.breakout {
  width: min(96%, 600px);
  margin: 16px auto;
}
.stats span:last-child {
  display: flex;
  gap: 4px;
  color: #ff7098;
}
canvas {
  display: block;
  width: 100%;
  border-radius: 12px;
  background: radial-gradient(ellipse at 50% 85%, #34346a, #171732);
  border: 2px solid #58588f;
  touch-action: none;
  cursor: crosshair;
}
</style>
