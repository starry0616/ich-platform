<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Star, StarFilled, Pointer, GoodsFilled, View, ArrowRight, Location, ChatDotRound } from '@element-plus/icons-vue'
import { getProjectDetail, getProjectList } from '@/api/project'
import { getInheritorDetail } from '@/api/inheritor'
import { getActivityList } from '@/api/activity'
import { favorite, like, comment, getComments, getInteractionState } from '@/api/interaction'
import { useUserStore } from '@/stores/user'
import { resolveUrl, formatDate } from '@/utils/format'
import { activityStatusText } from '@/utils/activityStatus'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import { resolveProjectCover } from '@/utils/realImages'
import {
  cleanDisplayCopy,
  getProjectMediaMeta,
  resolveProjectWorkshopPlate,
  resolveInheritorVisual,
  buildProjectExhibitionSteps
} from '@/utils/heritageDisplay'
import IchPlaceholder from '@/components/IchPlaceholder.vue'
import SealMark from '@/components/front/SealMark.vue'

const route = useRoute()
const userStore = useUserStore()

const project = ref(null)
const inheritor = ref(null)
const relatedInheritors = ref([])
const siblingProjects = ref([])
const comments = ref([])
const relActivities = ref([])
const relActLoading = ref(false)
const favState = ref(false)
const likeState = ref(false)
const commentText = ref('')
const commentOpen = ref(false)
const loading = ref(false)
const loadFailed = ref(false)
const favBusy = ref(false)
const likeBusy = ref(false)
const commentBusy = ref(false)
const heroNatural = ref({ w: 0, h: 0 })

const LEVELS = { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }
const levelText = computed(() => LEVELS[(project.value && project.value.level)] || '')
function levelTextFor(l) { return LEVELS[l] || '' }

const projectCover = computed(() => resolveProjectCover(project.value))
const hasCover = computed(() => !!(projectCover.value && !shouldUsePlaceholder(projectCover.value)))
const mediaMeta = computed(() => getProjectMediaMeta(project.value))

// 低清图（<720px）或竖幅长图（如峨山刺绣 371x1200）自动切入“展柜画框序厅”，杜绝 >2x 拉伸发虚或裁切主体
const useFramedHero = computed(() => {
  if (!hasCover.value) return true
  if (mediaMeta.value.lowRes || mediaMeta.value.orientation === 'tall' || mediaMeta.value.orientation === 'portrait') {
    return true
  }
  const { w, h } = heroNatural.value
  if (w > 0 && (w < 720 || (h > 0 && w / h < 0.95))) return true
  return false
})

const framedMaxWidth = computed(() => {
  const nw = heroNatural.value.w || mediaMeta.value.w || 420
  if (mediaMeta.value.orientation === 'tall') return '280px'
  if (mediaMeta.value.orientation === 'portrait') return '360px'
  return `${Math.min(Math.round(nw * 1.75), 540)}px`
})

const cleanSummary = computed(() => cleanDisplayCopy(project.value && project.value.summary))
const workshopPlate = computed(() => resolveProjectWorkshopPlate(project.value))
const exhibitionSteps = computed(() => buildProjectExhibitionSteps(project.value))

const allInheritors = computed(() => {
  if (relatedInheritors.value.length) return relatedInheritors.value
  return inheritor.value ? [inheritor.value] : []
})

const labelRows = computed(() => {
  const p = project.value || {}
  return [
    { k: '项目编号', v: p.projectCode },
    { k: '所属门类', v: p.categoryName },
    { k: '保护级别', v: levelText.value },
    { k: '公布批次', v: p.batchNo ? `第 ${p.batchNo} 批` : '' },
    { k: '公布年份', v: p.announceYear ? `${p.announceYear} 年` : '' },
    { k: '申报地区', v: p.region },
    { k: '保护单位', v: p.protectionUnit },
    { k: '项目类型', v: p.type }
  ].filter((r) => r.v)
})

const galleryPlates = computed(() => {
  const plates = []
  if (workshopPlate.value) {
    plates.push({
      key: 'workshop',
      url: workshopPlate.value.url,
      caption: workshopPlate.value.caption,
      tag: '技艺实景',
      title: `${project.value.projectName} · 现场工艺记录`,
      to: ''
    })
  }
  for (const sp of siblingProjects.value) {
    const cover = resolveProjectCover(sp)
    if (!cover || shouldUsePlaceholder(cover)) continue
    const sm = getProjectMediaMeta(sp)
    plates.push({
      key: `p-${sp.id}`,
      url: cover,
      caption: `${sp.region || '馆藏'} · ${sp.categoryName || ''}`,
      tag: levelTextFor(sp.level) || '馆藏',
      title: sp.projectName,
      to: `/projects/${sp.id}`,
      isTall: sm.orientation === 'tall' || sm.orientation === 'portrait',
      position: sm.position
    })
  }
  return plates.slice(0, 3)
})

