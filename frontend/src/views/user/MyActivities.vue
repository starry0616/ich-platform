<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getMySignups, cancelSignup } from '@/api/activity'
import { formatDate } from '@/utils/format'
import UserCenterShell from '@/components/user/UserCenterShell.vue'

const items = ref([])
const total = ref(0)
const loading = ref(false)
const cancellingId = ref(null)
const query = reactive({ page: 1, size: 10 })

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const res = await getMySignups({ page: query.page, size: query.size })
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function cancel(row) {
  if (cancellingId.value) return
  cancellingId.value = row.id
  try {
    await ElMessageBox.confirm('确认取消该活动报名？取消后席位将释放给其他馆友。', '取消报名', { type: 'warning' })
    await cancelSignup(row.activityId)
    ElMessage.success('已取消报名')
    load()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error((e && e.message) || '取消失败')
  } finally {
    cancellingId.value = null
  }
}

onMounted(() => load(1))
</script>

<template>
  <UserCenterShell title="我的报名" subtitle="活动当日凭电子报名编号现场核销签到；行程变动可随时取消。">
    <div v-loading="loading">
      <div v-if="items.length" class="tickets">
        <div v-for="row in items" :key="row.id" class="ticket" :class="{ 'is-cancelled': row.status === 2 }">
          <div class="ticket__stub">
            <span>核销编号</span>
            <strong>{{ row.signupNo || '—' }}</strong>
          </div>
          <div class="ticket__body">
            <router-link :to="`/activities/${row.activityId}`" class="ticket__title">
              {{ row.activityTitle || `活动 #${row.activityId}` }}
            </router-link>
            <div class="ticket__meta">
              <span>报名时间：{{ formatDate(row.signupTime) }}</span>
              <span v-if="row.status === 2" class="st is-off">已取消</span>
              <span v-else class="st" :class="row.checkinStatus === 1 ? 'is-ok' : 'is-wait'">
                {{ row.checkinStatus === 1 ? '已签到核销' : '待现场核销' }}
              </span>
            </div>
          </div>
          <div class="ticket__ops">
            <button
              v-if="row.status !== 2"
              type="button"
              class="cancel-btn"
              :disabled="cancellingId === row.id"
              @click="cancel(row)"
            >{{ cancellingId === row.id ? '取消中…' : '取消报名' }}</button>
            <span v-else class="cancelled-note">已失效</span>
          </div>
        </div>
      </div>

      <div v-else-if="!loading" class="uc-empty">
        <p>暂无活动报名记录。</p>
        <router-link to="/activities" class="btn btn--ghost btn--sm">浏览近期传承活动</router-link>
      </div>

      <div class="uc-pager" v-if="total > query.size">
        <el-pagination
          v-model:current-page="query.page"
          :page-size="query.size"
          :total="total"
          layout="prev, pager, next, total"
          background
          @current-change="load()"
        />
      </div>
    </div>
  </UserCenterShell>
</template>

<style scoped>
.tickets { display: flex; flex-direction: column; gap: 14px; }
.ticket {
  display: grid;
  grid-template-columns: 186px minmax(0, 1fr) auto;
  gap: 18px;
  align-items: center;
  padding: 16px 18px;
  background: rgba(245, 237, 221, .42);
  border: 1px solid var(--line);
}
.ticket.is-cancelled { opacity: .62; }
.ticket__stub {
  padding-right: 16px;
  border-right: 1px dashed var(--line-gold);
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.ticket__stub span { font-size: 11px; color: var(--ink-400); letter-spacing: .12em; }
.ticket__stub strong { font-family: var(--font-mono); font-size: 15px; color: var(--cinnabar-deep); letter-spacing: .04em; word-break: break-all; }
.ticket__title { font-family: var(--font-serif); font-size: var(--fs-md); color: var(--ink-900); transition: color .2s; }
.ticket__title:hover { color: var(--cinnabar); }
.ticket__meta { margin-top: 6px; display: flex; flex-wrap: wrap; align-items: center; gap: 8px 14px; font-size: var(--fs-xs); color: var(--ink-400); }
.st { padding: 1px 8px; font-size: 11px; border: 1px solid var(--line); }
.st.is-wait { color: var(--gold-deep); border-color: var(--line-gold); background: rgba(168, 133, 63, .08); }
.st.is-ok { color: var(--pine); border-color: rgba(30, 58, 51, .35); background: rgba(30, 58, 51, .06); }
.st.is-off { color: var(--ink-400); }
.cancel-btn { border: 1px solid var(--line); background: var(--paper-50); padding: 6px 12px; font-size: var(--fs-xs); color: var(--ink-600); cursor: pointer; }
.cancel-btn:hover { border-color: var(--cinnabar); color: var(--cinnabar); }
.cancelled-note { font-size: var(--fs-xs); color: var(--ink-300); }
.uc-empty { padding: 48px 0; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 14px; color: var(--ink-400); font-size: var(--fs-sm); }
.uc-pager { display: flex; justify-content: flex-end; margin-top: 22px; }

@media (max-width: 720px) {
  .ticket { grid-template-columns: 1fr; gap: 12px; }
  .ticket__stub { padding-right: 0; padding-bottom: 10px; border-right: 0; border-bottom: 1px dashed var(--line-gold); }
}
</style>
