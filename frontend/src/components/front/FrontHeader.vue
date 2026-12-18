<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getUnreadCount } from '@/api/message'
import { ElMessage } from 'element-plus'
import SealMark from './SealMark.vue'

const router = useRouter()
const userStore = useUserStore()
const unreadCount = ref(0)
const open = ref(false)
const scrolled = ref(false)

const avatar = computed(() => userStore.user && userStore.user.avatar)
const avatarText = computed(() => (userStore.nickname || 'U').charAt(0).toUpperCase())

const NAV = [
  { to: '/', label: '首页', exact: true },
  { to: '/projects', label: '非遗项目' },
  { to: '/inheritors', label: '传承人' },
  { to: '/articles', label: '文化资讯' },
  { to: '/activities', label: '传承活动' },
  { to: '/ai', label: 'AI 问答' }
]

function onScroll() { scrolled.value = window.scrollY > 24 }
function toggle() { open.value = !open.value }
function close() { open.value = false }
function lockScroll(v) {
  if (typeof document === 'undefined') return
  document.documentElement.style.overflow = v ? 'hidden' : ''
}

async function loadUnread() {
  if (!userStore.isLoggedIn) return
  try {
    const res = await getUnreadCount()
    unreadCount.value = (res.data && res.data.unread) || 0
  } catch (e) { unreadCount.value = 0 }
}

function handleCommand(cmd) {
  const map = {
    logout: '/', admin: '/admin', profile: '/profile', apply: '/inheritor-apply',
    favorites: '/my-favorites', articles: '/my-articles', activities: '/my-activities'
  }
  if (cmd === 'logout') { userStore.logout(); ElMessage.success('已退出登录') }
  router.push(map[cmd] || '/')
}

watch(open, lockScroll)

onMounted(() => {
  loadUnread()
  window.addEventListener('scroll', onScroll, { passive: true })
})
onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
  lockScroll(false)
})
</script>

<template>
  <header class="fh" :class="{ 'is-scrolled': scrolled, 'is-open': open }">
    <div class="fh__inner wrap">
      <router-link to="/" class="fh__brand" aria-label="非遗数字博物馆 首页">
        <SealMark char="非" :size="30" />
        <span class="fh__word">非遗数字博物馆</span>
      </router-link>

      <nav class="fh__nav" aria-label="主导航">
        <router-link
          v-for="item in NAV"
          :key="item.to"
          :to="item.to"
          class="fh__item"
          :exact-active-class="item.exact ? 'is-active' : ''"
          :active-class="item.exact ? '' : 'is-active'"
        >{{ item.label }}</router-link>
      </nav>

      <div class="fh__side">
        <template v-if="userStore.isLoggedIn">
          <button class="fh__bell" type="button" aria-label="消息通知" @click="router.push('/messages')">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99">
              <el-icon><Bell /></el-icon>
            </el-badge>
          </button>
          <el-dropdown @command="handleCommand" popper-class="fh-dropdown">
            <button class="fh__user" type="button">
              <el-avatar :size="30" :src="avatar" class="fh__avatar">{{ avatarText }}</el-avatar>
              <span class="fh__uname">{{ userStore.nickname }}</span>
              <el-icon class="fh__caret"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="apply">传承人认证</el-dropdown-item>
                <el-dropdown-item command="favorites">我的收藏</el-dropdown-item>
                <el-dropdown-item command="articles">我的发布</el-dropdown-item>
                <el-dropdown-item command="activities">我的报名</el-dropdown-item>
                <el-dropdown-item v-if="userStore.isAdmin" command="admin" divided>管理后台</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>

        <template v-else>
          <router-link to="/login" class="fh__login">登录</router-link>
          <router-link to="/register" class="fh__join">注册</router-link>
        </template>

        <button class="fh__toggle" type="button" :aria-label="open ? '关闭菜单' : '打开菜单'" @click="toggle">
          <span></span><span></span>
        </button>
      </div>
    </div>

    <!-- 移动端全屏纸面菜单：Teleport 到 body，避开 header 的 backdrop-filter 包含块 -->
    <Teleport to="body">
    <transition name="sheet">
      <div v-if="open" class="fh__sheet">
        <nav class="fh__sheet-nav">
          <router-link
            v-for="(item, i) in NAV"
            :key="item.to"
            :to="item.to"
            class="fh__sheet-item"
            :exact-active-class="item.exact ? 'is-active' : ''"
            :active-class="item.exact ? '' : 'is-active'"
            :style="{ '--d': `${60 + i * 45}ms` }"
            @click="close"
          >
            <span class="fh__sheet-idx">{{ String(i + 1).padStart(2, '0') }}</span>
            <span class="fh__sheet-label">{{ item.label }}</span>
          </router-link>
        </nav>
        <div class="fh__sheet-foot">
          <template v-if="userStore.isLoggedIn">
            <router-link to="/profile" @click="close">个人中心</router-link>
            <router-link v-if="userStore.isAdmin" to="/admin" @click="close">管理后台</router-link>
          </template>
          <template v-else>
            <router-link to="/login" @click="close">登录</router-link>
            <router-link to="/register" @click="close">注册</router-link>
          </template>
        </div>
      </div>
    </transition>
    </Teleport>
  </header>
</template>

