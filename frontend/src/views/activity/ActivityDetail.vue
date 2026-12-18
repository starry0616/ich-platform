<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Clock, Location, User, Ticket, ArrowRight, Check } from '@element-plus/icons-vue'
import { getActivityDetail, signupActivity, cancelSignup, getMySignups } from '@/api/activity'
import { getArticleList } from '@/api/article'
import { useUserStore } from '@/stores/user'
import { resolveUrl, formatDate } from '@/utils/format'
import { activityStatusText } from '@/utils/activityStatus'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import { resolveProjectCover } from '@/utils/realImages'
import { cleanDisplayCopy, buildActivityItinerary, resolveActivityVisual } from '@/utils/heritageDisplay'
import SealMark from '@/components/front/SealMark.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const activity = ref(null)
const loading = ref(false)
const loadFailed = ref(false)
const loadError = ref('')
const signupBusy = ref(false)
const cancelBusy = ref(false)
const mySignupNo = ref('')
const matchedArticle = ref(null)

const statusText = computed(() => activityStatusText(activity.value && activity.value.status, '未知'))
const statusClass = computed(() => ({ 1: 'is-open', 2: 'is-closed', 3: 'is-ongoing', 4: 'is-ended', 5: 'is-cancelled' }[activity.value && activity.value.status] || ''))
const signedUp = computed(() => !!mySignupNo.value)
const isFull = computed(() => {
  const a = activity.value
  return !!(a && a.quota && (a.signed || 0) >= a.quota)
})
const canSignup = computed(() => !!(activity.value && activity.value.status === 1 && !isFull.value))
const signupLabel = computed(() => {
  if (signedUp.value) return '您已报名本次活动'
  if (!activity.value) return '立即报名'
  if (activity.value.status !== 1) return statusText.value
  if (isFull.value) return '名额已满'
  return '立即报名'
})
const signupDisabled = computed(() => signupBusy.value || signedUp.value || !canSignup.value)
const quotaLabel = computed(() => {
  const a = activity.value
  if (!a || !a.quota) return '名额不限'
  return `${a.signed || 0} / ${a.quota} 人`
})
const remainingCount = computed(() => {
  const a = activity.value
  if (!a || !a.quota) return null
  return Math.max(0, a.quota - (a.signed || 0))
})
const quotaPct = computed(() => {
  const a = activity.value
  if (!a || !a.quota) return 0
  return Math.min(100, Math.round(((a.signed || 0) / a.quota) * 100))
})

const visual = computed(() => resolveActivityVisual(activity.value, matchedArticle.value))
const projectCover = computed(() => resolveProjectCover({ id: activity.value && activity.value.projectId }))
const projectCoverOk = computed(() => !!(activity.value && activity.value.projectId && projectCover.value && !shouldUsePlaceholder(projectCover.value)))
const isRichContent = computed(() => /<[a-z][^>]*>/i.test((activity.value && activity.value.content) || ''))
const cleanContent = computed(() => cleanDisplayCopy(activity.value && activity.value.content))
const itinerary = computed(() => buildActivityItinerary(activity.value))

function typeText(t) { return { 1: '展演', 2: '体验课堂', 3: '讲座', 4: '展览' }[t] || '活动' }
function monthOf(d) {
  if (!d) return '—'
  const dt = new Date(d)
  return isNaN(dt.getTime()) ? '—' : `${dt.getMonth() + 1}月`
}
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
function timeRangeText(a) {
  if (!a) return ''
  const s = formatDate(a.startTime)
  const e = formatDate(a.endTime)
  if (!s) return '时间待定'
  if (!e) return s
  return s.slice(0, 10) === e.slice(0, 10) ? `${s} — ${e.slice(11, 16)}` : `${s} — ${e}`
}

async function load(aid) {
  loading.value = true
  loadFailed.value = false
  loadError.value = ''
  matchedArticle.value = null
  mySignupNo.value = ''
  try {
    const res = await getActivityDetail(Number(aid))
    activity.value = res.data
    if (activity.value && activity.value.projectId) {
      try {
        const ar = await getArticleList({ page: 1, size: 50 })
        const list = (ar.data && ar.data.records) || ar.data || []
        matchedArticle.value = list.find((a) => a.projectId === activity.value.projectId) || null
      } catch (e) {}
    }
    if (userStore.isLoggedIn) {
      try {
        const r = await getMySignups({ page: 1, size: 100 })
        const list = (r.data && r.data.records) || r.data || []
        const m = list.find((s) => s.activityId === Number(aid) && s.status !== 2)
        mySignupNo.value = m ? (m.signupNo || '') : ''
      } catch (e) {}
    }
  } catch (e) {
    activity.value = null
    loadFailed.value = true
    loadError.value = (e && e.message) || '活动不存在或已下架'
  } finally {
    loading.value = false
  }
}

