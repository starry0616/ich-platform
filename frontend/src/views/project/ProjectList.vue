<script setup>
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Search, View, Star } from '@element-plus/icons-vue'
import { getProjectList, getCategoryList } from '@/api/project'
import { resolveUrl } from '@/utils/format'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import { resolveProjectCover } from '@/utils/realImages'
import { cleanDisplayCopy, getProjectMediaMeta } from '@/utils/heritageDisplay'
import IchPlaceholder from '@/components/IchPlaceholder.vue'
import SealMark from '@/components/front/SealMark.vue'

const route = useRoute()
const categories = ref([])
const projects = ref([])
const total = ref(0)
const loading = ref(false)
const loadFailed = ref(false)
const loadError = ref('')

const query = reactive({
  keyword: '',
  categoryId: null,
  level: null,
  sort: null,
  page: 1,
  size: 12
})

const LEVELS = [
  { val: null, label: '全部级别' },
  { val: 1, label: '国家级' },
  { val: 2, label: '省级' },
  { val: 3, label: '市级' },
  { val: 4, label: '县级' }
]
const SORTS = [
  { val: null, label: '默认序' },
  { val: 'year', label: '公布年份' },
  { val: 'views', label: '最多观展' },
  { val: 'favorites', label: '最多收藏' }
]

function levelText(l) { return { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }[l] || '' }
function levelClass(l) { return { 1: 'is-nat', 2: 'is-prov' }[l] || '' }
function catShort(name) { return name === '传统体育、游艺与杂技' ? '传统体育' : name }
function plateNo(index) { return String((query.page - 1) * query.size + index + 1).padStart(3, '0') }

const isFiltered = computed(() => !!(query.keyword || query.categoryId || query.level))

const leadProject = computed(() => {
  if (query.page !== 1 || isFiltered.value || projects.value.length < 2) return null
  const hi = projects.value.find((p) => {
    const m = getProjectMediaMeta(p)
    return !m.lowRes && m.orientation === 'landscape'
  })
  return hi || projects.value[0]
})

const gridProjects = computed(() => {
  if (!leadProject.value) return projects.value
  return projects.value.filter((p) => p.id !== leadProject.value.id)
})

const volumeRangeText = computed(() => {
  if (!total.value) return '000'
  const start = (query.page - 1) * query.size + 1
  const end = Math.min(total.value, start + projects.value.length - 1)
  return `图版 ${String(start).padStart(3, '0')}—${String(end).padStart(3, '0')}`
})

function mediaMetaOf(p) { return getProjectMediaMeta(p) }
function isTallPlate(p) {
  const m = getProjectMediaMeta(p)
  return m.orientation === 'tall' || m.orientation === 'portrait'
}
function plateClass(p) {
  const m = getProjectMediaMeta(p)
  if (m.orientation === 'tall' || m.orientation === 'portrait') return 'is-vertical'
  if (m.lowRes) return 'is-specimen'
  return ''
}

function selectCategory(id) { query.categoryId = id; load(1) }
function selectLevel(lv) { query.level = lv; load(1) }
function selectSort(s) { query.sort = s; load(1) }
function resetAll() {
  query.keyword = ''
  query.categoryId = null
  query.level = null
  query.sort = null
  load(1)
}

async function load(p) {
  if (p) query.page = p
  loading.value = true
  loadFailed.value = false
  try {
    const params = { page: query.page, size: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.categoryId) params.categoryId = query.categoryId
    if (query.level) params.level = query.level
    if (query.sort) params.sort = query.sort
    const res = await getProjectList(params)
    const d = res.data || {}
    projects.value = d.records || (Array.isArray(d) ? d : [])
    total.value = d.total || (Array.isArray(d) ? d.length : 0)
  } catch (e) {
    loadFailed.value = true
    loadError.value = (e && e.message) || '网络异常'
  } finally {
    loading.value = false
  }
}

function syncFromRoute() {
  const rkw = route.query.keyword
  const rcat = route.query.categoryId
  query.keyword = typeof rkw === 'string' ? rkw : ''
  query.categoryId = rcat ? Number(rcat) : null
}

