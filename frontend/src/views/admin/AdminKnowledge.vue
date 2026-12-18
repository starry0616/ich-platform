<template>
  <AdminRegister
    title="问答典籍"
    note="知识条目是 AI 问答的依据。新增或修改条目后需重建索引，前台检索才会用到新内容。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ statLabel }}</span></div>
    </template>
    <template #actions>
      <el-button plain :loading="reindexing" @click="reindex">重建索引</el-button>
      <el-button type="primary" @click="openEdit()">新增条目</el-button>
    </template>

    <AdminTabs v-model="query.sourceType" :tabs="typeTabs" @change="load(1)">
      <template #tools>
        <el-input
          v-model="query.keyword"
          class="reg__search"
          placeholder="检索条目标题"
          clearable
          @keyup.enter="load(1)"
          @clear="load(1)"
        />
        <el-button link type="primary" @click="load(1)">检索</el-button>
      </template>
    </AdminTabs>

    <el-table :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无条目" text="新增条目后重建索引，AI 问答才能引用这些资料。" />
      </template>
      <el-table-column label="编号" width="64">
        <template #default="{ row }"><span class="reg__id">#{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="条目" min-width="380">
        <template #default="{ row }">
          <span class="reg__name">{{ row.title }}</span>
          <p class="reg__sub excerpt">{{ row.content }}</p>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="110">
        <template #default="{ row }"><span class="reg__sub">{{ typeText(row.sourceType) }}</span></template>
      </el-table-column>
      <el-table-column label="关联" min-width="140">
        <template #default="{ row }">
          <span class="reg__sub">{{ relationText(row) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="更新时间" width="160">
        <template #default="{ row }"><span class="reg__sub">{{ formatDate(row.updateTime) }}</span></template>
      </el-table-column>
      <el-table-column label="办理" width="150" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts">
            <el-button link @click="openEdit(row)">编辑</el-button>
            <el-button link class="is-danger" @click="remove(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />

    <el-drawer v-model="drawerVisible" :title="form.id ? '编辑知识条目' : '新增知识条目'" size="600px" class="reg-drawer" :close-on-click-modal="false">
      <el-form :model="form" label-width="90px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" placeholder="请输入知识标题" maxlength="120" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.sourceType" style="width: 100%">
            <el-option label="非遗项目" :value="1" />
            <el-option label="传承人" :value="2" />
            <el-option label="活动" :value="3" />
            <el-option label="通用知识" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联项目">
          <el-input-number v-model="form.sourceId" :min="0" placeholder="可选" style="width: 100%" />
        </el-form-item>
        <el-form-item label="内容" required>
          <el-input v-model="form.content" type="textarea" :rows="10" maxlength="10000" show-word-limit placeholder="请输入知识内容，不超过 10000 字" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-drawer>
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getKnowledgeList, createKnowledge, updateKnowledge, deleteKnowledge, reindexKnowledge } from '@/api/admin'
import { formatDate } from '@/utils/format'
import { useNarrow } from '@/utils/useNarrow'

const narrow = useNarrow()

const items = ref([])
const total = ref(0)
const loading = ref(false)
const saving = ref(false)
const reindexing = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '', sourceType: undefined })
const drawerVisible = ref(false)
const form = reactive({ id: null, title: '', sourceType: 0, sourceId: null, content: '' })

const TYPES = { 0: '通用知识', 1: '非遗项目', 2: '传承人', 3: '活动' }
function typeText(t) {
  return TYPES[t] || '通用'
}
const statLabel = computed(() => (query.sourceType === undefined ? '全部条目' : typeText(query.sourceType)))
const typeTabs = computed(() => [
  { label: '全部', value: undefined },
  { label: '非遗项目', value: 1 },
  { label: '传承人', value: 2 },
  { label: '活动', value: 3 },
  { label: '通用知识', value: 0 }
])

function relationText(row) {
  if (row.sourceId) return `关联项目 #${row.sourceId}`
  if (row.categoryId) return `门类 #${row.categoryId}`
  return '通用资料'
}

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.sourceType !== undefined && query.sourceType !== '') params.sourceType = query.sourceType
    const res = await getKnowledgeList(params)
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

function openEdit(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      title: row.title || '',
      sourceType: row.sourceType ?? 0,
      sourceId: row.sourceId || null,
      content: row.content || ''
    })
  } else {
    Object.assign(form, { id: null, title: '', sourceType: 0, sourceId: null, content: '' })
  }
  drawerVisible.value = true
}

async function save() {
  if (!form.title.trim() || !form.content.trim()) {
    ElMessage.warning('标题和内容不能为空')
    return
  }
  saving.value = true
  try {
    if (form.id) {
      await updateKnowledge(form.id, { ...form })
    } else {
      await createKnowledge({ ...form })
    }
    ElMessage.success('已保存，重建索引后生效')
    drawerVisible.value = false
    load()
  } catch (e) {
    ElMessage.error(e.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除知识条目「${row.title}」？`, '删除确认', { type: 'warning' })
    await deleteKnowledge(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message || '删除失败')
  }
}

async function reindex() {
  reindexing.value = true
  try {
    await reindexKnowledge()
    ElMessage.success('索引已重建')
  } catch (e) {
    ElMessage.error(e.message || '重建索引失败')
  } finally {
    reindexing.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.excerpt {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  margin-top: 3px;
  line-height: 1.6;
}
</style>
