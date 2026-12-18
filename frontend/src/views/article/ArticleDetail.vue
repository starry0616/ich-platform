<script setup>
import { ref, computed, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import { getArticleDetail, getRelatedArticles, getArticleList } from '@/api/article'
import { resolveUrl, formatDate } from '@/utils/format'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import { resolveArticleCover, resolveProjectCover } from '@/utils/realImages'
import { cleanDisplayCopy } from '@/utils/heritageDisplay'
import IchPlaceholder from '@/components/IchPlaceholder.vue'
import SealMark from '@/components/front/SealMark.vue'

const route = useRoute()
const article = ref(null)
const related = ref([])
const loading = ref(false)
const loadFailed = ref(false)
const loadError = ref('')
const readProgress = ref(0)

const isRich = computed(() => /<[a-z][^>]*>/i.test((article.value && article.value.content) || ''))
const plainText = computed(() => ((article.value && article.value.content) || '').replace(/<[^>]+>/g, '').trim())
// 短稿用短版式：正文 < 300 字不启用长读三栏与进度条
const isLong = computed(() => plainText.value.length >= 300)
const readingTime = computed(() => Math.max(1, Math.ceil(plainText.value.length / 400)))
const cover = computed(() => resolveArticleCover(article.value))
const coverOk = computed(() => !!(article.value && cover.value && !shouldUsePlaceholder(cover.value)))
const projectCover = computed(() => resolveProjectCover({ id: article.value && article.value.projectId }))
const projectCoverOk = computed(() => !!(article.value && article.value.projectId && projectCover.value && !shouldUsePlaceholder(projectCover.value)))
const cleanSummary = computed(() => cleanDisplayCopy(article.value && article.value.summary))
const cleanBody = computed(() => cleanDisplayCopy(plainText.value))

function dateText(t) { return formatDate(t).slice(0, 10) }

function onScroll() {
  if (!isLong.value) return
  const el = document.querySelector('.read__content')
  if (!el) return
  const rect = el.getBoundingClientRect()
  const total = rect.height - window.innerHeight * 0.4
  const passed = window.innerHeight * 0.7 - rect.top
  readProgress.value = Math.min(100, Math.max(0, Math.round((passed / Math.max(1, total)) * 100)))
}

async function load(id) {
  loading.value = true
  loadFailed.value = false
  loadError.value = ''
  related.value = []
  try {
    const res = await getArticleDetail(id)
    article.value = res.data
    if (article.value && article.value.projectId) {
      try {
        const rr = await getRelatedArticles({ projectId: article.value.projectId, excludeId: article.value.id })
        related.value = rr.data || []
      } catch (e) {
        related.value = []
      }
    }
    if (!related.value.length && article.value) {
      try {
        const lr = await getArticleList({ page: 1, size: 6 })
        const list = (lr.data && lr.data.records) || lr.data || []
        related.value = list.filter((x) => String(x.id) !== String(article.value.id)).slice(0, 3)
      } catch (e) {}
    }
  } catch (e) {
    article.value = null
    loadFailed.value = true
    loadError.value = (e && e.message) || '文章不存在或已下架'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load(route.params.id)
  window.addEventListener('scroll', onScroll, { passive: true })
})
watch(() => route.params.id, (nextId) => { if (nextId) load(nextId) })
onBeforeUnmount(() => {
  window.removeEventListener('scroll', onScroll)
})
</script>

<template>
  <div class="read" v-loading="loading" element-loading-background="rgba(245,237,221,.72)">
    <template v-if="article">
      <!-- 长稿阅读进度（短稿不渲染） -->
      <div class="read__progress" v-if="isLong" aria-hidden="true"><i :style="{ transform: `scaleX(${readProgress / 100})` }"></i></div>

      <div class="wrap">
        <nav class="read__crumb" aria-label="位置">
          <router-link to="/">首页</router-link>
          <span>/</span>
          <router-link to="/articles">文化资讯</router-link>
          <span>/</span>
          <span class="is-current">{{ article.title }}</span>
        </nav>

        <!-- ===== 题头：栏目 / 日期 / 作者 / 来源 / 阅读时长（档案信息只出现这一次） ===== -->
        <header class="read__head" :class="{ 'is-long': isLong }">
          <div class="read__meta">
            <span class="read__cat">{{ article.categoryName || '非遗资讯' }}</span>
            <span>{{ dateText(article.publishTime) }}</span>
            <span v-if="article.authorName">文 / {{ article.authorName }}</span>
            <span v-if="article.source">来源 / {{ article.source }}</span>
            <span>{{ readingTime }} 分钟阅读</span>
          </div>
          <h1 class="read__title">{{ article.title }}</h1>
          <p class="read__summary" v-if="cleanSummary">{{ cleanSummary }}</p>
        </header>

        <!-- ===== 图注式封面：16:9 原比例，不做超宽裁切 ===== -->
        <figure class="read__cover" :class="{ 'is-wide': isLong }">
          <img v-if="coverOk" :src="resolveUrl(cover)" :alt="article.title" decoding="async" fetchpriority="high" />
          <IchPlaceholder v-else :title="article.title" :category="article.categoryName" ratio="16:9" />
          <figcaption>
            <span>图 · {{ article.source || article.authorName || '平台资料' }}</span>
            <span v-if="article.viewCount">{{ article.viewCount }} 次阅读</span>
          </figcaption>
        </figure>

        <!-- ===== 正文 ===== -->
        <div class="read__layout" :class="{ 'is-long': isLong }">
          <article class="read__content" :class="{ 'rich-text': isRich }">
            <div v-if="isRich" v-html="article.content"></div>
            <template v-else>
              <p v-for="(para, idx) in cleanBody.split(/\n{2,}/)" :key="idx" class="read__para">{{ para }}</p>
            </template>

            <!-- 短稿：编者按收束，不渲染“全文完”印章与三栏 -->
            <div v-if="!isLong" class="read__editor">
              <span>编者按</span>
              <p>本文为平台整理的{{ article.categoryName || '非遗' }}稿件，力求以简明篇幅呈现技艺要点与保护动态；如需系统了解，可进入下方关联馆藏查看完整项目档案。</p>
            </div>
            <div v-else class="read__end" aria-hidden="true">
              <span class="read__end-line"></span>
              <SealMark char="阅" :size="30" tone="gold" />
              <span class="read__end-text">全文完</span>
              <span class="read__end-line"></span>
            </div>

            <div class="read__tags">
              <span class="tag tag--muted" v-if="article.categoryName">{{ article.categoryName }}</span>
              <router-link v-if="article.projectId" :to="`/projects/${article.projectId}`" class="tag tag--gold">{{ article.projectName }}</router-link>
            </div>
          </article>

          <!-- 长稿侧栏：仅延伸阅读与关联馆藏，不重复题头档案 -->
          <aside class="read__aside" v-if="isLong">
            <router-link v-if="article.projectId" :to="`/projects/${article.projectId}`" class="aside-card">
              <span class="aside-card__label">关联馆藏</span>
              <div class="aside-card__media">
                <img v-if="projectCoverOk" :src="resolveUrl(projectCover)" :alt="article.projectName" loading="lazy" />
                <div v-else class="aside-card__ph">{{ (article.projectName || '艺').charAt(0) }}</div>
              </div>
              <strong>{{ article.projectName }}</strong>
              <span class="aside-card__link">进入项目数字展厅 <el-icon><ArrowRight /></el-icon></span>
            </router-link>
            <div class="aside-card aside-card--list" v-if="related.length">
              <span class="aside-card__label">继续阅读</span>
              <router-link v-for="a in related" :key="a.id" :to="`/articles/${a.id}`" class="aside-rel">
                <span>{{ a.title }}</span>
                <em>{{ dateText(a.publishTime) }}</em>
              </router-link>
            </div>
          </aside>
        </div>

        <!-- 关联馆藏横幅（短稿时在此呈现；长稿已在侧栏呈现则不重复） -->
        <section class="read__collection" v-if="article.projectId && !isLong">
          <router-link :to="`/projects/${article.projectId}`" class="collection">
            <div class="collection__media">
              <img v-if="projectCoverOk" :src="resolveUrl(projectCover)" :alt="article.projectName" loading="lazy" decoding="async" />
              <IchPlaceholder v-else :title="article.projectName" ratio="4:3" />
            </div>
            <div class="collection__body">
              <span class="collection__label">关联馆藏</span>
              <h2>{{ article.projectName }}</h2>
              <p>查看该项目的完整档案、技艺脉络、传承人与历史渊源。</p>
              <span class="collection__link">进入项目数字展厅 <el-icon><ArrowRight /></el-icon></span>
            </div>
          </router-link>
        </section>

        <!-- 继续阅读（短稿时在此呈现） -->
        <section class="read__related" v-if="related.length && !isLong">
          <div class="read__related-head"><span>继续阅读</span></div>
          <router-link v-for="a in related" :key="a.id" :to="`/articles/${a.id}`" class="rel">
            <span class="rel__date">{{ dateText(a.publishTime) }}</span>
            <span class="rel__title">{{ a.title }}</span>
            <span class="rel__cat" v-if="a.categoryName">{{ a.categoryName }}</span>
            <el-icon><ArrowRight /></el-icon>
          </router-link>
        </section>

        <nav class="read__nav" aria-label="页面导航">
          <router-link to="/articles" class="btn btn--ghost btn--sm">返回文化资讯</router-link>
        </nav>
      </div>
    </template>

    <div v-else-if="!loading && loadFailed" class="wrap read__state">
      <h1>没能取到这篇资讯</h1>
      <p>{{ loadError }}</p>
      <router-link to="/articles" class="btn btn--ghost btn--sm">返回资讯列表</router-link>
    </div>
  </div>
</template>

<style scoped>
.read { padding: clamp(22px, 3vw, 40px) 0 clamp(56px, 7vw, 96px); }
.read__progress {
  position: fixed;
  top: 0; left: 0; right: 0;
  height: 2px;
  z-index: 60;
  background: transparent;
  pointer-events: none;
}
.read__progress i {
  display: block;
  height: 100%;
  background: var(--cinnabar);
  transform-origin: left;
  transition: transform .1s linear;
}

.read__crumb {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding-bottom: 18px;
  font-size: var(--fs-2xs);
  color: var(--ink-400);
  letter-spacing: .1em;
  border-bottom: 1px solid var(--line);
}
.read__crumb a:hover { color: var(--cinnabar); }
.read__crumb .is-current { color: var(--ink-600); max-width: 36em; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

/* 题头 */
.read__head {
  max-width: 860px;
  margin: clamp(28px, 3.6vw, 44px) auto 0;
  text-align: left;
}
.read__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 18px;
  font-size: var(--fs-xs);
  color: var(--ink-400);
  letter-spacing: .06em;
}
.read__cat { color: var(--cinnabar); }
.read__title {
  margin-top: 16px;
  font-size: clamp(28px, 3.4vw, 44px);
  line-height: 1.28;
  letter-spacing: .03em;
}
.read__summary {
  margin-top: 16px;
  padding-left: 16px;
  border-left: 2px solid var(--gold);
  font-size: var(--fs-md);
  line-height: 1.85;
  color: var(--ink-600);
}

/* 封面 */
.read__cover {
  max-width: 860px;
  margin: clamp(24px, 3vw, 36px) auto 0;
  background: var(--paper-50);
  padding: 10px 10px 0;
  border: 1px solid var(--line);
}
.read__cover.is-wide { max-width: 1020px; }
.read__cover img { width: 100%; aspect-ratio: 16 / 9; object-fit: cover; display: block; }
.read__cover figcaption {
  display: flex;
  justify-content: space-between;
  padding: 8px 2px;
  font-size: 11px;
  color: var(--ink-400);
  letter-spacing: .06em;
}

/* 正文 */
.read__layout {
  max-width: 860px;
  margin: clamp(28px, 3.6vw, 44px) auto 0;
}
.read__layout.is-long {
  max-width: 1120px;
  display: grid;
  grid-template-columns: minmax(0, 760px) 280px;
  gap: clamp(32px, 5vw, 64px);
  align-items: start;
}
.read__content { min-width: 0; }
.read__content.rich-text :deep(p),
.read__para {
  font-size: var(--fs-md);
  line-height: 2;
  color: var(--ink-800);
  margin-bottom: 1.2em;
}
.read__content.rich-text :deep(h2),
.read__content.rich-text :deep(h3) {
  margin: 1.4em 0 .6em;
  font-size: var(--fs-xl);
}
.read__content.rich-text :deep(img) { margin: 1em 0; }
.read__content.rich-text :deep(blockquote) {
  margin: 1em 0;
  padding: 10px 16px;
  border-left: 2px solid var(--gold);
  color: var(--ink-600);
}

.read__editor {
  margin-top: 28px;
  padding: 18px 20px;
  background: rgba(252, 248, 240, .6);
  border: 1px solid var(--line);
}
.read__editor span { font-size: 11px; letter-spacing: .2em; color: var(--gold-deep); }
.read__editor p { margin-top: 6px; font-size: var(--fs-sm); line-height: 1.85; color: var(--ink-500); }

.read__end {
  display: flex;
  align-items: center;
  gap: 14px;
  margin: 32px 0 8px;
  color: var(--ink-400);
}
.read__end-line { flex: 1; height: 1px; background: var(--line-gold); }
.read__end-text { font-size: var(--fs-xs); letter-spacing: .2em; }

.read__tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 20px; }

