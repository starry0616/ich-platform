<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getMessageList, markRead, markAllRead } from '@/api/message'
import { formatDate } from '@/utils/format'
import UserCenterShell from '@/components/user/UserCenterShell.vue'

const items = ref([])
const total = ref(0)
const loading = ref(false)
const tab = ref('all')
const query = reactive({ page: 1, size: 10 })

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { page: query.page, size: query.size }
    if (tab.value === 'unread') params.unread = true
    const res = await getMessageList(params)
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function read(m) {
  if (m.isRead) return
  try {
    await markRead(m.id)
    m.isRead = true
  } catch (e) {}
}

async function markAll() {
  try {
    await markAllRead()
    items.value.forEach((m) => (m.isRead = true))
  } catch (e) {}
}

function switchTab(t) {
  tab.value = t
  load(1)
}

onMounted(() => load(1))
</script>

<template>
  <UserCenterShell title="消息通知" subtitle="活动报名回执、投稿审核与传承人认证进度将汇集于此。">
    <template #actions>
      <button type="button" class="btn btn--ghost btn--sm" @click="markAll">全部标为已读</button>
    </template>

    <div class="msg-tabs">
      <button type="button" :class="{ 'is-active': tab === 'all' }" @click="switchTab('all')">全部消息</button>
      <button type="button" :class="{ 'is-active': tab === 'unread' }" @click="switchTab('unread')">仅看未读</button>
    </div>

    <div v-loading="loading">
      <div v-if="items.length" class="msg-list">
        <div
          v-for="m in items"
          :key="m.id"
          class="msg-row"
          :class="{ 'is-unread': !m.isRead }"
          @click="read(m)"
        >
          <span class="msg-dot" aria-hidden="true"></span>
          <div class="msg-body">
            <div class="msg-head">
              <strong>{{ m.title }}</strong>
              <span>{{ formatDate(m.createTime) }}</span>
            </div>
            <p>{{ m.content }}</p>
          </div>
        </div>
      </div>

      <div v-else-if="!loading" class="uc-empty">
        <p>{{ tab === 'unread' ? '暂无未读消息。' : '暂无系统通知。' }}</p>
      </div>

      <div class="uc-pager" v-if="total > query.size">
        <el-pagination
          v-model:current-page="query.page"
          :page-size="query.size"
          :total="total"
          layout="prev, pager, next, total"
          background
          @current-change="load()"
        />
      </div>
    </div>
  </UserCenterShell>
</template>

<style scoped>
.msg-tabs { display: flex; gap: 20px; border-bottom: 1px solid var(--line-soft); margin-bottom: 8px; }
.msg-tabs button {
  border: 0; background: none; padding: 8px 0 12px; font-size: var(--fs-sm); color: var(--ink-500);
  cursor: pointer; position: relative;
}
.msg-tabs button.is-active { color: var(--cinnabar); font-weight: 600; }
.msg-tabs button.is-active::after { content: ''; position: absolute; left: 0; right: 0; bottom: -1px; height: 2px; background: var(--cinnabar); }

.msg-row {
  display: grid; grid-template-columns: 14px minmax(0, 1fr); gap: 12px; align-items: start;
  padding: 16px 10px; border-bottom: 1px solid var(--line-soft); cursor: pointer; transition: background .2s;
}
.msg-row:hover { background: rgba(245, 237, 221, .45); }
.msg-row.is-unread { background: rgba(165, 43, 38, .035); }
.msg-dot { width: 7px; height: 7px; border-radius: 50%; margin-top: 7px; background: var(--line); }
.msg-row.is-unread .msg-dot { background: var(--cinnabar); }
.msg-head { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 8px; }
.msg-head strong { font-family: var(--font-serif); font-size: var(--fs-base); color: var(--ink-900); }
.msg-head span { font-family: var(--font-mono); font-size: 11px; color: var(--ink-400); }
.msg-body p { margin-top: 6px; font-size: var(--fs-sm); line-height: 1.8; color: var(--ink-600); }
.uc-empty { padding: 48px 0; text-align: center; color: var(--ink-400); font-size: var(--fs-sm); }
.uc-pager { display: flex; justify-content: flex-end; margin-top: 22px; }
</style>
