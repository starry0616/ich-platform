<template>
  <AdminRegister
    title="活动日程"
    note="活动以日期块登记在此；报名名单与现场核销在此办理。取消活动需填写原因，取消后不可恢复。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ statLabel }}</span></div>
      <div class="reg__stat"><b class="is-pending">{{ pendingTotal }}</b><span>待审</span></div>
    </template>

    <AdminTabs v-model="query.status" :tabs="statusTabs" @change="load(1)">
      <template #tools>
        <el-input
          v-model="query.keyword"
          class="reg__search"
          placeholder="检索活动标题"
          clearable
          @keyup.enter="load(1)"
          @clear="load(1)"
        />
        <el-button link type="primary" @click="load(1)">检索</el-button>
      </template>
    </AdminTabs>

    <el-table :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无活动" text="切换上方页签可查看其他状态；活动由前台用户或管理员发起。" />
      </template>
      <el-table-column label="日期" width="150">
        <template #default="{ row }">
          <div class="dateblock">
            <span class="dateblock__day">{{ dayOf(row.startTime) }}</span>
            <span class="dateblock__rest">{{ monthOf(row.startTime) }} {{ weekdayOf(row.startTime) }}<br />{{ timeRange(row) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="活动" min-width="260">
        <template #default="{ row }">
          <router-link :to="`/activities/${row.id}`" class="reg__name">{{ row.title }}</router-link>
          <div class="reg__meta">
            <span>{{ typeText(row.activityType) }}</span>
            <span v-if="row.address">{{ row.address }}</span>
            <span v-if="row.projectName">{{ row.projectName }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="报名" width="110">
        <template #default="{ row }">
          <div class="quota">
            <span class="reg__num">{{ row.signed || 0 }}<span class="reg__sub"> / {{ row.quota || '不限' }}</span></span>
            <div class="quota__track"><div class="quota__fill" :class="{ 'is-full': isFull(row) }" :style="{ width: quotaPct(row) }"></div></div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <AdminMark :tone="statusTone(row.status)" :label="statusText(row.status)" />
        </template>
      </el-table-column>
      <el-table-column label="办理" width="260" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts">
            <el-button v-if="row.status === 0" link class="is-ok" @click="audit(row, 1)">通过</el-button>
            <el-button v-if="row.status === 0" link class="is-danger" @click="audit(row, 5)">驳回</el-button>
            <el-dropdown v-if="row.status >= 1 && row.status <= 4" trigger="click" @command="(s) => changeStatus(row, s)">
              <el-button link class="is-warn">变更状态</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item :command="1" :disabled="row.status === 1">报名中</el-dropdown-item>
                  <el-dropdown-item :command="2" :disabled="row.status === 2">报名结束</el-dropdown-item>
                  <el-dropdown-item :command="3" :disabled="row.status === 3">进行中</el-dropdown-item>
                  <el-dropdown-item :command="4" :disabled="row.status === 4">已结束</el-dropdown-item>
                  <el-dropdown-item :command="5" divided>取消活动</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button v-if="row.status >= 1 && row.status <= 4" link @click="openSignups(row)">报名名单</el-button>
            <el-button link class="is-danger" @click="remove(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />

    <!-- 报名名单：右侧抽屉 -->
    <el-drawer v-model="signupVisible" :title="`报名名单：${currentActivity ? currentActivity.title : ''}`" size="820px" class="reg-drawer">
      <el-table :data="signups" v-loading="signupLoading" class="reg__table" row-key="signupNo">
        <template #empty>
          <AdminEmpty title="尚无报名记录" text="前台用户报名后，名单会按报名时间依次入簿。" />
        </template>
        <el-table-column label="编号" width="120">
          <template #default="{ row }"><span class="reg__id">{{ row.signupNo }}</span></template>
        </el-table-column>
        <el-table-column label="报名人" min-width="140">
          <template #default="{ row }">
            <span class="reg__name">{{ row.realName || '未署名' }}</span>
            <div class="reg__meta"><span>{{ row.phone || '未留电话' }}</span></div>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="160" show-overflow-tooltip>
          <template #default="{ row }"><span class="reg__sub">{{ row.remark || '—' }}</span></template>
        </el-table-column>
        <el-table-column label="报名时间" width="150">
          <template #default="{ row }"><span class="reg__sub">{{ formatDate(row.signupTime) }}</span></template>
        </el-table-column>
        <el-table-column label="签到" width="90">
          <template #default="{ row }">
            <AdminMark :tone="row.checkinStatus === 1 ? 'ok' : 'off'" :label="row.checkinStatus === 1 ? '已签到' : '未签到'" />
          </template>
        </el-table-column>
        <el-table-column label="办理" width="90">
          <template #default="{ row }">
            <el-button v-if="row.checkinStatus !== 1" link class="is-ok" @click="doCheckin(row)">核销</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminActivityList, auditActivity, updateActivityStatus, deleteActivity, getActivitySignups, checkin } from '@/api/activity'
import { formatDate } from '@/utils/format'
import { ACTIVITY_STATUS_OPTIONS, activityStatusText } from '@/utils/activityStatus'
import { useNarrow } from '@/utils/useNarrow'

const narrow = useNarrow()

const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '', status: undefined })
const pendingTotal = ref(0)
const WEEKDAYS = ['日', '一', '二', '三', '四', '五', '六']