/* 侧栏 */
.read__aside { display: flex; flex-direction: column; gap: 18px; position: sticky; top: calc(var(--header-h) + 24px); }
.aside-card {
  display: flex;
  flex-direction: column;
  padding: 16px;
  background: var(--paper-50);
  border: 1px solid var(--line-gold);
  transition: border-color .25s;
}
.aside-card:hover { border-color: var(--cinnabar); }
.aside-card--list { border-color: var(--line); }
.aside-card__label { font-size: 11px; letter-spacing: .2em; color: var(--gold-deep); }
.aside-card__media { aspect-ratio: 4 / 3; margin-top: 10px; overflow: hidden; background: var(--paper-200); }
.aside-card__media img { width: 100%; height: 100%; object-fit: cover; }
.aside-card__ph { width: 100%; height: 100%; display: grid; place-items: center; font-family: var(--font-serif); font-size: 30px; color: var(--ink-400); }
.aside-card strong { margin-top: 10px; font-family: var(--font-serif); font-size: var(--fs-base); color: var(--ink-900); line-height: 1.4; }
.aside-card__link { margin-top: 8px; display: inline-flex; align-items: center; gap: 4px; font-size: var(--fs-xs); color: var(--cinnabar); }
.aside-rel {
  display: flex;
  flex-direction: column;
  gap: 3px;
  padding: 10px 0;
  border-bottom: 1px solid var(--line-soft);
}
.aside-rel:last-child { border-bottom: 0; padding-bottom: 0; }
.aside-rel span { font-size: var(--fs-sm); line-height: 1.5; color: var(--ink-700); transition: color .2s; }
.aside-rel:hover span { color: var(--cinnabar); }
.aside-rel em { font-style: normal; font-size: 11px; color: var(--ink-400); }
.aside-card--list .aside-card__label { display: block; margin-bottom: 4px; }