onMounted(async () => {
  syncFromRoute()
  try {
    const res = await getCategoryList()
    categories.value = res.data || []
  } catch (e) {}
  load(1)
})

watch(() => route.query, () => {
  syncFromRoute()
  load(1)
})
</script>

<template>
  <div class="catlog">
    <div class="wrap">
      <header class="catlog__head">
        <div>
          <nav class="catlog__crumb" aria-label="位置">
            <router-link to="/">首页</router-link>
            <span>/</span>
            <span>非遗图录</span>
          </nav>
          <div class="catlog__title-row">
            <h1 class="catlog__title">非遗图录</h1>
            <SealMark char="录" :size="32" />
          </div>
        </div>
        <div class="catlog__vol">
          <span class="catlog__vol-range">{{ volumeRangeText }}</span>
          <span class="catlog__vol-total">共 <b>{{ total }}</b> 项在册馆藏</span>
        </div>
      </header>

      <nav class="cat-ribbon" aria-label="非遗门类目录">
        <button type="button" class="cat-pill" :class="{ 'is-active': !query.categoryId }" @click="selectCategory(null)">全部门类</button>
        <button
          v-for="c in categories"
          :key="c.id"
          type="button"
          class="cat-pill"
          :class="{ 'is-active': query.categoryId === c.id }"
          @click="selectCategory(c.id)"
        >{{ catShort(c.categoryName) }}</button>
      </nav>

      <div class="ledger-bar">
        <div class="ledger-bar__levels">
          <button
            v-for="lv in LEVELS"
            :key="String(lv.val)"
            type="button"
            class="lv-btn"
            :class="{ 'is-active': query.level === lv.val }"
            @click="selectLevel(lv.val)"
          >{{ lv.label }}</button>
        </div>

        <div class="ledger-bar__right">
          <div class="ledger-sort">
            <span>排序</span>
            <button
              v-for="s in SORTS"
              :key="String(s.val)"
              type="button"
              class="sort-btn"
              :class="{ 'is-active': query.sort === s.val }"
              @click="selectSort(s.val)"
            >{{ s.label }}</button>
          </div>

          <form class="ledger-search" role="search" @submit.prevent="load(1)">
            <el-icon><Search /></el-icon>
            <input v-model="query.keyword" type="search" placeholder="检索项目名 / 地区 / 保护单位" aria-label="检索非遗项目" />
            <button type="submit">检索</button>
          </form>
        </div>
      </div>

      <div class="catlog__body" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
        <router-link v-if="leadProject" :to="`/projects/${leadProject.id}`" class="lead-folio">
          <div class="lead-folio__media">
            <img
              v-if="!shouldUsePlaceholder(resolveProjectCover(leadProject))"
              :src="resolveUrl(resolveProjectCover(leadProject))"
              :alt="leadProject.projectName"
              :style="{ objectPosition: mediaMetaOf(leadProject).position }"
              decoding="async"
              fetchpriority="high"
            />
            <IchPlaceholder v-else :title="leadProject.projectName" :category="leadProject.categoryName" ratio="16:9" />
            <span class="lead-folio__stamp">卷首特展 · No.001</span>
          </div>

          <div class="lead-folio__body">
            <div class="lead-folio__meta">
              <span class="lv-tag" :class="levelClass(leadProject.level)">{{ levelText(leadProject.level) }}</span>
              <span>{{ leadProject.categoryName }}</span>
              <span v-if="leadProject.projectCode" class="code">{{ leadProject.projectCode }}</span>
            </div>
            <h2>{{ leadProject.projectName }}</h2>
            <p class="lead-folio__summary">{{ cleanDisplayCopy(leadProject.summary) }}</p>
            <div class="lead-folio__foot">
              <span>{{ leadProject.region || '中国' }}</span>
              <span><el-icon><View /></el-icon>{{ leadProject.viewCount || 0 }}</span>
              <span><el-icon><Star /></el-icon>{{ leadProject.favoriteCount || 0 }}</span>
              <span class="go">进入展厅</span>
            </div>
          </div>
        </router-link>

        <div class="folio-grid" v-if="gridProjects.length">
          <router-link
            v-for="(p, idx) in gridProjects"
            :key="p.id"
            :to="`/projects/${p.id}`"
            class="entry"
            :class="plateClass(p)"
          >
            <div class="entry__media">
              <img
                v-if="!shouldUsePlaceholder(resolveProjectCover(p))"
                :src="resolveUrl(resolveProjectCover(p))"
                :alt="p.projectName"
                :style="{ objectPosition: mediaMetaOf(p).position }"
                loading="lazy"
                decoding="async"
              />
              <IchPlaceholder v-else :title="p.projectName" :category="p.categoryName" ratio="4:3" />
              <span v-if="isTallPlate(p)" class="entry__ratio-note">竖幅原图</span>
            </div>

            <div class="entry__body">
              <div class="entry__top">
                <span class="entry__no">No.{{ plateNo(leadProject ? idx + 1 : idx) }}</span>
                <span class="entry__cat">{{ p.categoryName }}</span>
                <span class="lv-tag" :class="levelClass(p.level)">{{ levelText(p.level) }}</span>
              </div>
              <h3 class="entry__name">{{ p.projectName }}</h3>
              <p class="entry__summary">{{ cleanDisplayCopy(p.summary) || '点击进入数字展厅查看完整档案。' }}</p>
              <div class="entry__foot">
                <span class="entry__region">{{ p.region || '—' }}</span>
                <span class="entry__nums">
                  <span><el-icon><View /></el-icon>{{ p.viewCount || 0 }}</span>
                  <span><el-icon><Star /></el-icon>{{ p.favoriteCount || 0 }}</span>
                </span>
              </div>
            </div>
          </router-link>
        </div>

        <div v-if="!loading && loadFailed" class="catlog__state">
          <h3>未能读取非遗图录</h3>
          <p>{{ loadError }}</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="load(1)">重试</button>
        </div>
        <div v-else-if="!loading && !projects.length" class="catlog__state">
          <h3>未找到匹配的非遗项目</h3>
          <p>可以清空筛选条件，浏览全部馆藏图录。</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="resetAll">查看全部项目</button>
        </div>
      </div>

      <footer class="catlog__pager" v-if="total > query.size">
        <span>卷 {{ query.page }} / {{ Math.ceil(total / query.size) }} · {{ volumeRangeText }} · 共 {{ total }} 项</span>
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
.catlog { padding: clamp(26px, 3.8vw, 48px) 0 clamp(64px, 8vw, 108px); }
.catlog__head {
  display: flex; flex-wrap: wrap; align-items: flex-end; justify-content: space-between;
  gap: 16px 32px; padding-bottom: 20px; border-bottom: 1px solid var(--ink-800);
}
.catlog__crumb { display: flex; gap: 8px; font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .1em; margin-bottom: 12px; }
.catlog__crumb a:hover { color: var(--cinnabar); }
.catlog__title-row { display: flex; align-items: center; gap: 14px; }
.catlog__title { font-size: clamp(32px, 4.2vw, 48px); letter-spacing: .18em; line-height: 1.14; }
.catlog__vol { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; font-size: var(--fs-xs); color: var(--ink-500); }
.catlog__vol-range { font-family: var(--font-mono); font-size: 12px; color: var(--gold-deep); letter-spacing: .08em; }
.catlog__vol-total b { font-family: var(--font-serif); font-size: 26px; color: var(--cinnabar); font-weight: 600; margin: 0 3px; }

