<template>
  <AdminRegister
    title="问答连接台"
    note="在线模型与离线模板在此切换。密钥只保存在后端运行内存，不入库、不回显，重启后需重新填写。"
  >
    <template #stats>
      <div class="reg__stat">
        <b :class="{ 'is-pending': !current?.enabled }">{{ current?.enabled ? '在线' : '离线' }}</b>
        <span>当前模式</span>
      </div>
    </template>

    <div class="console">
      <!-- 运行状态：一张名刺式的状态牌 -->
      <aside class="console__status">
        <h2>运行状态</h2>
        <dl>
          <div><dt>回答来源</dt><dd>{{ current?.enabled ? '外部模型' : '离线知识库模板' }}</dd></div>
          <div><dt>服务商</dt><dd>{{ providerLabel }}</dd></div>
          <div><dt>模型</dt><dd>{{ current?.modelName || '默认模型' }}</dd></div>
          <div><dt>密钥</dt><dd>{{ current?.hasKey ? current.keyMasked : '未配置' }}</dd></div>
          <div><dt>采样温度</dt><dd>{{ current?.temperature ?? '—' }}</dd></div>
          <div><dt>回答上限</dt><dd>{{ current?.maxTokens ?? '—' }} tokens</dd></div>
          <div><dt>历史轮数</dt><dd>{{ current?.maxHistory ?? '—' }} 轮</dd></div>
        </dl>
        <p class="console__hint">{{ current?.offlineHint || '启用外部模型后，问答将优先调用在线接口；失败时自动回退到离线模板。' }}</p>
      </aside>

      <!-- 连接参数 -->
      <section class="console__form">
        <h2>连接参数</h2>
        <el-form :model="form" label-width="128px">
          <el-form-item label="服务商">
            <el-select v-model="form.provider" style="width: 100%" @change="onProviderChange">
              <el-option v-for="p in providers" :key="p.code" :label="p.label" :value="p.code" />
            </el-select>
          </el-form-item>
          <el-form-item label="接口地址">
            <el-input
              v-model="form.baseUrl"
              :placeholder="form.provider === 'custom' ? 'OpenAI 兼容接口地址（仅 HTTPS、443）' : '预设服务商地址，由后端固定'"
              :disabled="form.provider !== 'custom'"
            />
          </el-form-item>
          <el-form-item label="模型名称">
            <el-input v-model="form.modelName" :placeholder="`留空使用默认模型：${currentProviderDefaultModel}`" />
          </el-form-item>
          <el-form-item label="API Key">
            <el-input
              v-model="form.apiKey"
              type="password"
              show-password
              :placeholder="current?.hasKey ? `已配置：${current.keyMasked}（留空表示不修改）` : '仅保存在后端运行内存，重启后需重新填写'"
              autocomplete="off"
            />
          </el-form-item>
          <el-form-item label="启用模型">
            <el-switch v-model="form.enabled" active-text="启用外部模型" inactive-text="停用，走离线模板" />
          </el-form-item>

          <h3 class="reg-section__title">生成参数</h3>
          <el-form-item label="采样温度">
            <el-input-number v-model="form.temperature" :min="0" :max="1" :step="0.1" :precision="1" />
            <span class="console__hint">温度越低，回答越忠于知识库资料</span>
          </el-form-item>
          <el-form-item label="回答 token 上限">
            <el-input-number v-model="form.maxTokens" :min="1" :max="4096" :step="100" />
          </el-form-item>
          <el-form-item label="历史轮数">
            <el-input-number v-model="form.maxHistory" :min="0" :max="20" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :loading="saving" @click="onSave">保存配置</el-button>
            <el-button :loading="testing" @click="onTest">测试连接</el-button>
            <el-button v-if="current?.hasKey" type="danger" plain :loading="clearing" @click="onClearKey">清除密钥</el-button>
          </el-form-item>
        </el-form>
      </section>
    </div>

    <!-- 测试回执 -->
    <section v-if="result" class="receipt">
      <div class="receipt__head">
        <h2>测试回执</h2>
        <AdminMark :tone="result.ok ? 'ok' : 'danger'" :label="result.ok ? '连接成功' : '连接失败'" />
      </div>
      <p class="receipt__msg">{{ result.message }}</p>
      <dl class="receipt__grid">
        <div><dt>结果分类</dt><dd>{{ stageText(result.stage) }}</dd></div>
        <div><dt>HTTP 状态</dt><dd>{{ result.httpStatus ?? '—' }}</dd></div>
        <div><dt>耗时</dt><dd>{{ result.elapsedMs }} ms</dd></div>
        <div><dt>使用模型</dt><dd>{{ result.model || '—' }}</dd></div>
      </dl>
    </section>
  </AdminRegister>
</template>

<script setup>
import { reactive, ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAiModelConfig,
  saveAiModelConfig,
  testAiModelConfig,
  getAiModelProviders,
  clearAiModelKey
} from '@/api/admin'

const providers = ref([])
const current = ref(null)
const saving = ref(false)
const testing = ref(false)
const clearing = ref(false)
const result = ref(null)

const form = reactive({
  provider: 'glm',
  baseUrl: '',
  modelName: '',
  apiKey: '',
  enabled: false,
  temperature: 0.3,
  maxTokens: 800,
  maxHistory: 4
})

