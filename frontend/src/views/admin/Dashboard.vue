<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { Collection, UserFilled, Document, Calendar, Avatar, Cpu, ArrowRight } from '@element-plus/icons-vue'
import request from '@/utils/request'

const loading = ref(false)
const trends = ref([]), dist = ref([]), logins = ref([]), signups = ref([])
// 各统计接口彼此独立：单项失败只在对应面板提示，不拖垮整体概览
const statsOk = ref(false)
const trendsOk = ref(false)
const distOk = ref(false)
const maxReg = ref(1), maxDist = ref(1), maxLogin = ref(1), maxSignup = ref(1)
const statsData = reactive({ projects: 0, inheritors: 0, articles: 0, activities: 0, users: 0, aiChats: 0 })

const cards = computed(() => [
  { label: '非遗项目', value: statsData.projects, icon: Collection, to: '/admin/projects' },
  { label: '传承人', value: statsData.inheritors, icon: UserFilled, to: '/admin/inheritors' },
  { label: '资讯文章', value: statsData.articles, icon: Document, to: '/admin/articles' },
  { label: '非遗活动', value: statsData.activities, icon: Calendar, to: '/admin/activities' },
  { label: '注册用户', value: statsData.users, icon: Avatar, to: '/admin/users' },
  { label: 'AI 问答', value: statsData.aiChats, icon: Cpu, to: '/admin/ai-settings' }
])

const QUICK = [
  { to: '/admin/projects', label: '项目审核' },
  { to: '/admin/inheritors', label: '传承人认证' },
  { to: '/admin/articles', label: '资讯审核' },
  { to: '/admin/comments', label: '评论与举报' },
  { to: '/admin/knowledge', label: '知识库索引' },
  { to: '/admin/logs', label: '操作日志' }
]

function barWidth(v, max) { const m = max || 1; return Math.round((v || 0) / m * 100) + '%' }
function shortDate(d) { return String(d || '').slice(5) }

onMounted(async () => {
  loading.value = true
  const [sRes, tRes, dRes] = await Promise.allSettled([
    request.get('/admin/stats/overview'),
    request.get('/admin/stats/trends?days=7'),
    // 后端实际提供的是 /admin/stats/category（返回 [{ name, value }]）；此前调用的是不存在的路径，面板恒为空
    request.get('/admin/stats/category')
  ])

  if (sRes.status === 'fulfilled' && sRes.value && sRes.value.data) {
    const sd = sRes.value.data
    Object.assign(statsData, {
      projects: sd.projects || 0, inheritors: sd.inheritors || 0,
      articles: sd.articles || 0, activities: sd.activities || 0,
      users: sd.users || 0, aiChats: sd.aiChats || 0
    })
    statsOk.value = true
  }

  if (tRes.status === 'fulfilled' && tRes.value && tRes.value.data) {
    const td = tRes.value.data
    const days = td.days || []
    const regs = td.registers || []; const logs = td.logins || []; const sups = td.signups || []
    trends.value = days.map((d, i) => ({ date: d, value: regs[i] || 0 }))
    logins.value = days.map((d, i) => ({ date: d, value: logs[i] || 0 }))
    signups.value = days.map((d, i) => ({ date: d, value: sups[i] || 0 }))
    maxReg.value = Math.max(1, ...regs)
    maxLogin.value = Math.max(1, ...logs)
    maxSignup.value = Math.max(1, ...sups)
    trendsOk.value = true
  }

  if (dRes.status === 'fulfilled' && dRes.value && Array.isArray(dRes.value.data)) {
    dist.value = dRes.value.data
    maxDist.value = Math.max(1, ...dist.value.map((d) => d.value || 0))
    distOk.value = true
  }
  loading.value = false
})
</script>

