<script setup>
import { ref, computed, nextTick, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { chat, getChatHistory, postFeedback, getAiStatus } from '@/api/ai'
import { getProjectList } from '@/api/project'
import { getInheritorList } from '@/api/inheritor'
import { getActivityList } from '@/api/activity'
import { getArticleList } from '@/api/article'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import { resolveUrl } from '@/utils/format'
import { resolveProjectCover, resolveArticleCover } from '@/utils/realImages'
import { shouldUsePlaceholder } from '@/utils/placeholder'
import SealMark from '@/components/front/SealMark.vue'

const route = useRoute()
const userStore = useUserStore()
const question = ref('')
const loading = ref(false)
const messages = ref([])
const threadEl = ref(null)
const inputEl = ref(null)
const sessionId = ref(null)
const status = ref({ modelEnabled: false, offlineHint: '' })
const statusError = ref(false)
const lastQuestion = ref('')

// 问询示例：问题 -> 会用到的馆藏档案（示例与馆藏一一对应，不伪造答案）
const samples = [
  { q: '介绍白族扎染', uses: '白族扎染技艺 · 项目档案', pid: 23 },
  { q: '玉溪青花瓷烧制技艺', uses: '玉溪青花瓷 · 项目档案', pid: 1 },
  { q: '通海高台是什么', uses: '抬阁（通海高台）· 项目档案', pid: 4 },
  { q: '这个平台有什么功能', uses: '平台功能说明资料', pid: null }
]
const suggestions = samples.map((s) => s.q)

function sampleThumb(s) {
  if (!s.pid) return ''
  const c = resolveProjectCover({ id: s.pid })
  return c && !shouldUsePlaceholder(c) ? c : ''
}

const indexCounts = ref({ projects: null, inheritors: null, activities: null, articles: null })
async function loadIndexCounts() {
  const safe = async (fn) => {
    try {
      const r = await fn({ page: 1, size: 1 })
      const d = r.data || {}
      return d.total || (Array.isArray(d) ? d.length : 0)
    } catch (e) { return null }
  }
  const [p, i, a, ar] = await Promise.all([
    safe(getProjectList), safe(getInheritorList), safe(getActivityList), safe(getArticleList)
  ])
  indexCounts.value = { projects: p, inheritors: i, activities: a, articles: ar }
}

const indexItems = computed(() => [
  { label: '非遗项目', to: '/projects', value: indexCounts.value.projects },
  { label: '传承人', to: '/inheritors', value: indexCounts.value.inheritors },
  { label: '传承活动', to: '/activities', value: indexCounts.value.activities },
  { label: '文化资讯', to: '/articles', value: indexCounts.value.articles }
])

const statusText = computed(() => {
  if (statusError.value) return '服务状态暂不可用'
  return status.value.modelEnabled ? '模型在线' : '知识库离线模式'
})
const statusClass = computed(() => {
  if (statusError.value) return 'is-unknown'
  return status.value.modelEnabled ? 'is-online' : 'is-offline'
})
const statusHint = computed(() => {
  if (statusError.value) return '暂时无法获取服务状态，请稍后再试。'
  return status.value.offlineHint || (status.value.modelEnabled ? '回答由模型与平台知识库共同生成。' : '回答基于平台已审核资料整理。')
})

function scrollBottom() {
  nextTick(() => {
    const thread = threadEl.value
    if (!thread) return
    const last = thread.lastElementChild
    if (last) last.scrollIntoView({ block: 'end' })
  })
}

function resizeInput() {
  const el = inputEl.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 120) + 'px'
}
watch(question, () => nextTick(resizeInput))

function friendlyError(e) {
  if (e && e.code === 'ECONNABORTED') return '请求超时，请检查网络后重试。'
  if (e && e.response && e.response.status === 429) return '提问过于频繁，请稍后再试。'
  if (e && e.response && e.response.status === 403) return '当前没有提问权限，请登录后再试。'
  if (e && e.message && (e.message.includes('频繁') || e.message.includes('限流'))) return e.message
  return '问答服务暂时不可用，请稍后再试。'
}

