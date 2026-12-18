<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import AuthShell from '@/components/auth/AuthShell.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const error = ref('')
const form = reactive({ username: '', password: '' })

async function submit() {
  error.value = ''
  if (!form.username.trim()) { error.value = '请输入用户名'; return }
  if (!form.password) { error.value = '请输入密码'; return }
  loading.value = true
  try {
    await userStore.login({ username: form.username.trim(), password: form.password })
    ElMessage.success('登录成功')
    router.push(route.query.redirect || '/')
  } catch (e) {
    error.value = e.message || '登录失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell brush="守艺" quote="一针一线，皆是光阴。">
    <h1 class="auth-title">登录</h1>
    <p class="auth-sub">继续你的非遗之旅</p>

    <div v-if="error" class="auth-error" role="alert">{{ error }}</div>

    <form class="auth-form" novalidate @submit.prevent="submit">
      <div class="auth-field">
        <label class="auth-label" for="login-username">用户名</label>
        <input
          id="login-username"
          v-model.trim="form.username"
          class="auth-input"
          type="text"
          autocomplete="username"
          placeholder="请输入用户名"
        />
      </div>
      <div class="auth-field">
        <label class="auth-label" for="login-password">密码</label>
        <input
          id="login-password"
          v-model="form.password"
          class="auth-input"
          type="password"
          autocomplete="current-password"
          placeholder="请输入密码"
        />
      </div>

      <button class="btn auth-submit" type="submit" :disabled="loading">
        {{ loading ? '登录中…' : '登录' }}
      </button>
    </form>

    <p class="auth-switch">还没有账号？<router-link to="/register">立即注册</router-link></p>
    <p class="auth-note">登录后可收藏项目、报名活动、发布资讯，并保存与 AI 的对话记录。</p>
  </AuthShell>
</template>
