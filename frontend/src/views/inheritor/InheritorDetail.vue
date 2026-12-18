<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import { getInheritorDetail, getInheritorList } from '@/api/inheritor'
import { resolveUrl } from '@/utils/format'
import { resolveProjectCover } from '@/utils/realImages'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import {
  cleanDisplayCopy,
  resolveInheritorVisual,
  buildInheritorTimeline
} from '@/utils/heritageDisplay'
import SealMark from '@/components/front/SealMark.vue'

const route = useRoute()
const inheritor = ref(null)
const peerInheritors = ref([])
const loading = ref(false)
const loadFailed = ref(false)

const LEVELS = { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }
function lvlText(l) { return LEVELS[l] || '代表性' }

const visual = computed(() => resolveInheritorVisual(inheritor.value))

const statementText = computed(() => {
  const h = inheritor.value
  if (!h) return ''
  const cleaned = cleanDisplayCopy(h.intro)
  if (cleaned) return cleaned
  const segs = []
  if (h.projectName) segs.push(`长期投身「${h.projectName}」保护与传习实践`)
  if (h.craftYears) segs.push(`累计从业 ${h.craftYears} 年`)
  if (h.region) segs.push(`扎根${h.region}守艺传薪`)
  return segs.length ? `${segs.join('，')}。` : '长期从事非物质文化遗产保护与活态传承工作。'
})

const timeline = computed(() => buildInheritorTimeline(inheritor.value))

const relatedProjects = computed(() => {
  const h = inheritor.value || {}
  const list = Array.isArray(h.relatedProjects) ? h.relatedProjects : []
  return list.map((p) => {
    const cover = resolveProjectCover(p)
    return {
      ...p,
      resolvedCover: cover && !shouldUsePlaceholder(cover) ? cover : '',
      cleanSummary: cleanDisplayCopy(p.summary)
    }
  })
})

const infoRows = computed(() => {
  const h = inheritor.value || {}
  return [
    { k: '性别', v: h.gender === 1 ? '男' : h.gender === 2 ? '女' : '' },
    { k: '出生年份', v: h.birthYear ? `${h.birthYear} 年` : '' },
    { k: '认定级别', v: lvlText(h.level) },
    { k: '所属地区', v: h.region },
    { k: '从业年限', v: h.craftYears ? `${h.craftYears} 年` : '' },
    { k: '证书编号', v: h.certNo }
  ].filter((r) => r.v)
})

