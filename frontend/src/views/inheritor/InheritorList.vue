<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { getInheritorList } from '@/api/inheritor'
import { resolveUrl } from '@/utils/format'
import { cleanDisplayCopy, resolveInheritorVisual } from '@/utils/heritageDisplay'
import SealMark from '@/components/front/SealMark.vue'

const inheritors = ref([])
const total = ref(0)
const loading = ref(false)
const loadFailed = ref(false)
const activeRegion = ref('ALL')
const query = reactive({ page: 1, size: 12 })

const LEVELS = { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }
function lvlText(l) { return LEVELS[l] || '代表性' }
function lvlClass(l) { return { 1: 'is-nat', 2: 'is-prov' }[l] || '' }

function shortRegion(r) {
  if (!r) return '其他地区'
  const m = String(r).match(/([^省市]+?(?:区|县|州|市))$/)
  return m ? m[1] : r
}

const regionTabs = computed(() => {
  const map = new Map()
  for (const h of inheritors.value) {
    const key = shortRegion(h.region)
    map.set(key, (map.get(key) || 0) + 1)
  }
  return Array.from(map.entries()).map(([label, count]) => ({ label, count }))
})

const craftTags = computed(() => {
  const seen = new Set()
  const out = []
  for (const h of inheritors.value) {
    if (h.projectName && !seen.has(h.projectName)) {
      seen.add(h.projectName)
      out.push(h.projectName)
    }
  }
  return out
})

const filteredList = computed(() => {
  if (activeRegion.value === 'ALL') return inheritors.value
  return inheritors.value.filter((h) => shortRegion(h.region) === activeRegion.value)
})

const showEditorialSpread = computed(() =>
  query.page === 1 && activeRegion.value === 'ALL' && filteredList.value.length >= 2
)
const leadInheritor = computed(() => (showEditorialSpread.value ? filteredList.value[0] : null))
const sideInheritors = computed(() => (showEditorialSpread.value ? filteredList.value.slice(1, 3) : []))
const restInheritors = computed(() => (showEditorialSpread.value ? filteredList.value.slice(3) : filteredList.value))

function visualOf(h) {
  return resolveInheritorVisual(h)
}

function bioExcerpt(h) {
  const cleaned = cleanDisplayCopy(h.intro)
  if (cleaned) return cleaned
  const parts = []
  if (h.projectName) parts.push(`深耕「${h.projectName}」技艺传承`)
  if (h.craftYears) parts.push(`从业 ${h.craftYears} 年`)
  if (h.region) parts.push(`扎根${h.region}`)
  return parts.length ? `${parts.join('，')}。` : '长期致力于地方非物质文化遗产的保护与活态传承。'
}