<template>
  <div class="dash" v-loading="loading">
    <header class="dash__head">
      <div>
        <h1>今日馆务一览</h1>
        <p class="dash__sub">馆藏、人物、内容、活动与用户运营的关键指标，按平台实时数据汇总。</p>
      </div>
      <nav class="dash__quick" aria-label="快捷入口">
        <router-link v-for="q in QUICK" :key="q.to" :to="q.to">{{ q.label }}<el-icon><ArrowRight /></el-icon></router-link>
      </nav>
    </header>

    <!-- 关键指标：一条横向指标带，细线分隔而非六张同款卡片 -->
    <p v-if="!loading && !statsOk" class="stats__unavailable">总览统计接口暂时不可用，下方指标可能不是最新数据。</p>
    <section class="stats" aria-label="关键指标">
      <router-link v-for="card in cards" :key="card.label" :to="card.to" class="stat">
        <div class="stat__top">
          <span class="stat__label">{{ card.label }}</span>
          <el-icon class="stat__icon"><component :is="card.icon" /></el-icon>
        </div>
        <strong class="stat__num">{{ card.value }}</strong>
        <span class="stat__go">进入管理</span>
      </router-link>
    </section>

    <div class="dash__grid">
      <section class="panel">
        <div class="panel__head"><h2>近 7 日注册趋势</h2><span>新注册用户 / 日</span></div>
        <p v-if="!trendsOk" class="panel__unavailable">该项统计接口暂时不可用，其余数据不受影响。</p>
        <el-empty v-else-if="!trends.length" description="暂无数据" :image-size="60" />
        <div v-for="t in trends" :key="t.date" class="bar-row">
          <span class="bar-date">{{ shortDate(t.date) }}</span>
          <div class="bar-track"><div class="bar-fill bar-fill--cinnabar" :style="{ width: barWidth(t.value, maxReg) }"></div></div>
          <span class="bar-val">{{ t.value }}</span>
        </div>
      </section>

      <section class="panel">
        <div class="panel__head"><h2>近 7 日活动报名</h2><span>报名人次 / 日</span></div>
        <p v-if="!trendsOk" class="panel__unavailable">该项统计接口暂时不可用，其余数据不受影响。</p>
        <el-empty v-else-if="!signups.length" description="暂无数据" :image-size="60" />
        <div v-for="t in signups" :key="t.date" class="bar-row">
          <span class="bar-date">{{ shortDate(t.date) }}</span>
          <div class="bar-track"><div class="bar-fill bar-fill--gold" :style="{ width: barWidth(t.value, maxSignup) }"></div></div>
          <span class="bar-val">{{ t.value }}</span>
        </div>
      </section>

      <section class="panel">
        <div class="panel__head"><h2>近 7 日登录趋势</h2><span>登录人次 / 日</span></div>
        <p v-if="!trendsOk" class="panel__unavailable">该项统计接口暂时不可用，其余数据不受影响。</p>
        <el-empty v-else-if="!logins.length" description="暂无数据" :image-size="60" />
        <div v-for="t in logins" :key="t.date" class="bar-row">
          <span class="bar-date">{{ shortDate(t.date) }}</span>
          <div class="bar-track"><div class="bar-fill bar-fill--pine" :style="{ width: barWidth(t.value, maxLogin) }"></div></div>
          <span class="bar-val">{{ t.value }}</span>
        </div>
      </section>

      <section class="panel">
        <div class="panel__head"><h2>馆藏门类分布</h2><span>项目数 / 门类</span></div>
        <p v-if="!distOk" class="panel__unavailable">门类分布统计接口暂时不可用，其余数据不受影响。</p>
        <el-empty v-else-if="!dist.length" description="暂无数据" :image-size="60" />
        <div v-for="d in dist" :key="d.name" class="bar-row bar-row--name">
          <span class="bar-name">{{ d.name }}</span>
          <div class="bar-track"><div class="bar-fill bar-fill--ink" :style="{ width: barWidth(d.value, maxDist) }"></div></div>
          <span class="bar-val">{{ d.value || 0 }}</span>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.dash__head {
  display: flex; flex-wrap: wrap; align-items: flex-end; justify-content: space-between; gap: 18px 32px;
  margin-bottom: 22px;
}
.dash__head h1 { margin-top: 0; font-size: clamp(24px, 2.6vw, 30px); letter-spacing: .12em; }
.dash__sub { margin-top: 6px; font-size: 12.5px; color: var(--ink-400); }
.dash__quick { display: flex; flex-wrap: wrap; gap: 8px 18px; }
.dash__quick a { display: inline-flex; align-items: center; gap: 3px; font-size: 12.5px; color: var(--ink-500); border-bottom: 1px solid var(--line); padding-bottom: 2px; transition: color .2s, border-color .2s; }
.dash__quick a:hover { color: var(--cinnabar); border-color: var(--cinnabar); }

