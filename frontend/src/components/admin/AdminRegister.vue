<script setup>
// 馆务台账页壳：一条文武线题头 + 卷首计数 + 主操作，正文由各页自己编排
defineProps({
  title: { type: String, required: true },
  note: { type: String, default: '' }
})
</script>

<template>
  <section class="reg">
    <header class="reg__head">
      <div class="reg__intro">
        <h1 class="reg__title">{{ title }}</h1>
        <p v-if="note" class="reg__note">{{ note }}</p>
      </div>
      <div v-if="$slots.actions || $slots.stats" class="reg__side">
        <div v-if="$slots.stats" class="reg__stats"><slot name="stats" /></div>
        <div v-if="$slots.actions" class="reg__actions"><slot name="actions" /></div>
      </div>
    </header>
    <div class="reg__body">
      <slot />
    </div>
  </section>
</template>
