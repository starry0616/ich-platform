<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import gsap from 'gsap'
import { ScrollTrigger } from 'gsap/ScrollTrigger'
import { getBannerList } from '@/api/admin'
import { getCategoryList, getHotProjects } from '@/api/project'
import { getArticleList } from '@/api/article'
import { getActivityList } from '@/api/activity'
import { getInheritorList } from '@/api/inheritor'
import { activityStatusText } from '@/utils/activityStatus'
import request from '@/utils/request'
import { resolveUrl, formatDate } from '@/utils/format'
import { resolveProjectCover, resolveArticleCover } from '@/utils/realImages'
import { cleanDisplayCopy, resolveInheritorVisual } from '@/utils/heritageDisplay'
import SealMark from '@/components/front/SealMark.vue'
import PatternBand from '@/components/front/PatternBand.vue'

gsap.registerPlugin(ScrollTrigger)

const router = useRouter()
const heroReady = ref(false)
const loading = ref(true)

const banners = ref([])
const categories = ref([])
const hotProjects = ref([])
const articles = ref([])
const activities = ref([])
const inheritors = ref([])
const stats = ref(null)
const bannerIdx = ref(0)
let bannerTimer = null

const HERO_IMG = '/uploads/real/project-34-jingju.jpg'
const TITLE = '传承华夏文明'
const SUB_TITLE = '探索非遗之美'

const CAT_CHAR = {
  '民间文学': '文', '传统音乐': '乐', '传统舞蹈': '舞', '传统戏剧': '戏', '曲艺': '曲',
  '传统体育、游艺与杂技': '武', '传统美术': '美', '传统技艺': '技', '传统医药': '医', '民俗': '俗'
}

// 277×187 的昆曲图放大到 680px 会明显发虚，排在后面，让高清图做主稿
const LOW_RES_IDS = new Set([10])
const displayProjects = computed(() => {
  const list = [...hotProjects.value]
  const low = list.filter((p) => LOW_RES_IDS.has(p.id))
  const high = list.filter((p) => !LOW_RES_IDS.has(p.id))
  return [...high, ...low]
})

const countText = computed(() => {
  const d = stats.value || {}
  return `已收录 ${d.projects || 0} 项非遗、${d.inheritors || 0} 位代表性传承人`
})
const currentBanner = computed(() => banners.value[bannerIdx.value] || null)

function catChar(n) { return CAT_CHAR[n] || '艺' }
const CAT_SHORT = { '传统体育、游艺与杂技': '传统体育' }
function catShort(n) { return CAT_SHORT[n] || n }
function levelText(l) { return { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }[l] || '' }
function monthOf(d) { if (!d) return '—'; return String(new Date(d).getMonth() + 1).padStart(2, '0') }
function dayOf(d) { if (!d) return '—'; return String(new Date(d).getDate()).padStart(2, '0') }
function typeText(t) { return { 1: '展演', 2: '体验课堂', 3: '讲座', 4: '展览' }[t] || '活动' }

function goBanner(b) {
  if (!b) return
  if (b.linkUrl) window.open(b.linkUrl, '_blank')
  else if (b.projectId) router.push(`/projects/${b.projectId}`)
}

const searchKeyword = ref('')
function doSearch() {
  const kw = searchKeyword.value.trim()
  router.push({ path: '/projects', query: kw ? { keyword: kw } : {} })
}

const aiQuestion = ref('')
function askAi() {
  const q = aiQuestion.value.trim()
  router.push({ path: '/ai', query: q ? { q } : {} })
}

onMounted(async () => {
  requestAnimationFrame(() => { heroReady.value = true })

  try {
    const [bR, cR, pR, aR, actR, iR, sR] = await Promise.all([
      getBannerList(), getCategoryList(), getHotProjects(),
      getArticleList({ page: 1, size: 4 }), getActivityList({ page: 1, size: 4 }),
      getInheritorList({ page: 1, size: 4, certStatus: 1 }), request.get('/stats/overview')
    ])
    banners.value = (bR.data || []).filter((b) => b.imageUrl) || []
    categories.value = cR.data || []
    hotProjects.value = pR.data || []
    articles.value = (aR.data && aR.data.records) || aR.data || []
    activities.value = (actR.data && actR.data.records) || actR.data || []
    inheritors.value = (iR.data && iR.data.records) || iR.data || []
    stats.value = sR.data
    if (banners.value.length > 1) {
      bannerTimer = setInterval(() => {
        bannerIdx.value = (bannerIdx.value + 1) % banners.value.length
      }, 5000)
    }
  } catch (e) {
    // 首页为聚合展示，单个接口失败不应阻塞整页
  }
  loading.value = false

  // GSAP：首屏影像缓慢落定 + 滚动视差
  if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    const media = document.querySelector('.hero__media img')
    if (media) {
      gsap.fromTo(media, { scale: 1.14, yPercent: -2 }, { scale: 1.04, yPercent: 0, duration: 2.6, ease: 'power3.out' })
      gsap.to(media, {
        yPercent: 8,
        ease: 'none',
        scrollTrigger: { trigger: '.hero', start: 'top top', end: 'bottom top', scrub: true }
      })
    }
  }
})

