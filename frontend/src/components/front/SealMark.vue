<script setup>
// 朱砂印章：用于品牌标记与章节落款
const props = defineProps({
  char: { type: String, default: '非' },
  size: { type: [Number, String], default: 34 },
  tone: { type: String, default: 'cinnabar' } // cinnabar | pine | gold
})
const px = typeof props.size === 'number' ? `${props.size}px` : props.size
</script>

<template>
  <span class="seal-mark" :class="`seal-mark--${tone}`" :style="{ width: px, height: px, fontSize: `calc(${px} * 0.5)` }">
    <span class="seal-mark__inner">{{ char }}</span>
  </span>
</template>

<style scoped>
.seal-mark {
  display: inline-grid;
  place-items: center;
  flex-shrink: 0;
  color: #fcf8f0;
  font-family: var(--font-serif);
  font-weight: 600;
  line-height: 1;
  letter-spacing: 0;
  position: relative;
  transform: rotate(-1.4deg);
  user-select: none;
}
.seal-mark::after {
  content: '';
  position: absolute;
  inset: 3px;
  border: 1px solid currentColor;
  opacity: .45;
  pointer-events: none;
}
.seal-mark__inner { transform: translateY(1px); }
.seal-mark--cinnabar { background: var(--cinnabar); box-shadow: 0 2px 10px rgba(165, 43, 38, .25); }
.seal-mark--pine { background: var(--pine); box-shadow: 0 2px 10px rgba(19, 36, 31, .25); }
.seal-mark--gold { background: var(--gold); box-shadow: 0 2px 10px rgba(125, 98, 47, .25); }
</style>
