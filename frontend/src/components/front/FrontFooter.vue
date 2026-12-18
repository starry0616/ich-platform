<script setup>
import SealMark from './SealMark.vue'
import PatternBand from './PatternBand.vue'

const COLS = [
  { title: '馆藏', items: [
    { to: '/projects', label: '非遗项目' },
    { to: '/inheritors', label: '传承人' },
    { to: '/articles', label: '文化资讯' },
    { to: '/activities', label: '传承活动' }
  ]},
  { title: '参与', items: [
    { to: '/ai', label: 'AI 问答' },
    { to: '/inheritor-apply', label: '传承人认证' },
    { to: '/profile', label: '个人中心' },
    { to: '/register', label: '注册账号' }
  ]}
]
</script>

<template>
  <footer class="ff">
    <div class="ff__band"><PatternBand variant="hui" /></div>
    <div class="wrap">
      <div class="ff__top">
        <div class="ff__brand">
          <div class="ff__logo">
            <SealMark char="非" :size="30" tone="gold" />
            <span>非遗数字博物馆</span>
          </div>
          <p class="ff__desc">
            以数字技术记录技艺、以互动体验连接人群。<br />
            让每一项非遗，都能被看见、被理解、被传承。
          </p>
        </div>

        <div class="ff__cols">
          <div v-for="col in COLS" :key="col.title" class="ff__col">
            <div class="ff__title">{{ col.title }}</div>
            <router-link v-for="it in col.items" :key="it.to" :to="it.to" class="ff__link">{{ it.label }}</router-link>
          </div>
        </div>

        <div class="ff__art" aria-hidden="true">
          <span class="ff__brush">守艺传心</span>
          <span class="ff__rule"></span>
        </div>
      </div>

      <div class="ff__bottom">
        <span>© 2026 非遗数字博物馆 · 本科毕业设计</span>
        <span class="ff__tech">Spring Boot · Vue 3 · Element Plus</span>
      </div>
    </div>
  </footer>
</template>

<style scoped>
.ff {
  background: var(--pine-deep);
  color: rgba(245, 237, 221, .62);
  padding: clamp(48px, 7vw, 88px) 0 28px;
  position: relative;
  overflow: hidden;
}
.ff__band {
  position: absolute;
  top: 0; left: 0; right: 0;
  opacity: .22;
  pointer-events: none;
}
.ff::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: radial-gradient(circle at 82% 18%, rgba(168, 133, 63, .16), transparent 55%);
  pointer-events: none;
}
.ff__top {
  position: relative;
  display: grid;
  grid-template-columns: minmax(240px, 1.1fr) auto auto;
  gap: clamp(28px, 6vw, 88px);
  align-items: start;
  padding-bottom: clamp(32px, 4vw, 56px);
  border-bottom: 1px solid rgba(245, 237, 221, .14);
}
.ff__logo { display: flex; align-items: center; gap: 12px; margin-bottom: 18px; }
.ff__logo span:last-child {
  font-family: var(--font-serif);
  font-size: 17px;
  letter-spacing: .16em;
  color: var(--paper-50);
}
.ff__desc { font-size: var(--fs-sm); line-height: 2; letter-spacing: .04em; max-width: 34em; }

.ff__cols { display: flex; gap: clamp(32px, 5vw, 72px); }
.ff__col { display: flex; flex-direction: column; gap: 10px; }
.ff__title {
  font-size: var(--fs-2xs);
  letter-spacing: .3em;
  color: var(--gold-light);
  margin-bottom: 6px;
}
.ff__link {
  font-size: var(--fs-sm);
  letter-spacing: .08em;
  color: rgba(245, 237, 221, .58);
  transition: color .25s;
  width: fit-content;
}
.ff__link:hover { color: var(--paper-50); }

.ff__art { display: flex; align-items: flex-start; gap: 14px; height: 148px; }
.ff__brush {
  writing-mode: vertical-rl;
  font-family: var(--font-brush);
  font-size: 28px;
  letter-spacing: .12em;
  color: rgba(205, 178, 122, .8);
  line-height: 1.1;
}
.ff__rule { width: 1px; height: 100%; background: linear-gradient(to bottom, var(--gold), transparent); }

.ff__bottom {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  justify-content: space-between;
  padding-top: 22px;
  font-size: var(--fs-2xs);
  letter-spacing: .08em;
  color: rgba(245, 237, 221, .34);
}
.ff__tech { font-family: var(--font-mono); letter-spacing: .04em; }

@media (max-width: 900px) {
  .ff__top { grid-template-columns: 1fr; gap: 36px; }
  .ff__art { display: none; }
  .ff__cols { gap: 48px; }
}
</style>


