<template>
  <AdminRegister
    title="首页展位"
    note="展位按排序依次出现在首页长卷首屏；停用后前台立即隐藏，删除后不可恢复。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ statLabel }}</span></div>
    </template>
    <template #actions>
      <el-button type="primary" @click="openEdit()">新增展位</el-button>
    </template>

    <AdminTabs v-model="query.status" :tabs="statusTabs" @change="load(1)" />

    <div v-if="items.length" class="slots">
      <article v-for="(row, idx) in items" :key="row.id" class="slot">
        <span class="slot__no">{{ pad((query.page - 1) * query.size + idx + 1) }}</span>
        <div class="slot__thumb">
          <img v-if="!shouldUsePlaceholder(bannerSrc(row))" :src="bannerSrc(row)" alt="" />
          <div v-else class="slot__blank"><el-icon><Picture /></el-icon></div>
        </div>
        <div class="slot__body">
          <div class="slot__title">{{ row.title }}</div>
          <div v-if="row.subtitle" class="slot__sub">{{ row.subtitle }}</div>
          <div class="slot__link">{{ row.linkUrl || '未设置跳转' }}</div>
        </div>
        <AdminMark :tone="row.status === 1 ? 'ok' : 'off'" :label="row.status === 1 ? '启用中' : '已停用'" />
        <div class="reg__acts">
          <el-button link @click="openEdit(row)">编辑</el-button>
          <el-button link class="is-danger" @click="remove(row)">删除</el-button>
        </div>
      </article>
    </div>
    <AdminEmpty v-else-if="!loading" title="尚无展位" text="新增展位后，首页长卷首屏会按排序展示这些画面。">
      <el-button type="primary" plain @click="openEdit()">新增展位</el-button>
    </AdminEmpty>

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />

    <el-drawer v-model="drawerVisible" :title="form.id ? '编辑展位' : '新增展位'" size="560px" class="reg-drawer" :close-on-click-modal="false">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" placeholder="请输入标题" maxlength="60" />
        </el-form-item>
        <el-form-item label="副标题">
          <el-input v-model="form.subtitle" placeholder="可选" maxlength="120" />
        </el-form-item>
        <el-form-item label="图片地址" required>
          <el-input v-model="form.imageUrl" placeholder="请输入图片 URL 或 /uploads/xxx.jpg" />
        </el-form-item>
        <el-form-item label="跳转链接">
          <el-input v-model="form.linkUrl" placeholder="可选，如 /projects/1" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" />
          <span class="reg__sub" style="margin-left: 12px;">数字越小越靠前</span>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-drawer>
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminBannerList, createBanner, updateBanner, deleteBanner } from '@/api/admin'
import { resolveUrl } from '@/utils/format'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import { resolveBannerImage } from '@/utils/realImages'

const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, status: undefined })
const drawerVisible = ref(false)
const form = reactive({ id: null, title: '', subtitle: '', imageUrl: '', linkUrl: '', sortNo: 0, status: 1 })

const statLabel = computed(() => (query.status === undefined ? '全部展位' : query.status === 1 ? '启用中' : '已停用'))
const statusTabs = computed(() => [
  { label: '全部', value: undefined },
  { label: '启用中', value: 1 },
  { label: '已停用', value: 0 }
])

function pad(n) {
  return String(n).padStart(2, '0')
}
function bannerSrc(row) {
  return resolveUrl(resolveBannerImage(row))
}

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    if (query.status !== undefined && query.status !== '') params.status = query.status
    const res = await getAdminBannerList(params)
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

function openEdit(row) {
  if (row) {
    Object.assign(form, { id: row.id, title: row.title, subtitle: row.subtitle, imageUrl: row.imageUrl, linkUrl: row.linkUrl, sortNo: row.sortNo ?? 0, status: row.status ?? 1 })
  } else {
    Object.assign(form, { id: null, title: '', subtitle: '', imageUrl: '', linkUrl: '', sortNo: 0, status: 1 })
  }
  drawerVisible.value = true
}

async function save() {
  if (!form.title.trim() || !form.imageUrl.trim()) {
    ElMessage.warning('标题和图片地址不能为空')
    return
  }
  try {
    if (form.id) {
      await updateBanner(form.id, { ...form })
    } else {
      await createBanner({ ...form })
    }
    ElMessage.success('已保存')
    drawerVisible.value = false
    load()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除展位「${row.title}」？`, '删除确认', { type: 'warning' })
    await deleteBanner(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message)
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.slot__blank { display: grid; place-items: center; width: 100%; height: 100%; color: var(--ink-300); font-size: 22px; }
</style>
