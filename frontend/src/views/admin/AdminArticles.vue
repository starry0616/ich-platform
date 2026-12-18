<template>
  <AdminRegister
    title="馆刊稿件"
    note="稿件由注册用户在个人中心投稿；审核通过后进入馆刊，置顶稿件占据头条展位，下架后前台即时隐藏。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ statLabel }}</span></div>
      <div class="reg__stat"><b class="is-pending">{{ pendingTotal }}</b><span>待审</span></div>
    </template>

    <AdminTabs v-model="query.auditStatus" :tabs="statusTabs" @change="load(1)">
      <template #tools>
        <el-input
          v-model="query.keyword"
          class="reg__search"
          placeholder="检索稿件标题"
          clearable
          @keyup.enter="load(1)"
          @clear="load(1)"
        />
        <el-button link type="primary" @click="load(1)">检索</el-button>
      </template>
    </AdminTabs>

    <el-table :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无稿件" text="切换上方页签可查看其他状态；用户投稿后会先进入「待审核」。" />
      </template>
      <el-table-column label="编号" width="64">
        <template #default="{ row }"><span class="reg__id">#{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="稿件" min-width="300">
        <template #default="{ row }">
          <router-link :to="`/articles/${row.id}`" class="reg__name">{{ row.title }}</router-link>
          <div class="reg__meta">
            <span>{{ row.categoryName || '未分栏目' }}</span>
            <span v-if="row.authorName">{{ row.authorName }}</span>
            <span v-if="row.publishTime">{{ formatDateShort(row.publishTime) }} 刊发</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="展位" width="96">
        <template #default="{ row }">
          <AdminMark v-if="row.isTop === 1" tone="gold" label="头条" />
          <span v-else class="reg__sub">—</span>
        </template>
      </el-table-column>
      <el-table-column label="浏览" width="80" align="right">
        <template #default="{ row }"><span class="reg__num">{{ row.viewCount || 0 }}</span></template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <AdminMark :tone="statusTone(row.auditStatus)" :label="statusText(row.auditStatus)" />
        </template>
      </el-table-column>
      <el-table-column label="办理" width="290" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts">
            <el-button v-if="row.auditStatus === 0" link class="is-ok" @click="audit(row, 1)">通过</el-button>
            <el-button v-if="row.auditStatus === 0" link class="is-danger" @click="audit(row, 3)">驳回</el-button>
            <el-button v-if="row.auditStatus === 1" link class="is-warn" @click="audit(row, 2)">下架</el-button>
            <el-button v-if="row.auditStatus !== 1" link @click="audit(row, 1)">上架</el-button>
            <el-button link @click="toggleTop(row)">{{ row.isTop === 1 ? '撤下头条' : '设为头条' }}</el-button>
            <el-button link class="is-danger" @click="remove(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminArticleList, auditArticle, toggleArticleTop, deleteArticle } from '@/api/article'
import { formatDateShort } from '@/utils/format'
import { useNarrow } from '@/utils/useNarrow'

const narrow = useNarrow()

const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '', auditStatus: undefined })
const pendingTotal = ref(0)

function statusText(s) {
  return { 0: '待审核', 1: '已发布', 2: '已下架', 3: '已驳回' }[s] || '未知'
}
function statusTone(s) {
  return { 0: 'pending', 1: 'ok', 2: 'off', 3: 'danger' }[s] || 'neutral'
}
const statLabel = computed(() => (query.auditStatus === undefined ? '全部稿件' : statusText(query.auditStatus)))
const statusTabs = computed(() => [
  { label: '全部', value: undefined },
  { label: '待审核', value: 0, count: pendingTotal.value },
  { label: '已发布', value: 1 },
  { label: '已下架', value: 2 },
  { label: '已驳回', value: 3 }
])

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.auditStatus !== undefined && query.auditStatus !== '') params.auditStatus = query.auditStatus
    const res = await getAdminArticleList(params)
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function loadPending() {
  try {
    const res = await getAdminArticleList({ pageNum: 1, pageSize: 1, auditStatus: 0 })
    pendingTotal.value = (res.data && res.data.total) || 0
  } catch (e) {
    pendingTotal.value = 0
  }
}

function refresh() {
  load()
  loadPending()
}

async function audit(row, status) {
  let remark = ''
  if (status === 3) {
    try {
      const { value } = await ElMessageBox.prompt('请输入驳回原因', '驳回稿件', {
        confirmButtonText: '确认驳回',
        cancelButtonText: '取消'
      })
      remark = value
    } catch (e) {
      return
    }
  }
  try {
    await auditArticle(row.id, status, remark)
    ElMessage.success(status === 1 ? '已通过并刊发' : status === 2 ? '已下架' : '已驳回')
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function toggleTop(row) {
  try {
    await toggleArticleTop(row.id, row.isTop === 1 ? 0 : 1)
    ElMessage.success(row.isTop === 1 ? '已撤下头条' : '已设为头条')
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除稿件「${row.title}」？`, '删除确认', { type: 'warning' })
    await deleteArticle(row.id)
    ElMessage.success('已删除')
    refresh()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message)
  }
}

onMounted(refresh)
</script>