onBeforeUnmount(() => {
  if (bannerTimer) clearInterval(bannerTimer)
  ScrollTrigger.getAll().forEach((t) => t.kill())
})
</script>

<template>
  <div class="home" :class="{ 'is-loading': loading }">
    <!-- ============ 首屏：戏台实景 + 竖排书法 ============ -->
    <section class="hero">
      <div class="hero__media">
        <img :src="HERO_IMG" alt="传统戏台上的戏曲演出" decoding="async" fetchpriority="high" />
      </div>
      <div class="hero__veil"></div>

      <div class="hero__inner wrap">
        <div class="hero__copy">
          <p class="hero__lead">一座可以走进去的非遗馆。<br />五千年的技艺，正在你眼前发生。</p>
          <p class="hero__sub">{{ countText }}，从唱腔到针脚，都可以在这里被重新看见。</p>
          <div class="hero__actions">
            <router-link to="/projects" class="btn btn--paper">进入馆藏</router-link>
            <router-link to="/activities" class="link-line link-line--light">查看近期活动</router-link>
          </div>
          <form class="hero__search" role="search" @submit.prevent="doSearch">
            <input
              v-model="searchKeyword"
              type="search"
              class="hero__search-input"
              placeholder="搜索非遗项目、传承人、技艺…"
              aria-label="搜索非遗内容"
            />
            <button type="submit" class="hero__search-btn">搜索</button>
          </form>
        </div>

        <div class="hero__title-wrap">
          <p class="hero__sub-title vert">{{ SUB_TITLE }}</p>
          <h1 class="hero__title vert" :aria-label="TITLE">
            <span
              v-for="(c, i) in TITLE"
              :key="i"
              class="char-in"
              :class="{ 'is-in': heroReady }"
              :style="{ '--char-delay': `${0.35 + i * 0.11}s` }"
              aria-hidden="true"
            >{{ c }}</span>
          </h1>
          <SealMark class="hero__seal" :class="{ 'is-in': heroReady }" char="非" :size="46" />
        </div>
      </div>

      <div class="hero__foot wrap">
        <div class="hero__banners" v-if="banners.length">
          <span class="hero__banners-label">本馆展讯</span>
          <button
            v-for="(b, i) in banners"
            :key="b.id"
            type="button"
            class="hero__banner"
            :class="{ 'is-on': i === bannerIdx }"
            @click="bannerIdx = i"
          >{{ b.title }}</button>
        </div>
        <button v-else type="button" class="hero__banner" @click="router.push('/projects')">
          {{ currentBanner ? currentBanner.title : '进入馆藏浏览全部非遗项目' }}
        </button>
        <span class="hero__scroll" aria-hidden="true"><i></i>向下浏览</span>
      </div>
    </section>

    <!-- ============ 十大门类：竹简式竖排 ============ -->
    <section class="cats" aria-labelledby="cats-title">
      <div class="wrap">
        <div class="sec-head" v-reveal>
          <SealMark char="类" :size="26" tone="pine" />
          <h2 id="cats-title" class="sec-head__title">十大门类</h2>
          <span class="sec-head__sub">按非遗名录体系分类收录</span>
          <router-link to="/projects" class="sec-head__link">浏览全部</router-link>
        </div>

        <div class="cats__strip" v-reveal="80">
          <router-link
            v-for="c in categories.slice(0, 10)"
            :key="c.id"
            :to="{ path: '/projects', query: { categoryId: c.id } }"
            class="cats__item"
            :title="c.categoryName"
          >
            <span class="cats__char">{{ catChar(c.categoryName) }}</span>
            <span class="cats__name vert">{{ catShort(c.categoryName) }}</span>
          </router-link>
        </div>
      </div>
    </section>

    <!-- ============ 精选项目：一大三小 ============ -->
    <section class="feat" aria-labelledby="feat-title">
      <div class="wrap">
        <div class="sec-head" v-reveal>
          <SealMark char="藏" :size="26" />
          <h2 id="feat-title" class="sec-head__title">精选馆藏</h2>
          <span class="sec-head__sub">按热度与代表性挑选</span>
          <router-link to="/projects" class="sec-head__link">更多项目</router-link>
        </div>

        <template v-if="displayProjects.length">
          <router-link
            v-if="displayProjects[0]"
            :to="`/projects/${displayProjects[0].id}`"
            class="lead"
            v-reveal
          >
            <div class="lead__media img-frame reveal-img" v-reveal:img="60">
              <img :src="resolveUrl(resolveProjectCover(displayProjects[0]))" :alt="displayProjects[0].projectName" decoding="async" />
            </div>
            <div class="lead__body">
              <div class="lead__meta">
                <span class="tag tag--cinnabar">{{ levelText(displayProjects[0].level) }}</span>
                <span class="lead__code">{{ displayProjects[0].projectCode }}</span>
                <span class="lead__cat">{{ displayProjects[0].categoryName }}</span>
              </div>
              <h3 class="lead__title">{{ displayProjects[0].projectName }}</h3>
              <p class="lead__summary">{{ cleanDisplayCopy(displayProjects[0].summary) }}</p>
              <div class="lead__foot">
                <span>{{ displayProjects[0].region }}</span>
                <span>{{ displayProjects[0].viewCount || 0 }} 次浏览</span>
                <span class="lead__more">查看项目详情</span>
              </div>
            </div>
          </router-link>

          <div class="feat__grid">
            <router-link
              v-for="(p, i) in displayProjects.slice(1, 4)"
              :key="p.id"
              :to="`/projects/${p.id}`"
              class="feat__card"
              v-reveal="i * 90"
            >
              <div class="feat__media img-frame">
                <img :src="resolveUrl(resolveProjectCover(p))" :alt="p.projectName" loading="lazy" decoding="async" />
              </div>
              <div class="feat__body">
                <div class="feat__meta">
                  <span class="tag tag--gold">{{ levelText(p.level) }}</span>
                  <span>{{ p.categoryName }}</span>
                </div>
                <h4 class="feat__title">{{ p.projectName }}</h4>
                <p class="feat__region">{{ p.region }}</p>
              </div>
            </router-link>
          </div>
        </template>
        <p v-else-if="!loading" class="empty-hint">暂无项目数据</p>
      </div>
    </section>

    <!-- ============ 传承人：名录 ============ -->
    <section class="people" aria-labelledby="people-title" v-if="inheritors.length">
      <div class="wrap">
        <div class="sec-head" v-reveal>
          <SealMark char="人" :size="26" tone="pine" />
          <h2 id="people-title" class="sec-head__title">传承人名录</h2>
          <span class="sec-head__sub">技艺的持有人</span>
          <router-link to="/inheritors" class="sec-head__link">全部传承人</router-link>
        </div>

        <div class="people__cards">
          <router-link
            v-for="(h, i) in inheritors.slice(0, 3)"
            :key="h.id"
            :to="`/inheritors/${h.id}`"
            class="people__card"
            v-reveal="i * 80"
          >
            <div class="people__thumb">
              <img
                v-if="resolveInheritorVisual(h).url"
                :src="resolveUrl(resolveInheritorVisual(h).url)"
                :alt="h.name"
                :style="{ objectPosition: resolveInheritorVisual(h).position }"
                loading="lazy"
                decoding="async"
              />
              <span v-else class="people__thumb-char">{{ (h.name || '传').charAt(0) }}</span>
              <span class="people__cap">{{ resolveInheritorVisual(h).isPortrait ? '人物肖像' : '技艺实景' }}</span>
            </div>
            <div class="people__card-body">
              <div class="people__card-top">
                <span class="people__name">{{ h.name }}</span>
                <span class="people__level" :class="{ 'is-nat': h.level === 1 }">{{ levelText(h.level) }}</span>
              </div>
              <span class="people__craft">{{ h.projectName || '非遗传承' }}</span>
              <div class="people__card-foot">
                <span class="people__region">{{ h.region || '' }}</span>
                <span v-if="h.craftYears">从业 {{ h.craftYears }} 年</span>
              </div>
            </div>
          </router-link>
        </div>
      </div>
    </section>

    <!-- ============ 文化资讯 ============ -->
    <section class="news" aria-labelledby="news-title">
      <div class="wrap">
        <div class="sec-head" v-reveal>
          <SealMark char="讯" :size="26" />
          <h2 id="news-title" class="sec-head__title">文化资讯</h2>
          <span class="sec-head__sub">保护动态、学术研究与传承故事</span>
          <router-link to="/articles" class="sec-head__link">全部资讯</router-link>
        </div>

        <div class="news__layout" v-if="articles.length">
          <router-link :to="`/articles/${articles[0].id}`" class="news__feature" v-reveal>
            <div class="news__feature-media img-frame reveal-img" v-reveal:img="60">
              <img :src="resolveUrl(resolveArticleCover(articles[0]))" :alt="articles[0].title" loading="lazy" decoding="async" />
            </div>
            <div class="news__feature-body">
              <div class="news__meta">
                <span>{{ formatDate(articles[0].publishTime).slice(0, 10) }}</span>
                <span>{{ articles[0].categoryName }}</span>
              </div>
              <h3 class="news__feature-title">{{ articles[0].title }}</h3>
              <p class="news__feature-summary">{{ articles[0].summary }}</p>
            </div>
          </router-link>

          <div class="news__list">
            <router-link
              v-for="(a, i) in articles.slice(1, 4)"
              :key="a.id"
              :to="`/articles/${a.id}`"
              class="news__item"
              v-reveal="i * 70"
            >
              <div class="news__date">
                <span class="news__day">{{ dayOf(a.publishTime) }}</span>
                <span class="news__month">{{ monthOf(a.publishTime) }}月</span>
              </div>
              <div class="news__item-body">
                <h4 class="news__item-title">{{ a.title }}</h4>
                <p class="news__item-summary">{{ a.summary }}</p>
              </div>
            </router-link>
          </div>
        </div>
        <p v-else-if="!loading" class="empty-hint">暂无资讯</p>
      </div>
    </section>

    <!-- ============ 近期活动：时间轴 ============ -->
    <section class="events" aria-labelledby="events-title">
      <div class="wrap">
        <div class="sec-head" v-reveal>
          <SealMark char="会" :size="26" tone="pine" />
          <h2 id="events-title" class="sec-head__title">近期活动</h2>
          <span class="sec-head__sub">展演、课堂、讲座与展览</span>
          <router-link to="/activities" class="sec-head__link">全部活动</router-link>
        </div>

        <ol class="events__list" v-if="activities.length">
          <li v-for="(act, i) in activities.slice(0, 4)" :key="act.id" v-reveal="i * 70">
            <router-link :to="`/activities/${act.id}`" class="events__row">
              <div class="events__date">
                <span class="events__month">{{ monthOf(act.startTime) }}月</span>
                <span class="events__day">{{ dayOf(act.startTime) }}</span>
              </div>
              <div class="events__body">
                <h4 class="events__title">{{ act.title }}</h4>
                <div class="events__meta">
                  <span>{{ typeText(act.activityType) }}</span>
                  <span>{{ act.address || '线上' }}</span>
                  <span v-if="act.projectName">{{ act.projectName }}</span>
                </div>
              </div>
              <div class="events__side">
                <span class="events__status" :class="{ 'is-open': act.status === 1 }">
                  {{ activityStatusText(act.status, '') }}
                </span>
                <span class="events__quota">{{ act.signed || 0 }}/{{ act.quota || '不限' }}</span>
              </div>
            </router-link>
          </li>
        </ol>
        <p v-else-if="!loading" class="empty-hint">暂无活动</p>
      </div>
    </section>

    <!-- ============ AI 问答 ============ -->
    <section class="ai" aria-labelledby="ai-title">
      <div class="wrap">
        <div class="ai__panel" v-reveal.scale>
          <div class="ai__shan" aria-hidden="true"><PatternBand variant="shan" /></div>
          <div class="ai__yun" aria-hidden="true"><PatternBand variant="yun" /></div>
          <div class="ai__brush vert" aria-hidden="true">问</div>
          <div class="ai__body">
            <h2 id="ai-title" class="ai__title">有想了解的非遗？直接问。</h2>
            <p class="ai__desc">基于平台知识库的智能问答，可以回答项目渊源、技艺特点、传承人故事，也能告诉你怎么报名活动。</p>
            <form class="ai__form" @submit.prevent="askAi">
              <input
                v-model="aiQuestion"
                type="text"
                class="ai__input"
                placeholder="例如：白族扎染的纹样有什么讲究？"
                aria-label="向 AI 提问"
              />
              <button type="submit" class="ai__submit">提问</button>
            </form>
            <div class="ai__chips">
              <button v-for="s in ['这个平台有什么功能', '介绍白族扎染', '如何报名活动']" :key="s" type="button" @click="aiQuestion = s; askAi()">{{ s }}</button>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