async function loadData(id) {
  loading.value = true
  loadFailed.value = false
  try {
    const [detailRes, listRes] = await Promise.all([
      getInheritorDetail(id),
      getInheritorList({ page: 1, size: 6 }).catch(() => ({ data: [] }))
    ])
    inheritor.value = detailRes.data || null
    const rawList = (listRes.data && listRes.data.records) || listRes.data || []
    peerInheritors.value = rawList.filter((item) => String(item.id) !== String(id)).slice(0, 2)
  } catch (e) {
    inheritor.value = null
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

onMounted(() => loadData(route.params.id))
watch(() => route.params.id, (nextId) => {
  if (nextId) loadData(nextId)
})
</script>

<template>
  <div class="dossier" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
    <div class="wrap" v-if="inheritor">
      <nav class="dossier__crumb" aria-label="位置">
        <router-link to="/">首页</router-link>
        <span>/</span>
        <router-link to="/inheritors">人物谱</router-link>
        <span>/</span>
        <span class="is-current">{{ inheritor.name }}</span>
      </nav>

      <div class="dossier__grid">
        <!-- 左：肖像/技艺实景 + 竖排名刺（整页仅此处用一枚朱砂印） -->
        <aside class="nameplate">
          <figure class="nameplate__visual">
            <img
              class="hero-zoom"
              v-if="visual.url"
              :src="resolveUrl(visual.url)"
              :alt="visual.caption"
              :style="{ objectPosition: visual.position }"
              decoding="async"
              fetchpriority="high"
            />
            <div v-else class="nameplate__fallback">
              <span class="vert">{{ inheritor.name }}</span>
            </div>
            <figcaption v-if="visual.caption" class="nameplate__cap">
              {{ visual.caption }}
            </figcaption>
          </figure>

          <div class="nameplate__card">
            <div class="nameplate__head">
              <h1 class="nameplate__name">{{ inheritor.name }}</h1>
              <SealMark char="传" :size="30" />
            </div>
            <div class="nameplate__craft">{{ inheritor.projectName || '非遗传承' }}</div>
            <div class="nameplate__tags">
              <span class="lvl" :class="{ 'is-nat': inheritor.level === 1 }">{{ lvlText(inheritor.level) }}传承人</span>
              <span v-if="inheritor.craftYears" class="years">从业 {{ inheritor.craftYears }} 年</span>
            </div>
            <div class="nameplate__foot">
              <span>{{ inheritor.region || '—' }}</span>
              <span v-if="inheritor.certNo" class="cert">{{ inheritor.certNo }}</span>
            </div>
          </div>
        </aside>

        <!-- 右：自述引言 → 从艺年表 → 关联馆藏 → 紧凑档案 -->
        <main class="dossier__main">
          <section class="quote-sec">
            <span class="sec-label">人物小传</span>
            <blockquote class="quote-sec__text">“{{ statementText }}”</blockquote>
            <div class="quote-sec__by">—— {{ inheritor.name }} · {{ inheritor.projectName || '代表性传承人' }}</div>
          </section>

          <section class="timeline-sec" v-if="timeline.length">
            <div class="sec-bar">
              <h2>从艺年表</h2>
              <span>依据在册档案整理</span>
            </div>
            <ol class="timeline" v-reveal.seq>
              <li v-for="(item, idx) in timeline" :key="idx" class="timeline__item">
                <div class="timeline__year">{{ item.year }}</div>
                <div class="timeline__content">
                  <h3>{{ item.label }}</h3>
                  <p>{{ item.detail }}</p>
                </div>
              </li>
            </ol>
          </section>

          <!-- 接入 API 已返回的 relatedProjects，展示代表性项目封面与入口 -->
          <section class="works-sec">
            <div class="sec-bar">
              <h2>相关馆藏项目</h2>
              <span>{{ relatedProjects.length ? `${relatedProjects.length} 项关联档案` : '技艺脉络' }}</span>
            </div>

            <div v-if="relatedProjects.length" class="works-list">
              <router-link
                v-for="p in relatedProjects"
                :key="p.id"
                :to="`/projects/${p.id}`"
                class="work-card"
              >
                <div class="work-card__media">
                  <img
                    v-if="p.resolvedCover"
                    :src="resolveUrl(p.resolvedCover)"
                    :alt="p.projectName"
                    loading="lazy"
                    decoding="async"
                  />
                  <div v-else class="work-card__ph">{{ (p.projectName || '艺').charAt(0) }}</div>
                </div>
                <div class="work-card__body">
                  <div class="work-card__meta">
                    <span v-if="p.projectCode" class="cert">{{ p.projectCode }}</span>
                    <span v-if="p.level">{{ lvlText(p.level) }}</span>
                    <span v-if="p.region">{{ p.region }}</span>
                  </div>
                  <h3>{{ p.projectName }}</h3>
                  <p v-if="p.cleanSummary">{{ p.cleanSummary }}</p>
                  <span class="work-card__link">进入项目数字展厅 <el-icon><ArrowRight /></el-icon></span>
                </div>
              </router-link>
            </div>

            <div v-else class="works-fallback">
              <p>所承技艺：<strong>{{ inheritor.projectName || '地方非遗代表性项目' }}</strong></p>
              <router-link
                :to="{ path: '/projects', query: inheritor.projectName ? { keyword: inheritor.projectName } : {} }"
                class="link-line"
              >在非遗图录中检索相关馆藏</router-link>
            </div>
          </section>

          <!-- 紧凑档案条 -->
          <section class="meta-sec" v-if="infoRows.length">
            <div class="sec-bar">
              <h2>基础档案</h2>
            </div>
            <dl class="meta-grid">
              <div v-for="row in infoRows" :key="row.k" class="meta-cell">
                <dt>{{ row.k }}</dt>
                <dd>{{ row.v }}</dd>
              </div>
            </dl>
          </section>

          <!-- 同谱传承人延伸阅读 -->
          <section class="peers-sec" v-if="peerInheritors.length">
            <div class="sec-bar">
              <h2>同谱守艺人</h2>
              <router-link to="/inheritors" class="link-line">返回完整人物谱</router-link>
            </div>
            <div class="peers-grid">
              <router-link
                v-for="peer in peerInheritors"
                :key="peer.id"
                :to="`/inheritors/${peer.id}`"
                class="peer-card"
              >
                <div class="peer-card__thumb">
                  <img
                    v-if="resolveInheritorVisual(peer).url"
                    :src="resolveUrl(resolveInheritorVisual(peer).url)"
                    :alt="peer.name"
                    loading="lazy"
                  />
                </div>
                <div class="peer-card__info">
                  <strong>{{ peer.name }}</strong>
                  <span>{{ peer.projectName || '非遗传承' }}</span>
                  <em>{{ peer.region }}</em>
                </div>
              </router-link>
            </div>
          </section>
        </main>
      </div>
    </div>

    <div v-else-if="!loading && loadFailed" class="wrap dossier__state">
      <h1>未能读取该传承人档案</h1>
      <p>档案可能不存在或暂时不可访问。</p>
      <router-link to="/inheritors" class="btn btn--ghost btn--sm">返回人物谱</router-link>
    </div>
  </div>
</template>

<style scoped>
.dossier {
  padding: clamp(24px, 3.5vw, 44px) 0 clamp(64px, 8vw, 108px);
}
.dossier__crumb {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  font-size: var(--fs-2xs);
  color: var(--ink-400);
  letter-spacing: .1em;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--line);
  margin-bottom: clamp(24px, 3.5vw, 40px);
}
.dossier__crumb a:hover { color: var(--cinnabar); }
.dossier__crumb .is-current { color: var(--ink-700); }

.dossier__grid {
  display: grid;
  grid-template-columns: 350px minmax(0, 1fr);
  gap: clamp(32px, 5vw, 72px);
  align-items: start;
}

/* ---------- 左侧：肖像/实景 + 名刺 ---------- */
.nameplate {
  position: sticky;
  top: calc(var(--header-h) + 24px);
  background: var(--paper-50);
  border: 1px solid var(--line);
}
.nameplate__visual {
  position: relative;
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: var(--pine-deep);
}
.nameplate__visual img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.nameplate__fallback {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  color: var(--paper-50);
  font-family: var(--font-serif);
  font-size: 40px;
  letter-spacing: .22em;
}
.nameplate__cap {
  position: absolute;
  left: 12px;
  bottom: 10px;
  padding: 4px 10px;
  background: rgba(19, 36, 31, .78);
  color: rgba(252, 248, 240, .9);
  font-size: 11px;
  letter-spacing: .06em;
}
.nameplate__card {
  padding: 22px 24px 24px;
}
.nameplate__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.nameplate__name {
  font-family: var(--font-serif);
  font-size: clamp(32px, 3vw, 40px);
  letter-spacing: .16em;
  line-height: 1.15;
}
.nameplate__craft {
  margin-top: 8px;
  font-size: var(--fs-md);
  color: var(--ink-700);
  font-family: var(--font-serif);
}
.nameplate__tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
}
.lvl {
  padding: 2px 9px;
  font-size: 11px;
  letter-spacing: .12em;
  border: 1px solid var(--line-gold);
  color: var(--gold-deep);
}
.lvl.is-nat {
  background: var(--cinnabar);
  border-color: var(--cinnabar);
  color: var(--paper-50);
}
.years {
  font-size: var(--fs-xs);
  color: var(--ink-500);
}
.nameplate__foot {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--line-soft);
  display: flex;
  justify-content: space-between;
  gap: 10px;
  font-size: var(--fs-xs);
  color: var(--ink-400);
}
.cert {
  font-family: var(--font-mono);
  font-size: 11.5px;
  color: var(--ink-400);
}