/* 关联馆藏横幅 */
.read__collection {
  max-width: 860px;
  margin: clamp(32px, 4vw, 48px) auto 0;
  padding-top: 24px;
  border-top: 1px solid var(--line-gold);
}
.collection {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  background: var(--paper-50);
  border: 1px solid var(--line);
  transition: border-color .3s;
}
.collection:hover { border-color: var(--cinnabar); }
.collection__media { aspect-ratio: 4 / 3; overflow: hidden; background: var(--paper-200); }
.collection__media img { width: 100%; height: 100%; object-fit: cover; transition: transform .8s var(--ease-out); }
.collection:hover .collection__media img { transform: scale(1.04); }
.collection__body { display: flex; flex-direction: column; padding: 20px 24px; }
.collection__label { font-size: 11px; letter-spacing: .2em; color: var(--gold-deep); }
.collection__body h2 { margin-top: 8px; font-size: 24px; letter-spacing: .05em; }
.collection:hover .collection__body h2 { color: var(--cinnabar); }
.collection__body p { margin-top: 8px; font-size: var(--fs-sm); color: var(--ink-500); }
.collection__link { margin-top: auto; padding-top: 12px; display: inline-flex; align-items: center; gap: 6px; font-size: var(--fs-xs); color: var(--cinnabar); }