/* ================= 首屏 ================= */
.hero {
  position: relative;
  min-height: min(94vh, 900px);
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  margin-top: calc(var(--header-h) * -1);
  color: var(--paper-50);
  overflow: hidden;
  isolation: isolate;
}
.hero__media { position: absolute; inset: 0; z-index: -2; }
.hero__media img {
  width: 100%; height: 100%;
  object-fit: cover;
  object-position: 50% 62%;
  transform-origin: center center;
}
.hero__veil {
  position: absolute; inset: 0; z-index: -1;
  background:
    linear-gradient(100deg, rgba(15, 22, 20, .82) 0%, rgba(15, 22, 20, .5) 42%, rgba(15, 22, 20, .12) 72%, rgba(15, 22, 20, .35) 100%),
    linear-gradient(to top, rgba(15, 22, 20, .92) 0%, rgba(15, 22, 20, .25) 32%, transparent 60%),
    linear-gradient(to left, rgba(15, 22, 20, .55) 0%, rgba(15, 22, 20, .18) 22%, transparent 42%);
}

.hero__inner {
  position: relative;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: clamp(24px, 5vw, 72px);
  padding-top: calc(var(--header-h) + clamp(40px, 8vh, 96px));
  padding-bottom: clamp(32px, 6vh, 72px);
}
.hero__copy { max-width: 34em; padding-bottom: 6px; }
.hero__lead {
  font-family: var(--font-serif);
  font-size: clamp(21px, 2.3vw, 30px);
  line-height: 1.7;
  letter-spacing: .06em;
  color: var(--paper-50);
}
.hero__sub {
  margin-top: 18px;
  font-size: var(--fs-sm);
  line-height: 1.9;
  letter-spacing: .06em;
  color: rgba(245, 237, 221, .7);
  max-width: 30em;
}
.hero__actions { display: flex; align-items: center; gap: 26px; margin-top: 34px; flex-wrap: wrap; }
.hero__search {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 28px;
  max-width: 400px;
  border-bottom: 1px solid rgba(245, 237, 221, .42);
  transition: border-color .3s var(--ease-out);
}
.hero__search:focus-within { border-bottom-color: var(--gold-light); }
.hero__search-input {
  flex: 1;
  min-width: 0;
  background: none;
  border: 0;
  color: var(--paper-50);
  font-size: var(--fs-sm);
  letter-spacing: .06em;
  padding: 8px 0;
}
.hero__search-input::placeholder { color: rgba(245, 237, 221, .55); }
.hero__search-input:focus { outline: none; }
.hero__search-input::-webkit-search-cancel-button { filter: invert(1); }
.hero__search-btn {
  background: none;
  border: 0;
  color: var(--gold-light);
  font-size: var(--fs-xs);
  letter-spacing: .24em;
  cursor: pointer;
  padding: 0 2px 0 0;
  transition: color .25s;
}
.hero__search-btn:hover { color: var(--paper-50); }

