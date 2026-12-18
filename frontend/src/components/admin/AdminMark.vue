<script setup>
// 状态印记：pending 为朱砂方印，其余为带点的墨字
defineProps({
  tone: { type: String, default: 'neutral' },
  label: { type: String, default: '' },
  plain: { type: Boolean, default: false }
})
</script>

<template>
  <span class="mark" :class="[`mark--${tone}`, { 'mark--plain': plain }]">
    <slot>{{ label }}</slot>
  </span>
</template>
