<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { getArticleList, getArticleCategories } from '@/api/article'
import { resolveUrl, formatDate } from '@/utils/format'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import { resolveArticleCover } from '@/utils/realImages'
import { cleanDisplayCopy } from '@/utils/heritageDisplay'
import IchPlaceholder from '@/components/IchPlaceholder.vue'
import SealMark from '@/components/front/SealMark.vue'

const articles = ref([])
const categories = ref([])
const categoryCounts = ref({})
const total = ref(0)
const loading = ref(false)
const loadFailed = ref(false)
const loadError = ref('')
const query = reactive({ page: 1, size: 10, keyword: '', categoryId: null })

const lead = computed(() => articles.value[0] || null)
const secondary = computed(() => articles.value.slice(1, 3))
const more = computed(() => articles.value.slice(3))
const issueDate = computed(() => {
  const dates = articles.value.map((a) => a.publishTime).filter(Boolean)
  if (!dates.length) return ''
  const newest = dates.sort((a, b) => new Date(b) - new Date(a))[0]
  const d = new Date(newest)
  return isNaN(d.getTime()) ? '' : `${d.getFullYear()} 年 ${d.getMonth() + 1} 月期`
})

// 只展示确有文章的栏目，避免“空标签假装有栏目”
const visibleCategories = computed(() => {
  const list = categories.value || []
  const counts = categoryCounts.value || {}
  const filtered = list.filter((c) => (counts[c.id] || 0) > 0)
  return filtered.length ? filtered : list
})

function dateText(t) { return formatDate(t).slice(0, 10) }
function monthDay(t) {
  const s = formatDate(t)
  return s ? `${s.slice(5, 7)}.${s.slice(8, 10)}` : ''
}
function summaryOf(a) { return cleanDisplayCopy(a.summary) }
function coverOk(a) {
  const c = resolveArticleCover(a)
  return !!(c && !shouldUsePlaceholder(c))
}

async function load(p) {
  if (p) query.page = p
  loading.value = true
  loadFailed.value = false
  loadError.value = ''
  try {
    const params = { page: query.page, size: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.categoryId) params.categoryId = query.categoryId
    const res = await getArticleList(params)
    const d = res.data || {}
    articles.value = d.records || (Array.isArray(d) ? d : [])
    total.value = d.total || (Array.isArray(d) ? d.length : 0)
  } catch (e) {
    articles.value = []
    total.value = 0
    loadFailed.value = true
    loadError.value = (e && e.message) || '网络异常，加载失败'
  } finally {
    loading.value = false
  }
}

async function loadCategoryCounts() {
  try {
    const res = await getArticleList({ page: 1, size: 100 })
    const list = (res.data && res.data.records) || res.data || []
    const counts = {}
    for (const a of list) {
      if (a.categoryId) counts[a.categoryId] = (counts[a.categoryId] || 0) + 1
    }
    categoryCounts.value = counts
  } catch (e) {
    categoryCounts.value = {}
  }
}

function search() { load(1) }
function selectCategory(id) {
  query.categoryId = id
  load(1)
}
function clearFilters() {
  query.keyword = ''
  query.categoryId = null
  load(1)
}

onMounted(async () => {
  try {
    const res = await getArticleCategories()
    categories.value = res.data || []
  } catch (e) {
    categories.value = []
  }
  await Promise.all([load(1), loadCategoryCounts()])
})
</script>