.link-line--light { color: rgba(245, 237, 221, .82); }
.link-line--light:hover { color: var(--paper-50); }
.link-line--light::after { background: var(--gold-light); }

.hero__title-wrap {
  position: relative;
  isolation: isolate;
  display: flex;
  align-items: flex-start;
  gap: clamp(22px, 2.6vw, 42px);
  flex-shrink: 0;
  padding-top: 8px;
  padding-right: clamp(0px, 1.6vw, 26px);
}
.hero__title-wrap::before {
  content: '';
  position: absolute;
  inset: -6% -22% -10% -18%;
  z-index: -1;
  pointer-events: none;
  background: radial-gradient(ellipse at 54% 44%, rgba(8, 13, 11, .8), rgba(8, 13, 11, .46) 58%, transparent 82%);
}
.hero__title {
  writing-mode: vertical-rl;
  font-family: var(--font-brush);
  font-size: var(--fs-hero);
  line-height: 1.06;
  letter-spacing: .06em;
  color: var(--paper-50);
  text-shadow: 0 2px 30px rgba(0, 0, 0, .35);
  display: block;
}
.hero__sub-title {
  font-family: var(--font-serif);
  font-size: clamp(13px, 1.15vw, 15px);
  font-weight: 500;
  letter-spacing: .26em;
  color: rgba(252, 248, 240, .96);
  margin-top: 6px;
  text-shadow: 0 0 18px rgba(0, 0, 0, .85), 0 1px 3px rgba(0, 0, 0, .7);
}
.hero__seal { margin-top: 4px; opacity: 0; transition: opacity .6s ease 1.6s; }
.hero__seal.is-in { opacity: 1; animation: seal-stamp .7s var(--ease-out) 1.55s both; }