/* ---------- 右侧正文 ---------- */
.dossier__main {
  display: flex;
  flex-direction: column;
  gap: clamp(32px, 4vw, 48px);
  min-width: 0;
}

.sec-label {
  display: inline-block;
  font-size: var(--fs-2xs);
  letter-spacing: .2em;
  color: var(--gold-deep);
  margin-bottom: 12px;
}
.quote-sec {
  padding-bottom: clamp(24px, 3vw, 34px);
  border-bottom: 1px solid var(--line-gold);
}
.quote-sec__text {
  font-family: var(--font-serif);
  font-size: clamp(20px, 2.2vw, 26px);
  line-height: 1.75;
  color: var(--ink-900);
  letter-spacing: .03em;
}
.quote-sec__by {
  margin-top: 14px;
  font-size: var(--fs-xs);
  color: var(--ink-400);
  letter-spacing: .08em;
}

.sec-bar {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
  margin-bottom: 20px;
}
.sec-bar h2 {
  font-size: clamp(19px, 1.9vw, 23px);
  letter-spacing: .12em;
}
.sec-bar > span {
  font-size: var(--fs-2xs);
  color: var(--ink-400);
  letter-spacing: .08em;
}

/* 年表 */
.timeline {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 18px;
}
.timeline__item {
  padding: 16px 18px;
  background: rgba(252, 248, 240, .62);
  border-top: 2px solid var(--gold);
  border-left: 1px solid var(--line-soft);
  border-right: 1px solid var(--line-soft);
  border-bottom: 1px solid var(--line-soft);
}
.timeline__year {
  font-family: var(--font-serif);
  font-size: 20px;
  color: var(--cinnabar);
  line-height: 1.2;
}
.timeline__content h3 {
  margin-top: 8px;
  font-size: var(--fs-sm);
  color: var(--ink-900);
  letter-spacing: .06em;
}
.timeline__content p {
  margin-top: 6px;
  font-size: var(--fs-xs);
  line-height: 1.75;
  color: var(--ink-500);
}