function parseAnswer(text) {
  const raw = String(text || '').trim()
  if (!raw) return []
  const blocks = []
  for (const para of raw.split(/\n{2,}/)) {
    const p = para.trim()
    if (!p) continue
    const lines = p.split('\n')
    const head = lines[0].match(/^\[(\d+)\]\s*(.+)$/)
    if (head) {
      blocks.push({ type: 'heading', num: head[1], title: head[2], body: lines.slice(1).join('\n').trim() })
      continue
    }
    if (/^（[\s\S]*）$/.test(p) && p.length < 180) {
      blocks.push({ type: 'note', text: p })
      continue
    }
    const listLines = lines.filter((l) => /^\s*([-•]|\d+[.、])\s+/.test(l))
    if (listLines.length && listLines.length === lines.length) {
      blocks.push({ type: 'list', items: lines.map((l) => l.replace(/^\s*([-•]|\d+[.、])\s+/, '')) })
      continue
    }
    blocks.push({ type: 'paragraph', text: p.replace(/\n/g, ' ') })
  }
  return blocks
}

function refLink(r) {
  if (!r || !r.sourceId) return ''
  if (r.sourceType === 1) return `/projects/${r.sourceId}`
  if (r.sourceType === 2) return `/inheritors/${r.sourceId}`
  if (r.sourceType === 3) return `/articles/${r.sourceId}`
  return ''
}
function refTypeLabel(r) {
  return { 1: '非遗项目', 2: '传承人', 3: '文化资讯', 4: '政策 / 术语', 5: '平台说明' }[r && r.sourceType] || '参考资料'
}
function refThumb(r) {
  if (!r || !r.sourceId) return ''
  if (r.sourceType === 1) {
    const c = resolveProjectCover({ id: r.sourceId })
    return c && !shouldUsePlaceholder(c) ? c : ''
  }
  if (r.sourceType === 3) {
    const c = resolveArticleCover({ id: r.sourceId })
    return c && !shouldUsePlaceholder(c) ? c : ''
  }
  return ''
}

async function send() {
  const q = question.value.trim()
  if (!q || loading.value) return
  lastQuestion.value = q
  messages.value.push({ role: 'user', content: q })
  question.value = ''
  loading.value = true
  scrollBottom()
  try {
    const res = await chat({ question: q, sessionId: sessionId.value })
    const d = res.data || {}
    sessionId.value = d.sessionId
    messages.value.push({
      role: 'assistant',
      content: d.answer || '抱歉，暂时无法回答该问题。',
      refs: d.refs || [],
      chatId: d.chatId,
      mode: d.sourceMode,
      domain: d.domain
    })
  } catch (e) {
    messages.value.push({ role: 'assistant', content: friendlyError(e), isError: true })
  } finally {
    loading.value = false
    scrollBottom()
  }
}

function sendSuggestion(s) {
  question.value = s
  send()
}
function retryLast() {
  if (!lastQuestion.value || loading.value) return
  question.value = lastQuestion.value
  send()
}
function startNewThread() {
  sessionId.value = null
  messages.value = []
  lastQuestion.value = ''
  nextTick(() => { if (inputEl.value) inputEl.value.focus() })
}

function tagOf(m) {
  if (!m || m.mode === 'NONE') return { text: '', type: '' }
  if (m.mode === 'MODEL_GENERAL') {
    return m.domain === 'CHAT' ? { text: '助手对话', type: 'general' } : { text: '模型通识回答 · 非知识库检索结果', type: 'general' }
  }
  return m.domain === 'PLATFORM' ? { text: '平台功能资料支持', type: 'platform' } : { text: '知识库资料支持', type: 'kb' }
}

async function sendFeedback(chatId, useful) {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录后再提交反馈')
    return
  }
  try {
    await postFeedback(chatId, { useful })
    ElMessage.success('感谢反馈')
  } catch (e) {
    ElMessage.error('反馈提交失败')
  }
}

function parseRefs(json) {
  if (!json) return []
  try {
    const parsed = JSON.parse(json)
    return Array.isArray(parsed) ? parsed : []
  } catch (e) {
    return []
  }
}