.hero__foot {
  position: relative;
  display: flex;
  align-items: center;
  gap: 20px;
  padding-top: 16px;
  padding-bottom: 18px;
  border-top: 1px solid rgba(245, 237, 221, .18);
  font-size: var(--fs-xs);
}
.hero__banners { display: flex; align-items: center; gap: 18px; flex-wrap: wrap; }
.hero__banners-label {
  font-family: var(--font-serif);
  letter-spacing: .28em;
  color: var(--gold-light);
  font-size: var(--fs-2xs);
}
.hero__banner {
  background: none;
  border: 0;
  padding: 0;
  color: rgba(245, 237, 221, .55);
  font-size: var(--fs-xs);
  letter-spacing: .08em;
  cursor: pointer;
  transition: color .3s;
}
.hero__banner:hover { color: var(--paper-50); }
.hero__banner.is-on { color: var(--paper-50); }
.hero__banner.is-on::before {
  content: '';
  display: inline-block;
  width: 14px; height: 1px;
  background: var(--gold-light);
  vertical-align: middle;
  margin-right: 8px;
}
.hero__scroll {
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: rgba(245, 237, 221, .45);
  letter-spacing: .2em;
  font-size: var(--fs-2xs);
  white-space: nowrap;
}
.hero__scroll i {
  display: block;
  width: 1px; height: 26px;
  background: rgba(245, 237, 221, .35);
  position: relative;
  overflow: hidden;
}
.hero__scroll i::after {
  content: '';
  position: absolute;
  top: -100%; left: 0;
  width: 100%; height: 100%;
  background: var(--gold-light);
  animation: scroll-hint 2.4s var(--ease-in-out) infinite;
}
@keyframes scroll-hint {
  0% { transform: translateY(0); }
  60%, 100% { transform: translateY(100%); }
}

