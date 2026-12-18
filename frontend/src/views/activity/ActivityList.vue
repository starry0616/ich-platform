<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { Location, Clock, ArrowRight } from '@element-plus/icons-vue'
import { getActivityList } from '@/api/activity'
import { resolveUrl, formatDate } from '@/utils/format'
import { activityStatusText } from '@/utils/activityStatus'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import { resolveProjectCover } from '@/utils/realImages'
import { cleanDisplayCopy, resolveActivityVisual } from '@/utils/heritageDisplay'
import SealMark from '@/components/front/SealMark.vue'

const activities = ref([])
const total = ref(0)
const loading = ref(false)
const loadFailed = ref(false)
const activeFilter = ref('ALL')
const query = reactive({ page: 1, size: 12 })

const openCount = computed(() => activities.value.filter((a) => a.status === 1).length)

const visibleActivities = computed(() => {
  if (activeFilter.value === 'OPEN') return activities.value.filter((a) => a.status === 1)
  if (activeFilter.value === 'PAST') return activities.value.filter((a) => a.status !== 1)
  return activities.value
})

const grouped = computed(() => {
  const map = new Map()
  for (const act of visibleActivities.value) {
    const d = act.startTime ? new Date(act.startTime) : null
    const valid = d && !isNaN(d.getTime())
    const key = valid ? `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}` : 'tbd'
    if (!map.has(key)) map.set(key, { key, label: monthLabel(d, valid), items: [] })
    map.get(key).items.push(act)
  }
  return [...map.values()]
    .sort((a, b) => {
      if (a.key === 'tbd') return 1
      if (b.key === 'tbd') return -1
      return a.key.localeCompare(b.key)
    })
    .map((g) => ({
      ...g,
      items: [...g.items].sort((a, b) => new Date(a.startTime) - new Date(b.startTime))
    }))
})