async function loadUserHistory() {
  if (!userStore.isLoggedIn) return
  try {
    const res = await getChatHistory({ page: 1, size: 10 })
    const records = (res.data && (res.data.records || res.data)) || []
    if (records.length) {
      sessionId.value = records[0].sessionId || null
      const ordered = [...records].reverse()
      messages.value = ordered.flatMap((r) => [
        { role: 'user', content: r.question },
        {
          role: 'assistant',
          content: r.answer,
          refs: parseRefs(r.refs),
          chatId: r.id,
          mode: r.sourceMode,
          domain: r.answerDomain
        }
      ])
    }
  } catch (e) {
    // 历史加载失败不阻断新对话
  }
}

watch(() => userStore.isLoggedIn, async (loggedIn) => {
  sessionId.value = null
  messages.value = []
  lastQuestion.value = ''
  if (loggedIn) {
    await loadUserHistory()
    scrollBottom()
  }
})

onMounted(async () => {
  loadIndexCounts()
  try {
    const s = await getAiStatus()
    status.value = s.data || {}
    statusError.value = false
  } catch (e) {
    statusError.value = true
  }
  await loadUserHistory()
  const preset = String(route.query.q || '').trim()
  if (preset) {
    question.value = preset
    send()
  } else {
    scrollBottom()
  }
  nextTick(resizeInput)
})
</script>