async function doSignup() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录后再报名活动')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (signupDisabled.value) return
  signupBusy.value = true
  try {
    const res = await signupActivity(Number(route.params.id))
    const d = res.data || {}
    mySignupNo.value = d.signupNo || (typeof d === 'string' ? d : '已登记')
    if (activity.value) activity.value.signed = (activity.value.signed || 0) + 1
    ElMessage.success('报名成功，报名编号已保存至「我的报名」')
  } catch (e) {
    ElMessage.error((e && e.message) || '报名失败')
  } finally {
    signupBusy.value = false
  }
}

async function doCancel() {
  if (cancelBusy.value) return
  try {
    await ElMessageBox.confirm('确定取消本次活动报名？取消后名额将释放给其他馆友。', '取消报名', {
      confirmButtonText: '确认取消', cancelButtonText: '保留名额', type: 'warning'
    })
  } catch (e) { return }
  cancelBusy.value = true
  try {
    await cancelSignup(Number(route.params.id))
    mySignupNo.value = ''
    if (activity.value) activity.value.signed = Math.max(0, (activity.value.signed || 1) - 1)
    ElMessage.success('已取消报名')
  } catch (e) {
    ElMessage.error((e && e.message) || '取消失败')
  } finally {
    cancelBusy.value = false
  }
}

onMounted(() => load(route.params.id))
watch(() => route.params.id, (nextId) => { if (nextId) load(nextId) })
</script>

