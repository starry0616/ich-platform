// Lenis 平滑滚动封装：尊重 prefers-reduced-motion
import { onMounted, onBeforeUnmount } from 'vue'
import Lenis from 'lenis'

export function useLenis() {
  let lenis = null
  let rafId = 0

  onMounted(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
    lenis = new Lenis({ duration: 1.05, lerp: 0.09, smoothWheel: true, wheelMultiplier: 0.95 })
    const raf = (time) => {
      lenis.raf(time)
      rafId = requestAnimationFrame(raf)
    }
    rafId = requestAnimationFrame(raf)
  })

  onBeforeUnmount(() => {
    cancelAnimationFrame(rafId)
    if (lenis) lenis.destroy()
    lenis = null
  })

  function scrollToTop() {
    if (lenis) lenis.scrollTo(0, { immediate: true })
    else window.scrollTo(0, 0)
  }

  return { scrollToTop }
}