function monthLabel(d, valid) {
  if (!valid || !d) return '时间待定'
  return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, '0')}`
}
function typeText(t) { return { 1: '展演', 2: '体验课堂', 3: '讲座', 4: '展览' }[t] || '活动' }
function statusText(s) { return activityStatusText(s, '未知') }
function statusClass(s) { return { 1: 'is-open', 2: 'is-closed', 3: 'is-ongoing', 4: 'is-ended', 5: 'is-cancelled' }[s] || '' }
function dayOf(d) {
  if (!d) return '—'
  const dt = new Date(d)
  return isNaN(dt.getTime()) ? '—' : String(dt.getDate()).padStart(2, '0')
}
function weekdayOf(d) {
  if (!d) return ''
  const dt = new Date(d)
  return isNaN(dt.getTime()) ? '' : '周' + ['日', '一', '二', '三', '四', '五', '六'][dt.getDay()]
}
function timeRange(act) {
  const s = formatDate(act.startTime)
  const e = formatDate(act.endTime)
  if (!s) return ''
  if (!e) return s.slice(5, 16)
  const sameDay = s.slice(0, 10) === e.slice(0, 10)
  return sameDay ? `${s.slice(11, 16)}—${e.slice(11, 16)}` : `${s.slice(5, 16)}—${e.slice(5, 16)}`
}
function quotaInfo(act) {
  const quota = Number(act.quota) || 0
  const signed = Number(act.signed) || 0
  if (!quota) return { label: '名额不限', pct: 0, remain: null }
  return {
    label: `${signed} / ${quota}`,
    pct: Math.min(100, Math.round((signed / quota) * 100)),
    remain: Math.max(0, quota - signed)
  }
}
function excerptOf(act) {
  const raw = cleanDisplayCopy((act.content || '').replace(/<[^>]+>/g, ''))
  if (raw) return raw.length > 68 ? raw.slice(0, 68) + '…' : raw
  if (act.inheritorName) return `由传承人 ${act.inheritorName} 现场带领，点击查看详细时段安排与报名须知。`
  return '点击进入活动专页查看具体环节、场地指引与报名席位。'
}
function visualOf(act) {
  const v = resolveActivityVisual(act, null)
  if (v.url) return v
  const pc = resolveProjectCover({ id: act.projectId })
  if (pc && !shouldUsePlaceholder(pc)) return { url: pc, caption: act.projectName || '' }
  return { url: '', caption: '' }
}

async function load(p) {
  if (p) query.page = p
  loading.value = true
  loadFailed.value = false
  try {
    const res = await getActivityList({ page: query.page, size: query.size })
    const d = res.data || {}
    activities.value = d.records || (Array.isArray(d) ? d : [])
    total.value = d.total || (Array.isArray(d) ? d.length : 0)
  } catch (e) {
    activities.value = []
    total.value = 0
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

onMounted(() => load(1))
</script>

<template>
  <div class="cal">
    <div class="wrap">
      <!-- ===== 活动日程头：取消通用回纹带与报头双线 ===== -->
      <header class="cal__head">
        <div>
          <nav class="cal__crumb" aria-label="位置">
            <router-link to="/">首页</router-link>
            <span>/</span>
            <span>传承活动</span>
          </nav>
          <div class="cal__title-row">
            <h1 class="cal__title">传承活动</h1>
            <SealMark char="约" :size="32" aria-hidden="true" />
          </div>
          <p class="cal__sub">展演、体验课堂、讲座与特展——把非遗从展柜带回日常现场。</p>
        </div>

        <div class="cal__summary">
          <div class="cal__nums">
            <strong>{{ openCount }}</strong>
            <span>场正在报名</span>
          </div>
          <p class="cal__tip">本期共 {{ total }} 场 · 报名编号在「我的报名」中保存核销</p>
        </div>
      </header>

      <!-- 状态筛选栏 -->
      <div class="cal__bar">
        <div class="cal__tabs" role="tablist">
          <button type="button" class="cal__tab" :class="{ 'is-active': activeFilter === 'ALL' }" @click="activeFilter = 'ALL'">
            全部（{{ activities.length }}）
          </button>
          <button type="button" class="cal__tab" :class="{ 'is-active': activeFilter === 'OPEN' }" @click="activeFilter = 'OPEN'">
            报名中（{{ openCount }}）
          </button>
          <button type="button" class="cal__tab" :class="{ 'is-active': activeFilter === 'PAST' }" @click="activeFilter = 'PAST'">
            已截止 / 往期（{{ activities.length - openCount }}）
          </button>
        </div>
        <router-link to="/my-activities" class="link-line">查看我的报名凭证</router-link>
      </div>

      <!-- ===== 月度日程流（整行可点，去掉重复 4 个按钮噪音） ===== -->
      <div class="cal__body" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
        <section v-for="g in grouped" :key="g.key" class="month">
          <div class="month__head">
            <span class="month__ym">{{ g.label }}</span>
            <span class="month__count">{{ g.items.length }} 场活动</span>
          </div>

          <div class="month__rows">
            <router-link
              v-for="act in g.items"
              :key="act.id"
              :to="`/activities/${act.id}`"
              class="row"
              :class="{ 'is-closed': act.status !== 1 }"
            >
              <!-- 左侧日期签 -->
              <div class="row__date">
                <strong>{{ dayOf(act.startTime) }}</strong>
                <span>{{ weekdayOf(act.startTime) }}</span>
              </div>

              <!-- 3:2 实景图或深绿排印票面（无灰底占位“非”字框） -->
              <div class="row__media">
                <img v-if="visualOf(act).url" :src="resolveUrl(visualOf(act).url)" :alt="act.title" loading="lazy" decoding="async" />
                <div v-else class="row__ticket">
                  <span>{{ typeText(act.activityType) }}</span>
                  <strong>{{ dayOf(act.startTime) }} 日</strong>
                  <em>{{ act.address || '馆内专场' }}</em>
                </div>
              </div>

              <!-- 核心信息：活动标题最高级，附“你会做什么”摘要 -->
              <div class="row__body">
                <div class="row__meta">
                  <span class="row__type">{{ typeText(act.activityType) }}</span>
                  <span class="row__clock"><el-icon><Clock /></el-icon>{{ timeRange(act) }}</span>
                  <span class="row__status" :class="statusClass(act.status)">{{ statusText(act.status) }}</span>
                </div>

                <h2 class="row__title">{{ act.title }}</h2>
                <p class="row__excerpt">{{ excerptOf(act) }}</p>

                <div class="row__foot">
                  <span><el-icon><Location /></el-icon>{{ act.address || '地点待公布' }}</span>
                  <span v-if="act.inheritorName">领衔 · {{ act.inheritorName }}</span>
                  <span v-if="act.projectName" class="row__proj">{{ act.projectName }}</span>

                  <div class="row__quota">
                    <span>{{ quotaInfo(act).label }}</span>
                    <div class="row__bar" v-if="act.quota"><i :style="{ width: quotaInfo(act).pct + '%' }"></i></div>
                    <em v-if="quotaInfo(act).remain !== null">余 {{ quotaInfo(act).remain }}</em>
                  </div>
                </div>
              </div>

              <span class="row__arrow" aria-hidden="true"><el-icon><ArrowRight /></el-icon></span>
            </router-link>
          </div>
        </section>

        <div v-if="!loading && loadFailed" class="cal__state">
          <h3>没能取到活动日程</h3>
          <button type="button" class="btn btn--ghost btn--sm" @click="load(1)">重新加载</button>
        </div>
        <div v-else-if="!loading && !visibleActivities.length" class="cal__state">
          <h3>当前筛选下暂无活动</h3>
          <button v-if="activeFilter !== 'ALL'" type="button" class="btn btn--ghost btn--sm" @click="activeFilter = 'ALL'">查看全部活动</button>
        </div>
      </div>

      <footer class="cal__pager" v-if="total > query.size">
        <span>第 {{ query.page }} / {{ Math.ceil(total / query.size) }} 页 · 共 {{ total }} 场</span>
        <el-pagination
          v-model:current-page="query.page"
          :page-size="query.size"
          :total="total"
          layout="prev, pager, next"
          background
          @current-change="load()"
        />
      </footer>
    </div>
  </div>
</template>

<style scoped>
.cal { padding: clamp(26px, 3.8vw, 48px) 0 clamp(64px, 8vw, 108px); }

.cal__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px 32px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--ink-800);
}
.cal__crumb { display: flex; gap: 8px; font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .1em; margin-bottom: 12px; }
.cal__crumb a:hover { color: var(--cinnabar); }
.cal__title-row { display: flex; align-items: center; gap: 14px; }
.cal__title { font-size: clamp(32px, 4.2vw, 48px); letter-spacing: .18em; line-height: 1.14; }
.cal__sub { margin-top: 10px; font-size: var(--fs-sm); color: var(--ink-500); }

.cal__summary {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  padding-left: 24px;
  border-left: 1px solid var(--line-gold);
}
.cal__nums { display: flex; align-items: baseline; gap: 8px; }
.cal__nums strong { font-family: var(--font-serif); font-size: 36px; line-height: 1; color: var(--cinnabar); }
.cal__nums span { font-size: var(--fs-xs); color: var(--ink-700); letter-spacing: .1em; }
.cal__tip { font-size: 11.5px; color: var(--ink-400); }

.cal__bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 20px;
  padding: 13px 0;
  border-bottom: 1px solid var(--line-gold);
}
.cal__tabs { display: flex; flex-wrap: wrap; gap: 8px 22px; }
.cal__tab {
  border: 0; background: none; padding: 4px 0; font-size: var(--fs-sm); color: var(--ink-500);
  cursor: pointer; position: relative; transition: color .2s;
}
.cal__tab:hover { color: var(--ink-900); }
.cal__tab.is-active { color: var(--cinnabar); font-weight: 600; }
.cal__tab.is-active::after { content: ''; position: absolute; left: 0; right: 0; bottom: -2px; height: 2px; background: var(--cinnabar); }

.cal__body { padding-top: clamp(22px, 3vw, 34px); min-height: 360px; }
.month + .month { margin-top: clamp(32px, 4.5vw, 52px); }

/* 月份标签降级为安静眉标，不再大于活动标题 */
.month__head {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line);
}
.month__ym { font-family: var(--font-mono); font-size: 13px; letter-spacing: .16em; color: var(--gold-deep); font-weight: 600; }
.month__count { font-size: 11.5px; color: var(--ink-400); }

.row {
  position: relative;
  display: grid;
  grid-template-columns: 74px 236px minmax(0, 1fr) 28px;
  gap: 24px;
  align-items: center;
  padding: 24px 12px 24px 4px;
  border-bottom: 1px solid var(--line-soft);
  transition: background .25s, padding-left .3s var(--ease-out);
}
.row:hover {
  background: rgba(252, 248, 240, .65);
  padding-left: 12px;
}
.row.is-closed { opacity: .82; }

.row__date {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 10px 6px;
  border-right: 1px solid var(--line-gold);
}
.row__date strong { font-family: var(--font-serif); font-size: 30px; line-height: 1.05; color: var(--cinnabar); }
.row.is-closed .row__date strong { color: var(--ink-500); }
.row__date span { margin-top: 4px; font-size: 11px; color: var(--ink-400); letter-spacing: .08em; }

.row__media {
  aspect-ratio: 3 / 2;
  overflow: hidden;
  background: var(--pine-deep);
  border: 1px solid var(--line-soft);
}
.row__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .8s var(--ease-out); }
.row:hover .row__media img { transform: scale(1.04); }

.row__ticket {
  width: 100%;
  height: 100%;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  background: radial-gradient(circle at 80% 20%, rgba(168, 133, 63, .22), transparent 60%), var(--pine-deep);
  color: var(--paper-50);
}
.row__ticket span { font-size: 11px; letter-spacing: .2em; color: var(--gold-light); }
.row__ticket strong { font-family: var(--font-serif); font-size: 24px; letter-spacing: .08em; }
.row__ticket em { font-style: normal; font-size: 11px; color: rgba(245, 237, 221, .7); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.row__body { min-width: 0; display: flex; flex-direction: column; }
.row__meta { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 14px; font-size: 11.5px; color: var(--ink-400); }
.row__type { color: var(--gold-deep); font-weight: 500; }
.row__clock { display: inline-flex; align-items: center; gap: 4px; font-family: var(--font-mono); }
.row__status { padding: 1px 8px; border: 1px solid var(--line); color: var(--ink-400); }
.row__status.is-open { color: var(--cinnabar); border-color: rgba(165, 43, 38, .4); background: rgba(165, 43, 38, .05); }
.row__status.is-ongoing { color: var(--gold-deep); border-color: var(--line-gold); }

.row__title {
  margin-top: 8px;
  font-size: clamp(21px, 2vw, 25px);
  line-height: 1.35;
  letter-spacing: .04em;
  color: var(--ink-900);
  transition: color .25s;
}
.row:hover .row__title { color: var(--cinnabar); }
.row__excerpt {
  margin-top: 7px;
  font-size: var(--fs-sm);
  line-height: 1.75;
  color: var(--ink-500);
}
.row__foot {
  margin-top: 12px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 18px;
  font-size: var(--fs-xs);
  color: var(--ink-400);
}
.row__foot > span { display: inline-flex; align-items: center; gap: 4px; }
.row__proj { color: var(--gold-deep); }
.row__quota {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 11.5px;
}
.row__bar { width: 78px; height: 3px; background: var(--line-soft); overflow: hidden; }
.row__bar i { display: block; height: 100%; background: var(--gold); }
.row__quota em { font-style: normal; color: var(--cinnabar); }

.row__arrow {
  color: var(--ink-300);
  font-size: 16px;
  opacity: .55;
  transition: transform .3s var(--ease-out), color .25s, opacity .25s;
}
.row:hover .row__arrow { color: var(--cinnabar); opacity: 1; transform: translateX(4px); }

.cal__state { text-align: center; padding: 64px 0; display: flex; flex-direction: column; align-items: center; gap: 10px; }
.cal__pager {
  display: flex; flex-wrap: wrap; align-items: center; gap: 18px;
  margin-top: 36px; padding-top: 18px; border-top: 1px solid var(--line); font-size: var(--fs-xs); color: var(--ink-400);
}
.cal__pager :deep(.el-pagination) { margin-left: auto; }

@media (max-width: 960px) {
  .row { grid-template-columns: 60px 180px minmax(0, 1fr); }
  .row__arrow { display: none; }
  .row__quota { margin-left: 0; }
}
@media (max-width: 720px) {
  .cal__summary { align-items: flex-start; padding-left: 0; border-left: 0; }
  .row { grid-template-columns: 54px minmax(0, 1fr); gap: 12px 14px; align-items: start; padding: 18px 0; }
  .row__media { grid-column: 2; }
  .row__body { grid-column: 2; }
  .cal__pager :deep(.el-pagination) { margin-left: 0; }
}
</style>