function onHeroLoad(e) {
  const img = e && e.target
  if (img && img.naturalWidth) {
    heroNatural.value = { w: img.naturalWidth, h: img.naturalHeight }
  }
}

async function loadProject(pid) {
  loading.value = true
  loadFailed.value = false
  heroNatural.value = { w: 0, h: 0 }
  inheritor.value = null
  relatedInheritors.value = []
  siblingProjects.value = []
  relActivities.value = []
  try {
    const res = await getProjectDetail(pid)
    project.value = res.data
    relatedInheritors.value = (project.value && project.value.relatedInheritors) || []
    if (project.value && project.value.inheritorId) {
      try {
        const ir = await getInheritorDetail(project.value.inheritorId)
        inheritor.value = ir.data
      } catch (e) {}
    }
    await Promise.all([
      loadComments(pid),
      loadState(pid),
      loadRelActivities(pid),
      loadSiblings(project.value)
    ])
  } catch (e) {
    project.value = null
    loadFailed.value = true
    ElMessage.error('项目不存在或已下架')
  } finally {
    loading.value = false
  }
}

async function loadSiblings(p) {
  if (!p) return
  try {
    const res = await getProjectList({ categoryId: p.categoryId, page: 1, size: 8 })
    let list = ((res.data && res.data.records) || res.data || []).filter((x) => String(x.id) !== String(p.id))
    if (list.length < 3) {
      const allRes = await getProjectList({ page: 1, size: 12 })
      const extra = ((allRes.data && allRes.data.records) || allRes.data || []).filter(
        (x) => String(x.id) !== String(p.id) && !list.some((y) => y.id === x.id)
      )
      list = [...list, ...extra]
    }
    const scored = list.sort((a, b) => (getProjectMediaMeta(a).lowRes ? 1 : 0) - (getProjectMediaMeta(b).lowRes ? 1 : 0))
    siblingProjects.value = scored.slice(0, 3)
  } catch (e) {
    siblingProjects.value = []
  }
}

async function loadRelActivities(pid) {
  relActLoading.value = true
  try {
    const res = await getActivityList({ projectId: Number(pid), page: 1, size: 3 })
    relActivities.value = (res.data && res.data.records) || []
  } catch (e) {
    relActivities.value = []
  } finally {
    relActLoading.value = false
  }
}

async function loadComments(pid) {
  try {
    const res = await getComments({ targetType: 1, targetId: pid, page: 1, size: 100 })
    comments.value = (res.data && (res.data.records || res.data)) || []
  } catch (e) {
    comments.value = []
  }
}

async function loadState(pid) {
  if (!userStore.isLoggedIn) {
    favState.value = false
    likeState.value = false
    return
  }
  try {
    const res = await getInteractionState(1, pid)
    const d = res.data || {}
    favState.value = !!d.favorited
    likeState.value = !!d.liked
  } catch (e) {}
}

async function toggleFavorite() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }
  if (favBusy.value) return
  favBusy.value = true
  const pid = Number(route.params.id)
  try {
    const res = await favorite(1, pid)
    const d = res.data || {}
    favState.value = !!d.favorited
    if (project.value) {
      project.value.favoriteCount = Math.max(0, (project.value.favoriteCount || 0) + (favState.value ? 1 : -1))
    }
    ElMessage.success(favState.value ? '已收藏到「我的收藏」' : '已取消收藏')
  } catch (e) {
    ElMessage.error(e.message || '操作失败')
  } finally {
    favBusy.value = false
  }
}

async function toggleLike() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }
  if (likeBusy.value) return
  likeBusy.value = true
  const pid = Number(route.params.id)
  try {
    const res = await like(1, pid)
    const d = res.data || {}
    likeState.value = !!d.liked
    ElMessage.success(likeState.value ? '已点赞' : '已取消点赞')
  } catch (e) {
    ElMessage.error(e.message || '操作失败')
  } finally {
    likeBusy.value = false
  }
}