.cat-ribbon { display: flex; flex-wrap: wrap; gap: 6px 18px; padding: 14px 0; border-bottom: 1px solid var(--line); }
.cat-pill {
  border: 0; background: none; padding: 5px 0; font-family: var(--font-serif);
  font-size: var(--fs-sm); color: var(--ink-500); letter-spacing: .06em; cursor: pointer; position: relative; transition: color .25s;
}
.cat-pill:hover { color: var(--ink-900); }
.cat-pill.is-active { color: var(--cinnabar); font-weight: 600; }
.cat-pill.is-active::after { content: ''; position: absolute; left: 0; right: 0; bottom: -2px; height: 2px; background: var(--cinnabar); }

.ledger-bar {
  display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between;
  gap: 14px 24px; padding: 14px 0; border-bottom: 1px solid var(--line-gold);
}
.ledger-bar__levels { display: flex; flex-wrap: wrap; gap: 8px; }
.lv-btn { border: 1px solid var(--line); background: transparent; padding: 4px 12px; font-size: var(--fs-xs); color: var(--ink-500); cursor: pointer; transition: all .2s; }
.lv-btn:hover { border-color: var(--ink-700); color: var(--ink-900); }
.lv-btn.is-active { background: var(--pine-deep); border-color: var(--pine-deep); color: var(--paper-50); }

