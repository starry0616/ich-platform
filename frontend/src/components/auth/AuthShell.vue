<script setup>
import SealMark from '@/components/front/SealMark.vue'
import PatternBand from '@/components/front/PatternBand.vue'

const ART_IMG = '/uploads/real/project-35-suxiu.jpg'

defineProps({
  quote: { type: String, default: '一针一线，皆是光阴。' },
  brush: { type: String, default: '守艺' }
})
</script>

<template>
  <div class="auth">
    <aside class="auth__art">
      <img class="auth__img" :src="ART_IMG" alt="苏绣龙袍绣片" />
      <div class="auth__veil"></div>
      <div class="auth__copy">
        <span class="auth__brush vert">{{ brush }}</span>
        <p class="auth__quote">{{ quote }}</p>
      </div>
      <div class="auth__frame" aria-hidden="true"></div>
      <div class="auth__band" aria-hidden="true"><PatternBand variant="hui" /></div>
    </aside>

    <main class="auth__panel">
      <div class="auth__box">
        <router-link to="/" class="auth__brand">
          <SealMark char="非" :size="32" />
          <span>非遗数字博物馆</span>
        </router-link>

        <slot />

        <div class="auth__back">
          <router-link to="/" class="link-line">返回首页</router-link>
        </div>
      </div>
    </main>
  </div>
</template>

<style scoped>
.auth {
  min-height: 100vh;
  display: grid;
  grid-template-columns: minmax(0, 46fr) minmax(0, 54fr);
  background: var(--paper-100);
}

/* ---------- 左侧绣片 ---------- */
.auth__art { position: relative; overflow: hidden; min-height: 100vh; }
.auth__img {
  position: absolute; inset: 0;
  width: 100%; height: 100%;
  object-fit: cover;
  object-position: 53% 45%;
  animation: auth-zoom 9s var(--ease-out) both;
}
@keyframes auth-zoom {
  from { transform: scale(1.24); }
  to   { transform: scale(1.14); }
}
.auth__veil {
  position: absolute; inset: 0;
  background:
    linear-gradient(to top, rgba(18, 23, 26, .82) 0%, rgba(18, 23, 26, .18) 45%, rgba(18, 23, 26, .32) 100%),
    linear-gradient(to right, rgba(165, 43, 38, .18), transparent 60%);
}
.auth__band {
  position: absolute;
  left: 0; right: 0; bottom: 0;
  opacity: .3;
  pointer-events: none;
}
.auth__frame {
  position: absolute;
  inset: 22px;
  border: 1px solid rgba(245, 237, 221, .28);
  pointer-events: none;
}
.auth__copy {
  position: absolute;
  left: clamp(24px, 4vw, 56px);
  bottom: clamp(28px, 5vh, 60px);
  right: clamp(24px, 4vw, 56px);
  display: flex;
  align-items: flex-end;
  gap: clamp(16px, 2vw, 26px);
  color: var(--paper-50);
}
.auth__brush {
  font-family: var(--font-brush);
  font-size: clamp(48px, 6vw, 82px);
  line-height: .95;
  letter-spacing: .08em;
  color: var(--paper-50);
  text-shadow: 0 2px 24px rgba(0, 0, 0, .35);
}
.auth__quote {
  font-family: var(--font-serif);
  font-size: var(--fs-sm);
  letter-spacing: .26em;
  color: rgba(245, 237, 221, .82);
  padding-bottom: 8px;
  text-shadow: 0 1px 16px rgba(0, 0, 0, .55);
}

/* ---------- 右侧表单 ---------- */
.auth__panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: clamp(28px, 5vw, 72px);
  position: relative;
}
.auth__panel::before {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  background: radial-gradient(circle at 78% 12%, rgba(168, 133, 63, .12), transparent 55%);
}
.auth__box {
  width: 100%;
  max-width: 420px;
  position: relative;
}
.auth__brand {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  margin-bottom: clamp(32px, 6vh, 64px);
}
.auth__brand span:last-child {
  font-family: var(--font-serif);
  font-size: 16px;
  letter-spacing: .16em;
  color: var(--ink-900);
}
.auth__back { margin-top: 40px; padding-top: 20px; border-top: 1px solid var(--line); }

@media (max-width: 900px) {
  .auth { grid-template-columns: 1fr; }
  .auth__art { min-height: 0; height: 34vh; }
  .auth__copy { left: 22px; bottom: 22px; right: 22px; gap: 12px; }
  .auth__brush { font-size: 44px; }
  .auth__quote { font-size: var(--fs-2xs); max-height: 120px; }
  .auth__frame { inset: 12px; }
  .auth__panel { padding: 36px 22px 48px; align-items: flex-start; }
  .auth__box { max-width: 460px; margin: 0 auto; }
  .auth__brand { margin-bottom: 30px; }
}
</style>






