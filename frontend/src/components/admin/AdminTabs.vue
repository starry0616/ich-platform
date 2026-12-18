<script setup>
// 台账页签：文字 + 一条会滑动的朱砂线（随当前页签移动），待决数用等宽数字缀后
import { ref, reactive, computed, watch, nextTick, onMounted, onBeforeUnmount } from 'vue'

const props = defineProps({
  modelValue: { type: [String, Number], default: undefined },
  tabs: { type: Array, required: true }
})
const emit = defineEmits(['update:modelValue', 'change'])

const tabsEl = ref(null)
const ink = reactive({ x: 0, w: 0, ready: false })
const tabRefs = new Map()
let resizeObserver = null
let settleTimer = 0

function setTabRef(value, el) {
  if (el) tabRefs.set(String(value), el)
  else tabRefs.delete(String(value))
}

function moveInk() {
  const el = tabRefs.get(String(props.modelValue))
  // 表格重载等瞬时不布局会测到 0，这类值不采信，避免朱砂线先跳回首页签再滑回
  if (!el || !el.isConnected || el.offsetWidth === 0) return
  const x = el.offsetLeft
  const w = el.offsetWidth
  if (x !== ink.x) ink.x = x
  if (w !== ink.w) ink.w = w
  ink.ready = true
}

const inkStyle = computed(() => ({
  transform: `translateX(${ink.x}px)`,
  width: `${ink.w}px`,
  opacity: ink.ready ? 1 : 0
}))

watch(() => [props.modelValue, props.tabs], () => nextTick(moveInk), { immediate: true, deep: true })

onMounted(() => {
  // 首次测量可能早于字体与页面转场完成：挂载后、下一帧、字体就绪、转场结束各校准一次
  nextTick(() => { moveInk(); requestAnimationFrame(moveInk) })
  if (typeof document !== 'undefined' && document.fonts && document.fonts.ready) document.fonts.ready.then(moveInk)
  settleTimer = window.setTimeout(moveInk, 420)
  if (typeof ResizeObserver !== 'undefined' && tabsEl.value) {
    resizeObserver = new ResizeObserver(moveInk)
    resizeObserver.observe(tabsEl.value)
  }
})

onBeforeUnmount(() => {
  window.clearTimeout(settleTimer)
  if (resizeObserver) resizeObserver.disconnect()
})

function pick(value) {
  emit('update:modelValue', value)
  emit('change', value)
}
</script>

<template>
  <div class="reg__bar">
    <nav class="reg__tabs" role="tablist" ref="tabsEl">
      <button
        v-for="t in tabs"
        :key="String(t.value)"
        :ref="(el) => setTabRef(t.value, el)"
        type="button"
        role="tab"
        class="reg__tab"
        :class="{ 'is-active': modelValue === t.value }"
        :aria-selected="modelValue === t.value"
        @click="pick(t.value)"
      >
        {{ t.label }}<em v-if="t.count !== undefined && t.count !== null">{{ t.count }}</em>
      </button>
      <span class="reg__tab-ink" :style="inkStyle" aria-hidden="true"></span>
    </nav>
    <div v-if="$slots.tools" class="reg__tools">
      <slot name="tools" />
    </div>
  </div>
</template>
