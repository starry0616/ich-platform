<script setup>
import { watch } from 'vue'
import { useRoute } from 'vue-router'
import FrontHeader from './front/FrontHeader.vue'
import FrontFooter from './front/FrontFooter.vue'
import { useLenis } from '@/composables/useLenis'

const route = useRoute()
const { scrollToTop } = useLenis()

watch(() => route.path, () => {
  // 路由切换后回到顶部，避免上一页的滚动位置带到下一页
  requestAnimationFrame(() => scrollToTop())
})
</script>

<template>
  <div class="front-layout">
    <FrontHeader />
    <main class="front-main">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" :key="route.path" />
        </transition>
      </router-view>
    </main>
    <FrontFooter />
  </div>
</template>

<style scoped>
.front-layout {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}
.front-main { flex: 1; padding-top: var(--header-h); }
</style>