/* ================= 门类 ================= */
.cats { padding-block: clamp(48px, 6vw, 84px) 0; }
.cats__strip {
  display: grid;
  grid-template-columns: repeat(10, 1fr);
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
}
.cats__item {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  padding: 26px 6px 22px;
  border-left: 1px solid var(--line);
  min-height: 196px;
  transition: background-color .45s var(--ease-out);
  position: relative;
}
.cats__item:first-child { border-left: 0; }
.cats__item::before {
  content: '';
  position: absolute;
  left: 0; right: 0; top: 0;
  height: 2px;
  background: var(--cinnabar);
  transform: scaleX(0);
  transform-origin: center;
  transition: transform .45s var(--ease-out);
}
.cats__item:hover { background: rgba(168, 133, 63, .07); }
.cats__item:hover::before { transform: scaleX(1); }
.cats__char {
  font-family: var(--font-brush);
  font-size: 38px;
  line-height: 1;
  color: var(--ink-700);
  transition: color .4s var(--ease-out), transform .5s var(--ease-out);
}
.cats__item:hover .cats__char { color: var(--cinnabar); transform: translateY(-3px); }
.cats__name {
  font-family: var(--font-serif);
  font-size: 12px;
  letter-spacing: .16em;
  color: var(--ink-500);
  line-height: 1.7;
}

/* ================= 精选 ================= */
.feat { padding-block: clamp(56px, 8vw, 110px); }
.lead {
  display: grid;
  grid-template-columns: 1.15fr .85fr;
  gap: clamp(24px, 4vw, 64px);
  align-items: stretch;
}
.lead__media { aspect-ratio: 16 / 10; }
.lead__body { display: flex; flex-direction: column; justify-content: center; padding: 8px 0; }
.lead__meta { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.lead__code { font-family: var(--font-mono); font-size: var(--fs-2xs); color: var(--ink-300); letter-spacing: .06em; }
.lead__cat { font-size: var(--fs-xs); color: var(--ink-400); letter-spacing: .08em; }
.lead__title {
  font-size: clamp(26px, 3.2vw, 40px);
  letter-spacing: .1em;
  margin: 18px 0 16px;
  line-height: 1.3;
}
.lead__summary { color: var(--ink-500); font-size: var(--fs-base); line-height: 1.95; max-width: 32em; }
.lead__foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px;
  margin-top: 26px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
  font-size: var(--fs-xs);
  color: var(--ink-400);
  letter-spacing: .06em;
}
.lead__more { color: var(--cinnabar); letter-spacing: .14em; margin-left: auto; }

.feat__grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: clamp(18px, 2.6vw, 36px);
  margin-top: clamp(32px, 4vw, 56px);
}
.feat__card { display: block; }
.feat__media { aspect-ratio: 4 / 3; }
.feat__body { padding-top: 16px; border-top: 1px solid var(--line); margin-top: 16px; }
.feat__meta { display: flex; align-items: center; gap: 10px; font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .06em; }
.feat__title {
  font-size: var(--fs-lg);
  letter-spacing: .08em;
  margin: 10px 0 6px;
  transition: color .3s;
}
.feat__card:hover .feat__title { color: var(--cinnabar); }
.feat__region { font-size: var(--fs-xs); color: var(--ink-400); letter-spacing: .06em; }