async function submitComment() {
  if (!userStore.isLoggedIn) { ElMessage.warning('请先登录'); return }
  const text = commentText.value.trim()
  if (!text) { ElMessage.warning('请输入留言内容'); return }
  if (commentBusy.value) return
  commentBusy.value = true
  const pid = Number(route.params.id)
  try {
    await comment({ targetType: 1, targetId: pid, content: text })
    commentText.value = ''
    commentOpen.value = false
    ElMessage.success('留言已发表')
    await loadComments(pid)
  } catch (e) {
    ElMessage.error(e.message || '留言失败')
  } finally {
    commentBusy.value = false
  }
}

onMounted(() => loadProject(route.params.id))
watch(() => route.params.id, (nextId) => {
  if (nextId) loadProject(nextId)
})
</script>

<template>
  <div class="hall" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
    <template v-if="project">
      <!-- ===== 序厅：高清全景 / 低清与竖幅自动切展柜画框 ===== -->
      <section class="hall__hero" :class="{ 'is-framed': useFramedHero }">
        <template v-if="!useFramedHero">
          <div class="hero-bg">
            <img
              class="hero-zoom"
              :src="resolveUrl(projectCover)"
              :alt="project.projectName"
              :style="{ objectPosition: mediaMeta.position }"
              decoding="async"
              fetchpriority="high"
              @load="onHeroLoad"
            />
            <div class="hero-bg__scrim"></div>
          </div>

          <div class="wrap hero-stage">
            <nav class="hall__crumb hall__crumb--light" aria-label="位置">
              <router-link to="/">首页</router-link>
              <span>/</span>
              <router-link to="/projects">非遗图录</router-link>
              <span>/</span>
              <span>{{ project.projectName }}</span>
            </nav>

            <div class="hero-stage__bottom">
              <div class="hero-stage__copy">
                <div class="hero-stage__meta">
                  <span class="badge-cinnabar" v-if="levelText">{{ levelText }}</span>
                  <span v-if="project.categoryName">{{ project.categoryName }}</span>
                  <span v-if="project.region">{{ project.region }}</span>
                  <span v-if="project.announceYear">{{ project.announceYear }} 年公布</span>
                </div>
                <h1 class="hero-stage__title">{{ project.projectName }}</h1>

                <div class="hero-stage__actions">
                  <button type="button" class="hbtn" :class="{ 'is-on': favState }" :disabled="favBusy" @click="toggleFavorite">
                    <el-icon><component :is="favState ? StarFilled : Star" /></el-icon>
                    <span>{{ favState ? '已收藏' : '收藏' }}</span>
                    <b>{{ project.favoriteCount || 0 }}</b>
                  </button>
                  <button type="button" class="hbtn" :class="{ 'is-on': likeState }" :disabled="likeBusy" @click="toggleLike">
                    <el-icon><component :is="likeState ? GoodsFilled : Pointer" /></el-icon>
                    <span>{{ likeState ? '已点赞' : '点赞' }}</span>
                  </button>
                  <span class="hero-stage__views"><el-icon><View /></el-icon>{{ project.viewCount || 0 }} 次观展</span>
                </div>
              </div>

              <div class="hero-stage__mark">
                <SealMark char="展" :size="44" />
                <span class="hero-stage__code" v-if="project.projectCode">{{ project.projectCode }}</span>
              </div>
            </div>
          </div>
        </template>

        <template v-else>
          <div class="wrap framed-stage">
            <nav class="hall__crumb hall__crumb--light" aria-label="位置">
              <router-link to="/">首页</router-link>
              <span>/</span>
              <router-link to="/projects">非遗图录</router-link>
              <span>/</span>
              <span>{{ project.projectName }}</span>
            </nav>

            <div class="framed-grid">
              <div class="framed-copy">
                <div class="hero-stage__meta">
                  <span class="badge-cinnabar" v-if="levelText">{{ levelText }}</span>
                  <span v-if="project.categoryName">{{ project.categoryName }}</span>
                  <span v-if="project.announceYear">{{ project.announceYear }} 年公布</span>
                </div>
                <h1 class="hero-stage__title">{{ project.projectName }}</h1>
                <p class="framed-region" v-if="project.region || project.protectionUnit">
                  {{ [project.region, project.protectionUnit].filter(Boolean).join(' · ') }}
                </p>

                <div class="hero-stage__actions">
                  <button type="button" class="hbtn" :class="{ 'is-on': favState }" :disabled="favBusy" @click="toggleFavorite">
                    <el-icon><component :is="favState ? StarFilled : Star" /></el-icon>
                    <span>{{ favState ? '已收藏' : '收藏' }}</span>
                    <b>{{ project.favoriteCount || 0 }}</b>
                  </button>
                  <button type="button" class="hbtn" :class="{ 'is-on': likeState }" :disabled="likeBusy" @click="toggleLike">
                    <el-icon><component :is="likeState ? GoodsFilled : Pointer" /></el-icon>
                    <span>{{ likeState ? '已点赞' : '点赞' }}</span>
                  </button>
                  <span class="hero-stage__views"><el-icon><View /></el-icon>{{ project.viewCount || 0 }} 次观展</span>
                </div>
              </div>

              <div class="framed-specimen">
                <figure class="specimen-mat" :style="{ maxWidth: framedMaxWidth }">
                  <img
                    v-if="hasCover"
                    :src="resolveUrl(projectCover)"
                    :alt="project.projectName"
                    decoding="async"
                    fetchpriority="high"
                    @load="onHeroLoad"
                  />
                  <IchPlaceholder v-else :title="project.projectName" :category="project.categoryName" ratio="4:3" />
                  <figcaption class="specimen-mat__cap">
                    <span>馆藏原图装裱</span>
                    <span v-if="project.projectCode">{{ project.projectCode }}</span>
                  </figcaption>
                </figure>
                <div class="framed-seal"><SealMark char="展" :size="38" /></div>
              </div>
            </div>
          </div>
        </template>
      </section>

      <!-- ===== 唯一展签墙牌 ===== -->
      <section class="plaque-band">
        <div class="wrap">
          <dl class="plaque">
            <div v-for="row in labelRows" :key="row.k" class="plaque__item">
              <dt>{{ row.k }}</dt>
              <dd>{{ row.v }}</dd>
            </div>
          </dl>
        </div>
      </section>

      <!-- ===== 展厅正区 ===== -->
      <div class="hall__content wrap">
        <section class="chapter chapter--intro">
          <div class="chapter__aside-title">
            <span class="chapter__no">序</span>
            <h2>展陈导言</h2>
          </div>
          <div class="chapter__body">
            <p class="lead-prose">{{ cleanSummary || `「${project.projectName}」为${project.region || '我国'}具有代表性的${project.categoryName || '非物质文化遗产'}项目。` }}</p>
            <div v-if="project.history" class="sub-block">
              <h3>历史渊源</h3>
              <p>{{ cleanDisplayCopy(project.history) }}</p>
            </div>
            <div v-if="project.content" class="sub-block">
              <h3>技艺与流变</h3>
              <div class="rich-text" v-html="project.content"></div>
            </div>
            <div v-if="project.statusDesc" class="sub-block">
              <h3>传承现状</h3>
              <p>{{ cleanDisplayCopy(project.statusDesc) }}</p>
            </div>
          </div>
        </section>

        <section class="chapter">
          <div class="chapter__head">
            <div class="chapter__title-group">
              <span class="chapter__no">展线</span>
              <h2>技艺脉络与观展要点</h2>
            </div>
            <span class="chapter__hint">按「{{ project.categoryName || '非遗技艺' }}」门类规律拆解</span>
          </div>

          <ol class="steps-rail" :class="{ 'is-five': exhibitionSteps.length === 5 }" v-reveal.seq>
            <li v-for="(s, idx) in exhibitionSteps" :key="idx" class="step-card">
              <div class="step-card__top">
                <span class="step-card__num">{{ s.step }}</span>
                <span class="step-card__idx">0{{ idx + 1 }}</span>
              </div>
              <h3>{{ s.name }}</h3>
              <p>{{ s.desc }}</p>
            </li>
          </ol>
        </section>

        <section class="chapter" v-if="galleryPlates.length">
          <div class="chapter__head">
            <div class="chapter__title-group">
              <span class="chapter__no">展柜</span>
              <h2>延伸图版与同脉馆藏</h2>
            </div>
            <router-link to="/projects" class="link-line">查看全部非遗图录</router-link>
          </div>

          <div class="showcase" :class="{ 'is-two': galleryPlates.length === 2, 'is-one': galleryPlates.length === 1 }">
            <component
              v-for="(plate, idx) in galleryPlates"
              :key="plate.key"
              :is="plate.to ? 'router-link' : 'div'"
              :to="plate.to || undefined"
              class="plate"
              :class="{ 'plate--primary': idx === 0, 'plate--tall': plate.isTall }"
            >
              <div class="plate__media">
                <img
                  :src="resolveUrl(plate.url)"
                  :alt="plate.title"
                  :style="{ objectPosition: plate.position || 'center' }"
                  loading="lazy"
                  decoding="async"
                />
                <span class="plate__tag">{{ plate.tag }}</span>
              </div>
              <div class="plate__info">
                <h3>{{ plate.title }}</h3>
                <p>{{ plate.caption }}</p>
              </div>
            </component>
          </div>
        </section>

        <section class="chapter">
          <div class="chapter__head">
            <div class="chapter__title-group">
              <span class="chapter__no">传习</span>
              <h2>活态传承与参与</h2>
            </div>
          </div>

          <div class="living-grid">
            <div class="living-panel">
              <h3 class="living-panel__title">代表性传承人</h3>
              <div v-if="allInheritors.length" class="living-list">
                <router-link
                  v-for="h in allInheritors"
                  :key="h.id"
                  :to="`/inheritors/${h.id}`"
                  class="inh-strip"
                >
                  <div class="inh-strip__thumb">
                    <img
                      v-if="resolveInheritorVisual({ ...h, projectId: h.projectId || project.id, projectName: h.projectName || project.projectName }).url"
                      :src="resolveUrl(resolveInheritorVisual({ ...h, projectId: h.projectId || project.id, projectName: h.projectName || project.projectName }).url)"
                      :alt="h.name"
                      loading="lazy"
                    />
                    <span v-else>{{ (h.name || '传').charAt(0) }}</span>
                  </div>
                  <div class="inh-strip__body">
                    <strong>{{ h.name }}</strong>
                    <span>{{ [levelTextFor(h.level), h.region, h.craftYears ? `从业 ${h.craftYears} 年` : ''].filter(Boolean).join(' · ') }}</span>
                  </div>
                  <el-icon><ArrowRight /></el-icon>
                </router-link>
              </div>
              <div v-else class="living-note">
                <p>该项目暂未关联在册人物档案，您可前往人物谱浏览其他守艺人，或直接向智能问询处检索相关背景。</p>
                <router-link :to="{ path: '/ai', query: { q: `介绍${project.projectName}` } }" class="link-line">
                  向问询处了解「{{ project.projectName }}」
                </router-link>
              </div>
            </div>

            <div class="living-panel">
              <h3 class="living-panel__title">近期体验与活动</h3>
              <div v-if="relActivities.length" class="living-list" v-loading="relActLoading">
                <router-link
                  v-for="a in relActivities"
                  :key="a.id"
                  :to="`/activities/${a.id}`"
                  class="act-strip"
                >
                  <div class="act-strip__date">{{ formatDate(a.startTime).slice(5, 10) }}</div>
                  <div class="act-strip__body">
                    <strong>{{ a.title }}</strong>
                    <span><el-icon><Location /></el-icon>{{ a.address || '线上活动' }} · {{ activityStatusText(a.status, '') }}</span>
                  </div>
                  <el-icon><ArrowRight /></el-icon>
                </router-link>
              </div>
              <div v-else class="living-note">
                <p>近期暂无该项目的专场线下活动安排，可浏览当期全部非遗展演与体验课堂。</p>
                <router-link to="/activities" class="link-line">浏览当期传承活动日程</router-link>
              </div>
            </div>
          </div>
        </section>

        <section class="chapter chapter--comments" id="comments">
          <div class="chapter__head">
            <div class="chapter__title-group">
              <span class="chapter__no">留墨</span>
              <h2>观展留言</h2>
              <span class="comment-count">{{ comments.length }} 条</span>
            </div>

            <button
              v-if="userStore.isLoggedIn && !commentOpen"
              type="button"
              class="btn btn--ghost btn--sm"
              @click="commentOpen = true"
            >
              <el-icon><ChatDotRound /></el-icon>
              <span>写下观展体会</span>
            </button>
            <router-link v-else-if="!userStore.isLoggedIn" to="/login" class="link-line">登录后留墨</router-link>
          </div>

          <div v-if="userStore.isLoggedIn && commentOpen" class="cbox">
            <el-input
              v-model="commentText"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="写下你对这项非遗技艺的观察、疑问或感受…"
              class="cbox__input"
            />
            <div class="cbox__foot">
              <button type="button" class="link-line" @click="commentOpen = false">收起</button>
              <button type="button" class="btn btn--sm" :disabled="commentBusy" @click="submitComment">
                {{ commentBusy ? '提交中…' : '发表留言' }}
              </button>
            </div>
          </div>

          <div v-if="comments.length" class="clist">
            <div v-for="c in comments" :key="c.id" class="clist__item">
              <div class="clist__mark">{{ (c.nickname || c.username || '友').charAt(0) }}</div>
              <div class="clist__body">
                <div class="clist__head">
                  <strong>{{ c.nickname || c.username || '馆友' }}</strong>
                  <span>{{ formatDate(c.createTime) }}</span>
                </div>
                <p>{{ c.content }}</p>
              </div>
            </div>
          </div>
          <p v-else class="clist__empty">尚无观展留言。点击右上角「写下观展体会」留下第一条记录。</p>
        </section>
      </div>
    </template>

    <div v-else-if="!loading && loadFailed" class="wrap hall__state">
      <h1>未能读取该项目档案</h1>
      <router-link to="/projects" class="btn btn--ghost btn--sm">返回非遗图录</router-link>
    </div>
  </div>