async function load(p) {
  if (p) query.page = p
  loading.value = true
  loadFailed.value = false
  try {
    const res = await getInheritorList({ page: query.page, size: query.size })
    const d = res.data || {}
    inheritors.value = d.records || (Array.isArray(d) ? d : [])
    total.value = d.total || (Array.isArray(d) ? d.length : 0)
  } catch (e) {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

onMounted(() => load(1))
</script>

<template>
  <div class="folio">
    <div class="wrap">
      <!-- 人物谱专属抬头：不套用通栏回纹带，改用书志式题头 + 技艺索引 -->
      <header class="folio__head">
        <div class="folio__head-left">
          <nav class="folio__crumb" aria-label="位置">
            <router-link to="/">首页</router-link>
            <span>/</span>
            <span>人物谱</span>
          </nav>
          <div class="folio__title-row">
            <h1 class="folio__title">人物谱</h1>
            <SealMark char="谱" :size="32" />
          </div>
          <p class="folio__sub">手艺不会凭空流传，它活在每一双守艺人的手里。以下收录经平台核验的代表性传承人档案。</p>
        </div>

        <div class="folio__index">
          <div class="folio__stat">
            <strong>{{ total }}</strong>
            <span>位在册传承人</span>
          </div>
          <div class="folio__crafts" v-if="craftTags.length">
            <span class="folio__crafts-label">技艺脉络</span>
            <div class="folio__crafts-list">
              <span v-for="c in craftTags.slice(0, 6)" :key="c">{{ c }}</span>
            </div>
          </div>
        </div>
      </header>

      <!-- 地域聚簇切换条 -->
      <div class="folio__bar" v-if="regionTabs.length > 1">
        <span class="folio__bar-label">按地域寻人</span>
        <div class="folio__tabs" role="tablist">
          <button
            type="button"
            class="folio__tab"
            :class="{ 'is-active': activeRegion === 'ALL' }"
            @click="activeRegion = 'ALL'"
          >全部（{{ inheritors.length }}）</button>
          <button
            v-for="tab in regionTabs"
            :key="tab.label"
            type="button"
            class="folio__tab"
            :class="{ 'is-active': activeRegion === tab.label }"
            @click="activeRegion = tab.label"
          >{{ tab.label }}（{{ tab.count }}）</button>
        </div>
      </div>

      <div class="folio__stage" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
        <!-- 杂志人物专题：一大两小非对称对开 -->
        <section v-if="showEditorialSpread && leadInheritor" class="spread">
          <router-link :to="`/inheritors/${leadInheritor.id}`" class="lead-card">
            <figure class="lead-card__media">
              <img
                v-if="visualOf(leadInheritor).url"
                :src="resolveUrl(visualOf(leadInheritor).url)"
                :alt="visualOf(leadInheritor).caption"
                :style="{ objectPosition: visualOf(leadInheritor).position }"
                decoding="async"
                fetchpriority="high"
              />
              <div v-else class="plate-fallback">
                <span class="vert">{{ leadInheritor.name }}</span>
              </div>
              <figcaption v-if="visualOf(leadInheritor).caption" class="media-cap">
                {{ visualOf(leadInheritor).caption }}
              </figcaption>
            </figure>

            <div class="lead-card__body">
              <div class="lead-card__meta">
                <span class="lvl" :class="lvlClass(leadInheritor.level)">{{ lvlText(leadInheritor.level) }}</span>
                <span class="craft">{{ leadInheritor.projectName || '非遗传承' }}</span>
                <span v-if="leadInheritor.craftYears" class="years">从艺 {{ leadInheritor.craftYears }} 年</span>
              </div>
              <div class="lead-card__name-row">
                <h2 class="lead-card__name">{{ leadInheritor.name }}</h2>
                <span v-if="leadInheritor.certNo" class="cert">{{ leadInheritor.certNo }}</span>
              </div>
              <p class="lead-card__quote">“{{ bioExcerpt(leadInheritor) }}”</p>
              <div class="lead-card__foot">
                <span>{{ leadInheritor.region || '—' }}</span>
                <span class="enter">翻阅人物档案</span>
              </div>
            </div>
          </router-link>

          <div class="side-stack">
            <router-link
              v-for="h in sideInheritors"
              :key="h.id"
              :to="`/inheritors/${h.id}`"
              class="side-card"
            >
              <figure class="side-card__media">
                <img
                  v-if="visualOf(h).url"
                  :src="resolveUrl(visualOf(h).url)"
                  :alt="visualOf(h).caption"
                  :style="{ objectPosition: visualOf(h).position }"
                  loading="lazy"
                  decoding="async"
                />
                <div v-else class="plate-fallback plate-fallback--sm">
                  <span class="vert">{{ h.name }}</span>
                </div>
                <figcaption v-if="visualOf(h).caption" class="media-cap media-cap--sm">
                  {{ visualOf(h).isPortrait ? '人物肖像' : '技艺实景' }}
                </figcaption>
              </figure>

              <div class="side-card__body">
                <div class="side-card__top">
                  <h2 class="side-card__name">{{ h.name }}</h2>
                  <span class="lvl" :class="lvlClass(h.level)">{{ lvlText(h.level) }}</span>
                </div>
                <div class="side-card__craft">{{ h.projectName || '非遗传承' }}</div>
                <p class="side-card__excerpt">{{ bioExcerpt(h) }}</p>
                <div class="side-card__foot">
                  <span>{{ h.region || '—' }}</span>
                  <span v-if="h.craftYears">从业 {{ h.craftYears }} 年</span>
                  <span v-if="h.certNo" class="cert">{{ h.certNo }}</span>
                </div>
              </div>
            </router-link>
          </div>
        </section>

        <!-- 其余或筛选态名录网格 -->
        <section v-if="restInheritors.length" class="roster">
          <div v-if="showEditorialSpread" class="roster__head">
            <h2>更多在册传承人</h2>
            <span>{{ restInheritors.length }} 位</span>
          </div>
          <div class="roster__grid">
            <router-link
              v-for="h in restInheritors"
              :key="h.id"
              :to="`/inheritors/${h.id}`"
              class="roster-card"
            >
              <figure class="roster-card__media">
                <img
                  v-if="visualOf(h).url"
                  :src="resolveUrl(visualOf(h).url)"
                  :alt="visualOf(h).caption"
                  :style="{ objectPosition: visualOf(h).position }"
                  loading="lazy"
                  decoding="async"
                />
                <div v-else class="plate-fallback plate-fallback--sm">
                  <span class="vert">{{ h.name }}</span>
                </div>
              </figure>
              <div class="roster-card__body">
                <div class="roster-card__top">
                  <h3>{{ h.name }}</h3>
                  <span class="lvl" :class="lvlClass(h.level)">{{ lvlText(h.level) }}</span>
                </div>
                <div class="roster-card__craft">{{ h.projectName || '非遗传承' }}</div>
                <p class="roster-card__excerpt">{{ bioExcerpt(h) }}</p>
                <div class="roster-card__foot">
                  <span>{{ h.region || '—' }}</span>
                  <span v-if="h.craftYears">{{ h.craftYears }} 年</span>
                </div>
              </div>
            </router-link>
          </div>
        </section>

        <div v-if="!loading && loadFailed" class="folio__state">
          <h3>未能取到传承人名录</h3>
          <p>请检查网络连接后重试。</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="load(1)">重新加载</button>
        </div>
        <div v-else-if="!loading && !filteredList.length" class="folio__state">
          <h3>当前筛选下暂无传承人</h3>
          <button v-if="activeRegion !== 'ALL'" type="button" class="btn btn--ghost btn--sm" @click="activeRegion = 'ALL'">查看全部传承人</button>
        </div>
      </div>

      <!-- 分页 -->
      <div class="folio__pager" v-if="total > query.size">
        <span>卷 {{ query.page }} / {{ Math.ceil(total / query.size) }} · 共 {{ total }} 位在册</span>
        <el-pagination
          v-model:current-page="query.page"
          :page-size="query.size"
          :total="total"
          layout="prev, pager, next"
          background
          @current-change="load()"
        />
      </div>

      <!-- 卷尾：传承人入册通道与地域概览，收束页面底部留白 -->
      <section class="folio__call">
        <div class="folio__call-copy">
          <span class="folio__call-kicker">入册征集</span>
          <h2>如果您是非遗代表性传承人，欢迎在此建档入册</h2>
          <p>通过平台提交传承履历、所属非遗项目与资质证明，经审核后即可建立专属数字人物档案，并参与非遗资讯供稿与体验活动教学。</p>
        </div>
        <div class="folio__call-actions">
          <router-link to="/inheritor-apply" class="btn">申请传承人认证</router-link>
          <router-link to="/projects" class="link-line">先浏览非遗项目图录</router-link>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.folio {
  padding: clamp(28px, 4vw, 52px) 0 clamp(64px, 8vw, 108px);
}

/* ---------- 书志式抬头 ---------- */
.folio__head {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(260px, .85fr);
  gap: clamp(24px, 4vw, 56px);
  align-items: end;
  padding-bottom: clamp(24px, 3vw, 36px);
  border-bottom: 1px solid var(--ink-800);
}
.folio__crumb {
  display: flex;
  gap: 8px;
  font-size: var(--fs-2xs);
  color: var(--ink-400);
  letter-spacing: .1em;
  margin-bottom: 14px;
}
.folio__crumb a:hover { color: var(--cinnabar); }

.folio__title-row {
  display: flex;
  align-items: center;
  gap: 16px;
}
.folio__title {
  font-size: clamp(34px, 4.4vw, 52px);
  letter-spacing: .2em;
  line-height: 1.12;
}
.folio__sub {
  margin-top: 12px;
  max-width: 38em;
  font-size: var(--fs-sm);
  line-height: 1.9;
  color: var(--ink-500);
}

.folio__index {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-left: clamp(20px, 2.8vw, 36px);
  border-left: 1px solid var(--line-gold);
}
.folio__stat {
  display: flex;
  align-items: baseline;
  gap: 10px;
}
.folio__stat strong {
  font-family: var(--font-serif);
  font-size: clamp(34px, 3.6vw, 44px);
  line-height: 1;
  color: var(--cinnabar);
}
.folio__stat span {
  font-size: var(--fs-xs);
  color: var(--ink-500);
  letter-spacing: .12em;
}
.folio__crafts {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.folio__crafts-label {
  font-size: var(--fs-2xs);
  color: var(--ink-400);
  letter-spacing: .14em;
}
.folio__crafts-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 12px;
  font-size: var(--fs-xs);
  color: var(--ink-700);
}

/* ---------- 地域索引条 ---------- */
.folio__bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px 24px;
  padding: 14px 0;
  border-bottom: 1px solid var(--line);
}
.folio__bar-label {
  font-size: var(--fs-2xs);
  color: var(--ink-400);
  letter-spacing: .14em;
}
.folio__tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
}
.folio__tab {
  border: 0;
  background: none;
  padding: 4px 0;
  font-size: var(--fs-sm);
  color: var(--ink-500);
  cursor: pointer;
  position: relative;
  transition: color .25s;
}
.folio__tab:hover { color: var(--ink-900); }
.folio__tab.is-active {
  color: var(--cinnabar);
  font-weight: 600;
}
.folio__tab.is-active::after {
  content: '';
  position: absolute;
  left: 0; right: 0; bottom: -2px;
  height: 2px;
  background: var(--cinnabar);
}

