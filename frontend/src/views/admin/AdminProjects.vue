<template>
  <AdminRegister
    title="馆藏入藏审核"
    note="新录入的项目先进待审卷宗，通过后进入在册馆藏；下架、驳回与删除均留档可查。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ total }}</b><span>{{ statLabel }}</span></div>
      <div class="reg__stat"><b class="is-pending">{{ pendingTotal }}</b><span>待审</span></div>
    </template>
    <template #actions>
      <el-button type="primary" @click="openCreate">录入新项目</el-button>
    </template>

    <!-- 待审卷宗：置顶横排，通过与驳回就地办理 -->
    <section v-if="pending.length" class="dossier" aria-label="待审卷宗">
      <div class="dossier__head">
        <h2>待审卷宗</h2>
        <span>{{ pendingTotal }} 件待定</span>
      </div>
      <div class="dossier__list">
        <article v-for="row in pending" :key="row.id" class="dossier__item">
          <div class="dossier__thumb" :class="{ 'is-blank': !row.coverUrl }">
            <img v-if="row.coverUrl" :src="resolveUrl(row.coverUrl)" alt="" />
            <el-icon v-else><Picture /></el-icon>
          </div>
          <div class="dossier__body">
            <h3>{{ row.projectName }}</h3>
            <p>{{ row.categoryName || '未归类' }}<span v-if="row.region">，{{ row.region }}</span></p>
          </div>
          <div class="dossier__acts">
            <el-button type="primary" size="small" @click="audit(row, 1)">通过入藏</el-button>
            <el-button size="small" @click="audit(row, 3)">驳回</el-button>
          </div>
        </article>
      </div>
    </section>

    <AdminTabs v-model="query.auditStatus" :tabs="statusTabs" @change="load(1)">
      <template #tools>
        <el-input
          v-model="query.keyword"
          class="reg__search"
          placeholder="检索项目名称"
          clearable
          @keyup.enter="load(1)"
          @clear="load(1)"
        />
        <el-button link type="primary" @click="load(1)">检索</el-button>
      </template>
    </AdminTabs>

    <el-table :data="items" v-loading="loading" class="reg__table" row-key="id">
      <template #empty>
        <AdminEmpty title="此卷尚无项目" text="切换上方页签可查看其他状态；录入新项目后会先进入待审卷宗。" />
      </template>
      <el-table-column label="编号" width="64">
        <template #default="{ row }"><span class="reg__id">#{{ row.id }}</span></template>
      </el-table-column>
      <el-table-column label="项目" min-width="240">
        <template #default="{ row }">
          <router-link :to="`/projects/${row.id}`" class="reg__name">{{ row.projectName }}</router-link>
          <div class="reg__meta">
            <span>{{ row.categoryName || '未归类' }}</span>
            <span v-if="row.projectCode">{{ row.projectCode }}</span>
            <span v-if="row.region">{{ row.region }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="级别" width="96">
        <template #default="{ row }"><span class="reg__sub">{{ levelText(row.level) }}</span></template>
      </el-table-column>
      <el-table-column label="浏览" width="80" align="right">
        <template #default="{ row }"><span class="reg__num">{{ row.viewCount || 0 }}</span></template>
      </el-table-column>
      <el-table-column label="收藏" width="80" align="right">
        <template #default="{ row }"><span class="reg__num">{{ row.favoriteCount || 0 }}</span></template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <AdminMark :tone="statusTone(row.auditStatus)" :label="statusText(row.auditStatus)" />
        </template>
      </el-table-column>
      <el-table-column label="办理" width="230" :fixed="narrow ? false : 'right'">
        <template #default="{ row }">
          <div class="reg__acts">
            <el-button v-if="row.auditStatus === 0" link class="is-ok" @click="audit(row, 1)">通过</el-button>
            <el-button v-if="row.auditStatus === 0" link class="is-danger" @click="audit(row, 3)">驳回</el-button>
            <el-button v-if="row.auditStatus === 1" link class="is-warn" @click="audit(row, 2)">下架</el-button>
            <el-button v-if="row.auditStatus !== 1" link @click="audit(row, 1)">上架</el-button>
            <el-button link class="is-danger" @click="remove(row)">删除</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <AdminPager :page="query.page" :size="query.size" :total="total" @change="load" />

    <!-- 录入卷宗：右侧抽屉，分三段 -->
    <el-drawer v-model="drawerVisible" title="录入非遗项目" size="720px" class="reg-drawer" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="110px">
        <section class="reg-section">
          <h3 class="reg-section__title">基本信息</h3>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="项目名称" prop="projectName">
                <el-input v-model="form.projectName" maxlength="100" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="项目编号" prop="projectCode">
                <el-input v-model="form.projectCode" maxlength="50" placeholder="如 YX-001" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="所属门类" prop="categoryId">
                <el-select v-model="form.categoryId" placeholder="选择门类" style="width: 100%">
                  <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="级别">
                <el-select v-model="form.level" style="width: 100%">
                  <el-option label="国家级" :value="1" />
                  <el-option label="省级" :value="2" />
                  <el-option label="市级" :value="3" />
                  <el-option label="县级" :value="4" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="申报地区">
                <el-input v-model="form.region" maxlength="120" placeholder="如 云南省玉溪市" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="批次">
                <el-input-number v-model="form.batchNo" :min="1" :max="10" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="公布年份">
                <el-input-number v-model="form.announceYear" :min="2000" :max="2100" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="项目类型">
                <el-select v-model="form.type" clearable style="width: 100%">
                  <el-option label="新增项目" value="新增项目" />
                  <el-option label="扩展项目" value="扩展项目" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="保护单位">
            <el-input v-model="form.protectionUnit" maxlength="150" />
          </el-form-item>
        </section>

        <section class="reg-section">
          <h3 class="reg-section__title">图文与馆藏</h3>
          <el-form-item label="封面图">
            <div class="upload-row">
              <el-upload :show-file-list="false" :http-request="doUploadCover" accept="image/*">
                <el-button type="primary" plain>上传封面</el-button>
              </el-upload>
              <el-input v-model="form.coverUrl" placeholder="或粘贴图片 URL" class="url-input" />
            </div>
          </el-form-item>
          <el-form-item label="项目简介">
            <el-input v-model="form.summary" type="textarea" :rows="2" maxlength="500" show-word-limit />
          </el-form-item>
          <el-form-item label="项目详情">
            <el-input v-model="form.content" type="textarea" :rows="5" maxlength="10000" show-word-limit />
          </el-form-item>
          <el-form-item label="保护现状">
            <el-input v-model="form.statusDesc" type="textarea" :rows="2" maxlength="500" show-word-limit />
          </el-form-item>
          <el-form-item label="传承历史">
            <el-input v-model="form.history" type="textarea" :rows="3" maxlength="2000" show-word-limit />
          </el-form-item>
        </section>

        <section class="reg-section">
          <h3 class="reg-section__title">关联与排序</h3>
          <el-form-item label="关联传承人">
            <el-select v-model="form.inheritorId" placeholder="选填" clearable filterable style="width: 100%">
              <el-option v-for="i in inheritors" :key="i.id" :label="i.name" :value="i.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="排序号">
            <el-input-number v-model="form.sortNo" :min="0" />
          </el-form-item>
        </section>
      </el-form>
      <template #footer>
        <el-button @click="drawerVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">保存并发布</el-button>
      </template>
    </el-drawer>
  </AdminRegister>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminProjectList, auditProject, deleteProject, createProject, getCategoryList } from '@/api/project'