<template>
  <div class="ai">
    <div class="wrap">
      <!-- ===== 问询处抬头：紧凑题头 + 服务状态（取消报头双线与回纹带） ===== -->
      <header class="ai__head">
        <div>
          <nav class="ai__crumb" aria-label="位置">
            <router-link to="/">首页</router-link><span>/</span><span>AI 问答</span>
          </nav>
          <div class="ai__title-row">
            <h1 class="ai__title">非遗问询处</h1>
            <SealMark char="问" :size="30" aria-hidden="true" />
          </div>
          <p class="ai__sub">以已审核的非遗资料为据，回答项目、传承人与平台使用问题，并尽量标明资料来源。</p>
        </div>
        <div class="ai__status" :class="statusClass">
          <span class="ai__status-dot" aria-hidden="true"></span>
          <span>{{ statusText }}</span>
        </div>
      </header>

      <div class="ai__layout">
        <!-- ===== 左栏：馆藏索引台（把“知识来源”前置到提问之前） ===== -->
        <aside class="ai__rail">
          <div class="ai__rail-head">
            <span>馆藏索引</span>
            <em>回答依据来自以下已审核馆藏</em>
          </div>
          <nav class="ai__index">
            <router-link v-for="it in indexItems" :key="it.to" :to="it.to" class="ai__index-item">
              <span>{{ it.label }}</span>
              <strong>{{ it.value === null ? '—' : it.value }}</strong>
            </router-link>
          </nav>

          <div class="ai__rail-block">
            <h3>可以这样问</h3>
            <button v-for="s in suggestions" :key="s" type="button" class="ai__chip" @click="sendSuggestion(s)">{{ s }}</button>
          </div>

          <div class="ai__rail-block">
            <h3>讲解说明</h3>
            <p>{{ statusHint }}</p>
            <p v-if="!userStore.isLoggedIn">当前为游客模式，可直接体验问答；登录后可保存对话历史并提交反馈。</p>
            <p v-else>当前登录：{{ userStore.nickname }}</p>
          </div>
        </aside>

        <!-- ===== 主区 ===== -->
        <main class="ai__main">
          <!-- 空态：三个问询示例 + 对应馆藏图，替代通用“大标题 + 输入框” -->
          <section class="ai__welcome" v-if="!messages.length">
            <p class="ai__welcome-kicker">问询处</p>
            <h2 class="ai__welcome-title">关于非遗，你想知道什么？</h2>
            <p class="ai__welcome-desc">可以问一项技艺、一位传承人，也可以问本平台怎么用。下面是几个常见问法，每个问题都标注了会用到的馆藏档案。</p>

            <div class="ai__samples">
              <button v-for="s in samples" :key="s.q" type="button" class="sample" @click="sendSuggestion(s.q)">
                <div class="sample__thumb">
                  <img v-if="sampleThumb(s)" :src="resolveUrl(sampleThumb(s))" :alt="s.uses" loading="lazy" />
                  <span v-else class="sample__thumb-char">馆</span>
                </div>
                <div class="sample__body">
                  <strong class="sample__q">{{ s.q }}</strong>
                  <span class="sample__uses">会用到：{{ s.uses }}</span>
                </div>
              </button>
            </div>
          </section>

          <!-- 对话流 -->
          <div class="ai__thread" ref="threadEl">
            <article v-for="(m, idx) in messages" :key="idx" class="entry" :class="`entry--${m.role}`">
              <span class="entry__mark" aria-hidden="true">{{ m.role === 'user' ? '问' : '答' }}</span>

              <div class="entry__content">
                <template v-if="m.role === 'assistant'">
                  <div v-if="m.isError" class="answer answer--error">
                    <p>{{ m.content }}</p>
                    <button type="button" class="link-line" @click="retryLast">重新提问</button>
                  </div>

                  <div v-else class="answer">
                    <span v-if="tagOf(m).text" class="answer__tag" :class="tagOf(m).type">{{ tagOf(m).text }}</span>

                    <template v-for="(block, bi) in parseAnswer(m.content)" :key="bi">
                      <div v-if="block.type === 'heading'" class="answer__head">
                        <span class="answer__num">{{ block.num }}</span>
                        <h4>{{ block.title }}</h4>
                        <p v-if="block.body">{{ block.body }}</p>
                      </div>
                      <p v-else-if="block.type === 'note'" class="answer__note">{{ block.text }}</p>
                      <ul v-else-if="block.type === 'list'" class="answer__list">
                        <li v-for="(item, li) in block.items" :key="li">{{ item }}</li>
                      </ul>
                      <p v-else>{{ block.text }}</p>
                    </template>

                    <!-- 依据卡：带馆藏缩略图 -->
                    <div v-if="m.refs && m.refs.length" class="refs">
                      <div class="refs__head">
                        <span>参考来源</span>
                        <span>{{ m.refs.length }} 条</span>
                      </div>
                      <div class="refs__grid">
                        <component
                          v-for="(r, ri) in m.refs"
                          :key="ri"
                          :is="refLink(r) ? 'router-link' : 'div'"
                          :to="refLink(r) || undefined"
                          class="ref"
                          :class="{ 'ref--static': !refLink(r) }"
                        >
                          <div class="ref__thumb" v-if="refThumb(r)">
                            <img :src="resolveUrl(refThumb(r))" :alt="r.title" loading="lazy" />
                          </div>
                          <div class="ref__body">
                            <span class="ref__type">{{ refTypeLabel(r) }}</span>
                            <span class="ref__title">{{ r.title || r.sourceTitle || '参考资料' }}</span>
                            <span class="ref__snippet" v-if="r.snippet">{{ r.snippet }}</span>
                            <span class="ref__link" v-if="refLink(r)">查看来源</span>
                          </div>
                        </component>
                      </div>
                    </div>

                    <div class="answer__feedback" v-if="m.chatId">
                      <span>这个回答有帮助吗？</span>
                      <button type="button" @click="sendFeedback(m.chatId, true)">有帮助</button>
                      <button type="button" @click="sendFeedback(m.chatId, false)">需改进</button>
                    </div>
                  </div>
                </template>

                <template v-else>
                  <p class="entry__text">{{ m.content }}</p>
                </template>
              </div>
            </article>

            <article v-if="loading" class="entry entry--assistant">
              <span class="entry__mark" aria-hidden="true">答</span>
              <div class="entry__content">
                <div class="answer answer--loading"><span class="dots"><i></i><i></i><i></i></span>正在翻阅馆藏资料…</div>
              </div>
            </article>
          </div>

          <!-- 输入区：纸面色输入条 + 墨色“问”按钮 -->
          <div class="ai__composer-wrap">
            <form class="ai__composer" @submit.prevent="send">
              <textarea
                ref="inputEl"
                v-model="question"
                class="ai__input"
                rows="1"
                placeholder="输入你的问题，Enter 发送，Shift + Enter 换行"
                aria-label="输入问题"
                @keydown.enter.exact.prevent="send"
              ></textarea>
              <button type="submit" class="btn ai__send" :disabled="loading || !question.trim()">
                {{ loading ? '讲解中…' : '问' }}
              </button>
            </form>
            <div class="ai__composer-hint">
              <span>{{ statusHint.replace(/[。.]?$/, "。") }} 涉及预约、报名等事项请以页面实时信息为准。</span>
              <button v-if="messages.length" type="button" class="ai__new" @click="startNewThread">新开一问</button>
            </div>
          </div>
        </main>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ai {
  padding: clamp(22px, 3vw, 40px) 0 clamp(56px, 7vw, 96px);
  min-height: calc(100vh - var(--header-h));
}
.ai__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px 32px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--ink-800);
}
.ai__crumb { display: flex; gap: 8px; font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .1em; margin-bottom: 12px; }
.ai__crumb a:hover { color: var(--cinnabar); }
.ai__title-row { display: flex; align-items: center; gap: 14px; }
.ai__title { font-size: clamp(32px, 4.2vw, 48px); letter-spacing: .18em; line-height: 1.14; }
.ai__sub { margin-top: 10px; max-width: 46em; font-size: var(--fs-sm); color: var(--ink-500); }