<style scoped>
.fh {
  position: fixed;
  inset: 0 0 auto 0;
  z-index: 80;
  background: rgba(245, 237, 221, .82);
  backdrop-filter: blur(14px) saturate(1.1);
  -webkit-backdrop-filter: blur(14px) saturate(1.1);
  border-bottom: 1px solid transparent;
  transition: background .45s var(--ease-out), border-color .45s var(--ease-out);
}
.fh.is-scrolled {
  background: rgba(245, 237, 221, .94);
  border-bottom-color: var(--line-gold);
}
.fh__inner {
  height: var(--header-h);
  display: flex;
  align-items: center;
  gap: clamp(16px, 3vw, 48px);
}
.fh__brand { display: inline-flex; align-items: center; gap: 12px; flex-shrink: 0; }
.fh__word {
  font-family: var(--font-serif);
  font-size: 17px;
  font-weight: 600;
  letter-spacing: .16em;
  color: var(--ink-900);
  white-space: nowrap;
}
.fh__nav { display: flex; align-items: center; gap: clamp(2px, 1.2vw, 10px); margin-left: auto; }
.fh__item {
  position: relative;
  padding: 8px 12px;
  font-size: var(--fs-sm);
  letter-spacing: .1em;
  color: var(--ink-500);
  transition: color .3s var(--ease-out);
  white-space: nowrap;
}
.fh__item::after {
  content: '';
  position: absolute;
  left: 12px; right: 12px; bottom: 2px;
  height: 1px;
  background: var(--cinnabar);
  transform: scaleX(0);
  transform-origin: right;
  transition: transform .4s var(--ease-out);
}
.fh__item:hover { color: var(--ink-900); }
.fh__item:hover::after { transform: scaleX(1); transform-origin: left; }
.fh__item.is-active { color: var(--cinnabar); }
.fh__item.is-active::after { transform: scaleX(1); }

.fh__side { display: flex; align-items: center; gap: 14px; flex-shrink: 0; }
.fh__bell {
  display: grid; place-items: center;
  width: 34px; height: 34px;
  background: none; border: 0; cursor: pointer;
  color: var(--ink-500);
  transition: color .25s;
}
.fh__bell:hover { color: var(--cinnabar); }
.fh__bell :deep(.el-badge__content) { font-size: 10px; height: 15px; padding: 0 4px; }

.fh__user {
  display: inline-flex; align-items: center; gap: 8px;
  background: none; border: 0; cursor: pointer;
  font-size: var(--fs-sm); color: var(--ink-700);
  padding: 2px;
}
.fh__avatar { background: var(--paper-200); color: var(--cinnabar-deep); font-family: var(--font-serif); }
.fh__uname { max-width: 96px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.fh__caret { font-size: 11px; color: var(--ink-300); }

.fh__login {
  font-size: var(--fs-sm);
  letter-spacing: .12em;
  color: var(--ink-600);
  padding: 8px 4px;
  border-bottom: 1px solid transparent;
  transition: color .25s, border-color .25s;
}
.fh__login:hover { color: var(--cinnabar); border-bottom-color: var(--cinnabar); }
.fh__join {
  font-size: var(--fs-xs);
  letter-spacing: .16em;
  color: var(--ink-800);
  border: 1px solid var(--line);
  padding: 7px 16px;
  transition: all .35s var(--ease-out);
}
.fh__join:hover { background: var(--cinnabar); border-color: var(--cinnabar); color: var(--paper-50); }

.fh__toggle {
  display: none;
  width: 38px; height: 38px;
  background: none; border: 0; cursor: pointer;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
}
.fh__toggle span {
  display: block;
  width: 20px; height: 1.5px;
  background: var(--ink-800);
  transition: transform .35s var(--ease-out), opacity .3s;
}
.fh.is-open .fh__toggle span:first-child { transform: translateY(4px) rotate(45deg); }
.fh.is-open .fh__toggle span:last-child { transform: translateY(-3.5px) rotate(-45deg); }

/* 全屏菜单 */
.fh__sheet {
  position: fixed;
  inset: var(--header-h) 0 0 0;
  z-index: 79;
  background: var(--paper-100);
  display: flex;
  flex-direction: column;
  padding: clamp(24px, 6vw, 48px) var(--gutter) 32px;
  overflow-y: auto;
}
.fh__sheet-nav { display: flex; flex-direction: column; }
.fh__sheet-item {
  display: flex;
  align-items: baseline;
  gap: 16px;
  padding: 18px 0;
  border-bottom: 1px solid var(--line);
  animation: sheet-in .55s var(--ease-out) both;
  animation-delay: var(--d, 0ms);
}
@keyframes sheet-in {
  from { opacity: 0; transform: translateY(16px); }
  to   { opacity: 1; transform: none; }
}
.fh__sheet-item.is-active .fh__sheet-label { color: var(--cinnabar); }
.fh__sheet-item.is-active .fh__sheet-idx { color: var(--cinnabar); }
.fh__sheet-idx {
  font-family: var(--font-serif);
  font-size: var(--fs-2xs);
  color: var(--ink-300);
  letter-spacing: .1em;
  min-width: 22px;
}
.fh__sheet-label {
  font-family: var(--font-serif);
  font-size: clamp(24px, 7vw, 34px);
  letter-spacing: .12em;
  color: var(--ink-900);
}
.fh__sheet-foot {
  margin-top: auto;
  padding-top: 32px;
  display: flex;
  gap: 24px;
  font-size: var(--fs-sm);
  letter-spacing: .12em;
  color: var(--ink-500);
}
.fh__sheet-foot a { border-bottom: 1px solid var(--line); padding-bottom: 3px; }
.sheet-enter-active, .sheet-leave-active { transition: opacity .35s var(--ease-out); }
.sheet-enter-from, .sheet-leave-to { opacity: 0; }


@media (max-width: 1080px) {
  .fh__nav { display: none; }
  .fh__toggle { display: flex; }
  .fh__login, .fh__uname, .fh__caret { display: none; }
  .fh__side { margin-left: auto; }
}
@media (max-width: 640px) {
  .fh__word { font-size: 15px; letter-spacing: .12em; }
  .fh__join { padding: 6px 12px; }
}
</style>