/* ================= 传承人 ================= */
.people { padding-block: clamp(40px, 5vw, 68px); background: rgba(236, 223, 199, .28); }
.people__cards { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: clamp(18px, 2.4vw, 28px); }
.people__card { display: flex; flex-direction: column; background: var(--paper-50); border: 1px solid var(--line); transition: border-color .35s var(--ease-out); }
.people__card:hover { border-color: var(--gold); }
.people__thumb { position: relative; aspect-ratio: 16 / 10; overflow: hidden; background: var(--pine-deep); display: grid; place-items: center; }
.people__thumb img { width: 100%; height: 100%; object-fit: cover; transition: transform .8s var(--ease-out); }
.people__card:hover .people__thumb img { transform: scale(1.04); }
.people__thumb-char { font-family: var(--font-serif); font-size: 36px; color: var(--paper-50); }
.people__cap { position: absolute; left: 10px; bottom: 8px; padding: 2px 8px; background: rgba(19, 36, 31, .76); color: rgba(252, 248, 240, .88); font-size: 10.5px; letter-spacing: .08em; }
.people__card-body { padding: 18px 20px 20px; display: flex; flex-direction: column; gap: 6px; flex: 1; }
.people__card-top { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.people__name { font-family: var(--font-serif); font-size: clamp(22px, 2.2vw, 28px); letter-spacing: .12em; color: var(--ink-900); transition: color .25s; }
.people__card:hover .people__name { color: var(--cinnabar); }
.people__level { font-size: var(--fs-2xs); letter-spacing: .12em; color: var(--ink-400); border: 1px solid var(--line); padding: 1px 6px; }
.people__level.is-nat { color: var(--cinnabar); border-color: rgba(165, 43, 38, .4); }
.people__craft { font-size: var(--fs-base); color: var(--ink-500); letter-spacing: .04em; }
.people__card-foot { margin-top: auto; padding-top: 12px; border-top: 1px solid var(--line-soft); display: flex; justify-content: space-between; gap: 10px; font-size: var(--fs-2xs); color: var(--ink-400); }
.people__region { letter-spacing: .06em; }
@media (max-width: 900px) { .people__cards { grid-template-columns: 1fr; } }

/* ================= 资讯 ================= */
.news { padding-block: clamp(48px, 6.5vw, 92px); }
.news__layout { display: block; }
.news__feature {
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  gap: clamp(24px, 3.4vw, 52px);
  align-items: center;
}
.news__feature-media { aspect-ratio: 16 / 10; }
.news__feature-body { padding-top: 0; }
.news__meta { display: flex; gap: 14px; font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .1em; }
.news__feature-title { font-size: clamp(20px, 2vw, 26px); letter-spacing: .08em; margin: 12px 0 10px; line-height: 1.5; }
.news__feature-summary {
  font-size: var(--fs-sm); color: var(--ink-500); line-height: 1.85;
  display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden;
}
.news__list {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  margin-top: clamp(22px, 3vw, 36px);
  border-top: 1px solid var(--line);
}
.news__item { display: flex; gap: 18px; padding: 20px 28px 22px 0; border-right: 1px solid var(--line); }
.news__item:last-child { border-right: 0; padding-right: 0; }
.news__date { display: flex; flex-direction: column; align-items: center; min-width: 42px; }
.news__day { font-family: var(--font-serif); font-size: 26px; line-height: 1; color: var(--cinnabar); }
.news__month { font-size: var(--fs-2xs); color: var(--ink-300); letter-spacing: .1em; margin-top: 4px; }
.news__item-title { font-size: var(--fs-md); letter-spacing: .05em; line-height: 1.55; transition: color .3s; }
.news__item:hover .news__item-title { color: var(--cinnabar); }
.news__item-summary {
  font-size: var(--fs-xs); color: var(--ink-400); margin-top: 6px; line-height: 1.7;
  display: -webkit-box; -webkit-line-clamp: 1; -webkit-box-orient: vertical; overflow: hidden;
}

/* ================= 活动 ================= */
.events { padding-block: clamp(40px, 5vw, 80px); background: rgba(236, 223, 199, .28); }
.events__list { position: relative; }
.events__list::before {
  content: '';
  position: absolute;
  left: 5px; top: 16px; bottom: 16px;
  width: 1px;
  background: var(--line-gold);
}
.events__row {
  position: relative;
  display: grid;
  grid-template-columns: 84px 1fr auto;
  gap: clamp(16px, 3vw, 40px);
  align-items: center;
  padding: 18px 0;
}
.events__date {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  position: relative;
  z-index: 1;
  padding-left: 30px;
}
.events__month { font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .08em; }
.events__day { font-family: var(--font-serif); font-size: 28px; line-height: 1.05; color: var(--ink-900); }
.events__row::before {
  content: '';
  position: absolute;
  left: 1px; top: 50%;
  width: 9px; height: 9px;
  margin-top: -4.5px;
  background: var(--pine);
  border: 1px solid var(--gold);
  transform: rotate(45deg);
  z-index: 2;
  transition: background .3s, border-color .3s;
}
.events__row:hover::before { background: var(--cinnabar); border-color: var(--cinnabar); }
.events__title { font-size: var(--fs-lg); letter-spacing: .06em; transition: color .3s; }
.events__row:hover .events__title { color: var(--cinnabar); }
.events__meta { display: flex; gap: 16px; flex-wrap: wrap; font-size: var(--fs-xs); color: var(--ink-400); margin-top: 6px; letter-spacing: .04em; }
.events__side { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; }
.events__status { font-size: var(--fs-xs); letter-spacing: .1em; color: var(--ink-400); }
.events__status.is-open { color: var(--cinnabar); }
.events__quota { font-family: var(--font-mono); font-size: var(--fs-2xs); color: var(--ink-300); }

/* ================= AI ================= */
.ai { padding-block: clamp(56px, 8vw, 110px); }
.ai__panel {
  position: relative;
  display: flex;
  gap: clamp(20px, 3vw, 40px);
  padding: clamp(28px, 4vw, 56px);
  background: var(--pine-deep);
  color: var(--paper-50);
  overflow: hidden;
}
.ai__shan {
  position: absolute;
  right: 4%;
  bottom: 0;
  width: 46%;
  opacity: .1;
  pointer-events: none;
  z-index: 0;
}
.ai__yun {
  position: absolute;
  right: -14px;
  top: -12px;
  width: 168px;
  opacity: .13;
  pointer-events: none;
  z-index: 0;
}
.ai__brush, .ai__body { position: relative; z-index: 1; }
.ai__panel::before {
  content: '';
  position: absolute;
  inset: 12px;
  border: 1px solid rgba(205, 178, 122, .3);
  pointer-events: none;
}
.ai__brush {
  font-family: var(--font-brush);
  font-size: clamp(56px, 7vw, 96px);
  line-height: 1;
  color: rgba(205, 178, 122, .45);
  flex-shrink: 0;
}
.ai__title { font-size: clamp(22px, 2.6vw, 32px); letter-spacing: .1em; color: var(--paper-50); }
.ai__desc { margin-top: 12px; font-size: var(--fs-sm); color: rgba(245, 237, 221, .6); max-width: 46em; line-height: 1.9; }
.ai__form { display: flex; gap: 0; margin-top: 26px; max-width: 560px; border-bottom: 1px solid rgba(205, 178, 122, .5); }
.ai__input {
  flex: 1;
  background: none;
  border: 0;
  color: var(--paper-50);
  font-size: var(--fs-base);
  padding: 12px 2px;
  letter-spacing: .04em;
}
.ai__input::placeholder { color: rgba(245, 237, 221, .5); }
.ai__input:focus { outline: none; }
.ai__submit {
  background: none;
  border: 0;
  color: var(--gold-light);
  font-size: var(--fs-sm);
  letter-spacing: .3em;
  cursor: pointer;
  padding: 0 4px;
  transition: color .3s, letter-spacing .4s var(--ease-out);
}
.ai__submit:hover { color: var(--paper-50); letter-spacing: .36em; }
.ai__chips { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 22px; }
.ai__chips button {
  background: none;
  border: 1px solid rgba(245, 237, 221, .22);
  color: rgba(245, 237, 221, .65);
  font-size: var(--fs-xs);
  letter-spacing: .06em;
  padding: 6px 14px;
  cursor: pointer;
  transition: all .3s var(--ease-out);
}
.ai__chips button:hover { border-color: var(--gold-light); color: var(--paper-50); }

/* ================= 响应式 ================= */
@media (max-width: 1080px) {
  .hero__title-wrap { gap: 10px; }
  .hero__title { font-size: clamp(44px, 7.5vw, 64px); height: auto; }
  .lead { grid-template-columns: 1fr; }
  .lead__media { aspect-ratio: 16 / 9; }
  .feat__grid { grid-template-columns: repeat(3, 1fr); }
  .cats__strip { display: flex; overflow-x: auto; scroll-snap-type: x mandatory; }
  .cats__item { min-width: 104px; scroll-snap-align: start; }
}
@media (max-width: 860px) {
  .hero { min-height: 88vh; }
  .hero__veil {
    background:
      linear-gradient(to top, rgba(15, 22, 20, .94) 0%, rgba(15, 22, 20, .55) 42%, rgba(15, 22, 20, .38) 100%),
      linear-gradient(to right, rgba(15, 22, 20, .35), rgba(15, 22, 20, .15));
  }
  .hero__inner { flex-direction: column; align-items: flex-start; justify-content: flex-end; gap: 26px; }
  .hero__title-wrap { order: -1; align-self: flex-end; flex-direction: column; align-items: flex-end; gap: 8px; }
  .hero__title { writing-mode: horizontal-tb; font-size: clamp(36px, 11.6vw, 56px); letter-spacing: .04em; }
  .hero__sub-title { writing-mode: horizontal-tb; letter-spacing: .34em; font-size: 12px; margin-top: 0; }
  .hero__seal { display: none; }
  .news__feature { grid-template-columns: 1fr; }
  .news__list { grid-template-columns: 1fr; }
  .news__item { border-right: 0; padding-right: 0; }
  .feat__grid { grid-template-columns: 1fr; gap: 28px; }
  .people__grid { grid-template-columns: 1fr; }
}
@media (max-width: 640px) {
  .hero__lead { font-size: 20px; }
  .hero__sub { font-size: var(--fs-xs); }
  .hero__banners { gap: 12px; }
  .hero__banners-label { display: none; }
  .hero__scroll { display: none; }
  .people__row { grid-template-columns: auto auto 1fr; }
  .people__region, .people__meta { display: none; }
  .events__row { grid-template-columns: 64px 1fr; }
  .events__side { grid-column: 2; flex-direction: row; align-items: center; gap: 12px; }
  .events__list::before { left: 31px; }
  .events__row::before { left: 27px; }
  .ai__brush { display: none; }
  .ai__panel { padding: 26px 20px; }
  .ai__shan {
  position: absolute;
  right: 4%;
  bottom: 0;
  width: 46%;
  opacity: .1;
  pointer-events: none;
  z-index: 0;
}
.ai__yun {
  position: absolute;
  right: -14px;
  top: -12px;
  width: 168px;
  opacity: .13;
  pointer-events: none;
  z-index: 0;
}
.ai__brush, .ai__body { position: relative; z-index: 1; }
.ai__panel::before { inset: 8px; }
}
</style>

















