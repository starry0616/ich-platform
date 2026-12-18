<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getMyArticles, getArticleCategories, createArticle } from '@/api/article'
import { getProjectList } from '@/api/project'
import { uploadMedia } from '@/api/media'
import { formatDate } from '@/utils/format'
import UserCenterShell from '@/components/user/UserCenterShell.vue'

const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10 })

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const categories = ref([])
const projects = ref([])
const form = reactive({ title: '', categoryId: undefined, coverUrl: '', summary: '', content: '', projectId: undefined, source: '' })

const rules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择栏目', trigger: 'change' }],
  content: [{ required: true, message: '请输入正文内容', trigger: 'blur' }]
}

function statusText(s) { return { 0: '待审核', 1: '已发布', 2: '已下架', 3: '已驳回' }[s] || '未知' }
function statusClass(s) { return { 0: 'is-wait', 1: 'is-ok', 2: 'is-off', 3: 'is-rej' }[s] || '' }

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const res = await getMyArticles({ page: query.page, size: query.size })
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

function openPublish() {
  Object.assign(form, { title: '', categoryId: undefined, coverUrl: '', summary: '', content: '', projectId: undefined, source: '' })
  dialogVisible.value = true
}

async function doUploadCover(opt) {
  try {
    const res = await uploadMedia(opt.file)
    const url = res.data || ''
    form.coverUrl = typeof url === 'string' ? url : (url.url || url)
    ElMessage.success('封面已上传')
  } catch (e) {
    ElMessage.error((e && e.message) || '上传失败')
  }
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      await createArticle({ ...form })
      ElMessage.success('投稿已提交，等待管理员审核')
      dialogVisible.value = false
      load(1)
    } catch (e) {
      ElMessage.error((e && e.message) || '发布失败')
    } finally {
      submitting.value = false
    }
  })
}

onMounted(async () => {
  load(1)
  try {
    const [c, p] = await Promise.all([getArticleCategories(), getProjectList({ page: 1, size: 100 })])
    categories.value = c.data || []
    projects.value = (p.data && (p.data.records || p.data)) || []
  } catch (e) {}
})
</script>

<template>
  <UserCenterShell title="我的发布" subtitle="面向馆刊投稿非遗动态、田野记录与技艺故事，经审核后公开发布。">
    <template #actions>
      <button type="button" class="btn btn--sm" @click="openPublish">投稿发布</button>
    </template>

    <div v-loading="loading">
      <div v-if="items.length" class="manuscripts">
        <div v-for="row in items" :key="row.id" class="ms-row">
          <div class="ms-row__main">
            <router-link :to="`/articles/${row.id}`" class="ms-row__title">{{ row.title }}</router-link>
            <div class="ms-row__meta">
              <span>{{ row.categoryName || '未分类' }}</span>
              <span>{{ row.viewCount || 0 }} 次阅读</span>
              <span>{{ formatDate(row.publishTime) || '待刊发' }}</span>
            </div>
          </div>
          <span class="ms-status" :class="statusClass(row.auditStatus)">{{ statusText(row.auditStatus) }}</span>
        </div>
      </div>

      <div v-else-if="!loading" class="uc-empty">
        <p>您还没有向馆刊提交过稿件。</p>
        <button type="button" class="btn btn--ghost btn--sm" @click="openPublish">撰写第一篇稿件</button>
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

    <el-dialog v-model="dialogVisible" title="投稿至文化资讯馆刊" width="660px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="请输入稿件标题" />
        </el-form-item>
        <el-form-item label="栏目" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="选择栏目" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="封面图">
          <div class="upload-row">
            <el-upload :show-file-list="false" :http-request="doUploadCover" accept="image/*">
              <el-button type="primary" plain>上传封面</el-button>
            </el-upload>
            <el-input v-model="form.coverUrl" placeholder="或粘贴图片 URL" class="url-input" />
          </div>
        </el-form-item>
        <el-form-item label="摘要" prop="summary">
          <el-input v-model="form.summary" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="正文" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="7" maxlength="10000" show-word-limit />
        </el-form-item>
        <el-form-item label="关联项目">
          <el-select v-model="form.projectId" placeholder="选填：关联的非遗项目" clearable filterable style="width: 100%">
            <el-option v-for="p in projects" :key="p.id" :label="p.projectName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源">
          <el-input v-model="form.source" maxlength="50" placeholder="选填：如「玉溪市文化馆」" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">提交审核</el-button>
      </template>
    </el-dialog>
  </UserCenterShell>
</template>

<style scoped>
.ms-row {
  display: flex; align-items: center; justify-content: space-between; gap: 16px;
  padding: 16px 0; border-bottom: 1px solid var(--line-soft);
}
.ms-row__main { min-width: 0; }
.ms-row__title { font-family: var(--font-serif); font-size: var(--fs-md); color: var(--ink-900); transition: color .2s; }
.ms-row__title:hover { color: var(--cinnabar); }
.ms-row__meta { margin-top: 6px; display: flex; flex-wrap: wrap; gap: 8px 16px; font-size: var(--fs-xs); color: var(--ink-400); }
.ms-status { flex-shrink: 0; padding: 2px 9px; font-size: 11px; border: 1px solid var(--line); color: var(--ink-500); }
.ms-status.is-wait { color: var(--gold-deep); border-color: var(--line-gold); background: rgba(168, 133, 63, .08); }
.ms-status.is-ok { color: var(--pine); border-color: rgba(30, 58, 51, .35); background: rgba(30, 58, 51, .06); }
.ms-status.is-rej { color: var(--cinnabar); border-color: rgba(165, 43, 38, .35); }
.upload-row { display: flex; gap: 10px; width: 100%; }
.url-input { flex: 1; }
.uc-empty { padding: 48px 0; text-align: center; display: flex; flex-direction: column; align-items: center; gap: 14px; color: var(--ink-400); font-size: var(--fs-sm); }
.uc-pager { display: flex; justify-content: flex-end; margin-top: 22px; }
</style>