const stageMap = {
  SUCCESS: '成功',
  AUTH_FAILED: '认证失败（Key 无效）',
  FORBIDDEN: '访问被拒绝',
  NOT_FOUND: '接口或模型不存在',
  BAD_REQUEST: '请求参数错误',
  RATE_LIMITED: '限流或额度不足',
  UPSTREAM_ERROR: '服务商服务端错误',
  NETWORK_ERROR: '网络/连接失败',
  BAD_RESPONSE: '响应格式异常',
  INVALID_PROVIDER: '服务商无效'
}

const currentProvider = computed(() => providers.value.find(p => p.code === form.provider))
const currentProviderDefaultModel = computed(() => currentProvider.value?.defaultModel || '')
const providerLabel = computed(() => {
  const code = current.value?.providerCode || form.provider
  const p = providers.value.find((x) => x.code === code)
  return p ? p.label : (code || '—')
})

function stageText(stage) {
  return stageMap[stage] || stage || '—'
}

function onProviderChange() {
  result.value = null
  if (form.provider !== 'custom') {
    form.baseUrl = currentProvider.value?.baseUrl || ''
    if (!form.modelName) {
      form.modelName = currentProvider.value?.defaultModel || ''
    }
  } else {
    form.baseUrl = ''
    form.modelName = ''
  }
}

async function loadAll() {
  const [cfg, pv] = await Promise.all([getAiModelConfig(), getAiModelProviders()])
  current.value = cfg.data
  providers.value = pv.data || []
  form.provider = cfg.data.providerCode
  form.baseUrl = cfg.data.baseUrl || ''
  form.modelName = cfg.data.modelName || ''
  form.enabled = cfg.data.enabled
  form.temperature = cfg.data.temperature ?? 0.3
  form.maxTokens = cfg.data.maxTokens ?? 800
  form.maxHistory = cfg.data.maxHistory ?? 4
}

async function onSave() {
  saving.value = true
  try {
    const res = await saveAiModelConfig({ ...form })
    current.value = res.data
    ElMessage.success('配置已保存并立即生效')
    await loadAll()
  } catch (e) {
    ElMessage.error(e.message || '保存失败，请稍后重试')
  } finally {
    saving.value = false
  }
}

async function onTest() {
  testing.value = true
  result.value = null
  try {
    const payload = {
      provider: form.provider,
      baseUrl: form.baseUrl,
      modelName: form.modelName,
      apiKey: form.apiKey
    }
    const res = await testAiModelConfig(payload)
    result.value = res.data
    if (res.data?.ok) {
      ElMessage.success('连接成功')
    } else {
      ElMessage.warning('连接测试未通过，请查看回执说明')
    }
  } catch (e) {
    ElMessage.error('测试请求失败，请稍后重试')
  } finally {
    testing.value = false
  }
}

async function onClearKey() {
  try {
    await ElMessageBox.confirm(
      '清除后后端内存中的 API Key 立即失效，模型将降级为离线回答；是否继续？',
      '清除密钥',
      { type: 'warning', confirmButtonText: '清除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  clearing.value = true
  try {
    const res = await clearAiModelKey()
    current.value = res.data
    ElMessage.success('密钥已清除')
    await loadAll()
  } catch (e) {
    ElMessage.error(e.message || '清除失败，请稍后重试')
  } finally {
    clearing.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.console { display: grid; grid-template-columns: 320px minmax(0, 1fr); gap: 36px; align-items: start; }
.console__status, .console__form, .receipt { padding: 18px 22px 20px; border: 1px solid var(--line); background: var(--paper-50); }
.console h2, .receipt h2 { font-family: var(--font-serif); font-size: 15px; font-weight: 600; letter-spacing: .1em; padding-bottom: 10px; border-bottom: 1px solid var(--line-gold); margin-bottom: 14px; }
.console__status dl { margin: 0; }
.console__status dl > div { display: flex; justify-content: space-between; gap: 12px; padding: 9px 0; border-bottom: 1px solid var(--line-soft); }
.console__status dt { font-size: 12.5px; color: var(--ink-400); letter-spacing: .06em; flex-shrink: 0; }
.console__status dd { margin: 0; font-size: 13px; color: var(--ink-800); text-align: right; word-break: break-all; }
.console__hint { margin-top: 14px; font-size: 12px; line-height: 1.75; color: var(--ink-400); }
.console__form .reg-section__title { margin-top: 10px; }
.console__form .el-form-item { margin-bottom: 16px; }
.console__form .el-form-item .console__hint { margin: 0 0 0 12px; }
.receipt { margin-top: 18px; }
.receipt__head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.receipt__head h2 { flex: 1; }
.receipt__msg { margin: 0 0 12px; font-size: 13px; line-height: 1.7; color: var(--ink-500); }
.receipt__grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px 24px; margin: 0; }
.receipt__grid dt { font-size: 11.5px; color: var(--ink-400); letter-spacing: .06em; }
.receipt__grid dd { margin: 4px 0 0; font-size: 13px; color: var(--ink-800); word-break: break-all; }
@media (max-width: 1000px) {
  .console { grid-template-columns: 1fr; }
  .receipt__grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