.ai__status {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 6px 12px;
  border: 1px solid var(--line);
  font-size: var(--fs-xs);
  color: var(--ink-500);
  background: var(--paper-50);
}
.ai__status-dot { width: 7px; height: 7px; border-radius: 50%; background: var(--ink-300); }
.ai__status.is-online { color: var(--pine); border-color: rgba(30, 58, 51, .35); }
.ai__status.is-online .ai__status-dot { background: var(--pine-light); }
.ai__status.is-offline { color: var(--gold-deep); border-color: var(--line-gold); }
.ai__status.is-offline .ai__status-dot { background: var(--gold); }
.ai__status.is-unknown { color: var(--ink-400); }

.ai__layout {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: clamp(28px, 4vw, 56px);
  align-items: start;
  padding-top: clamp(24px, 3vw, 36px);
  min-height: 520px;
}

/* ---------- 左栏：馆藏索引 ---------- */
.ai__rail {
  position: sticky;
  top: calc(var(--header-h) + 24px);
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.ai__rail-head { padding-bottom: 10px; border-bottom: 1px solid var(--line-gold); }
.ai__rail-head span { display: block; font-family: var(--font-serif); font-size: var(--fs-lg); letter-spacing: .14em; color: var(--ink-900); }
.ai__rail-head em { display: block; margin-top: 4px; font-style: normal; font-size: 11px; color: var(--ink-400); line-height: 1.6; }
.ai__index {
  display: grid;
  grid-template-columns: 1fr 1fr;
  border: 1px solid var(--line);
  background: var(--paper-50);
}
.ai__index-item {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 12px 14px;
  border-right: 1px solid var(--line-soft);
  border-bottom: 1px solid var(--line-soft);
  transition: background .2s;
}
.ai__index-item:nth-child(2n) { border-right: 0; }
.ai__index-item:nth-last-child(-n + 2) { border-bottom: 0; }
.ai__index-item:hover { background: rgba(168, 133, 63, .08); }
.ai__index-item span { font-size: var(--fs-xs); color: var(--ink-500); }
.ai__index-item strong { font-family: var(--font-serif); font-size: 22px; color: var(--ink-900); line-height: 1.1; }

.ai__rail-block h3 { font-size: 11px; letter-spacing: .2em; color: var(--gold-deep); margin-bottom: 10px; font-weight: 500; }
.ai__rail-block p { font-size: var(--fs-xs); line-height: 1.8; color: var(--ink-500); margin-bottom: 8px; }
.ai__chip {
  display: block;
  width: 100%;
  text-align: left;
  border: 0;
  border-bottom: 1px solid var(--line-soft);
  background: none;
  padding: 9px 0;
  font-size: var(--fs-sm);
  color: var(--ink-700);
  cursor: pointer;
  transition: color .2s, padding-left .25s;
}
.ai__chip:hover { color: var(--cinnabar); padding-left: 6px; }

/* ---------- 主区空态 ---------- */
.ai__main { min-width: 0; display: flex; flex-direction: column; min-height: 520px; }
.ai__welcome { padding-top: 6px; }
.ai__welcome-kicker { font-size: 11px; letter-spacing: .24em; color: var(--gold-deep); }
.ai__welcome-title { margin-top: 10px; font-size: clamp(26px, 3vw, 36px); letter-spacing: .06em; }
.ai__welcome-desc { margin-top: 10px; max-width: 44em; font-size: var(--fs-sm); line-height: 1.85; color: var(--ink-500); }

.ai__samples {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  margin-top: 26px;
}
.sample {
  display: grid;
  grid-template-columns: 120px minmax(0, 1fr);
  align-items: stretch;
  text-align: left;
  border: 1px solid var(--line);
  background: var(--paper-50);
  cursor: pointer;
  transition: border-color .25s;
}
.sample:hover { border-color: var(--cinnabar); }
.sample__thumb { aspect-ratio: 16 / 10; overflow: hidden; background: var(--pine-deep); display: grid; place-items: center; }
.sample__thumb img { width: 100%; height: 100%; object-fit: cover; transition: transform .7s var(--ease-out); }
.sample:hover .sample__thumb img { transform: scale(1.04); }
.sample__thumb-char { font-family: var(--font-serif); font-size: 26px; color: var(--gold-light); }
.sample__body { display: flex; flex-direction: column; justify-content: center; gap: 8px; padding: 14px 16px; min-width: 0; }
.sample__q { font-family: var(--font-serif); font-size: var(--fs-base); color: var(--ink-900); line-height: 1.4; }
.sample:hover .sample__q { color: var(--cinnabar); }
.sample__uses { font-size: 11.5px; color: var(--ink-400); line-height: 1.5; }

/* ---------- 对话流 ---------- */
.ai__thread { display: flex; flex-direction: column; gap: 22px; padding-top: 8px; flex: 1; }
.entry { display: grid; grid-template-columns: 36px minmax(0, 1fr); gap: 14px; align-items: start; }
.entry--user { grid-template-columns: minmax(0, 1fr) 36px; }
.entry--user .entry__mark { grid-column: 2; grid-row: 1; }
.entry--user .entry__content { grid-column: 1; grid-row: 1; }
.entry__mark {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  font-family: var(--font-serif);
  font-size: var(--fs-md);
  border: 1px solid var(--line-gold);
  color: var(--cinnabar);
  background: var(--paper-50);
}
.entry--assistant .entry__mark { color: var(--pine); border-color: rgba(30, 58, 51, .35); }
.entry__content { min-width: 0; }
.entry--user .entry__content {
  justify-self: end;
  max-width: 78%;
  padding: 12px 16px;
  background: var(--pine-deep);
  color: var(--paper-50);
  border-radius: 2px;
}
.entry__text { font-size: var(--fs-base); line-height: 1.8; }

.answer { padding: 4px 0 4px 16px; border-left: 2px solid rgba(30, 58, 51, .35); }
.answer > p { font-size: var(--fs-base); line-height: 1.95; color: var(--ink-800); margin-bottom: .8em; }
.answer--error p { color: var(--cinnabar-deep); }
.answer--loading { display: flex; align-items: center; gap: 10px; color: var(--ink-400); font-size: var(--fs-sm); }
.dots { display: inline-flex; gap: 4px; }
.dots i { width: 5px; height: 5px; border-radius: 50%; background: var(--gold); animation: blink 1.2s infinite; }
.dots i:nth-child(2) { animation-delay: .2s; }
.dots i:nth-child(3) { animation-delay: .4s; }
@keyframes blink { 0%, 80%, 100% { opacity: .25; } 40% { opacity: 1; } }

.answer__tag {
  display: inline-block;
  margin-bottom: 10px;
  padding: 2px 8px;
  font-size: 10.5px;
  letter-spacing: .12em;
  border: 1px solid rgba(30, 58, 51, .3);
  color: var(--pine);
}
.answer__tag.platform { color: var(--gold-deep); border-color: var(--line-gold); }
.answer__tag.general { color: var(--ink-400); }
.answer__head { margin: 14px 0 8px; }
.answer__num { font-family: var(--font-serif); color: var(--cinnabar); margin-right: 8px; }
.answer__head h4 { display: inline; font-size: var(--fs-md); letter-spacing: .04em; }
.answer__head p { margin-top: 6px; }
.answer__note { font-size: var(--fs-xs); color: var(--ink-400); }
.answer__list { margin: 6px 0 10px 18px; list-style: disc; }
.answer__list li { font-size: var(--fs-base); line-height: 1.9; color: var(--ink-800); }

.refs { margin-top: 18px; padding-top: 14px; border-top: 1px solid var(--line); }
.refs__head { display: flex; justify-content: space-between; margin-bottom: 10px; font-size: var(--fs-2xs); letter-spacing: .12em; color: var(--ink-400); }
.refs__grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.ref { display: grid; grid-template-columns: 64px minmax(0, 1fr); gap: 10px; padding: 10px; border: 1px solid var(--line-gold); background: rgba(252, 248, 240, .6); text-decoration: none; transition: border-color .3s, background .3s; }
.ref:hover { border-color: var(--cinnabar); background: var(--paper-50); }
.ref--static { cursor: default; }
.ref__thumb { aspect-ratio: 4 / 3; overflow: hidden; background: var(--paper-200); }
.ref__thumb img { width: 100%; height: 100%; object-fit: cover; }
.ref__body { display: flex; flex-direction: column; min-width: 0; }
.ref__type { font-size: 10.5px; letter-spacing: .1em; color: var(--gold-deep); }
.ref__title { display: block; overflow-wrap: anywhere; margin-top: 3px; font-family: var(--font-serif); font-size: var(--fs-sm); color: var(--ink-800); line-height: 1.4; }
.ref__snippet { display: -webkit-box; overflow-wrap: anywhere; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; margin-top: 4px; font-size: 11px; line-height: 1.6; color: var(--ink-400); }
.ref__link { margin-top: auto; padding-top: 4px; font-size: 11px; color: var(--cinnabar); }

.answer__feedback { display: flex; align-items: center; gap: 8px; margin-top: 12px; font-size: var(--fs-2xs); color: var(--ink-400); }
.answer__feedback button { border: 0; background: none; color: var(--ink-500); cursor: pointer; font-size: var(--fs-2xs); padding: 2px 4px; border-bottom: 1px solid transparent; }
.answer__feedback button:hover { color: var(--cinnabar); border-color: var(--cinnabar); }

/* ---------- 输入区 ---------- */
.ai__composer-wrap { margin-top: auto; padding-top: 18px; }
.ai__composer {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  padding: 10px;
  background: var(--paper-50);
  border: 1px solid var(--line-gold);
}
.ai__input {
  flex: 1;
  min-height: 42px;
  max-height: 120px;
  padding: 10px 12px;
  border: 1px solid var(--line-soft);
  background: var(--paper-100);
  outline: none;
  resize: none;
  font-family: var(--font-sans);
  font-size: var(--fs-sm);
  line-height: 1.7;
  color: var(--ink-800);
  transition: border-color .3s, background .3s;
}
.ai__input:focus { border-color: var(--cinnabar); background: var(--paper-50); }
.ai__input::placeholder { color: var(--ink-300); }
.ai__send { flex: 0 0 auto; height: 42px; min-width: 58px; background: var(--pine-deep); border-color: var(--pine-deep); }
.ai__send:hover { color: var(--paper-50); }
.ai__send:disabled { opacity: .5; cursor: not-allowed; }
.ai__composer-hint { display: flex; justify-content: space-between; gap: 12px; margin-top: 8px; font-size: 11px; line-height: 1.6; color: var(--ink-400); }
.ai__new { border: 0; background: none; color: var(--ink-500); cursor: pointer; font-size: 11px; text-decoration: underline; white-space: nowrap; }
.ai__new:hover { color: var(--cinnabar); }

@media (max-width: 1024px) {
  .ai__layout { grid-template-columns: 1fr; min-height: 0; }
  .ai__rail { position: static; }
  .ai__rail-block--suggest { display: none; }
}
@media (max-width: 720px) {
  .ai__samples { grid-template-columns: 1fr; }
  .refs__grid { grid-template-columns: 1fr; }
  .entry--user .entry__content { max-width: 88%; }
  .ai__composer-hint { flex-direction: column; }
}
@media (prefers-reduced-motion: reduce) {
  .dots i { animation: none; opacity: .6; }
}
</style>