.stats {
  display: grid; grid-template-columns: repeat(6, minmax(0, 1fr));
  background: var(--paper-50); border: 1px solid var(--line); border-top: 2px solid var(--ink-800);
}
.stat {
  display: flex; flex-direction: column; gap: 8px; padding: 18px 20px 16px;
  border-right: 1px solid var(--line-soft); transition: background .2s;
}
.stat:last-child { border-right: 0; }
.stat:hover { background: rgba(245, 237, 221, .5); }
.stat__top { display: flex; align-items: center; justify-content: space-between; }
.stat__label { font-size: 12px; color: var(--ink-500); letter-spacing: .1em; }
.stat__icon { color: var(--gold-deep); font-size: 16px; }
.stat__num { font-family: var(--font-serif); font-size: clamp(26px, 2.6vw, 34px); line-height: 1.05; color: var(--ink-900); }
.stat__go { font-size: 10.5px; color: var(--ink-300); letter-spacing: .1em; }

.panel__unavailable { padding: 26px 0; text-align: center; font-size: 12.5px; color: var(--ink-400); line-height: 1.7; }
.stats__unavailable { margin: -8px 0 12px; padding: 10px 14px; font-size: 12px; color: var(--gold-deep); background: rgba(168, 133, 63, .08); border: 1px solid var(--line-gold); }
.dash__grid {
  display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 18px; margin-top: 18px;
}
.panel { background: var(--paper-50); border: 1px solid var(--line); padding: 18px 20px 14px; }
.panel__head { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; padding-bottom: 10px; border-bottom: 1px solid var(--line-gold); margin-bottom: 12px; }
.panel__head h2 { font-size: 15px; letter-spacing: .1em; }
.panel__head span { font-size: 11px; color: var(--ink-400); letter-spacing: .08em; }

.bar-row { display: flex; align-items: center; gap: 12px; padding: 6px 0; }
.bar-date, .bar-name { width: 44px; flex-shrink: 0; font-family: var(--font-mono); font-size: 11.5px; color: var(--ink-400); }
.bar-row--name .bar-name { width: 108px; font-family: var(--font-sans); font-size: 12px; color: var(--ink-500); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.bar-track { flex: 1; height: 10px; background: rgba(27, 35, 32, .06); overflow: hidden; }
.bar-fill { height: 100%; min-width: 2px; transition: width .5s var(--ease-out); }
.bar-fill--cinnabar { background: var(--cinnabar); }
.bar-fill--gold { background: var(--gold); }
.bar-fill--pine { background: var(--pine-light); }
.bar-fill--ink { background: var(--ink-500); }
.bar-val { width: 28px; text-align: right; font-size: 11.5px; color: var(--ink-500); font-family: var(--font-mono); }

@media (max-width: 1180px) { .stats { grid-template-columns: repeat(3, minmax(0, 1fr)); } .stat:nth-child(3n) { border-right: 0; } .stat:nth-child(-n + 3) { border-bottom: 1px solid var(--line-soft); } }
@media (max-width: 860px) { .dash__grid { grid-template-columns: 1fr; } }
@media (max-width: 560px) { .stats { grid-template-columns: repeat(2, minmax(0, 1fr)); } .stat { border-right: 1px solid var(--line-soft) !important; border-bottom: 1px solid var(--line-soft); } .stat:nth-child(2n) { border-right: 0 !important; } }
</style>
