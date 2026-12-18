<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getMyFavorites, favorite } from '@/api/interaction'
import { formatDate } from '@/utils/format'
import UserCenterShell from '@/components/user/UserCenterShell.vue'

const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10 })

function typeText(t) { return { 1: '非遗项目', 2: '文化资讯', 3: '传承活动', 4: '传承人' }[t] || '馆藏' }
function targetLink(row) {
  const map = { 1: '/projects/', 2: '/articles/', 3: '/activities/', 4: '/inheritors/' }
  const prefix = map[row.targetType]
  return prefix ? prefix + row.targetId : '#'
}

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const res = await getMyFavorites({ page: query.page, size: query.size })
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function remove(row) {
  try {
    await favorite(row.targetType, row.targetId)
    ElMessage.success('已取消收藏')
    load()
  } catch (e) {
    ElMessage.error((e && e.message) || '操作失败')
  }
}

onMounted(() => load(1))
</script>

<template>
  <UserCenterShell title="我的收藏" :subtitle="`共收藏 ${total} 项馆藏与内容，可随时翻阅或整理。`">
    <div v-loading="loading" class="ledger">
      <div v-if="items.length" class="ledger__list">
        <div v-for="row in items" :key="row.id" class="ledger__row">
          <span class="ledger__tag">{{ typeText(row.targetType) }}</span>
          <router-link :to="targetLink(row)" class="ledger__title">{{ row.targetTitle || '未命名条目' }}</router-link>
          <span class="ledger__time">{{ formatDate(row.createTime).slice(0, 16) }}</span>
          <button type="button" class="ledger__op" @click="remove(row)">取消收藏</button>
        </div>
      </div>

      <div v-else-if="!loading" class="uc-empty">
        <p>您还没有收藏任何非遗项目或文章。</p>
        <router-link to="/projects" class="btn btn--ghost btn--sm">前往非遗图录</router-link>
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
.ledger__row {
  display: grid;
  grid-template-columns: 88px minmax(0, 1fr) 140px auto;
  gap: 14px;
  align-items: center;
  padding: 15px 0;
  border-bottom: 1px solid var(--line-soft);
}
.ledger__tag {
  padding: 2px 8px;
  text-align: center;
  font-size: 11px;
  letter-spacing: .08em;
  border: 1px solid var(--line-gold);
  color: var(--gold-deep);
}
.ledger__title {
  font-family: var(--font-serif);
  font-size: var(--fs-base);
  color: var(--ink-900);
  transition: color .2s;
}
.ledger__title:hover { color: var(--cinnabar); }
.ledger__time { font-family: var(--font-mono); font-size: 11.5px; color: var(--ink-400); }
.ledger__op { border: 0; background: none; font-size: var(--fs-xs); color: var(--ink-400); cursor: pointer; }
.ledger__op:hover { color: var(--cinnabar); text-decoration: underline; }

.uc-empty { padding: 48px 0; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 14px; color: var(--ink-400); font-size: var(--fs-sm); }
.uc-pager { display: flex; justify-content: flex-end; margin-top: 22px; }

@media (max-width: 720px) {
  .ledger__row { grid-template-columns: auto minmax(0, 1fr); gap: 8px 12px; }
  .ledger__time { grid-column: 1 / -1; }
}
</style>