<template>
  <div class="evpage" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
    <div class="wrap" v-if="activity">
      <nav class="evpage__crumb" aria-label="位置">
        <router-link to="/">首页</router-link>
        <span>/</span>
        <router-link to="/activities">传承活动</router-link>
        <span>/</span>
        <span class="is-current">{{ activity.title }}</span>
      </nav>

      <header class="evhead">
        <figure class="evhead__media">
          <template v-if="visual.url">
            <img class="hero-zoom" :src="resolveUrl(visual.url)" :alt="activity.title" decoding="async" fetchpriority="high" />
            <figcaption class="evhead__cap">{{ visual.caption }}</figcaption>
          </template>
          <div v-else class="evhead__ticket-art">
            <span class="ticket-art__type">{{ typeText(activity.activityType) }} · 馆内专场</span>
            <strong class="ticket-art__title">{{ activity.title }}</strong>
            <span class="ticket-art__place">{{ activity.address || '非遗数字博物馆' }}</span>
          </div>
          <div class="evhead__date-stub">
            <span class="stub-m">{{ monthOf(activity.startTime) }}</span>
            <strong class="stub-d">{{ dayOf(activity.startTime) }}</strong>
            <span class="stub-w">{{ weekdayOf(activity.startTime) }}</span>
          </div>
        </figure>

        <div class="evhead__info">
          <div class="evhead__badges">
            <span class="ev-type">{{ typeText(activity.activityType) }}</span>
            <span class="ev-status" :class="statusClass">{{ statusText }}</span>
          </div>
          <h1 class="evhead__title">{{ activity.title }}</h1>
          <p class="evhead__lead" v-if="cleanContent && !isRichContent">{{ cleanContent }}</p>

          <ul class="evhead__facts">
            <li><el-icon><Clock /></el-icon><span>{{ timeRangeText(activity) }}</span></li>
            <li><el-icon><Location /></el-icon><span>{{ activity.address || '地点待公布' }}</span></li>
            <li v-if="activity.inheritorName"><el-icon><User /></el-icon><span>主讲 / 示范：{{ activity.inheritorName }}</span></li>
            <li><el-icon><Ticket /></el-icon><span>名额 {{ quotaLabel }}</span></li>
          </ul>
        </div>
      </header>

      <div class="evbody">
        <main class="evbody__main">
          <section v-if="isRichContent" class="evsec">
            <div class="evsec__head"><h2>活动简介</h2></div>
            <div class="rich-text evsec__rich" v-html="activity.content"></div>
          </section>

          <section class="evsec">
            <div class="evsec__head">
              <h2>你会经历什么</h2>
              <span>按活动时段安排 · 共 {{ itinerary.length }} 个环节</span>
            </div>

            <ol class="flow" v-reveal.seq>
              <li v-for="(step, idx) in itinerary" :key="idx" class="flow__step">
                <div class="flow__time">{{ step.time }}</div>
                <div class="flow__dot" aria-hidden="true"></div>
                <div class="flow__body">
                  <h3>{{ step.title }}</h3>
                  <p>{{ step.desc }}</p>
                </div>
              </li>
            </ol>
          </section>

          <section class="evsec" v-if="activity.projectId">
            <div class="evsec__head">
              <h2>关联非遗馆藏</h2>
              <span>行前预习项目脉络</span>
            </div>

            <router-link :to="`/projects/${activity.projectId}`" class="rel-proj">
              <div class="rel-proj__media">
                <img v-if="projectCoverOk" :src="resolveUrl(projectCover)" :alt="activity.projectName" loading="lazy" />
                <div v-else class="rel-proj__ph">{{ (activity.projectName || '艺').charAt(0) }}</div>
              </div>
              <div class="rel-proj__body">
                <span class="rel-proj__tag">非遗馆藏档案</span>
                <h3>{{ activity.projectName || '查看关联非遗项目' }}</h3>
                <p v-if="activity.inheritorName">关联传承人：{{ activity.inheritorName }}。点击进入项目数字展厅查看技艺脉络与图文档案。</p>
                <p v-else>点击进入该项目数字展厅，提前了解技艺源流、工序与代表图版。</p>
                <span class="rel-proj__cta">进入数字展厅 <el-icon><ArrowRight /></el-icon></span>
              </div>
            </router-link>
          </section>
        </main>

        <aside class="evbody__aside">
          <div class="pass">
            <div class="pass__head">
              <div class="pass__title">
                <span>席位与报名</span>
                <em class="ev-status" :class="statusClass">{{ statusText }}</em>
              </div>
              <SealMark char="约" :size="30" />
            </div>

            <div class="pass__quota">
              <div class="pass__quota-row">
                <strong>{{ quotaLabel }}</strong>
                <span v-if="remainingCount !== null">剩余 {{ remainingCount }} 席</span>
              </div>
              <div class="pass__bar" v-if="activity.quota">
                <i :style="{ width: quotaPct + '%' }"></i>
              </div>
              <p class="pass__deadline" v-if="activity.signupDeadline">
                报名截止：{{ formatDate(activity.signupDeadline) }}
              </p>
            </div>

            <div v-if="signedUp" class="pass__voucher">
              <div class="pass__voucher-top">
                <el-icon><Check /></el-icon>
                <span>报名成功 · 电子核销凭证</span>
              </div>
              <div class="pass__code">{{ mySignupNo }}</div>
              <div class="pass__voucher-ops">
                <router-link to="/my-activities" class="link-line">前往「我的报名」</router-link>
                <button type="button" class="cancel-link" :disabled="cancelBusy" @click="doCancel">
                  {{ cancelBusy ? '取消中…' : '取消报名' }}
                </button>
              </div>
            </div>

            <div v-else class="pass__actions">
              <button type="button" class="btn pass__btn" :disabled="signupDisabled" @click="doSignup">
                {{ signupBusy ? '提交报名中…' : signupLabel }}
              </button>
              <p v-if="!userStore.isLoggedIn" class="pass__login-tip">
                游客可先浏览行程，报名需先 <router-link :to="{ path: '/login', query: { redirect: route.fullPath } }">登录账号</router-link>。
              </p>
            </div>

            <div class="pass__guide">
              <h3>报名后须知</h3>
              <ul>
                <li><strong>生成编号：</strong>提交后立即获得专属报名编号，自动存入个人中心「我的报名」。</li>
                <li><strong>现场核销：</strong>活动当日提前 15 分钟到场，向工作人员出示报名编号完成签到。</li>
                <li><strong>行程变更：</strong>如临时无法到场，可在本页或「我的报名」中随时取消并释放席位。</li>
              </ul>
            </div>

            <div class="pass__foot">
              <router-link to="/activities" class="link-line">返回全部活动日程</router-link>
            </div>
          </div>
        </aside>
      </div>
    </div>

    <div v-else-if="!loading && loadFailed" class="wrap evpage__state">
      <h1>未能读取该活动详情</h1>
      <p>{{ loadError }}</p>
      <router-link to="/activities" class="btn btn--ghost btn--sm">返回活动列表</router-link>
    </div>

    <div v-if="activity" class="mobile-bar">
      <div class="mobile-bar__meta">
        <strong>{{ signedUp ? `编号 ${mySignupNo}` : quotaLabel }}</strong>
        <span>{{ statusText }}</span>
      </div>
      <button v-if="!signedUp" type="button" class="btn btn--sm" :disabled="signupDisabled" @click="doSignup">
        {{ signupBusy ? '提交中…' : signupLabel }}
      </button>
      <router-link v-else to="/my-activities" class="btn btn--ghost btn--sm">查看凭证</router-link>
    </div>
  </div>