/* 关联馆藏 */
.works-list {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.work-card {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .3s;
}
.work-card:hover { border-color: var(--cinnabar); }
.work-card__media {
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: var(--paper-200);
}
.work-card__media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform .8s var(--ease-out);
}
.work-card:hover .work-card__media img { transform: scale(1.04); }
.work-card__ph {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  font-family: var(--font-serif);
  font-size: 36px;
  color: var(--ink-400);
}
.work-card__body {
  display: flex;
  flex-direction: column;
  padding: 18px 22px;
}
.work-card__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  font-size: 11.5px;
  color: var(--ink-400);
}
.work-card__body h3 {
  margin-top: 8px;
  font-size: 22px;
  letter-spacing: .06em;
  color: var(--ink-900);
  transition: color .25s;
}
.work-card:hover .work-card__body h3 { color: var(--cinnabar); }
.work-card__body p {
  margin-top: 8px;
  font-size: var(--fs-xs);
  line-height: 1.8;
  color: var(--ink-500);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.work-card__link {
  margin-top: auto;
  padding-top: 12px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: var(--fs-xs);
  color: var(--cinnabar);
  letter-spacing: .08em;
}

.works-fallback {
  padding: 20px 22px;
  background: rgba(252, 248, 240, .6);
  border: 1px solid var(--line);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: var(--fs-sm);
  color: var(--ink-600);
}

/* 紧凑档案网格 */
.meta-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px 28px;
  padding: 20px 22px;
  background: rgba(252, 248, 240, .55);
  border: 1px solid var(--line);
}
.meta-cell dt {
  font-size: 11px;
  color: var(--ink-400);
  letter-spacing: .12em;
}
.meta-cell dd {
  margin-top: 4px;
  font-size: var(--fs-sm);
  color: var(--ink-800);
  font-weight: 500;
}

/* 同谱延伸 */
.peers-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}
.peer-card {
  display: grid;
  grid-template-columns: 96px minmax(0, 1fr);
  gap: 14px;
  align-items: center;
  padding: 12px;
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .25s;
}
.peer-card:hover { border-color: var(--gold); }
.peer-card__thumb {
  width: 96px;
  height: 72px;
  overflow: hidden;
  background: var(--pine-deep);
}
.peer-card__thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.peer-card__info {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}
.peer-card__info strong {
  font-family: var(--font-serif);
  font-size: var(--fs-md);
  color: var(--ink-900);
}
.peer-card:hover .peer-card__info strong { color: var(--cinnabar); }
.peer-card__info span { font-size: var(--fs-xs); color: var(--ink-600); }
.peer-card__info em { font-style: normal; font-size: 11px; color: var(--ink-400); }

.dossier__state {
  text-align: center;
  padding: 72px 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}

@media (max-width: 1024px) {
  .dossier__grid { grid-template-columns: 1fr; }
  .nameplate { position: static; display: grid; grid-template-columns: 280px minmax(0, 1fr); }
  .meta-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 720px) {
  .nameplate { grid-template-columns: 1fr; }
  .work-card { grid-template-columns: 1fr; }
  .peers-grid { grid-template-columns: 1fr; }
  .meta-grid { grid-template-columns: 1fr 1fr; }
}
</style>
