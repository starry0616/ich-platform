<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import SealMark from './front/SealMark.vue'
import '@/assets/styles/admin.css'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const drawerOpen = ref(false)

const SECTION_LABELS = {
  '/admin': '数据概览',
  '/admin/projects': '非遗项目管理',
  '/admin/inheritors': '传承人管理',
  '/admin/articles': '资讯管理',
  '/admin/activities': '活动管理',
  '/admin/users': '用户管理',
  '/admin/comments': '评论与举报',
  '/admin/knowledge': 'AI 知识库',
  '/admin/ai-settings': 'AI 模型设置',
  '/admin/categories': '非遗类别',
  '/admin/banners': '轮播图管理',
  '/admin/logs': '日志审计'
}
const currentLabel = computed(() => SECTION_LABELS[route.path] || '管理后台')
const activeMenu = computed(() => (route.path === '/admin' ? '/admin' : route.path))
const avatarText = computed(() => (userStore.nickname || 'A').charAt(0).toUpperCase())

function handleCmd(cmd) {
  if (cmd === 'home') router.push('/')
  else if (cmd === 'logout') {
    userStore.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}
watch(() => route.fullPath, () => { drawerOpen.value = false })
</script>

<template>
  <el-container class="admin-layout">
    <div v-if="drawerOpen" class="aside-mask" @click="drawerOpen = false"></div>

    <el-aside width="232px" class="aside" :class="{ open: drawerOpen }">
      <div class="aside-logo">
        <SealMark char="非" :size="30" tone="gold" />
        <div class="logo-text">
          <strong>非遗数字博物馆</strong>
          <span>管理后台 · 纸韵台</span>
        </div>
      </div>

      <el-menu :default-active="activeMenu" router background-color="transparent" text-color="rgba(245,237,221,.68)" active-text-color="#fcf8f0">
        <el-menu-item index="/admin"><el-icon><DataLine /></el-icon><span>数据概览</span></el-menu-item>
        <el-menu-item-group title="馆藏与人物">
          <el-menu-item index="/admin/projects"><el-icon><Collection /></el-icon><span>非遗项目</span></el-menu-item>
          <el-menu-item index="/admin/inheritors"><el-icon><UserFilled /></el-icon><span>传承人</span></el-menu-item>
          <el-menu-item index="/admin/categories"><el-icon><Files /></el-icon><span>非遗类别</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="内容与活动">
          <el-menu-item index="/admin/articles"><el-icon><Document /></el-icon><span>文化资讯</span></el-menu-item>
          <el-menu-item index="/admin/activities"><el-icon><Calendar /></el-icon><span>传承活动</span></el-menu-item>
          <el-menu-item index="/admin/banners"><el-icon><Picture /></el-icon><span>轮播图</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="读者与秩序">
          <el-menu-item index="/admin/users"><el-icon><Avatar /></el-icon><span>用户管理</span></el-menu-item>
          <el-menu-item index="/admin/comments"><el-icon><ChatLineRound /></el-icon><span>评论与举报</span></el-menu-item>
        </el-menu-item-group>
        <el-menu-item-group title="智能与系统">
          <el-menu-item index="/admin/knowledge"><el-icon><Reading /></el-icon><span>AI 知识库</span></el-menu-item>
          <el-menu-item index="/admin/ai-settings"><el-icon><Cpu /></el-icon><span>AI 模型设置</span></el-menu-item>
          <el-menu-item index="/admin/logs"><el-icon><Tickets /></el-icon><span>日志审计</span></el-menu-item>
        </el-menu-item-group>
      </el-menu>

      <div class="aside-foot">
        <router-link to="/" class="back-home">← 返回前台展馆</router-link>
        <span>本科毕业设计 · 2026</span>
      </div>
    </el-aside>

    <el-container>
      <el-header class="admin-header">
        <button class="aside-toggle" :aria-label="drawerOpen ? '关闭菜单' : '打开菜单'" @click="drawerOpen = !drawerOpen">
          <el-icon><Menu /></el-icon>
        </button>
        <div class="header-title">{{ currentLabel }}<em>非遗文化传承与互动平台</em></div>
        <div class="header-right" style="display:flex;align-items:center;">
          <router-link to="/" class="header-front"><el-icon><HomeFilled /></el-icon>前台</router-link>
          <el-dropdown @command="handleCmd">
            <span class="admin-user">
              <el-avatar :size="30" class="avatar">{{ avatarText }}</el-avatar>
              <span>{{ userStore.nickname }}</span>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="home">返回前台</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="admin-main">
        <router-view v-slot="{ Component }">
          <transition name="reg-page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>
