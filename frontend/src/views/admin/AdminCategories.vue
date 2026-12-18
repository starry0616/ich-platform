<template>
  <AdminRegister
    title="门类谱系"
    note="门类按层级编排，编号用于展签与检索；子类归入所属门类，删除前请确认没有馆藏项目引用。"
  >
    <template #stats>
      <div class="reg__stat"><b>{{ items.length }}</b><span>门类总数</span></div>
      <div class="reg__stat"><b>{{ tree.length }}</b><span>顶层门类</span></div>
    </template>
    <template #actions>
      <el-button type="primary" @click="openEdit()">新增门类</el-button>
    </template>

    <div v-if="tree.length" class="tree">
      <div class="tree__head">
        <span>编号</span><span>门类</span><span>子类</span><span>排序</span><span>状态</span><span>办理</span>
      </div>
      <template v-for="node in tree" :key="node.id">
        <div class="tree__row">
          <span class="tree__code">{{ node.categoryCode || '—' }}</span>
          <div>
            <div class="tree__name">{{ node.categoryName }}</div>
            <div v-if="node.icon" class="tree__sub">已配置图标</div>
          </div>
          <span class="reg__sub">{{ node.children.length ? `含 ${node.children.length} 个子类` : '无子类' }}</span>
          <span class="reg__num">{{ node.sortNo ?? 0 }}</span>
          <AdminMark :tone="node.status === 1 ? 'ok' : 'off'" :label="node.status === 1 ? '启用' : '停用'" />
          <div class="reg__acts">
            <el-button link @click="openEdit(node)">编辑</el-button>
            <el-button link class="is-danger" @click="remove(node)">删除</el-button>
          </div>
        </div>
        <div v-for="child in node.children" :key="child.id" class="tree__row is-child">
          <span class="tree__code is-leaf">{{ child.categoryCode || '·' }}</span>
          <div>
            <span class="tree__name">{{ child.categoryName }}</span>
          </div>
          <span class="reg__sub">归于 {{ node.categoryName }}</span>
          <span class="reg__num">{{ child.sortNo ?? 0 }}</span>
          <AdminMark :tone="child.status === 1 ? 'ok' : 'off'" :label="child.status === 1 ? '启用' : '停用'" />
          <div class="reg__acts">
            <el-button link @click="openEdit(child)">编辑</el-button>
            <el-button link class="is-danger" @click="remove(child)">删除</el-button>
          </div>
        </div>
      </template>
    </div>
    <AdminEmpty v-else-if="!loading" title="谱系尚空" text="先建立顶层门类，再为其添加子类；门类会出现在首页门类索引与项目筛选中。">
      <el-button type="primary" plain @click="openEdit()">新增门类</el-button>
    </AdminEmpty>

    <el-drawer v-model="drawerVisible" :title="form.id ? '编辑门类' : '新增门类'" size="520px" class="reg-drawer" :close-on-click-modal="false">
      <el-form :model="form" label-width="90px">
        <el-form-item label="类别名称" required>
          <el-input v-model="form.categoryName" placeholder="如：传统技艺" maxlength="30" />
        </el-form-item>
        <el-form-item label="类别编号">
          <el-input v-model="form.categoryCode" placeholder="可选，如 Ⅷ" maxlength="10" />
        </el-form-item>
        <el-form-item label="父级类别">
          <el-select v-model="form.parentId" placeholder="默认顶层" clearable style="width: 100%">
            <el-option label="顶层（无父级）" :value="0" />
            <el-option v-for="p in topParents" :key="p.id" :label="p.categoryName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" />
        </el-form-item>
        <el-form-item label="图标地址">
          <el-input v-model="form.icon" placeholder="可选，图标 URL" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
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
import {
  getAdminCategoryList,
  createCategory,
  updateCategory,
  deleteCategory
} from '@/api/admin'

const items = ref([])
const loading = ref(false)
const saving = ref(false)
const drawerVisible = ref(false)
const form = reactive({
  id: null,
  categoryName: '',
  categoryCode: '',
  parentId: 0,
  sortNo: 0,
  icon: '',
  status: 1
})

// 父级下拉仅提供顶层类别，避免多层嵌套带来的归属混乱
const topParents = computed(() => items.value.filter((c) => !c.parentId || c.parentId === 0))

// 平铺列表 → 谱系：顶层在前，子类紧随其后；找不到父级的记录按顶层展示，不丢行
const tree = computed(() => {
  const ids = new Set(items.value.map((c) => c.id))
  const tops = items.value.filter((c) => !c.parentId || !ids.has(c.parentId))
  return tops.map((t) => ({ ...t, children: items.value.filter((c) => c.parentId === t.id) }))
})

async function load() {
  loading.value = true
  try {
    const res = await getAdminCategoryList()
    items.value = res.data || []
  } catch (e) {
    items.value = []
    ElMessage.error(e.message || '门类列表加载失败')
  } finally {
    loading.value = false
  }
}

function openEdit(row) {
  if (row) {
    Object.assign(form, {
      id: row.id,
      categoryName: row.categoryName,
      categoryCode: row.categoryCode || '',
      parentId: row.parentId ?? 0,
      sortNo: row.sortNo ?? 0,
      icon: row.icon || '',
      status: row.status ?? 1
    })
  } else {
    Object.assign(form, {
      id: null,
      categoryName: '',
      categoryCode: '',
      parentId: 0,
      sortNo: 0,
      icon: '',
      status: 1
    })
  }
  drawerVisible.value = true
}

async function save() {
  if (!form.categoryName.trim()) {
    ElMessage.warning('类别名称不能为空')
    return
  }
  saving.value = true
  try {
    const payload = {
      categoryName: form.categoryName.trim(),
      categoryCode: form.categoryCode.trim() || null,
      parentId: form.parentId ?? 0,
      sortNo: form.sortNo ?? 0,
      icon: form.icon.trim() || null,
      status: form.status
    }
    if (form.id) {
      await updateCategory(form.id, payload)
    } else {
      await createCategory(payload)
    }
    ElMessage.success('已保存')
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
    await ElMessageBox.confirm(`确认删除门类「${row.categoryName}」？若有馆藏项目引用，删除会被拒绝。`, '删除确认', { type: 'warning' })
    await deleteCategory(row.id)
    ElMessage.success('已删除')
    load()
  } catch (e) {
    if (e === 'cancel' || e === 'close') return
    ElMessage.error(e.message || '删除失败')
  }
}

onMounted(() => load())
</script>