<template>
  <div class="journal">
    <div class="wrap">
      <!-- ===== 刊头：标题 + 本期信息 + 栏目导航（取消通用双线报头） ===== -->
      <header class="journal__mast">
        <div class="journal__mast-left">
          <nav class="journal__crumb" aria-label="位置">
            <router-link to="/">首页</router-link>
            <span>/</span>
            <span>文化资讯</span>
          </nav>
          <div class="journal__title-row">
            <h1 class="journal__title">文化资讯</h1>
            <SealMark char="讯" :size="32" aria-hidden="true" />
          </div>
          <p class="journal__sub">非遗保护动态、学术研究与传承故事，按期整理成刊。</p>
        </div>

        <div class="journal__issue">
          <span class="journal__issue-label">本期</span>
          <strong>{{ issueDate || '更新中' }}</strong>
          <span class="journal__issue-count">共 {{ total }} 篇 · {{ visibleCategories.length }} 个栏目</span>
        </div>
      </header>

      <div class="journal__bar">
        <nav class="journal__cats" aria-label="资讯栏目">
          <button
            type="button"
            class="journal__cat"
            :class="{ 'is-active': !query.categoryId }"
            :aria-pressed="!query.categoryId"
            @click="selectCategory(null)"
          >全部</button>
          <button
            v-for="c in visibleCategories"
            :key="c.id"
            type="button"
            class="journal__cat"
            :class="{ 'is-active': query.categoryId === c.id }"
            :aria-pressed="query.categoryId === c.id"
            @click="selectCategory(c.id)"
          >
            {{ c.name }}
            <em v-if="categoryCounts[c.id]">{{ categoryCounts[c.id] }}</em>
          </button>
        </nav>

        <form class="journal__search" role="search" @submit.prevent="search">
          <el-icon class="journal__search-icon"><Search /></el-icon>
          <input
            v-model="query.keyword"
            type="text"
            inputmode="search"
            placeholder="检索标题或摘要"
            aria-label="检索资讯"
          />
          <button type="submit" class="journal__search-btn">检索</button>
          <button v-if="query.keyword" type="button" class="journal__search-clear" @click="clearFilters">清空</button>
        </form>
      </div>

      <div class="journal__body" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
        <!-- ===== 本期版面：左“本期目次”侧栏 + 右头条与对开 ===== -->
        <div v-if="articles.length" class="issue-layout">
          <aside class="toc">
            <div class="toc__head">
              <span>本期目次</span>
              <em>Contents</em>
            </div>
            <ol class="toc__list">
              <li v-for="(a, i) in articles" :key="a.id">
                <router-link :to="`/articles/${a.id}`" class="toc__item" :class="{ 'is-lead': i === 0 }">
                  <span class="toc__no">{{ String(i + 1).padStart(2, '0') }}</span>
                  <span class="toc__text">
                    <strong>{{ a.title }}</strong>
                    <em>{{ a.categoryName || '非遗资讯' }} · {{ dateText(a.publishTime) }}</em>
                  </span>
                </router-link>
              </li>
            </ol>

            <div class="toc__editor">
              <span class="toc__editor-label">编者按</span>
              <p>本期汇集平台近期整理的非遗保护动态与技艺专题。所有稿件均标注作者与来源，关联馆藏可直接进入项目数字展厅延伸阅读。</p>
            </div>

            <router-link to="/my-articles" class="toc__submit">
              <strong>馆刊征稿</strong>
              <span>登录后可在「我的发布」提交稿件，经审核后刊出</span>
            </router-link>
          </aside>

          <main class="issue-main">
            <!-- 头条：16:9 原比例，不再 2.33:1 超宽裁切 -->
            <router-link v-if="lead" :to="`/articles/${lead.id}`" class="feature">
              <figure class="feature__media">
                <img
                  v-if="coverOk(lead)"
                  :src="resolveUrl(resolveArticleCover(lead))"
                  :alt="lead.title"
                  decoding="async"
                  fetchpriority="high"
                />
                <IchPlaceholder v-else :title="lead.title" :category="lead.categoryName" ratio="16:9" />
                <span class="feature__flag">头条</span>
                <figcaption class="feature__cap">图 · {{ lead.source || lead.authorName || '平台资料' }}</figcaption>
              </figure>
              <div class="feature__body">
                <div class="feature__meta">
                  <span class="feature__cat">{{ lead.categoryName || '非遗资讯' }}</span>
                  <span>{{ dateText(lead.publishTime) }}</span>
                  <span v-if="lead.authorName">文 / {{ lead.authorName }}</span>
                  <span v-if="lead.source">来源 / {{ lead.source }}</span>
                </div>
                <h2 class="feature__title">{{ lead.title }}</h2>
                <p class="feature__summary">{{ summaryOf(lead) }}</p>
                <div class="feature__foot">
                  <span><el-icon><View /></el-icon>{{ lead.viewCount || 0 }} 次阅读</span>
                  <span class="feature__more">阅读全文</span>
                </div>
              </div>
            </router-link>

            <!-- 对开内页：两种画幅形成图版节奏 -->
            <div class="spreads" v-if="secondary.length">
              <router-link
                v-for="(a, i) in secondary"
                :key="a.id"
                :to="`/articles/${a.id}`"
                class="spread"
                :class="{ 'spread--portrait': i === 1 }"
              >
                <figure class="spread__media">
                  <img
                    v-if="coverOk(a)"
                    :src="resolveUrl(resolveArticleCover(a))"
                    :alt="a.title"
                    loading="lazy"
                    decoding="async"
                  />
                  <IchPlaceholder v-else :title="a.title" :category="a.categoryName" :ratio="i === 1 ? '4:3' : '16:9'" />
                  <span class="spread__cat">{{ a.categoryName || '非遗资讯' }}</span>
                </figure>
                <div class="spread__body">
                  <span class="spread__date">{{ monthDay(a.publishTime) }}</span>
                  <h3>{{ a.title }}</h3>
                  <p>{{ summaryOf(a) }}</p>
                  <div class="spread__foot">
                    <span>{{ a.authorName || '平台编辑' }}</span>
                    <span>{{ a.viewCount || 0 }} 次阅读</span>
                  </div>
                </div>
              </router-link>
            </div>

            <!-- 更多篇目：题签行 -->
            <section class="more" v-if="more.length">
              <div class="more__head">
                <h2>更多篇目</h2>
                <span>{{ more.length }} 篇</span>
              </div>
              <router-link
                v-for="a in more"
                :key="a.id"
                :to="`/articles/${a.id}`"
                class="more__row"
              >
                <span class="more__date">{{ dateText(a.publishTime) }}</span>
                <span class="more__title">{{ a.title }}</span>
                <span class="more__cat">{{ a.categoryName }}</span>
                <span class="more__views">{{ a.viewCount || 0 }} 阅读</span>
                <el-icon><ArrowRight /></el-icon>
              </router-link>
            </section>
          </main>
        </div>

        <div v-if="!loading && loadFailed" class="journal__state">
          <h3>没能取到本期资讯</h3>
          <p>{{ loadError }}</p>
          <button type="button" class="btn btn--ghost btn--sm" @click="load(1)">重新加载</button>
        </div>
        <div v-else-if="!loading && !articles.length" class="journal__state">
          <h3>{{ query.keyword || query.categoryId ? '当前条件下暂无稿件' : '本期资讯正在整理中' }}</h3>
          <p v-if="query.keyword || query.categoryId">可以清空检索与栏目条件，浏览全部已刊稿件。</p>
          <button v-if="query.keyword || query.categoryId" type="button" class="btn btn--ghost btn--sm" @click="clearFilters">查看全部稿件</button>
        </div>
      </div>

      <footer class="journal__pager" v-if="total > query.size">
        <span>第 {{ query.page }} / {{ Math.ceil(total / query.size) }} 页 · 共 {{ total }} 篇</span>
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
.journal { padding: clamp(26px, 3.8vw, 48px) 0 clamp(64px, 8vw, 108px); }