/* ---------- 一大两小人物专题对开 ---------- */
.folio__stage {
  padding-top: clamp(28px, 3.6vw, 44px);
  min-height: 360px;
}
.spread {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
  gap: clamp(24px, 3.2vw, 44px);
  align-items: stretch;
}

.lead-card {
  display: flex;
  flex-direction: column;
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .35s var(--ease-out);
}
.lead-card:hover { border-color: var(--gold); }
.lead-card__media {
  position: relative;
  aspect-ratio: 16 / 10;
  overflow: hidden;
  background: var(--pine-deep);
}
.lead-card__media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform .9s var(--ease-out);
}
.lead-card:hover .lead-card__media img { transform: scale(1.03); }

.media-cap {
  position: absolute;
  left: 14px;
  bottom: 12px;
  padding: 4px 10px;
  background: rgba(19, 36, 31, .76);
  color: rgba(252, 248, 240, .9);
  font-size: 11px;
  letter-spacing: .08em;
  backdrop-filter: blur(4px);
}
.media-cap--sm {
  left: 10px;
  bottom: 10px;
  padding: 3px 8px;
}

.lead-card__body {
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: clamp(22px, 2.8vw, 34px);
}
.lead-card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 14px;
  font-size: var(--fs-xs);
  color: var(--ink-500);
}
.lvl {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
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
.craft { color: var(--ink-800); font-weight: 500; }
.years { color: var(--ink-400); }

.lead-card__name-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
}
.lead-card__name {
  font-family: var(--font-serif);
  font-size: clamp(30px, 3.2vw, 40px);
  letter-spacing: .16em;
  color: var(--ink-900);
  transition: color .25s;
}
.lead-card:hover .lead-card__name { color: var(--cinnabar); }
.cert {
  font-family: var(--font-mono);
  font-size: 11px;
  color: var(--ink-400);
  letter-spacing: .06em;
}

