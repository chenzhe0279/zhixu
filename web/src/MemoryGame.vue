<script setup lang="ts">
import { ref, watch, onUnmounted } from 'vue'
import { Rocket, Moon, Sun, Ghost, Cherry, Gem, Fish, Leaf, Sparkles } from '@lucide/vue'

const props = defineProps<{ playing: boolean }>()
const emit = defineEmits<{ score: [number]; finish: [string] }>()
const icons = [Rocket, Moon, Sun, Ghost, Cherry, Gem, Fish, Leaf]
const names = ['火箭', '月亮', '太阳', '幽灵', '樱桃', '宝石', '小鱼', '叶子']
const colors = ['#ff828f', '#a69cff', '#ffe673', '#6fddf7', '#ff668e', '#c185fa', '#65d7d5', '#8ee89e']
const cards = Array.from({ length: 16 }, (_, i) => i % 8)
for (let i = cards.length - 1; i > 0; i--) {
  const j = Math.floor(Math.random() * (i + 1))
  ;[cards[i], cards[j]] = [cards[j], cards[i]]
}
const opened = ref<number[]>([])
const matched = ref<number[]>([])
const tries = ref(0)
let timer = 0

function reveal(index: number) {
  if (
    !props.playing ||
    opened.value.length === 2 ||
    opened.value.includes(index) ||
    matched.value.includes(index)
  )
    return
  opened.value.push(index)
  if (opened.value.length < 2) return
  tries.value++
  if (cards[opened.value[0]] !== cards[index]) {
    timer = window.setTimeout(() => (opened.value = []), 700)
    return
  }
  matched.value.push(...opened.value)
  opened.value = []
  emit('score', matched.value.length * 50)
  if (matched.value.length === 16) emit('score', 800 + Math.max(0, 500 - tries.value * 20))
  if (matched.value.length === 16) emit('finish', '全部配对成功')
}
watch(
  () => props.playing,
  (playing) => {
    if (!playing) {
      window.clearTimeout(timer)
      if (opened.value.length === 2) opened.value = []
    }
  },
)
onUnmounted(() => window.clearTimeout(timer))
</script>
<template>
  <div class="memory puzzle">
    <div class="stats">
      已配对 {{ matched.length / 2 }} / 8
      <span>翻牌 {{ tries }} 次</span>
    </div>
    <div class="board">
      <button
        v-for="(card, i) in cards"
        :key="i"
        :class="{ open: opened.includes(i), matched: matched.includes(i) }"
        :disabled="!playing || matched.includes(i)"
        @click="reveal(i)"
        :aria-label="'第' + (i + 1) + '张' + (opened.includes(i) || matched.includes(i) ? names[card] : '')"
      >
        <component
          v-if="opened.includes(i) || matched.includes(i)"
          :is="icons[card]"
          :style="{ color: colors[card] }"
        />
        <Sparkles v-else />
      </button>
    </div>
  </div>
</template>
<style scoped>
.board button {
  display: grid;
  place-items: center;
  aspect-ratio: 1;
  border: 1px solid #6b65a4;
  background: linear-gradient(145deg, #534a93, #332d68);
  border-radius: 12px;
  color: #bbb5ff;
  box-shadow: 0 4px 0 #1b183b;
  opacity: 1;
}
.board button svg {
  width: 41%;
  height: 41%;
}
.board button:hover:not(:disabled) {
  border-color: #efdcff;
  background: #655db0;
}
.board button.open,
.board button.matched {
  background: #151833;
  border-color: #ae98ff;
  box-shadow: inset 0 0 17px #5b4ab22e;
}
.board button.matched {
  border-color: #37877d;
  background: #142f38;
}
</style>