.ledger-bar__right { display: flex; flex-wrap: wrap; align-items: center; gap: 16px 24px; }
.ledger-sort { display: flex; align-items: center; gap: 10px; font-size: var(--fs-xs); color: var(--ink-400); }
.sort-btn { border: 0; background: none; padding: 2px 0; font-size: var(--fs-xs); color: var(--ink-500); cursor: pointer; }
.sort-btn:hover { color: var(--ink-900); }
.sort-btn.is-active { color: var(--cinnabar); font-weight: 600; border-bottom: 1px solid var(--cinnabar); }

.ledger-search { display: flex; align-items: center; gap: 8px; padding: 0 4px 4px 0; border-bottom: 1px solid var(--ink-700); min-width: 240px; }
.ledger-search :deep(.el-icon) { color: var(--ink-400); font-size: 14px; }
.ledger-search input { flex: 1; border: 0; background: transparent; outline: none; font-size: var(--fs-xs); color: var(--ink-800); }
.ledger-search input::placeholder { color: var(--ink-300); }
.ledger-search button { border: 0; background: none; font-size: var(--fs-xs); color: var(--cinnabar); letter-spacing: .1em; cursor: pointer; }

.catlog__body { padding-top: clamp(24px, 3vw, 36px); min-height: 360px; }

.lead-folio {
  display: grid; grid-template-columns: minmax(0, 1.45fr) minmax(300px, 1fr);
  background: var(--paper-50); border: 1px solid var(--line);
  margin-bottom: clamp(28px, 3.6vw, 44px); transition: border-color .35s;
}
.lead-folio:hover { border-color: var(--gold); }
.lead-folio__media { position: relative; aspect-ratio: 16 / 9; overflow: hidden; background: var(--pine-deep); }
.lead-folio__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .9s var(--ease-out); }
.lead-folio:hover .lead-folio__media img { transform: scale(1.03); }
.lead-folio__stamp {
  position: absolute; left: 16px; top: 16px; padding: 4px 12px;
  background: rgba(19, 36, 31, .84); color: var(--gold-light); font-size: 11.5px; letter-spacing: .14em;
}
.lead-folio__body { display: flex; flex-direction: column; padding: clamp(24px, 3vw, 36px); }
.lead-folio__meta { display: flex; flex-wrap: wrap; align-items: center; gap: 10px 14px; font-size: var(--fs-xs); color: var(--ink-400); }
.code { font-family: var(--font-mono); font-size: 11.5px; color: var(--ink-400); }
.lead-folio__body h2 { margin-top: 14px; font-size: clamp(26px, 2.8vw, 34px); letter-spacing: .08em; line-height: 1.25; transition: color .25s; }
.lead-folio:hover .lead-folio__body h2 { color: var(--cinnabar); }
.lead-folio__summary {
  margin-top: 14px; font-size: var(--fs-sm); line-height: 1.9; color: var(--ink-600);
  display: -webkit-box; -webkit-line-clamp: 4; -webkit-box-orient: vertical; overflow: hidden;
}
.lead-folio__foot {
  margin-top: auto; padding-top: 20px; border-top: 1px solid var(--line-soft);
  display: flex; align-items: center; gap: 16px; font-size: var(--fs-xs); color: var(--ink-400);
}
.lead-folio__foot span { display: inline-flex; align-items: center; gap: 4px; }
.lead-folio__foot .go { margin-left: auto; color: var(--cinnabar); letter-spacing: .1em; border-bottom: 1px solid rgba(165, 43, 38, .35); }