.journal__mast {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px 32px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--ink-800);
}
.journal__crumb { display: flex; gap: 8px; font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .1em; margin-bottom: 12px; }
.journal__crumb a:hover { color: var(--cinnabar); }
.journal__title-row { display: flex; align-items: center; gap: 14px; }
.journal__title { font-size: clamp(32px, 4.2vw, 48px); letter-spacing: .18em; line-height: 1.14; }
.journal__sub { margin-top: 10px; font-size: var(--fs-sm); color: var(--ink-500); }

.journal__issue {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
  padding-left: 24px;
  border-left: 1px solid var(--line-gold);
  text-align: right;
}
.journal__issue-label { font-size: 11px; letter-spacing: .24em; color: var(--gold-deep); }
.journal__issue strong { font-family: var(--font-serif); font-size: var(--fs-lg); color: var(--ink-900); letter-spacing: .06em; }
.journal__issue-count { font-size: var(--fs-xs); color: var(--ink-400); }

.journal__bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 24px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line-gold);
}
.journal__cats { display: flex; flex-wrap: wrap; gap: 6px 20px; }
.journal__cat {
  border: 0;
  background: none;
  padding: 4px 0;
  font-family: var(--font-serif);
  font-size: var(--fs-sm);
  color: var(--ink-500);
  letter-spacing: .06em;
  cursor: pointer;
  position: relative;
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
}
.journal__cat em { font-style: normal; font-family: var(--font-mono); font-size: 10.5px; color: var(--ink-300); }
.journal__cat:hover { color: var(--ink-900); }
.journal__cat.is-active { color: var(--cinnabar); font-weight: 600; }
.journal__cat.is-active::after { content: ''; position: absolute; left: 0; right: 0; bottom: -3px; height: 2px; background: var(--cinnabar); }