</template>

<style scoped>
.evpage { padding: clamp(22px, 3vw, 40px) 0 clamp(68px, 8vw, 108px); }
.evpage__crumb {
  display: flex; flex-wrap: wrap; gap: 8px; font-size: var(--fs-2xs); color: var(--ink-400);
  letter-spacing: .1em; padding-bottom: 18px; border-bottom: 1px solid var(--line); margin-bottom: clamp(22px, 3vw, 34px);
}
.evpage__crumb a:hover { color: var(--cinnabar); }
.evpage__crumb .is-current { color: var(--ink-700); }

.evhead {
  display: grid; grid-template-columns: minmax(0, 1.38fr) minmax(300px, 1fr);
  gap: clamp(24px, 3.6vw, 48px); align-items: stretch;
  padding-bottom: clamp(28px, 3.6vw, 42px); border-bottom: 1px solid var(--line-gold);
}
.evhead__media { position: relative; min-height: 360px; aspect-ratio: 16 / 10; overflow: hidden; background: var(--pine-deep); border: 1px solid var(--line); }
.evhead__media img { width: 100%; height: 100%; object-fit: cover; }
.evhead__cap { position: absolute; left: 14px; bottom: 12px; padding: 4px 10px; background: rgba(19, 36, 31, .78); color: rgba(252, 248, 240, .92); font-size: 11px; letter-spacing: .06em; }
.evhead__date-stub {
  position: absolute; top: 16px; left: 16px; width: 68px; padding: 10px 8px;
  background: var(--cinnabar); color: var(--paper-50); display: flex; flex-direction: column; align-items: center;
  text-align: center; box-shadow: 0 10px 24px rgba(18, 23, 26, .28);
}
.stub-m { font-size: 11px; letter-spacing: .12em; opacity: .88; }
.stub-d { font-family: var(--font-serif); font-size: 28px; line-height: 1.1; margin: 2px 0; }
.stub-w { font-size: 11px; opacity: .82; }

.evhead__ticket-art {
  width: 100%; height: 100%; padding: 48px 36px 36px 108px;
  display: flex; flex-direction: column; justify-content: center; gap: 12px;
  background: radial-gradient(circle at 82% 24%, rgba(168, 133, 63, .18), transparent 55%), var(--pine-deep);
  color: var(--paper-50);
}
.ticket-art__type { font-size: 12px; letter-spacing: .2em; color: var(--gold-light); }
.ticket-art__title { font-family: var(--font-serif); font-size: clamp(24px, 2.8vw, 34px); letter-spacing: .08em; line-height: 1.35; }
.ticket-art__place { font-size: var(--fs-sm); color: rgba(245, 237, 221, .72); }

.evhead__info { display: flex; flex-direction: column; justify-content: center; }
.evhead__badges { display: flex; align-items: center; gap: 10px; }
.ev-type { padding: 2px 10px; border: 1px solid var(--line-gold); background: rgba(168, 133, 63, .08); color: var(--gold-deep); font-size: 11.5px; letter-spacing: .12em; }
.ev-status { font-style: normal; padding: 2px 9px; font-size: 11.5px; letter-spacing: .08em; border: 1px solid var(--line); color: var(--ink-500); }
.ev-status.is-open { color: var(--cinnabar); border-color: rgba(165, 43, 38, .4); background: rgba(165, 43, 38, .05); }
.ev-status.is-ongoing { color: var(--gold-deep); border-color: var(--line-gold); }