</template>

<style scoped>
.hall { padding-bottom: clamp(56px, 7vw, 96px); }

.hall__hero {
  position: relative;
  min-height: clamp(460px, 60vh, 620px);
  display: flex;
  align-items: stretch;
  background: var(--pine-deep);
  color: var(--paper-50);
  overflow: hidden;
}
.hero-bg { position: absolute; inset: 0; }
.hero-bg img { width: 100%; height: 100%; object-fit: cover; }
.hero-bg__scrim {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(to top, rgba(16, 28, 24, .92) 0%, rgba(16, 28, 24, .58) 44%, rgba(16, 28, 24, .28) 100%),
    linear-gradient(to right, rgba(16, 28, 24, .76) 0%, rgba(16, 28, 24, .25) 55%, rgba(16, 28, 24, .18) 100%);
}
.hero-stage {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding-top: 24px;
  padding-bottom: clamp(32px, 4vw, 52px);
}
.hall__crumb {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  font-size: var(--fs-2xs);
  letter-spacing: .1em;
}
.hall__crumb--light { color: rgba(245, 237, 221, .68); }
.hall__crumb--light a:hover { color: var(--paper-50); }

.hero-stage__bottom {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 32px;
  padding-top: 84px;
}
.hero-stage__copy { max-width: 760px; }
.hero-stage__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 14px;
  font-size: var(--fs-xs);
  color: rgba(245, 237, 221, .82);
  letter-spacing: .08em;
}
.badge-cinnabar {
  padding: 2px 10px;
  background: var(--cinnabar);
  color: var(--paper-50);
  font-size: 11px;
  letter-spacing: .14em;
}
.hero-stage__title {
  margin-top: 14px;
  color: var(--paper-50);
  font-size: clamp(32px, 4.4vw, 56px);
  letter-spacing: .1em;
  line-height: 1.2;
}
.hero-stage__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 24px;
}
.hbtn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 38px;
  padding: 0 16px;
  border: 1px solid rgba(245, 237, 221, .35);
  background: rgba(19, 36, 31, .52);
  color: var(--paper-50);
  font-size: var(--fs-xs);
  letter-spacing: .08em;
  cursor: pointer;
  backdrop-filter: blur(6px);
  transition: border-color .25s, background .25s;
}
.hbtn:hover { border-color: var(--gold-light); background: rgba(19, 36, 31, .82); }
.hbtn.is-on { background: var(--cinnabar); border-color: var(--cinnabar); }
.hbtn b { font-weight: 500; font-family: var(--font-mono); font-size: 11.5px; }
.hero-stage__views {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-left: 6px;
  font-size: var(--fs-xs);
  color: rgba(245, 237, 221, .68);
}
.hero-stage__mark {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.hero-stage__code {
  writing-mode: vertical-rl;
  font-family: var(--font-mono);
  font-size: 11.5px;
  letter-spacing: .18em;
  color: var(--gold-light);
}

.hall__hero.is-framed {
  min-height: 0;
  background:
    radial-gradient(circle at 78% 36%, rgba(168, 133, 63, .14), transparent 52%),
    var(--pine-deep);
}
.framed-stage { padding-top: 24px; padding-bottom: clamp(36px, 4.5vw, 56px); }
.framed-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(260px, .85fr);
  gap: clamp(28px, 5vw, 64px);
  align-items: center;
  padding-top: clamp(24px, 3vw, 40px);
}
.framed-region {
  margin-top: 14px;
  font-size: var(--fs-sm);
  color: rgba(245, 237, 221, .72);
  letter-spacing: .05em;
}
.framed-specimen { position: relative; display: flex; justify-content: center; align-items: center; }
.specimen-mat {
  width: 100%;
  padding: 14px 14px 12px;
  background: var(--paper-50);
  border: 1px solid rgba(205, 178, 122, .55);
  box-shadow: 0 22px 48px rgba(0, 0, 0, .35);
}
.specimen-mat img {
  width: 100%;
  height: auto;
  max-height: 440px;
  object-fit: contain;
  background: var(--paper-100);
}
.specimen-mat__cap {
  margin-top: 10px;
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--ink-400);
  letter-spacing: .08em;
}
.framed-seal { position: absolute; right: -14px; top: -14px; }