.journal__search {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 4px;
  border-bottom: 1px solid var(--ink-700);
  min-width: 260px;
}
.journal__search-icon { color: var(--ink-400); font-size: 14px; }
.journal__search input { flex: 1; border: 0; background: transparent; outline: none; font-size: var(--fs-xs); color: var(--ink-800); }
.journal__search input::placeholder { color: var(--ink-300); }
.journal__search-btn { border: 0; background: none; font-size: var(--fs-xs); color: var(--cinnabar); letter-spacing: .1em; cursor: pointer; }
.journal__search-clear { border: 0; background: none; font-size: 11px; color: var(--ink-400); cursor: pointer; text-decoration: underline; }

.journal__body { padding-top: clamp(24px, 3vw, 36px); min-height: 360px; }

/* ---------- 本期版面 ---------- */
.issue-layout {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: clamp(28px, 4vw, 56px);
  align-items: start;
}

/* 目次侧栏 */
.toc {
  position: sticky;
  top: calc(var(--header-h) + 24px);
  padding: 22px 22px 20px;
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-top: 2px solid var(--ink-800);
}
.toc__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line-gold);
}
.toc__head span { font-family: var(--font-serif); font-size: var(--fs-lg); letter-spacing: .16em; color: var(--ink-900); }
.toc__head em { font-style: normal; font-size: 10.5px; letter-spacing: .18em; color: var(--ink-300); }
.toc__list { margin-top: 6px; }
.toc__item {
  display: grid;
  grid-template-columns: 30px minmax(0, 1fr);
  gap: 10px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line-soft);
  align-items: start;
}
.toc__no { font-family: var(--font-mono); font-size: 11px; color: var(--ink-300); padding-top: 4px; }
.toc__item.is-lead .toc__no { color: var(--cinnabar); }
.toc__text { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.toc__text strong {
  font-family: var(--font-serif);
  font-size: var(--fs-sm);
  line-height: 1.5;
  color: var(--ink-800);
  font-weight: 500;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  transition: color .25s;
}
.toc__item.is-lead .toc__text strong { font-weight: 600; color: var(--ink-900); }
.toc__item:hover .toc__text strong { color: var(--cinnabar); }
.toc__text em { font-style: normal; font-size: 10.5px; color: var(--ink-400); }

.toc__editor { margin-top: 18px; padding-top: 14px; border-top: 1px solid var(--line-gold); }
.toc__editor-label { font-size: 11px; letter-spacing: .2em; color: var(--gold-deep); }
.toc__editor p { margin-top: 6px; font-size: var(--fs-xs); line-height: 1.8; color: var(--ink-500); }

.toc__submit {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-top: 16px;
  padding: 12px 14px;
  background: rgba(30, 58, 51, .05);
  border: 1px solid rgba(30, 58, 51, .18);
  transition: border-color .25s;
}
.toc__submit:hover { border-color: var(--pine); }
.toc__submit strong { font-family: var(--font-serif); font-size: var(--fs-sm); letter-spacing: .1em; color: var(--pine); }
.toc__submit span { font-size: 11px; line-height: 1.6; color: var(--ink-500); }

/* 头条 */
.feature {
  display: flex;
  flex-direction: column;
  background: var(--paper-50);
  border: 1px solid var(--line);
}
.feature__media { position: relative; aspect-ratio: 16 / 9; overflow: hidden; background: var(--paper-200); }
.feature__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .9s var(--ease-out); }
.feature:hover .feature__media img { transform: scale(1.03); }
.feature__flag {
  position: absolute;
  left: 16px;
  top: 16px;
  padding: 4px 12px;
  background: var(--cinnabar);
  color: var(--paper-50);
  font-size: 11.5px;
  letter-spacing: .16em;
}
.feature__cap {
  position: absolute;
  right: 14px;
  bottom: 12px;
  padding: 3px 10px;
  background: rgba(19, 36, 31, .76);
  color: rgba(252, 248, 240, .88);
  font-size: 11px;
  letter-spacing: .06em;
}
.feature__body { display: flex; flex-direction: column; padding: clamp(22px, 2.8vw, 32px); }
.feature__meta { display: flex; flex-wrap: wrap; gap: 8px 16px; font-size: var(--fs-xs); color: var(--ink-400); }
.feature__cat { color: var(--cinnabar); }
.feature__title {
  margin-top: 12px;
  font-size: clamp(24px, 2.6vw, 32px);
  line-height: 1.32;
  letter-spacing: .04em;
  transition: color .25s;
}
.feature:hover .feature__title { color: var(--cinnabar); }
.feature__summary {
  margin-top: 12px;
  font-size: var(--fs-base);
  line-height: 1.9;
  color: var(--ink-600);
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.feature__foot {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--line-soft);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: var(--fs-xs);
  color: var(--ink-400);
}
.feature__foot span { display: inline-flex; align-items: center; gap: 4px; }
.feature__more { color: var(--cinnabar); letter-spacing: .1em; }