/* 继续阅读 */
.read__related { max-width: 860px; margin: clamp(28px, 3.6vw, 40px) auto 0; }
.read__related-head {
  display: flex;
  align-items: center;
  gap: 14px;
  font-size: var(--fs-sm);
  letter-spacing: .14em;
  color: var(--ink-500);
  margin-bottom: 6px;
}
.read__related-head::after { content: ''; flex: 1; height: 1px; background: var(--line-gold); }
.rel {
  display: grid;
  grid-template-columns: 90px minmax(0, 1fr) 110px 20px;
  gap: 14px;
  align-items: center;
  padding: 14px 0;
  border-bottom: 1px solid var(--line-soft);
  font-size: var(--fs-sm);
}
.rel__date { font-family: var(--font-mono); font-size: 11.5px; color: var(--ink-400); }
.rel__title { font-family: var(--font-serif); color: var(--ink-800); transition: color .2s; }
.rel:hover .rel__title { color: var(--cinnabar); }
.rel__cat { font-size: 11px; color: var(--ink-400); }
.rel :deep(.el-icon) { color: var(--ink-300); }

.read__nav {
  max-width: 860px;
  margin: clamp(32px, 4vw, 48px) auto 0;
  padding-top: 20px;
  border-top: 1px solid var(--line);
}

.read__state { text-align: center; padding: 72px 0; display: flex; flex-direction: column; align-items: center; gap: 12px; }

@media (max-width: 1024px) {
  .read__layout.is-long { grid-template-columns: 1fr; }
  .read__aside { position: static; flex-direction: row; flex-wrap: wrap; }
  .read__aside > * { flex: 1 1 260px; }
}
@media (max-width: 720px) {
  .collection { grid-template-columns: 1fr; }
  .rel { grid-template-columns: 80px minmax(0, 1fr) 20px; }
  .rel__cat { display: none; }
}
</style>