import { getAdminInheritorList } from '@/api/inheritor'
import { uploadMedia } from '@/api/media'
import { resolveUrl } from '@/utils/format'
import { useNarrow } from '@/utils/useNarrow'

const narrow = useNarrow()

const items = ref([])
const total = ref(0)
const loading = ref(false)
const query = reactive({ page: 1, size: 10, keyword: '', auditStatus: undefined })

// 待审卷宗独立取数：置顶横排，与下方台账页签互不影响
const pending = ref([])
const pendingTotal = ref(0)

function levelText(l) {
  return { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }[l] || '—'
}
function statusText(s) {
  return { 0: '待审核', 1: '已发布', 2: '已下架', 3: '已驳回' }[s] || '未知'
}
function statusTone(s) {
  return { 0: 'pending', 1: 'ok', 2: 'off', 3: 'danger' }[s] || 'neutral'
}
const statLabel = computed(() => (query.auditStatus === undefined ? '全部项目' : statusText(query.auditStatus)))
const statusTabs = computed(() => [
  { label: '全部', value: undefined },
  { label: '待审核', value: 0, count: pendingTotal.value },
  { label: '已发布', value: 1 },
  { label: '已下架', value: 2 },
  { label: '已驳回', value: 3 }
])

async function load(page) {
  if (page) query.page = page
  loading.value = true
  try {
    const params = { pageNum: query.page, pageSize: query.size }
    if (query.keyword) params.keyword = query.keyword
    if (query.auditStatus !== undefined && query.auditStatus !== '') params.auditStatus = query.auditStatus
    const res = await getAdminProjectList(params)
    const d = res.data || {}
    items.value = d.records || []
    total.value = d.total || 0
  } catch (e) {
    items.value = []
  } finally {
    loading.value = false
  }
}