.plaque-band { background: var(--paper-50); border-bottom: 1px solid var(--line-gold); }
.plaque { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); }
.plaque__item {
  padding: 16px 18px;
  border-right: 1px solid var(--line-soft);
}
.plaque__item:first-child { padding-left: 0; }
.plaque__item:last-child { border-right: 0; }
.plaque__item dt { font-size: 11px; letter-spacing: .12em; color: var(--ink-400); }
.plaque__item dd { margin-top: 4px; font-size: var(--fs-sm); color: var(--ink-800); font-weight: 500; }

.hall__content {
  max-width: 1140px;
  padding-top: clamp(40px, 5vw, 68px);
  display: flex;
  flex-direction: column;
  gap: clamp(44px, 5.5vw, 72px);
}
.chapter--intro {
  display: grid;
  grid-template-columns: 180px minmax(0, 1fr);
  gap: 24px 48px;
  align-items: start;
}
.chapter__aside-title { position: sticky; top: calc(var(--header-h) + 24px); }
.chapter__no {
  display: inline-block;
  font-family: var(--font-serif);
  font-size: 12px;
  letter-spacing: .2em;
  color: var(--cinnabar);
  border-bottom: 1px solid rgba(165, 43, 38, .35);
  padding-bottom: 3px;
  margin-bottom: 8px;
}
.chapter__aside-title h2,
.chapter__title-group h2 { font-size: clamp(22px, 2.2vw, 28px); letter-spacing: .1em; }
.lead-prose {
  font-family: var(--font-serif);
  font-size: clamp(18px, 1.8vw, 21px);
  line-height: 2;
  color: var(--ink-800);
  max-width: 44em;
}
.sub-block {
  margin-top: 28px;
  padding-top: 24px;
  border-top: 1px solid var(--line-soft);
  max-width: 46em;
}
.sub-block h3 { font-size: var(--fs-md); letter-spacing: .1em; color: var(--ink-900); margin-bottom: 10px; }
.sub-block p, .sub-block .rich-text { font-size: var(--fs-base); line-height: 1.95; color: var(--ink-600); }

