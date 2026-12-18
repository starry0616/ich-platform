<template>
  <AdminRegister
    title="传承人名册"
    note="传承人由用户在前台提交认证申请；通过后进入人物谱并可与馆藏项目关联，驳回需写明原因。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ statLabel }}</span></div>
      <div class="reg__stat"><b class="is-pending">{{ pendingTotal }}</b><span>待认证</span></div>
    </template>

    <AdminTabs v-model="query.certStatus" :tabs="statusTabs" @change="load(1)">
      <template #tools>
        <el-input
          v-model="query.keyword"
          class="reg__search"
          placeholder="检索姓名或所属项目"
          clearable
          @keyup.enter="load(1)"
          @clear="load(1)"
        />
        <el-button link type="primary" @click="load(1)">检索</el-button>
      </template>
    </AdminTabs>

    <el-table :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无传承人" text="用户在前台提交认证申请后，会先出现在「待认证」页签。" />
      </template>
      <el-table-column label="编号" width="64">
        <template #default="{ row }"><span class="reg__id">#{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="人物" min-width="260">
        <template #default="{ row }">
          <router-link :to="`/inheritors/${row.id}`" class="person reg__name">
            <span class="sealname">{{ (row.name || '名').charAt(0) }}</span>
            <span>{{ row.name }}</span>
          </router-link>
          <div class="reg__meta" style="padding-left: 40px;">
            <span>{{ row.projectName || '未关联项目' }}</span>
            <span v-if="row.region">{{ row.region }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="级别" width="96">
        <template #default="{ row }"><span class="reg__sub">{{ levelText(row.level) }}</span></template>
      </el-table-column>
      <el-table-column label="从业" width="96" align="right">
        <template #default="{ row }"><span class="reg__num">{{ row.craftYears || 0 }} 年</span></template>
      </el-table-column>
      <el-table-column label="认证" width="110">
        <template #default="{ row }">
          <AdminMark :tone="statusTone(row.certStatus)" :label="statusText(row.certStatus)" />
        </template>
      </el-table-column>
      <el-table-column label="办理" width="200" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts">
            <el-button v-if="row.certStatus === 0" link class="is-ok" @click="audit(row, 1)">通过认证</el-button>
            <el-button v-if="row.certStatus === 0" link class="is-danger" @click="audit(row, 2)">驳回</el-button>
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
import { getAdminInheritorList, auditInheritor, deleteInheritor } from '@/api/inheritor'
import { useNarrow } from '@/utils/useNarrow'

const narrow = useNarrow()

const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '', certStatus: undefined })
const pendingTotal = ref(0)

function levelText(l) {
  return { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }[l] || '—'
}
function statusText(s) {
  return { 0: '待认证', 1: '已认证', 2: '已驳回' }[s] || '未知'
}
function statusTone(s) {
  return { 0: 'pending', 1: 'ok', 2: 'danger' }[s] || 'neutral'
}
const statLabel = computed(() => (query.certStatus === undefined ? '全部人物' : statusText(query.certStatus)))
const statusTabs = computed(() => [
  { label: '全部', value: undefined },
  { label: '待认证', value: 0, count: pendingTotal.value },
  { label: '已认证', value: 1 },
  { label: '已驳回', value: 2 }
])

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.certStatus !== undefined && query.certStatus !== '') params.certStatus = query.certStatus
    const res = await getAdminInheritorList(params)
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
    const res = await getAdminInheritorList({ pageNum: 1, pageSize: 1, certStatus: 0 })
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
  if (status === 2) {
    try {
      const { value } = await ElMessageBox.prompt('请输入驳回原因', '驳回认证', {
        confirmButtonText: '确认驳回',
        cancelButtonText: '取消'
      })
      remark = value
    } catch (e) {
      return
    }
  }
  try {
    await auditInheritor(row.id, status)
    ElMessage.success(status === 1 ? '已通过认证' : '已驳回')
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除传承人「${row.name}」？`, '删除确认', { type: 'warning' })
    await deleteInheritor(row.id)
    ElMessage.success('已删除')
    refresh()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message)
  }
}

onMounted(refresh)
</script>