/* 对开内页 */
.spreads {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: clamp(18px, 2.4vw, 28px);
  margin-top: clamp(20px, 2.6vw, 30px);
}
.spread {
  display: flex;
  flex-direction: column;
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .3s;
}
.spread:hover { border-color: var(--gold); }
.spread__media { position: relative; aspect-ratio: 16 / 9; overflow: hidden; background: var(--paper-200); }
.spread--portrait .spread__media { aspect-ratio: 4 / 3; }
.spread__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .8s var(--ease-out); }
.spread:hover .spread__media img { transform: scale(1.04); }
.spread__cat {
  position: absolute;
  left: 12px;
  bottom: 12px;
  padding: 3px 9px;
  background: rgba(19, 36, 31, .78);
  color: var(--paper-50);
  font-size: 11px;
  letter-spacing: .1em;
}
.spread__body { display: flex; flex-direction: column; padding: 18px 20px 20px; flex: 1; }
.spread__date { font-family: var(--font-mono); font-size: 11px; color: var(--cinnabar); }
.spread__body h3 {
  margin-top: 8px;
  font-size: clamp(18px, 1.7vw, 21px);
  line-height: 1.4;
  letter-spacing: .03em;
  transition: color .25s;
}
.spread:hover .spread__body h3 { color: var(--cinnabar); }
.spread__body p {
  margin-top: 8px;
  font-size: var(--fs-xs);
  line-height: 1.8;
  color: var(--ink-500);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.spread__foot {
  margin-top: auto;
  padding-top: 12px;
  display: flex;
  justify-content: space-between;
  font-size: 11px;
  color: var(--ink-400);
}

/* 更多篇目 */
.more { margin-top: clamp(28px, 3.6vw, 44px); padding-top: 20px; border-top: 1px solid var(--line-gold); }
.more__head { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 6px; }
.more__head h2 { font-size: var(--fs-lg); letter-spacing: .12em; }
.more__head span { font-size: var(--fs-xs); color: var(--ink-400); }
.more__row {
  display: grid;
  grid-template-columns: 100px minmax(0, 1fr) 110px 90px 20px;
  gap: 14px;
  align-items: center;
  padding: 14px 0;
  border-bottom: 1px solid var(--line-soft);
  font-size: var(--fs-sm);
  color: var(--ink-700);
}
.more__row:hover .more__title { color: var(--cinnabar); }
.more__date { font-family: var(--font-mono); font-size: 11.5px; color: var(--ink-400); }
.more__title { font-family: var(--font-serif); font-size: var(--fs-base); transition: color .25s; }
.more__cat { font-size: 11px; color: var(--ink-400); }
.more__views { font-size: 11px; color: var(--ink-300); text-align: right; }
.more__row :deep(.el-icon) { color: var(--ink-300); }

.journal__state {
  text-align: center;
  padding: 64px 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}
.journal__state h3 { font-size: var(--fs-lg); letter-spacing: .1em; }
.journal__state p { font-size: var(--fs-sm); color: var(--ink-400); }

.journal__pager {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px;
  margin-top: 40px;
  padding-top: 18px;
  border-top: 1px solid var(--line);
  font-size: var(--fs-xs);
  color: var(--ink-400);
}
.journal__pager :deep(.el-pagination) { margin-left: auto; }

@media (max-width: 1040px) {
  .issue-layout { grid-template-columns: 1fr; }
  .toc { position: static; }
}
@media (max-width: 720px) {
  .journal__issue { align-items: flex-start; padding-left: 0; border-left: 0; text-align: left; }
  .journal__search { width: 100%; min-width: 0; }
  .spreads { grid-template-columns: 1fr; }
  .more__row { grid-template-columns: 80px minmax(0, 1fr) 20px; }
  .more__cat, .more__views { display: none; }
  .journal__pager :deep(.el-pagination) { margin-left: 0; }
}
</style>
