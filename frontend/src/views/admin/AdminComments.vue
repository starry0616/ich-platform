<template>
  <AdminRegister
    title="舆情与评论"
    note="先决举报，再巡评论。隐藏评论会同步前台，恢复后重新可见；处理举报时可选择同时屏蔽被举报评论。"
  >
    <template #stats>
      <div class="reg__stat"><b class="is-pending">{{ pendingReports }}</b><span>待处理举报</span></div>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ tab === 'comments' ? '本页评论' : '本页举报' }}</span></div>
    </template>

    <AdminTabs v-model="tab" :tabs="tabs" @change="load(1)">
      <template #tools>
        <el-input
          v-if="tab === 'comments'"
          v-model="query.keyword"
          class="reg__search"
          placeholder="检索评论内容"
          clearable
          @keyup.enter="load(1)"
          @clear="load(1)"
        />
        <el-button v-if="tab === 'comments'" link type="primary" @click="load(1)">检索</el-button>
      </template>
    </AdminTabs>

    <!-- 评论台账 -->
    <el-table v-if="tab === 'comments'" :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无评论" text="读者在馆藏、人物与活动下留言后，会按时间倒序入簿。" />
      </template>
      <el-table-column label="编号" width="64">
        <template #default="{ row }"><span class="reg__id">#{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="评论" min-width="360">
        <template #default="{ row }">
          <p class="quote">{{ row.content }}</p>
          <div class="reg__meta">
            <span>{{ row.userNickname || '匿名读者' }}</span>
            <span>评{{ targetText(row.targetType) }} #{{ row.targetId }}</span>
            <span>{{ formatDate(row.createTime) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="点赞" width="72" align="right">
        <template #default="{ row }"><span class="reg__num">{{ row.likeCount || 0 }}</span></template>
      </el-table-column>
      <el-table-column label="状态" width="96">
        <template #default="{ row }">
          <AdminMark :tone="row.status === 1 ? 'ok' : 'off'" :label="row.status === 1 ? '显示中' : '已隐藏'" />
        </template>
      </el-table-column>
      <el-table-column label="办理" width="120" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts">
            <el-button v-if="row.status === 1" link class="is-danger" @click="setStatus(row, 0)">隐藏</el-button>
            <el-button v-else link class="is-ok" @click="setStatus(row, 1)">恢复</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <!-- 举报台账 -->
    <el-table v-else :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无举报" text="读者举报评论后会进入此处；待处理举报可在此决定处理或驳回。" />
      </template>
      <el-table-column label="编号" width="64">
        <template #default="{ row }"><span class="reg__id">#{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="举报" min-width="360">
        <template #default="{ row }">
          <p class="quote">{{ row.reason || '未填写原因' }}</p>
          <div class="reg__meta">
            <span>举报人 {{ row.reporter_name || row.user_id || '—' }}</span>
            <span>被举报 {{ targetText(row.target_type) }} #{{ row.target_id }}</span>
            <span v-if="row.create_time">{{ formatDate(row.create_time) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <AdminMark :tone="reportTone(row.status)" :label="reportText(row.status)" />
        </template>
      </el-table-column>
      <el-table-column label="办理" width="150" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts">
            <template v-if="row.status === 0">
            <el-button link class="is-ok" @click="openReport(row)">处理</el-button>
              <el-button link @click="rejectReport(row)">驳回</el-button>
            </template>
            <span v-else class="reg__sub">{{ row.remark || '已办结' }}</span>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />

    <!-- 处理举报：决定是否同时屏蔽被举报评论 -->
    <el-dialog v-model="reportVisible" title="处理举报" width="480px" :close-on-click-modal="false">
      <p class="reg__sub" style="line-height: 1.8;">举报内容：{{ reportForm.reason }}</p>
      <el-checkbox v-model="reportForm.blockComment" style="margin-top: 14px;">同时屏蔽被举报的评论</el-checkbox>
      <el-input
        v-model="reportForm.remark"
        type="textarea"
        :rows="3"
        maxlength="200"
        placeholder="处理备注（可选，写入审计日志）"
        style="margin-top: 14px;"
      />
      <template #footer>
        <el-button @click="reportVisible = false">取消</el-button>
        <el-button type="primary" :loading="reportSaving" @click="confirmReport">确认处理</el-button>
      </template>
    </el-dialog>
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getCommentList, setCommentStatus, getReportList, handleReport as apiHandleReport, rejectReport as apiRejectReport } from '@/api/admin'
import { formatDate } from '@/utils/format'
import { useNarrow } from '@/utils/useNarrow'

const narrow = useNarrow()

const tab = ref('comments')
const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '' })
const pendingReports = ref(0)
const reportVisible = ref(false)
const reportSaving = ref(false)
const reportTarget = ref(null)
const reportForm = reactive({ blockComment: false, remark: '', reason: '' })

const tabs = computed(() => [
  { label: '评论列表', value: 'comments' },
  { label: '待处理举报', value: 'reports', count: pendingReports.value }
])

function targetText(t) {
  return { 1: '非遗项目', 2: '传承人', 3: '资讯', 4: '活动' }[t] || '对象'
}
function reportText(s) {
  return { 0: '待处理', 1: '已处理', 2: '已驳回' }[s] || '未知'
}
function reportTone(s) {
  return { 0: 'pending', 1: 'ok', 2: 'off' }[s] || 'neutral'
}

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const d = tab.value === 'comments'
      ? await loadComments()
      : await loadReports()
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function loadComments() {
  const params = { pageNum: query.page, pageSize: query.size }
  if (query.keyword) params.keyword = query.keyword
  const res = await getCommentList(params)
  return res.data || {}
}

async function loadReports() {
  const res = await getReportList({ pageNum: query.page, pageSize: query.size })
  return res.data || {}
}

async function loadPendingReports() {
  try {
    const res = await getReportList({ status: 0, pageNum: 1, pageSize: 1 })
    pendingReports.value = (res.data && res.data.total) || 0
  } catch (e) {
    pendingReports.value = 0
  }
}

function refresh() {
  load()
  loadPendingReports()
}

async function setStatus(row, status) {
  try {
    await setCommentStatus(row.id, { status })
    ElMessage.success(status === 0 ? '已隐藏该评论' : '已恢复显示')
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

function openReport(row) {
  reportTarget.value = row
  reportForm.blockComment = false
  reportForm.remark = ''
  reportForm.reason = row.reason || '未填写原因'
  reportVisible.value = true
}

async function confirmReport() {
  reportSaving.value = true
  try {
    await apiHandleReport(reportTarget.value.id, { blockComment: reportForm.blockComment, remark: reportForm.remark || null })
    ElMessage.success(reportForm.blockComment ? '已处理，并屏蔽该评论' : '已处理')
    reportVisible.value = false
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    reportSaving.value = false
  }
}

async function rejectReport(row) {
  try {
    await apiRejectReport(row.id, {})
    ElMessage.success('已驳回举报')
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

onMounted(refresh)
</script>