function typeText(t) {
  return { 1: '展演展示', 2: '体验课堂', 3: '技艺传习', 4: '展览讲座' }[t] || '活动'
}
function statusText(s) {
  return activityStatusText(s)
}
function statusTone(s) {
  return { 0: 'pending', 1: 'ok', 2: 'neutral', 3: 'gold', 4: 'off', 5: 'danger' }[s] || 'neutral'
}
const statLabel = computed(() => (query.status === undefined ? '全部活动' : statusText(query.status)))
const statusTabs = computed(() => [
  { label: '全部', value: undefined },
  { label: '待审核', value: 0, count: pendingTotal.value },
  ...ACTIVITY_STATUS_OPTIONS.filter((o) => o.value !== 0).map((o) => ({ label: o.label, value: o.value }))
])

function toDate(t) {
  const x = new Date(t)
  return isNaN(x.getTime()) ? null : x
}
function pad(n) {
  return String(n).padStart(2, '0')
}
function dayOf(t) {
  const x = toDate(t)
  return x ? pad(x.getDate()) : '—'
}
function monthOf(t) {
  const x = toDate(t)
  return x ? `${x.getMonth() + 1}月` : ''
}
function weekdayOf(t) {
  const x = toDate(t)
  return x ? `周${WEEKDAYS[x.getDay()]}` : ''
}
function timeOf(t) {
  const x = toDate(t)
  return x ? `${pad(x.getHours())}:${pad(x.getMinutes())}` : ''
}
function timeRange(row) {
  const s = timeOf(row.startTime)
  const e = timeOf(row.endTime)
  if (s && e) return `${s}–${e}`
  return s || (row.startTime ? String(row.startTime) : '时间待定')
}
function quotaPct(row) {
  if (!row.quota) return row.signed ? '100%' : '0%'
  return `${Math.min(100, Math.round(((row.signed || 0) / row.quota) * 100))}%`
}
function isFull(row) {
  return !!row.quota && (row.signed || 0) >= row.quota
}

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.status !== undefined && query.status !== '') params.status = query.status
    const res = await getAdminActivityList(params)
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
    const res = await getAdminActivityList({ pageNum: 1, pageSize: 1, status: 0 })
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
  if (status === 5) {
    try {
      const { value } = await ElMessageBox.prompt('请输入操作原因', '操作确认', {
        confirmButtonText: '确认',
        cancelButtonText: '取消'
      })
      remark = value
    } catch (e) {
      return
    }
  }
  try {
    await auditActivity(row.id, status, remark)
    ElMessage.success(status === 1 ? '已通过' : '已驳回')
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function changeStatus(row, status) {
  let remark = ''
  if (status === 5) {
    try {
      const { value } = await ElMessageBox.prompt('请输入取消原因（取消后不可恢复）', '取消活动确认', {
        confirmButtonText: '确认取消',
        cancelButtonText: '返回'
      })
      remark = value
    } catch (e) {
      return
    }
  }
  try {
    await updateActivityStatus(row.id, status, remark)
    ElMessage.success(`状态已更新为「${activityStatusText(status)}」`)
    refresh()
  } catch (e) {
    ElMessage.error(e.message || '状态更新失败')
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除活动「${row.title}」？`, '删除确认', { type: 'warning' })
    await deleteActivity(row.id)
    ElMessage.success('已删除')
    refresh()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message)
  }
}

const signupVisible = ref(false)
const signupLoading = ref(false)
const currentActivity = ref(null)
const signups = ref([])

async function openSignups(row) {
  currentActivity.value = row
  signupVisible.value = true
  signupLoading.value = true
  try {
    const res = await getActivitySignups(row.id, { pageNum: 1, pageSize: 100 })
    const d = res.data || {}
    signups.value = (d.records || d) || []
  } catch (e) {
    signups.value = []
  } finally {
    signupLoading.value = false
  }
}

async function doCheckin(row) {
  try {
    await checkin(currentActivity.value.id, row.signupNo)
    ElMessage.success('签到成功')
    row.checkinStatus = 1
  } catch (e) {
    ElMessage.error(e.message || '核销失败')
  }
}

onMounted(refresh)
</script>
