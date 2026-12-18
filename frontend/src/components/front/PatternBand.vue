<script setup>
// 传统纹样：回纹（边饰带）、云纹（角饰）、山水（暗纹）
// 全部以 currentColor 描边，由父级控制颜色与透明度，避免抢戏。
const props = defineProps({
  variant: { type: String, default: 'hui' }, // hui | yun | shan
  uid: { type: String, default: '' }
})
const id = props.uid || `${props.variant}-${Math.random().toString(36).slice(2, 7)}`
</script>

<template>
  <div class="pat" :class="`pat--${variant}`" aria-hidden="true">
    <!-- 回纹：连续方胜回环 -->
    <svg v-if="variant === 'hui'" class="pat__svg" width="100%" height="18" preserveAspectRatio="none">
      <defs>
        <pattern :id="id" width="18" height="18" patternUnits="userSpaceOnUse">
          <path d="M0 18 V0 H18 V18 H7 V7 H13 V13" fill="none" stroke="currentColor" stroke-width="1.1" />
        </pattern>
      </defs>
      <rect width="100%" height="18" :fill="`url(#${id})`" />
    </svg>

    <!-- 云纹：如意云头 -->
    <svg v-else-if="variant === 'yun'" class="pat__svg" viewBox="0 0 120 60" width="120" height="60">
      <g fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round">
        <path d="M14 48 C6 48 1 42 1 35 C1 28 6 23 13 23 C15 14 23 8 32 8 C40 8 47 12 50 19 C52 18 54 18 56 18 C65 18 72 25 72 34 C72 42 66 48 58 48 Z" />
        <path d="M58 48 C58 42 63 38 69 38 C75 38 80 42 80 48" />
        <path d="M80 48 C80 44 84 41 88 41 C92 41 96 44 96 48" />
        <circle cx="28" cy="27" r="6" />
        <circle cx="28" cy="27" r="2" />
      </g>
    </svg>

    <!-- 山水：层叠远山与水线 -->
    <svg v-else class="pat__svg" viewBox="0 0 400 160" preserveAspectRatio="none">
      <g fill="none" stroke="currentColor" stroke-width="1.1" stroke-linejoin="round">
        <path d="M0 132 L52 58 L96 108 L146 30 L206 118 L252 70 L312 132 Z" />
        <path d="M0 146 L64 100 L124 138 L188 96 L248 148 L306 112 L400 146" opacity=".6" />
        <path d="M0 156 H400" opacity=".35" />
        <path d="M0 150 H120" opacity=".2" />
        <path d="M300 152 H400" opacity=".2" />
      </g>
    </svg>
  </div>
</template>

<style scoped>
.pat { display: block; pointer-events: none; user-select: none; }
.pat__svg { display: block; width: 100%; height: auto; }
.pat--hui { color: var(--gold-light); }
.pat--yun { color: var(--gold-light); }
.pat--shan { color: var(--gold-light); }
.pat--shan .pat__svg { height: 100%; }
</style>