.lead-card__quote {
  margin-top: 16px;
  padding-left: 16px;
  border-left: 2px solid var(--gold);
  font-family: var(--font-serif);
  font-size: var(--fs-md);
  line-height: 1.85;
  color: var(--ink-700);
}
.lead-card__foot {
  margin-top: auto;
  padding-top: 22px;
  border-top: 1px solid var(--line-soft);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: var(--fs-xs);
  color: var(--ink-400);
}
.enter {
  color: var(--cinnabar);
  letter-spacing: .1em;
  border-bottom: 1px solid rgba(165, 43, 38, .35);
  padding-bottom: 2px;
}

/* 右侧双人物竖叠 */
.side-stack {
  display: grid;
  grid-template-rows: 1fr 1fr;
  gap: clamp(18px, 2.4vw, 28px);
}
.side-card {
  display: grid;
  grid-template-columns: 205px minmax(0, 1fr);
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .35s var(--ease-out);
}
.side-card:hover { border-color: var(--gold); }
.side-card__media {
  position: relative;
  min-height: 220px;
  overflow: hidden;
  background: var(--pine-deep);
}
.side-card__media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform .85s var(--ease-out);
}
.side-card:hover .side-card__media img { transform: scale(1.04); }

.side-card__body {
  display: flex;
  flex-direction: column;
  padding: clamp(18px, 2vw, 24px);
  min-width: 0;
}
.side-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.side-card__name {
  font-family: var(--font-serif);
  font-size: clamp(22px, 2.2vw, 28px);
  letter-spacing: .14em;
  color: var(--ink-900);
  transition: color .25s;
}
.side-card:hover .side-card__name { color: var(--cinnabar); }
.side-card__craft {
  margin-top: 6px;
  font-size: var(--fs-sm);
  color: var(--ink-700);
  font-weight: 500;
}
.side-card__excerpt {
  margin-top: 10px;
  font-size: var(--fs-xs);
  line-height: 1.8;
  color: var(--ink-500);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.side-card__foot {
  margin-top: auto;
  padding-top: 14px;
  border-top: 1px solid var(--line-soft);
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  font-size: 11.5px;
  color: var(--ink-400);
}
.side-card__foot .cert { margin-left: auto; }

/* ---------- 更多或筛选态名录 ---------- */
.roster { margin-top: clamp(32px, 4vw, 52px); }
.spread + .roster { padding-top: clamp(28px, 3.6vw, 44px); border-top: 1px solid var(--line-gold); }
.roster__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 22px;
}
.roster__head h2 { font-size: var(--fs-xl); letter-spacing: .12em; }
.roster__head span { font-size: var(--fs-xs); color: var(--ink-400); }