.evhead__title { margin-top: 14px; font-size: clamp(28px, 3vw, 38px); line-height: 1.3; letter-spacing: .05em; }
.evhead__lead { margin-top: 14px; padding-left: 14px; border-left: 2px solid var(--gold); font-size: var(--fs-base); line-height: 1.85; color: var(--ink-600); }
.evhead__facts { margin-top: 22px; padding-top: 18px; border-top: 1px solid var(--line-soft); display: flex; flex-direction: column; gap: 10px; }
.evhead__facts li { display: flex; align-items: center; gap: 10px; font-size: var(--fs-sm); color: var(--ink-700); }
.evhead__facts :deep(.el-icon) { color: var(--gold-deep); font-size: 15px; flex-shrink: 0; }

.evbody { display: grid; grid-template-columns: minmax(0, 1fr) 356px; gap: clamp(32px, 4.5vw, 60px); align-items: start; padding-top: clamp(32px, 4vw, 48px); }
.evbody__main { display: flex; flex-direction: column; gap: clamp(36px, 4.5vw, 52px); min-width: 0; }
.evsec__head { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 10px; padding-bottom: 12px; border-bottom: 1px solid var(--line); margin-bottom: 22px; }
.evsec__head h2 { font-size: clamp(20px, 2vw, 24px); letter-spacing: .1em; }
.evsec__head span { font-size: var(--fs-xs); color: var(--ink-400); }
.evsec__rich { font-size: var(--fs-base); line-height: 1.95; color: var(--ink-700); }

.flow { display: flex; flex-direction: column; }
.flow__step { display: grid; grid-template-columns: 74px 20px minmax(0, 1fr); gap: 14px; padding: 18px 0; border-bottom: 1px solid var(--line-soft); align-items: start; }
/* 流程竖线：随序列自上而下画出，穿过各时间点 */
.flow { position: relative; --flow-dot-x: 92px; }
.flow::before {
  content: ''; position: absolute; left: var(--flow-dot-x); top: 28px; bottom: 28px; width: 1px;
  background: var(--line-gold-strong); transform: scaleY(0); transform-origin: top;
  transition: transform 1.1s var(--ease-out) .15s;
}
.flow.is-in::before { transform: scaleY(1); }
.flow__step:last-child { border-bottom: 0; }
.flow__time { font-family: var(--font-mono); font-size: 13px; color: var(--cinnabar); font-weight: 600; padding-top: 2px; }
.flow__dot { position: relative; z-index: 1; width: 9px; height: 9px; margin-top: 7px; border-radius: 50%; background: var(--gold); box-shadow: 0 0 0 4px rgba(168, 133, 63, .16); }
.flow__body h3 { font-size: var(--fs-md); letter-spacing: .05em; color: var(--ink-900); }
.flow__body p { margin-top: 6px; font-size: var(--fs-sm); line-height: 1.8; color: var(--ink-500); }

.rel-proj { display: grid; grid-template-columns: 230px minmax(0, 1fr); background: var(--paper-50); border: 1px solid var(--line); transition: border-color .3s; }
.rel-proj:hover { border-color: var(--cinnabar); }
.rel-proj__media { aspect-ratio: 4 / 3; overflow: hidden; background: var(--paper-200); }
.rel-proj__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .8s var(--ease-out); }
.rel-proj:hover .rel-proj__media img { transform: scale(1.04); }
.rel-proj__ph { width: 100%; height: 100%; display: grid; place-items: center; font-family: var(--font-serif); font-size: 36px; color: var(--ink-400); }
.rel-proj__body { display: flex; flex-direction: column; padding: 18px 22px; }
.rel-proj__tag { font-size: 11px; letter-spacing: .14em; color: var(--gold-deep); }
.rel-proj__body h3 { margin-top: 6px; font-size: 21px; letter-spacing: .05em; color: var(--ink-900); }
.rel-proj:hover .rel-proj__body h3 { color: var(--cinnabar); }
.rel-proj__body p { margin-top: 8px; font-size: var(--fs-xs); line-height: 1.8; color: var(--ink-500); }
.rel-proj__cta { margin-top: auto; padding-top: 12px; display: inline-flex; align-items: center; gap: 6px; font-size: var(--fs-xs); color: var(--cinnabar); }