.chapter__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px 24px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 24px;
}
.chapter__title-group { display: flex; align-items: baseline; gap: 14px; }
.chapter__title-group .chapter__no { margin-bottom: 0; }
.chapter__hint { font-size: var(--fs-xs); color: var(--ink-400); }

.steps-rail { display: grid; grid-template-columns: repeat(auto-fit, minmax(190px, 1fr)); gap: 16px; }
.steps-rail.is-five { grid-template-columns: repeat(5, minmax(0, 1fr)); }
@media (max-width: 1024px) { .steps-rail.is-five { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 600px) { .steps-rail.is-five { grid-template-columns: 1fr; } }
.step-card {
  padding: 20px;
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-top: 2px solid var(--gold);
  display: flex;
  flex-direction: column;
}
.step-card__top { display: flex; align-items: baseline; justify-content: space-between; }
.step-card__num { font-family: var(--font-serif); font-size: 24px; color: var(--cinnabar); line-height: 1; }
.step-card__idx { font-family: var(--font-mono); font-size: 11px; color: var(--ink-300); }
.step-card h3 { margin-top: 14px; font-size: var(--fs-md); letter-spacing: .08em; }
.step-card p { margin-top: 8px; font-size: var(--fs-xs); line-height: 1.8; color: var(--ink-500); }

.showcase { display: grid; grid-template-columns: 1.35fr 1fr 1fr; gap: 20px; align-items: stretch; }
.showcase.is-two { grid-template-columns: 1.25fr 1fr; }
.showcase.is-one { grid-template-columns: 1fr; }
.plate {
  display: flex;
  flex-direction: column;
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .3s;
}
a.plate:hover { border-color: var(--cinnabar); }
.plate__media { position: relative; aspect-ratio: 4 / 3; overflow: hidden; background: var(--paper-200); }
.plate--primary .plate__media { aspect-ratio: 16 / 10; }
.plate--tall .plate__media { background: var(--pine-deep); }
.plate__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .8s var(--ease-out); }
.plate--tall .plate__media img { object-fit: contain; padding: 8px; }
a.plate:hover .plate__media img { transform: scale(1.04); }
.plate__tag {
  position: absolute;
  top: 10px; left: 10px;
  padding: 2px 8px;
  background: rgba(19, 36, 31, .78);
  color: var(--paper-50);
  font-size: 11px;
  letter-spacing: .1em;
}
.plate__info { padding: 16px 18px 18px; }
.plate__info h3 { font-size: var(--fs-md); letter-spacing: .04em; color: var(--ink-900); }
a.plate:hover .plate__info h3 { color: var(--cinnabar); }
.plate__info p { margin-top: 6px; font-size: var(--fs-xs); color: var(--ink-400); }

