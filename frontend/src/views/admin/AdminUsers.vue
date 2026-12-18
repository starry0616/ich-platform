<template>
  <AdminRegister
    title="读者名册"
    note="管理注册读者的账号状态与角色。禁用后该读者立即无法登录；角色变更即时生效，请谨慎授予管理员。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>注册读者</span></div>
    </template>

    <div class="reg__bar">
      <span class="reg__count">按注册时间倒序</span>
      <div class="reg__tools">
        <el-input
          v-model="query.keyword"
          class="reg__search"
          placeholder="检索用户名或昵称"
          clearable
          @keyup.enter="load(1)"
          @clear="load(1)"
        />
        <el-button link type="primary" @click="load(1)">检索</el-button>
      </div>
    </div>

    <el-table :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无读者" text="换个关键词检索，或等待新读者注册。" />
      </template>
      <el-table-column label="编号" width="64">
        <template #default="{ row }"><span class="reg__id">#{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="读者" min-width="240">
        <template #default="{ row }">
          <div class="person">
            <span class="sealname">{{ (row.nickname || row.username || '读').charAt(0) }}</span>
            <div>
              <span class="reg__name">{{ row.nickname || row.username }}</span>
              <div class="reg__meta"><span>{{ row.username }}</span></div>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="角色" width="130">
        <template #default="{ row }">
          <AdminMark :tone="roleTone(row.roleId)" :label="roleName(row.roleId)" />
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <AdminMark :tone="row.status === 1 ? 'ok' : 'danger'" :label="row.status === 1 ? '正常' : '已禁用'" />
        </template>
      </el-table-column>
      <el-table-column label="注册时间" width="160">
        <template #default="{ row }"><span class="reg__sub">{{ formatDate(row.createTime) }}</span></template>
      </el-table-column>
      <el-table-column label="办理" width="250" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts" style="gap: 8px;">
            <el-button link :class="row.status === 1 ? 'is-warn' : 'is-ok'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
            <el-select
              :model-value="row.roleId"
              size="small"
              class="role-select"
              @change="(v) => changeRole(row, v)"
            >
              <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
            </el-select>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminUserList, setUserStatus, setUserRole, getRoles } from '@/api/admin'
import { formatDate } from '@/utils/format'
import { useNarrow } from '@/utils/useNarrow'

const narrow = useNarrow()

const items = ref([])
const roles = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '' })

function roleName(roleId) {
  const r = roles.value.find((x) => x.id === roleId)
  return r ? r.roleName : '读者'
}
function roleTone(roleId) {
  const r = roles.value.find((x) => x.id === roleId)
  const code = r ? r.roleCode : ''
  return { ROLE_ADMIN: 'pending', ROLE_INHERITOR: 'gold', ROLE_USER: 'ok' }[code] || 'neutral'
}

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    if (query.keyword) params.keyword = query.keyword
    const res = await getAdminUserList(params)
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function toggleStatus(row) {
  const target = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(`确认${target === 0 ? '禁用' : '启用'}读者「${row.username}」？`, '状态确认', { type: 'warning' })
    await setUserStatus(row.id, { status: target })
    row.status = target
    ElMessage.success(target === 0 ? '已禁用' : '已启用')
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message)
  }
}

async function changeRole(row, roleId) {
  try {
    await setUserRole(row.id, { roleId })
    row.roleId = roleId
    ElMessage.success('角色已更新')
  } catch (e) {
    ElMessage.error(e.message)
    load()
  }
}

onMounted(async () => {
  try {
    const res = await getRoles()
    roles.value = res.data || []
  } catch (e) {}
  load(1)
})
</script>

<style scoped>
.role-select { width: 112px; }
.role-select :deep(.el-select__wrapper) { border-radius: 2px; background: transparent; box-shadow: 0 0 0 1px var(--line) inset; font-size: 12.5px; min-height: 26px; }
</style>
