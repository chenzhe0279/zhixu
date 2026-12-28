<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { Heart, Clock3 } from '@lucide/vue'
import { paintSky, ship, star, rock, width, height } from './arcadeArt'

const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const field = ref<HTMLCanvasElement>()
const lives = ref(3)
const seconds = ref(60)
const pressed = new Set<string>()
let frame = 0
let previous = 0
let elapsed = 0
let nextDrop = 0
let invulnerable = 0
let score = 0
let x = 160
let target: number | undefined
let ctx: CanvasRenderingContext2D
const sky = document.createElement('canvas')
const objects: { x: number; y: number; speed: number; bonus: boolean }[] = []
const shipY = 152
const clamp = (value: number) => Math.max(14, Math.min(width - 14, value))

function draw() {
  ctx.drawImage(sky, 0, 0)
  for (const item of objects) {
    if (item.bonus) star(ctx, item.x, item.y)
    else rock(ctx, item.x, item.y)
  }
  ctx.globalAlpha = invulnerable > 0 && Math.floor(invulnerable * 10) % 2 ? 0.45 : 1
  ship(ctx, x, shipY)
  ctx.globalAlpha = 1
}

function tick(now: number) {
  const dt = Math.min(0.05, (now - previous) / 1000)
  previous = now
  elapsed += dt
  seconds.value = Math.max(0, Math.ceil(60 - elapsed))
  invulnerable = Math.max(0, invulnerable - dt)
  const direction =
    Number(pressed.has('ArrowRight') || pressed.has('d')) -
    Number(pressed.has('ArrowLeft') || pressed.has('a'))
  if (direction) x = clamp(x + direction * 185 * dt)
  else if (target !== undefined) x += Math.max(-260 * dt, Math.min(260 * dt, target - x))
  if (elapsed >= nextDrop) {
    const bonus = Math.random() < 0.52
    objects.push({ x: 14 + Math.random() * (width - 28), y: -10, speed: 62 + elapsed * 1.4, bonus })
    nextDrop = elapsed + Math.max(0.27, 0.65 - elapsed * 0.006)
  }
  for (let i = objects.length - 1; i >= 0; i--) {
    const item = objects[i]
    item.y += item.speed * dt
    if (item.y > height + 10) {
      objects.splice(i, 1)
      continue
    }
    if (Math.abs(item.x - x) > 16 || Math.abs(item.y - shipY) > 14) continue
    objects.splice(i, 1)
    if (item.bonus) {
      score += 10
      emit('score', score)
    } else if (!invulnerable) {
      lives.value--
      invulnerable = 1.4
      if (!lives.value) break
    }
  }
  draw()
  if (!lives.value || !seconds.value) emit('finish', lives.value ? '航程完成' : '飞船受损')
  else frame = requestAnimationFrame(tick)
}
function aim(event: PointerEvent) {
  if (!props.playing || !field.value) return
  const rect = field.value.getBoundingClientRect()
  target = clamp(((event.clientX - rect.left) / rect.width) * width)
}
function key(event: KeyboardEvent) {
  const key = event.key.length === 1 ? event.key.toLowerCase() : event.key
  if (!props.playing || !['ArrowLeft', 'ArrowRight', 'a', 'd'].includes(key)) return
  event.preventDefault()
  target = undefined
  if (event.type === 'keydown') pressed.add(key)
  else pressed.delete(key)
}
function stop() {
  cancelAnimationFrame(frame)
  pressed.clear()
  target = undefined
}
watch(
  () => props.playing,
  (playing) => {
    stop()
    if (playing) {
      previous = performance.now()
      frame = requestAnimationFrame(tick)
    }
  },
)
onMounted(() => {
  sky.width = width
  sky.height = height
  paintSky(sky.getContext('2d')!)
  ctx = field.value!.getContext('2d')!
  draw()
  window.addEventListener('keydown', key)
  window.addEventListener('keyup', key)
})
onUnmounted(() => {
  stop()
  window.removeEventListener('keydown', key)
  window.removeEventListener('keyup', key)
})
</script>
<template>
  <div class="orbit">
    <canvas
      ref="field"
      :width="width"
      :height="height"
      aria-label="飞船航道"
      @pointerdown="aim"
      @pointermove="aim"
    />
    <div class="hud">
      <span :aria-label="'剩余生命 ' + lives">
        <Heart v-for="n in 3" :key="n" :size="19" :fill="n <= lives ? 'currentColor' : 'none'" />
      </span>
      <span>
        <Clock3 :size="17" />
        {{ seconds }} 秒
      </span>
    </div>
  </div>
</template>
<style scoped>
.orbit {
  position: relative;
  width: 100%;
}
canvas {
  display: block;
  width: 100%;
  image-rendering: pixelated;
  touch-action: none;
  cursor: crosshair;
}
.hud {
  position: absolute;
  top: 5%;
  left: 4%;
  right: 4%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  pointer-events: none;
}
.hud span {
  display: flex;
  align-items: center;
  gap: 5px;
  font-weight: 650;
  background: #0c0d2999;
  border-radius: 8px;
  padding: 6px 10px;
}
.hud span:first-child {
  color: #ff769b;
}
</style>
