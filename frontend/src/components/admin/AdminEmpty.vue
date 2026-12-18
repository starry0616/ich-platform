<script setup>
// 空卷：说明下一步，而不是一张灰色插画
defineProps({
  title: { type: String, default: '此卷尚无记录' },
  text: { type: String, default: '' }
})
</script>

<template>
  <div class="reg__empty">
    <b>{{ title }}</b>
    <span v-if="text">{{ text }}</span>
    <slot />
  </div>
</template>
