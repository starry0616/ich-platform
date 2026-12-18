<template>
  <AdminRegister
    title="馆务流水"
    note="记录审核、状态变更、密钥操作与登录结果，按时间倒序入簿；流水只读，不可修改。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ tab === 'op' ? '操作记录' : '登录记录' }}</span></div>
    </template>

    <AdminTabs v-model="tab" :tabs="[{ label: '操作流水', value: 'op' }, { label: '登录流水', value: 'login' }]" @change="load(1)" />

    <div v-if="groups.length" class="flow">
      <section v-for="g in groups" :key="g.date">
        <h2 class="flow__day">{{ g.date }}<span>{{ g.weekday }}</span></h2>
        <div v-for="row in g.rows" :key="row.id" class="flow__row">
          <span class="flow__time">{{ timeOf(tab === 'op' ? row.createTime : row.loginTime) }}</span>
          <div class="flow__main">
            <template v-if="tab === 'op'">
              <b>{{ row.auditorName || '系统' }}</b>
              <span class="flow__verb">{{ actionText(row.action) }}</span>
              <span>{{ targetText(row.targetType) }} #{{ row.targetId }}</span>
            </template>
            <template v-else>
              <b>{{ row.username }}</b>
              <span class="flow__verb">{{ row.status === 1 ? '登录成功' : '登录失败' }}</span>
            </template>
            <p v-if="row.remark || row.message || row.ip" class="flow__note">
              <span v-if="row.ip">{{ row.ip }}</span>
              <span v-if="row.remark || row.message">{{ row.remark || row.message }}</span>
            </p>
          </div>
          <AdminMark
            v-if="tab === 'login'"
            :tone="row.status === 1 ? 'ok' : 'danger'"
            :label="row.status === 1 ? '成功' : '失败'"
          />
        </div>
      </section>
    </div>
    <AdminEmpty v-else-if="!loading" title="此日尚无流水" text="后台的审核与登录操作会按时间自动记入此处。" />

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { getOperLog, getLoginLog } from '@/api/admin'

const tab = ref('op')
const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10 })
const WEEKDAYS = ['日', '一', '二', '三', '四', '五', '六']

function targetText(t) {
  return { 1: '非遗项目', 2: '传承人', 3: '资讯', 4: '活动', 5: '用户', 6: '评论' }[t] || '对象'
}
function actionText(a) {
  return { 1: '通过', 2: '下架', 3: '驳回', 4: '删除', 5: '禁用', 6: '其他' }[a] || ('操作' + (a ?? ''))
}
function timeOf(t) {
  if (!t) return ''
  const d = new Date(t)
  if (isNaN(d.getTime())) return String(t)
  const pad = (n) => String(n).padStart(2, '0')
  return `${pad(d.getHours())}:${pad(d.getMinutes())}`
}
function weekdayOf(dateStr) {
  const d = new Date(dateStr)
  if (isNaN(d.getTime())) return ''
  return `周${WEEKDAYS[d.getDay()]}`
}

// 同一日归为一节，节内保持接口返回的倒序
const groups = computed(() => {
  const map = new Map()
  for (const row of items.value) {
    const key = String((tab.value === 'op' ? row.createTime : row.loginTime) || '').slice(0, 10) || '日期未记'
    if (!map.has(key)) map.set(key, [])
    map.get(key).push(row)
  }
  return Array.from(map, ([date, rows]) => ({ date, weekday: weekdayOf(date), rows }))
})

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    const api = tab.value === 'op' ? getOperLog : getLoginLog
    const res = await api(params)
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.flow__verb { margin: 0 6px; color: var(--cinnabar); }
.flow__note span + span { margin-left: 12px; }
</style>
