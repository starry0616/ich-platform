<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' }
})

const route = useRoute()
const userStore = useUserStore()

const user = computed(() => userStore.user || {})
const displayName = computed(() => user.value.nickname || user.value.username || '馆友')
const monogram = computed(() => displayName.value.charAt(0).toUpperCase())
const roleLabel = computed(() => ({
  ROLE_ADMIN: '平台管理员',
  ROLE_INHERITOR: '认证传承人',
  ROLE_USER: '注册馆友'
}[user.value.roleCode] || '注册馆友'))

const NAV = [
  { to: '/profile', label: '个人资料', tag: '档案' },
  { to: '/my-favorites', label: '我的收藏', tag: '馆藏' },
  { to: '/my-articles', label: '我的发布', tag: '投稿' },
  { to: '/my-activities', label: '我的报名', tag: '凭证' },
  { to: '/messages', label: '消息通知', tag: '信笺' }
]
</script>

<template>
  <div class="uc">
    <div class="wrap">
      <nav class="uc__crumb" aria-label="位置">
        <router-link to="/">首页</router-link>
        <span>/</span>
        <router-link to="/profile">个人中心</router-link>
        <span>/</span>
        <span class="is-current">{{ title }}</span>
      </nav>

      <div class="uc__grid">
        <aside class="uc__side">
          <div class="passport">
            <div class="passport__top">
              <div class="passport__seal">{{ monogram }}</div>
              <div class="passport__who">
                <strong>{{ displayName }}</strong>
                <span>@{{ user.username || 'user' }}</span>
              </div>
            </div>
            <div class="passport__role">
              <span>身份</span>
              <em>{{ roleLabel }}</em>
            </div>
          </div>

          <nav class="uc__nav" aria-label="个人中心栏目">
            <router-link
              v-for="item in NAV"
              :key="item.to"
              :to="item.to"
              class="uc__nav-item"
              :class="{ 'is-active': route.path === item.to }"
            >
              <span>{{ item.label }}</span>
              <em>{{ item.tag }}</em>
            </router-link>
          </nav>

          <router-link to="/inheritor-apply" class="uc__apply-link">
            <strong>传承人认证</strong>
            <span>提交技艺履历与资质建档</span>
          </router-link>
        </aside>

        <section class="uc__panel">
          <header class="uc__panel-head">
            <div>
              <h1>{{ title }}</h1>
              <p v-if="subtitle">{{ subtitle }}</p>
            </div>
            <div class="uc__panel-actions"><slot name="actions" /></div>
          </header>
          <div class="uc__panel-body">
            <slot />
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
.uc { padding: clamp(24px, 3.5vw, 44px) 0 clamp(64px, 8vw, 104px); }
.uc__crumb {
  display: flex; flex-wrap: wrap; gap: 8px; font-size: var(--fs-2xs); color: var(--ink-400);
  letter-spacing: .1em; padding-bottom: 18px; border-bottom: 1px solid var(--line); margin-bottom: clamp(24px, 3vw, 36px);
}
.uc__crumb a:hover { color: var(--cinnabar); }
.uc__crumb .is-current { color: var(--ink-700); }

.uc__grid {
  display: grid;
  grid-template-columns: 252px minmax(0, 1fr);
  gap: clamp(24px, 3.6vw, 48px);
  align-items: start;
}

.uc__side { display: flex; flex-direction: column; gap: 16px; position: sticky; top: calc(var(--header-h) + 24px); }

.passport {
  background: var(--pine-deep);
  color: var(--paper-50);
  padding: 20px;
  border-top: 2px solid var(--gold);
}
.passport__top { display: flex; align-items: center; gap: 14px; }
.passport__seal {
  width: 48px; height: 48px; flex-shrink: 0;
  display: grid; place-items: center;
  background: var(--cinnabar);
  color: var(--paper-50);
  font-family: var(--font-serif);
  font-size: 22px;
  border: 1px solid rgba(252, 248, 240, .24);
}
.passport__who { min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.passport__who strong { font-family: var(--font-serif); font-size: var(--fs-md); letter-spacing: .06em; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.passport__who span { font-family: var(--font-mono); font-size: 11px; color: rgba(245, 237, 221, .58); }
.passport__role {
  margin-top: 16px; padding-top: 12px; border-top: 1px solid rgba(245, 237, 221, .14);
  display: flex; justify-content: space-between; align-items: center; font-size: 11.5px;
}
.passport__role span { color: rgba(245, 237, 221, .56); letter-spacing: .12em; }
.passport__role em { font-style: normal; color: var(--gold-light); letter-spacing: .08em; }

.uc__nav {
  background: var(--paper-50);
  border: 1px solid var(--line);
  display: flex;
  flex-direction: column;
}
.uc__nav-item {
  display: flex; align-items: center; justify-content: space-between;
  padding: 13px 18px;
  font-size: var(--fs-sm);
  color: var(--ink-600);
  border-bottom: 1px solid var(--line-soft);
  border-left: 2px solid transparent;
  transition: all .2s;
}
.uc__nav-item:last-child { border-bottom: 0; }
.uc__nav-item em { font-style: normal; font-size: 11px; color: var(--ink-300); letter-spacing: .1em; }
.uc__nav-item:hover { color: var(--ink-900); background: rgba(245, 237, 221, .5); }
.uc__nav-item.is-active {
  color: var(--cinnabar);
  background: rgba(165, 43, 38, .04);
  border-left-color: var(--cinnabar);
  font-weight: 600;
}
.uc__nav-item.is-active em { color: var(--cinnabar); }

.uc__apply-link {
  display: flex; flex-direction: column; gap: 4px;
  padding: 14px 18px;
  background: rgba(252, 248, 240, .6);
  border: 1px solid var(--line-gold);
  transition: border-color .25s;
}
.uc__apply-link:hover { border-color: var(--cinnabar); }
.uc__apply-link strong { font-family: var(--font-serif); font-size: var(--fs-sm); letter-spacing: .1em; color: var(--ink-900); }
.uc__apply-link span { font-size: 11.5px; color: var(--ink-400); }

.uc__panel {
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-top: 2px solid var(--gold);
  min-width: 0;
}
.uc__panel-head {
  display: flex; flex-wrap: wrap; align-items: flex-end; justify-content: space-between; gap: 12px 20px;
  padding: clamp(20px, 2.6vw, 28px) clamp(20px, 3vw, 32px) 18px;
  border-bottom: 1px solid var(--line-soft);
}
.uc__panel-head h1 { font-size: clamp(22px, 2.4vw, 28px); letter-spacing: .12em; line-height: 1.2; }
.uc__panel-head p { margin-top: 6px; font-size: var(--fs-xs); color: var(--ink-400); }
.uc__panel-body { padding: clamp(20px, 2.6vw, 28px) clamp(20px, 3vw, 32px) clamp(24px, 3vw, 36px); }

@media (max-width: 960px) {
  .uc__grid { grid-template-columns: 1fr; }
  .uc__side { position: static; }
  .uc__nav { flex-direction: row; flex-wrap: wrap; }
  .uc__nav-item { flex: 1 1 auto; border-bottom: 0; border-left: 0; border-bottom: 2px solid transparent; padding: 10px 14px; justify-content: center; gap: 6px; }
  .uc__nav-item em { display: none; }
  .uc__nav-item.is-active { border-left-color: transparent; border-bottom-color: var(--cinnabar); }
}
</style>
