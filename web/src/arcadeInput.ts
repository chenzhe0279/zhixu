import { onMounted, onUnmounted, watch } from 'vue'

// The game clock only advances while the arcade is playing.
export function useClock(playing: () => boolean, step: (seconds: number) => void) {
  let frame = 0
  let previous = 0
  function tick(now: number) {
    if (!playing()) return
    const dt = Math.max(0, Math.min(0.05, (now - previous) / 1000))
    previous = now
    step(dt)
    frame = requestAnimationFrame(tick)
  }
  watch(playing, (active) => {
    cancelAnimationFrame(frame)
    if (active) {
      previous = performance.now()
      frame = requestAnimationFrame(tick)
    }
  })
  onUnmounted(() => cancelAnimationFrame(frame))
}

export function useKeys(playing: () => boolean, action: (key: string) => boolean) {
  function key(event: KeyboardEvent) {
    if (!playing() || event.ctrlKey || event.metaKey || event.altKey) return
    if (action(event.key)) event.preventDefault()
  }
  onMounted(() => window.addEventListener('keydown', key))
  onUnmounted(() => window.removeEventListener('keydown', key))
}

export function swipe(move: (key: string) => void) {
  let origin: { x: number; y: number; id: number } | undefined
  return {
    pointerdown(e: PointerEvent) {
      if (!e.isPrimary) return
      origin = { x: e.clientX, y: e.clientY, id: e.pointerId }
      ;(e.currentTarget as HTMLElement).setPointerCapture(e.pointerId)
    },
    pointerup(e: PointerEvent) {
      if (!origin || origin.id !== e.pointerId) return
      const x = e.clientX - origin.x
      const y = e.clientY - origin.y
      origin = undefined
      if (Math.max(Math.abs(x), Math.abs(y)) < 15) return
      move(Math.abs(x) > Math.abs(y) ? (x > 0 ? 'ArrowRight' : 'ArrowLeft') : y > 0 ? 'ArrowDown' : 'ArrowUp')
    },
    pointercancel() {
      origin = undefined
    },
  }
}
