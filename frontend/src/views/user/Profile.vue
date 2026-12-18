<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { getProfile, updateProfile } from '@/api/user'
import UserCenterShell from '@/components/user/UserCenterShell.vue'

const userStore = useUserStore()
const profile = ref({})
const loading = ref(false)
const saving = ref(false)
const form = reactive({ nickname: '', phone: '', email: '', avatar: '' })

onMounted(async () => {
  loading.value = true
  try {
    const res = await getProfile()
    profile.value = res.data || {}
    Object.assign(form, {
      nickname: profile.value.nickname || '',
      phone: profile.value.phone || '',
      email: profile.value.email || '',
      avatar: profile.value.avatar || ''
    })
  } catch (e) {}
  loading.value = false
})

async function doSave() {
  saving.value = true
  try {
    await updateProfile({ ...form })
    ElMessage.success('个人资料已更新')
    userStore.refreshMe()
  } catch (e) {
    ElMessage.error((e && e.message) || '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <UserCenterShell title="个人资料" subtitle="维护您的馆友昵称与联络信息，用于活动报名与消息通知。">
    <div v-loading="loading" class="prof-wrap">
      <el-form :model="form" label-position="top" class="prof-form">
        <div class="prof-grid">
          <el-form-item label="登录账号">
            <el-input :model-value="profile.username || userStore.user?.username || ''" disabled />
          </el-form-item>
          <el-form-item label="显示昵称">
            <el-input v-model="form.nickname" placeholder="请输入昵称" maxlength="30" />
          </el-form-item>
          <el-form-item label="手机号">
            <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="20" />
          </el-form-item>
          <el-form-item label="电子邮箱">
            <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="60" />
          </el-form-item>
        </div>

        <el-form-item label="头像链接（选填）">
          <el-input v-model="form.avatar" placeholder="粘贴头像图片 URL，留空则显示姓氏印章" />
        </el-form-item>

        <div class="prof-foot">
          <button type="button" class="btn" :disabled="saving" @click="doSave">
            {{ saving ? '保存中…' : '保存修改' }}
          </button>
        </div>
      </el-form>
    </div>
  </UserCenterShell>
</template>

<style scoped>
.prof-form { max-width: 680px; }
.prof-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 4px 24px; }
.prof-foot { margin-top: 20px; padding-top: 18px; border-top: 1px solid var(--line-soft); }
@media (max-width: 640px) { .prof-grid { grid-template-columns: 1fr; } }
</style>