async function loadPending() {
  try {
    const res = await getAdminProjectList({ pageNum: 1, pageSize: 6, auditStatus: 0 })
    const d = res.data || {}
    pending.value = d.records || []
    pendingTotal.value = d.total || 0
  } catch (e) {
    pending.value = []
    pendingTotal.value = 0
  }
}

function refresh() {
  load()
  loadPending()
}

async function audit(row, status) {
  let remark = ''
  if (status === 3) {
    try {
      const { value } = await ElMessageBox.prompt('请输入驳回原因', '驳回项目', {
        confirmButtonText: '确认驳回',
        cancelButtonText: '取消'
      })
      remark = value
    } catch (e) {
      return
    }
  }
  try {
    await auditProject(row.id, status, remark)
    ElMessage.success(status === 1 ? '已通过入藏' : status === 2 ? '已下架' : '已驳回')
    refresh()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除项目「${row.projectName}」？`, '删除确认', { type: 'warning' })
    await deleteProject(row.id)
    ElMessage.success('已删除')
    refresh()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message)
  }
}

const drawerVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const categories = ref([])
const inheritors = ref([])
const emptyForm = () => ({
  projectName: '', projectCode: '', categoryId: undefined, level: 1, region: '',
  batchNo: undefined, announceYear: undefined, type: undefined, protectionUnit: '',
  coverUrl: '', summary: '', content: '', history: '', statusDesc: '',
  inheritorId: undefined, sortNo: 0
})
const form = reactive(emptyForm())
const formRules = {
  projectName: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择所属门类', trigger: 'change' }]
}

function openCreate() {
  Object.assign(form, emptyForm())
  drawerVisible.value = true
}

async function doUploadCover(opt) {
  try {
    const res = await uploadMedia(opt.file)
    const url = res.data || ''
    form.coverUrl = typeof url === 'string' ? url : (url.url || url)
    ElMessage.success('封面已上传')
  } catch (e) {
    ElMessage.error(e.message)
  }
}

async function submitCreate() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      await createProject({ ...form })
      ElMessage.success('已保存并发布')
      drawerVisible.value = false
      refresh()
    } catch (e) {
      ElMessage.error(e.message || '保存失败')
    } finally {
      submitting.value = false
    }
  })
}

onMounted(async () => {
  refresh()
  try {
    const [cs, its] = await Promise.all([
      getCategoryList(),
      getAdminInheritorList({ pageNum: 1, pageSize: 100 })
    ])
    categories.value = cs.data || []
    inheritors.value = (its.data && (its.data.records || its.data)) || []
  } catch (e) {}
})
</script>

<style scoped>
.upload-row { display: flex; gap: 10px; width: 100%; }
.url-input { flex: 1; }
@media (max-width: 768px) {
  .upload-row { flex-wrap: wrap; }
  .url-input { flex: 1 1 100%; }
}
</style>
