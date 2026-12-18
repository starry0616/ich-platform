// 滚动揭示指令：进入视口时加 is-in，只触发一次
// 用法：v-reveal / v-reveal:left / v-reveal:right / v-reveal:scale / v-reveal:img / v-reveal="120"
// 序列：v-reveal.seq —— 容器进入视口后，子项按 --seq-i 依次落位（用于本身有顺序的内容：展线 / 流程 / 年表）
let observer = null

function ensureObserver() {
  if (observer) return observer
  observer = new IntersectionObserver(
    (entries) => {
      entries.forEach((entry) => {
        if (!entry.isIntersecting) return
        entry.target.classList.add('is-in')
        observer.unobserve(entry.target)
      })
    },
    { rootMargin: '0px 0px -10% 0px', threshold: 0.06 }
  )
  return observer
}

export const revealDirective = {
  mounted(el, binding) {
    const mods = binding.modifiers || {}
    // 同时支持 v-reveal:img（参数写法）与 v-reveal.img（修饰符写法）
    const isImg = mods.img || binding.arg === 'img'
    const isSeq = mods.seq || binding.arg === 'seq'
    if (isSeq) {
      el.classList.add('reveal-seq')
      Array.from(el.children).forEach((child, i) => child.style.setProperty('--seq-i', String(i)))
    } else if (isImg) {
      el.classList.add('reveal-img')
    } else {
      el.classList.add('reveal')
      if (mods.left) el.classList.add('reveal--left')
      if (mods.right) el.classList.add('reveal--right')
      if (mods.scale) el.classList.add('reveal--scale')
    }
    if (typeof binding.value === 'number') {
      el.style.setProperty('--reveal-delay', `${binding.value}ms`)
    }
    if (typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      el.classList.add('is-in')
      return
    }
    ensureObserver().observe(el)
  },
  unmounted(el) {
    if (observer) observer.unobserve(el)
  }
}

export default revealDirective