.folio-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: clamp(20px, 2.8vw, 34px) clamp(24px, 3.6vw, 48px); }
.entry {
  position: relative; display: grid; grid-template-columns: 230px minmax(0, 1fr);
  gap: 20px; padding-bottom: clamp(20px, 2.6vw, 28px); border-bottom: 1px solid var(--line); align-items: stretch;
}
.entry::before {
  content: ''; position: absolute; left: -12px; top: 4px; bottom: 24px; width: 2px;
  background: var(--cinnabar); transform: scaleY(0); transform-origin: top; transition: transform .35s var(--ease-out);
}
.entry:hover::before { transform: scaleY(1); }
.entry__media { position: relative; aspect-ratio: 4 / 3; overflow: hidden; background: var(--paper-200); border: 1px solid var(--line-soft); }
.entry__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .8s var(--ease-out); }
.entry:hover .entry__media img { transform: scale(1.04); }
.entry.is-vertical .entry__media { background: var(--pine-deep); padding: 6px; }
.entry.is-vertical .entry__media img { object-fit: contain; }
.entry.is-specimen .entry__media { background: var(--paper-50); padding: 8px; }
.entry.is-specimen .entry__media img { object-fit: contain; }
.entry__ratio-note {
  position: absolute; right: 8px; bottom: 8px; padding: 2px 6px;
  background: rgba(19, 36, 31, .78); color: var(--gold-light); font-size: 10px; letter-spacing: .08em;
}
.entry__body { display: flex; flex-direction: column; min-width: 0; }
.entry__top { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 10px; }
.entry__no { font-family: var(--font-mono); font-size: 11px; color: var(--ink-300); }
.entry__cat { font-size: 11.5px; color: var(--ink-400); }
.lv-tag { padding: 1px 7px; font-size: 10.5px; letter-spacing: .1em; border: 1px solid var(--line-gold); color: var(--gold-deep); }
.lv-tag.is-nat { border-color: rgba(165, 43, 38, .35); color: var(--cinnabar-deep); background: rgba(165, 43, 38, .05); }
.entry__name { margin-top: 8px; font-size: clamp(19px, 1.8vw, 22px); line-height: 1.35; letter-spacing: .04em; color: var(--ink-900); transition: color .25s; }
.entry:hover .entry__name { color: var(--cinnabar); }
.entry__summary {
  margin-top: 8px; font-size: var(--fs-xs); line-height: 1.8; color: var(--ink-500);
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.entry__foot {
  margin-top: auto; padding-top: 12px; display: flex; align-items: center; justify-content: space-between;
  gap: 10px; font-size: 11.5px; color: var(--ink-400);
}
.entry__region { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.entry__nums { display: inline-flex; gap: 12px; flex-shrink: 0; }
.entry__nums span { display: inline-flex; align-items: center; gap: 3px; }

.catlog__state { text-align: center; padding: 64px 0; display: flex; flex-direction: column; align-items: center; gap: 10px; }
.catlog__state p { font-size: var(--fs-sm); color: var(--ink-400); }
.catlog__pager {
  display: flex; flex-wrap: wrap; align-items: center; gap: 18px;
  margin-top: 40px; padding-top: 18px; border-top: 1px solid var(--line); font-size: var(--fs-xs); color: var(--ink-400);
}
.catlog__pager :deep(.el-pagination) { margin-left: auto; }

@media (max-width: 1100px) {
  .lead-folio { grid-template-columns: 1fr; }
  .folio-grid { grid-template-columns: 1fr; }
}
@media (max-width: 720px) {
  .catlog__vol { align-items: flex-start; }
  .entry { grid-template-columns: 1fr; gap: 12px; }
  .entry::before { display: none; }
  .ledger-search { width: 100%; min-width: 0; }
  .catlog__pager :deep(.el-pagination) { margin-left: 0; }
}
</style>