.roster__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(18px, 2.4vw, 28px);
}
.roster-card {
  display: flex;
  flex-direction: column;
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .3s;
}
.roster-card:hover { border-color: var(--gold); }
.roster-card__media {
  aspect-ratio: 4 / 3;
  overflow: hidden;
  background: var(--pine-deep);
}
.roster-card__media img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform .8s var(--ease-out);
}
.roster-card:hover .roster-card__media img { transform: scale(1.04); }
.roster-card__body {
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: 18px 20px 20px;
}
.roster-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.roster-card__top h3 { font-size: 22px; letter-spacing: .12em; }
.roster-card:hover .roster-card__top h3 { color: var(--cinnabar); }
.roster-card__craft { margin-top: 6px; font-size: var(--fs-sm); color: var(--ink-700); }
.roster-card__excerpt {
  margin-top: 8px;
  font-size: var(--fs-xs);
  line-height: 1.75;
  color: var(--ink-500);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.roster-card__foot {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px solid var(--line-soft);
  display: flex;
  justify-content: space-between;
  font-size: 11.5px;
  color: var(--ink-400);
}

.plate-fallback {
  width: 100%;
  height: 100%;
  min-height: 220px;
  display: grid;
  place-items: center;
  background: linear-gradient(160deg, var(--pine) 0%, var(--pine-deep) 100%);
  color: rgba(252, 248, 240, .86);
  font-family: var(--font-serif);
  font-size: 42px;
  letter-spacing: .24em;
}
.plate-fallback--sm { font-size: 28px; min-height: 180px; }

/* ---------- 状态 / 分页 / 卷尾征集 ---------- */
.folio__state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  padding: 56px 0;
  text-align: center;
}
.folio__state h3 { font-size: var(--fs-lg); letter-spacing: .1em; }
.folio__state p { font-size: var(--fs-sm); color: var(--ink-400); }

.folio__pager {
  display: flex;
  align-items: center;
  gap: 20px;
  margin-top: 40px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
  font-size: var(--fs-xs);
  color: var(--ink-400);
}
.folio__pager :deep(.el-pagination) { margin-left: auto; }

.folio__call {
  margin-top: clamp(44px, 6vw, 76px);
  padding: clamp(28px, 4vw, 44px);
  background: var(--pine-deep);
  color: rgba(245, 237, 221, .84);
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) auto;
  gap: 24px 48px;
  align-items: center;
  border-top: 2px solid var(--gold);
}
.folio__call-kicker {
  display: inline-block;
  font-size: var(--fs-2xs);
  letter-spacing: .24em;
  color: var(--gold-light);
  margin-bottom: 10px;
}
.folio__call h2 {
  color: var(--paper-50);
  font-size: clamp(22px, 2.4vw, 28px);
  letter-spacing: .08em;
}
.folio__call p {
  margin-top: 10px;
  max-width: 44em;
  font-size: var(--fs-sm);
  line-height: 1.9;
  color: rgba(245, 237, 221, .68);
}
.folio__call-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 14px;
}
.folio__call-actions .link-line {
  color: rgba(245, 237, 221, .78);
  border-color: rgba(205, 178, 122, .45);
}
.folio__call-actions .link-line:hover { color: var(--paper-50); border-color: var(--paper-50); }

@media (max-width: 1040px) {
  .folio__head { grid-template-columns: 1fr; }
  .folio__index { padding-left: 0; border-left: 0; padding-top: 16px; border-top: 1px solid var(--line-gold); }
  .spread { grid-template-columns: 1fr; }
  .side-stack { grid-template-rows: auto; grid-template-columns: 1fr 1fr; }
  .side-card { grid-template-columns: 1fr; }
  .side-card__media { min-height: 180px; aspect-ratio: 16 / 10; }
  .roster__grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .folio__call { grid-template-columns: 1fr; }
}
@media (max-width: 720px) {
  .side-stack { grid-template-columns: 1fr; }
  .roster__grid { grid-template-columns: 1fr; }
  .folio__call-actions { width: 100%; }
  .folio__call-actions .btn { width: 100%; }
}
</style>