.living-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 24px; }
.living-panel { padding: 22px 24px; background: var(--paper-50); border: 1px solid var(--line); }
.living-panel__title {
  font-size: var(--fs-md);
  letter-spacing: .1em;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line-soft);
  margin-bottom: 14px;
}
.living-list { display: flex; flex-direction: column; gap: 12px; }
.inh-strip, .act-strip {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px;
  border: 1px solid var(--line-soft);
  background: rgba(245, 237, 221, .45);
  transition: border-color .25s;
}
.inh-strip:hover, .act-strip:hover { border-color: var(--gold); }
.inh-strip__thumb {
  width: 56px; height: 44px; flex-shrink: 0; overflow: hidden;
  background: var(--pine-deep); color: var(--paper-50);
  display: grid; place-items: center; font-family: var(--font-serif);
}
.inh-strip__thumb img { width: 100%; height: 100%; object-fit: cover; }
.inh-strip__body, .act-strip__body { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.inh-strip__body strong, .act-strip__body strong { font-family: var(--font-serif); font-size: var(--fs-base); color: var(--ink-900); }
.inh-strip__body span, .act-strip__body span {
  font-size: var(--fs-xs); color: var(--ink-400);
  display: inline-flex; align-items: center; gap: 4px;
}
.act-strip__date {
  padding: 4px 10px;
  background: var(--pine-deep);
  color: var(--gold-light);
  font-family: var(--font-mono);
  font-size: 12px;
  flex-shrink: 0;
}
.living-note { display: flex; flex-direction: column; align-items: flex-start; gap: 12px; font-size: var(--fs-sm); color: var(--ink-500); line-height: 1.85; }

.comment-count { font-size: var(--fs-xs); color: var(--ink-400); }
.cbox { padding: 16px 18px; background: var(--paper-50); border: 1px solid var(--line-gold); margin-bottom: 24px; }
.cbox__input :deep(.el-textarea__inner) { background: transparent; box-shadow: none !important; padding: 0; }
.cbox__foot { display: flex; align-items: center; justify-content: flex-end; gap: 18px; margin-top: 12px; padding-top: 12px; border-top: 1px solid var(--line-soft); }
.clist__item { display: flex; gap: 14px; padding: 16px 0; border-bottom: 1px solid var(--line-soft); }
.clist__mark {
  width: 34px; height: 34px; flex-shrink: 0;
  display: grid; place-items: center;
  background: var(--paper-200); color: var(--cinnabar-deep); font-family: var(--font-serif);
}
.clist__body { min-width: 0; flex: 1; }
.clist__head { display: flex; align-items: baseline; gap: 12px; }
.clist__head strong { font-size: var(--fs-xs); color: var(--ink-800); }
.clist__head span { font-size: 11px; color: var(--ink-300); }
.clist__body p { margin-top: 6px; font-size: var(--fs-sm); color: var(--ink-600); line-height: 1.8; }
.clist__empty { font-size: var(--fs-sm); color: var(--ink-400); padding: 12px 0; }

.hall__state { text-align: center; padding: 80px 0; display: flex; flex-direction: column; align-items: center; gap: 14px; }

@media (max-width: 1024px) {
  .framed-grid { grid-template-columns: 1fr; }
  .chapter--intro { grid-template-columns: 1fr; gap: 14px; }
  .chapter__aside-title { position: static; }
  .showcase { grid-template-columns: 1fr 1fr; }
  .showcase .plate--primary { grid-column: 1 / -1; }
  .living-grid { grid-template-columns: 1fr; }
}
@media (max-width: 720px) {
  .hall__hero { min-height: 420px; }
  .hero-stage__bottom { flex-direction: column; align-items: flex-start; padding-top: 44px; }
  .hero-stage__mark { flex-direction: row; }
  .hero-stage__code { writing-mode: horizontal-tb; }
  .plaque { grid-template-columns: 1fr 1fr; }
  .plaque__item { padding: 12px 12px 12px 0; border-right: 0; border-bottom: 1px solid var(--line-soft); }
  .showcase, .showcase.is-two { grid-template-columns: 1fr; }
}
</style>