.pass { position: sticky; top: calc(var(--header-h) + 24px); padding: 24px; background: var(--paper-50); border: 1px solid var(--line-gold); }
.pass__head { display: flex; align-items: center; justify-content: space-between; padding-bottom: 16px; border-bottom: 1px solid var(--line-soft); }
.pass__title { display: flex; align-items: center; gap: 10px; }
.pass__title > span { font-family: var(--font-serif); font-size: var(--fs-lg); letter-spacing: .1em; color: var(--ink-900); }

.pass__quota { padding: 18px 0; border-bottom: 1px solid var(--line-soft); }
.pass__quota-row { display: flex; justify-content: space-between; align-items: baseline; }
.pass__quota-row strong { font-family: var(--font-serif); font-size: 22px; color: var(--ink-900); }
.pass__quota-row span { font-size: var(--fs-xs); color: var(--cinnabar); }
.pass__bar { height: 4px; background: var(--line-soft); margin-top: 10px; overflow: hidden; }
.pass__bar i { display: block; height: 100%; background: var(--cinnabar); transition: width .5s var(--ease-out); }
.pass__deadline { margin-top: 10px; font-size: var(--fs-xs); color: var(--ink-400); }

.pass__actions { padding: 18px 0; border-bottom: 1px solid var(--line-soft); }
.pass__btn { width: 100%; }
.pass__btn:disabled { opacity: .55; cursor: not-allowed; }
.pass__login-tip { margin-top: 10px; font-size: var(--fs-xs); color: var(--ink-400); line-height: 1.7; }
.pass__login-tip a { color: var(--cinnabar); border-bottom: 1px solid rgba(165, 43, 38, .4); }

.pass__voucher { margin: 18px 0; padding: 16px; background: rgba(30, 58, 51, .06); border: 1px solid rgba(30, 58, 51, .28); }
.pass__voucher-top { display: flex; align-items: center; gap: 6px; font-size: var(--fs-xs); color: var(--pine); font-weight: 600; }
.pass__code { margin-top: 8px; font-family: var(--font-mono); font-size: 20px; letter-spacing: .08em; color: var(--ink-900); }
.pass__voucher-ops { margin-top: 12px; display: flex; align-items: center; justify-content: space-between; font-size: var(--fs-xs); }
.cancel-link { border: 0; background: none; color: var(--ink-400); cursor: pointer; font-size: var(--fs-xs); text-decoration: underline; }
.cancel-link:hover { color: var(--cinnabar); }

.pass__guide { padding: 18px 0; }
.pass__guide h3 { font-size: var(--fs-sm); letter-spacing: .1em; color: var(--ink-800); margin-bottom: 10px; }
.pass__guide ul { display: flex; flex-direction: column; gap: 8px; }
.pass__guide li { font-size: var(--fs-xs); line-height: 1.75; color: var(--ink-500); }
.pass__guide strong { color: var(--ink-800); font-weight: 600; }
.pass__foot { padding-top: 14px; border-top: 1px solid var(--line-soft); }

.evpage__state { text-align: center; padding: 72px 0; display: flex; flex-direction: column; align-items: center; gap: 12px; }
.mobile-bar { display: none; }

@media (max-width: 1024px) {
  .evhead { grid-template-columns: 1fr; }
  .evbody { grid-template-columns: 1fr; }
  .pass { position: static; }
}
@media (max-width: 720px) {
  .evpage { padding-bottom: 92px; }
  .evhead__media { min-height: 220px; }
  .evhead__ticket-art { padding: 84px 20px 24px; }
  .rel-proj { grid-template-columns: 1fr; }
  .flow__step { grid-template-columns: 58px 16px minmax(0, 1fr); gap: 10px; }
  .flow { --flow-dot-x: 72px; }
  .mobile-bar {
    position: fixed; left: 0; right: 0; bottom: 0; z-index: 40;
    display: flex; align-items: center; justify-content: space-between; gap: 12px;
    padding: 10px 16px; background: rgba(252, 248, 240, .96);
    border-top: 1px solid var(--line-gold); backdrop-filter: blur(8px);
  }
  .mobile-bar__meta { display: flex; flex-direction: column; font-size: 12px; }
  .mobile-bar__meta strong { color: var(--ink-900); font-family: var(--font-serif); font-size: 15px; }
  .mobile-bar__meta span { color: var(--cinnabar); font-size: 11px; }
}
</style>
