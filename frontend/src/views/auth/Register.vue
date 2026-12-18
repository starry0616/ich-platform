<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import AuthShell from '@/components/auth/AuthShell.vue'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const error = ref('')
const form = reactive({ username: '', password: '', nickname: '' })

function validate() {
  if (!form.username.trim()) return '请输入用户名'
  if (!/^[A-Za-z0-9_]{3,50}$/.test(form.username.trim())) return '用户名需为 3–50 位字母、数字或下划线'
  if (!form.password) return '请输入密码'
  if (form.password.length < 8) return '密码至少 8 位'
  if (!/[A-Za-z]/.test(form.password) || !/\d/.test(form.password)) return '密码需同时包含字母和数字'
  return ''
}

async function submit() {
  error.value = ''
  const msg = validate()
  if (msg) { error.value = msg; return }
  loading.value = true
  try {
    await userStore.register({
      username: form.username.trim(),
      password: form.password,
      nickname: form.nickname.trim()
    })
    ElMessage.success('注册成功，请登录')
    router.push('/login')
  } catch (e) {
    error.value = e.message || '注册失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <AuthShell brush="入馆" quote="以新知，续旧艺。">
    <h1 class="auth-title">注册</h1>
    <p class="auth-sub">创建账号，开始记录与传承</p>

    <div v-if="error" class="auth-error" role="alert">{{ error }}</div>

    <form class="auth-form" novalidate @submit.prevent="submit">
      <div class="auth-field">
        <label class="auth-label" for="reg-username">用户名</label>
        <input
          id="reg-username"
          v-model.trim="form.username"
          class="auth-input"
          type="text"
          autocomplete="username"
          placeholder="3–50 位字母、数字或下划线"
        />
      </div>
      <div class="auth-field">
        <label class="auth-label" for="reg-password">密码</label>
        <input
          id="reg-password"
          v-model="form.password"
          class="auth-input"
          type="password"
          autocomplete="new-password"
          placeholder="至少 8 位，需包含字母和数字"
        />
      </div>
      <div class="auth-field">
        <label class="auth-label" for="reg-nickname">昵称</label>
        <input
          id="reg-nickname"
          v-model.trim="form.nickname"
          class="auth-input"
          type="text"
          autocomplete="nickname"
          placeholder="选填，默认使用用户名"
        />
      </div>

      <button class="btn auth-submit" type="submit" :disabled="loading">
        {{ loading ? '提交中…' : '注册' }}
      </button>
    </form>

    <p class="auth-switch">已有账号？<router-link to="/login">立即登录</router-link></p>
  </AuthShell>
</template>
