<script setup lang="ts">
import {
  Feather,
  WandSparkles,
  BookOpen,
  Flower2,
  Crown,
  Scroll,
  Heart,
  Compass,
  Shield,
  Lamp,
  CircleDashed,
  Scale,
  Hourglass,
  Leaf,
  Droplets,
  Link2,
  Castle,
  Star,
  Moon,
  Sun,
  Bell,
  Globe,
} from '@lucide/vue'

defineProps<{ slotNumber: number; card?: { id: number; title: string; reversed: boolean } }>()
const symbols = [
  Feather,
  WandSparkles,
  BookOpen,
  Flower2,
  Crown,
  Scroll,
  Heart,
  Compass,
  Shield,
  Lamp,
  CircleDashed,
  Scale,
  Hourglass,
  Leaf,
  Droplets,
  Link2,
  Castle,
  Star,
  Moon,
  Sun,
  Bell,
  Globe,
]
const roman = [
  '0',
  'I',
  'II',
  'III',
  'IV',
  'V',
  'VI',
  'VII',
  'VIII',
  'IX',
  'X',
  'XI',
  'XII',
  'XIII',
  'XIV',
  'XV',
  'XVI',
  'XVII',
  'XVIII',
  'XIX',
  'XX',
  'XXI',
]
</script>

<template>
  <div class="tarot" :class="{ revealed: card }" aria-hidden="true">
    <div class="face back">
      <svg viewBox="0 0 160 250" fill="none" stroke="currentColor" stroke-width=".85">
        <rect x="6" y="6" width="148" height="238" rx="10" />
        <rect x="10" y="10" width="140" height="230" rx="8" opacity=".55" />
        <g
          v-for="i in 4"
          :key="i"
          :transform="'translate(80 125) scale(' + (i % 2 ? 1 : -1) + ' ' + (i < 3 ? 1 : -1) + ')'"
        >
          <path d="M66 87Q45 91 43 111M66 74Q36 80 27 111M66 60Q52 63 43 74M66 95Q54 97 51 111" />
          <path
            d="M64 76Q55 58 59 47Q65 62 64 76M51 82Q38 70 39 58Q48 66 51 82M41 91Q27 85 20 71Q35 75 41 91M33 102Q20 102 13 95Q27 94 33 102"
            fill="currentColor"
            opacity=".66"
          />
          <path d="M0 103L4 111L0 119L-4 111Z" fill="currentColor" />
          <path d="M-5 80L0 94L5 80L0 66Z" />
          <path d="M40 43L42 49L48 51L42 53L40 59L38 53L32 51L38 49Z" fill="currentColor" />
          <path d="M58 17V34M49 25H67M52 19L64 31M64 19L52 31" />
          <circle cx="20" cy="52" r="1.7" fill="currentColor" />
          <circle cx="24" cy="66" r="1" fill="currentColor" />
          <circle cx="56" cy="45" r="1.2" fill="currentColor" />
          <circle cx="26" cy="93" r="1.3" fill="currentColor" />
        </g>
        <g transform="translate(80 125)">
          <circle r="54" stroke-dasharray="1 4" stroke-width="2" />
          <circle r="49" />
          <circle r="44" opacity=".6" />
          <path
            v-for="ray in 48"
            :key="ray"
            :transform="'rotate(' + ray * 7.5 + ')'"
            :d="ray % 2 ? 'M0 29V39' : 'M0 28V43'"
          />
          <circle r="26" stroke-width="1.4" />
          <circle r="23" stroke-dasharray="1 2" />
          <path v-if="slotNumber === 1" fill="currentColor" d="M6 -18A19 19 0 1 0 17 8A16 16 0 0 1 6 -18Z" />
          <g v-else-if="slotNumber === 2" fill="currentColor">
            <circle r="10" />
            <path
              v-for="ray in 12"
              :key="ray"
              :transform="'rotate(' + ray * 30 + ')'"
              d="M-2 11L0 20L2 11Z"
            />
          </g>
          <path
            v-else
            fill="currentColor"
            d="M0 -20L4 -5L15 -14L7 -3L20 0L7 3L15 14L4 5L0 20L-4 5L-15 14L-7 3L-20 0L-7 -3L-15 -14L-4 -5Z"
          />
          <path d="M-67 0L-62 -3L-57 0L-62 3ZM67 0L62 -3L57 0L62 3Z" fill="currentColor" />
        </g>
      </svg>
    </div>
    <div v-if="card" class="face front" :class="{ reverse: card.reversed }">
      <span>{{ roman[card.id] }}</span>
      <div class="symbol"><component :is="symbols[card.id]" :stroke-width="1.2" /></div>
      <strong>{{ card.title }}</strong>
    </div>
  </div>
</template>

<style scoped>
.tarot {
  position: relative;
  aspect-ratio: 160/250;
  color: #eecb89;
  border-radius: 8%;
  box-shadow: 0 13px 17px #03041370;
  transform-style: preserve-3d;
}
.face {
  position: absolute;
  inset: 0;
  border-radius: 8%;
  border: 1px solid #f7d498;
  background: radial-gradient(ellipse at center, #403a79 0%, #231f54 56%, #151735 100%);
  backface-visibility: hidden;
  overflow: hidden;
}
.back svg {
  width: 100%;
  height: 100%;
}
.front {
  display: flex;
  align-items: center;
  justify-content: space-around;
  flex-direction: column;
  padding: 9% 5%;
  background: radial-gradient(ellipse at center, #ffefd1, #ecd0a2);
  border-color: #fff1cf;
  color: #372a4d;
  transform: rotateY(180deg);
}
.front:after {
  content: '';
  position: absolute;
  inset: 5%;
  border: 1px solid #775d52;
  border-radius: 6%;
}
.reverse {
  transform: rotateY(180deg) rotate(180deg);
}
.front span {
  font:
    19px Georgia,
    serif;
}
.front strong {
  font:
    600 clamp(15px, 2vw, 22px) 'Songti SC',
    'SimSun',
    serif;
}
.symbol {
  position: relative;
  width: 76%;
  aspect-ratio: 1;
  border: 1px solid #8c714d;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #4b3963;
}
.symbol:before {
  position: absolute;
  content: '';
  inset: 5%;
  border: 1px dashed #b28e5e;
  border-radius: 50%;
}
.symbol svg {
  width: 58%;
  height: 58%;
}
.revealed {
  transform: rotateY(180deg);
  animation: reveal 0.65s ease-out;
}
@keyframes reveal {
  from {
    transform: rotateY(0);
  }
}
@media (prefers-reduced-motion: reduce) {
  .revealed {
    animation: none;
  }
}
</style>
