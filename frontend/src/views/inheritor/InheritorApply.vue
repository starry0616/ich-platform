<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { applyInheritor, getApplyStatus } from '@/api/inheritor'
import { getProjectList } from '@/api/project'
import { uploadMedia } from '@/api/media'
import SealMark from '@/components/front/SealMark.vue'

const formRef = ref(null)
const loading = ref(false)
const status = ref(null)
const projects = ref([])

const form = reactive({
  name: '',
  gender: 1,
  level: undefined,
  region: '',
  projectId: undefined,
  craftYears: undefined,
  certNo: '',
  certImg: '',
  intro: '',
  works: '',
  contact: ''
})

const rules = {
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  gender: [{ required: true, message: '请选择性别', trigger: 'change' }],
  level: [{ required: true, message: '请选择传承级别', trigger: 'change' }],
  region: [{ required: true, message: '请输入所属地区', trigger: 'blur' }],
  projectId: [{ required: true, message: '请选择关联非遗项目', trigger: 'change' }],
  craftYears: [{ required: true, message: '请输入从业年限', trigger: 'blur' }],
  intro: [{ required: true, message: '请输入个人介绍', trigger: 'blur' }],
  contact: [{ required: true, message: '请输入联系方式', trigger: 'blur' }]
}

const statusMeta = computed(() => {
  if (status.value === 1) return { label: '已认证', cls: 'is-ok', desc: '恭喜，您已通过平台认证并建档入册。' }
  if (status.value === 2) return { label: '需修改重提', cls: 'is-rej', desc: '上次提交未通过复核，可完善资料后重新提交。' }
  if (status.value === 0) return { label: '审核中', cls: 'is-wait', desc: '申报卷宗已收悉，馆方审核后将通过消息通知告知结果。' }
  return { label: '未申报', cls: '', desc: '如实填报技艺履历与资质材料，提交后进入审核队列。' }
})

async function loadStatus() {
  try {
    const res = await getApplyStatus()
    const it = res.data || {}
    if (it && it.certStatus !== undefined && it.certStatus !== null) {
      status.value = it.certStatus
      form.name = it.name || form.name
      form.gender = it.gender || form.gender
      form.level = it.level ?? form.level
      form.region = it.region || form.region
      form.projectId = it.projectId ?? form.projectId
      form.craftYears = it.craftYears ?? form.craftYears
      form.certNo = it.certNo || ''
      form.certImg = it.certImg || ''
      form.intro = it.intro || ''
      form.works = it.works || ''
      form.contact = it.contact || ''
    } else {
      status.value = null
    }
  } catch (e) {
    status.value = null
  }
}

async function doUploadCert(opt) {
  try {
    const res = await uploadMedia(opt.file)
    const url = res.data || ''
    form.certImg = typeof url === 'string' ? url : (url.url || url)
    ElMessage.success('证书图片已上传')
  } catch (e) {
    ElMessage.error((e && e.message) || '上传失败')
  }
}

async function submit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await applyInheritor({ ...form })
      ElMessage.success('申请已提交，等待管理员审核')
      status.value = 0
    } catch (e) {
      ElMessage.error((e && e.message) || '提交失败')
    } finally {
      loading.value = false
    }
  })
}

onMounted(async () => {
  loadStatus()
  try {
    const res = await getProjectList({ page: 1, size: 100 })
    projects.value = (res.data && (res.data.records || res.data)) || []
  } catch (e) {}
})
</script>

<template>
  <div class="apply">
    <div class="wrap">
      <nav class="apply__crumb" aria-label="位置">
        <router-link to="/">首页</router-link><span>/</span>
        <router-link to="/inheritors">人物谱</router-link><span>/</span>
        <span class="is-current">传承人认证申报</span>
      </nav>

      <div class="apply__grid">
        <aside class="apply__guide">
          <div class="guide-head">
            <SealMark char="证" :size="34" />
            <div>
              <h1>传承人认证</h1>
              <p>非遗数字博物馆人物入册卷宗</p>
            </div>
          </div>

          <div class="status-card" :class="statusMeta.cls">
            <div class="status-card__top">
              <span>当前申报状态</span>
              <strong>{{ statusMeta.label }}</strong>
            </div>
            <p>{{ statusMeta.desc }}</p>
          </div>

          <ol class="guide-steps">
            <li><span>01</span><div><strong>填报技艺档案</strong><p>填写姓名、认定级别、所承非遗项目、从业年限与代表履历。</p></div></li>
            <li><span>02</span><div><strong>馆方核验资质</strong><p>管理员依据证书编号与资质图件进行复核，结果同步至消息中心。</p></div></li>
            <li><span>03</span><div><strong>建档公开展示</strong><p>通过后自动收录至「人物谱」，关联对应项目展厅与线下活动。</p></div></li>
          </ol>

          <router-link to="/inheritors" class="link-line">先看看已入册人物谱</router-link>
        </aside>

        <section class="apply__paper">
          <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="apply__form">
            <div class="fsec">
              <h2>基础身份与认定信息</h2>
              <div class="frow">
                <el-form-item label="真实姓名" prop="name">
                  <el-input v-model="form.name" maxlength="30" placeholder="请输入真实姓名" />
                </el-form-item>
                <el-form-item label="性别" prop="gender">
                  <el-radio-group v-model="form.gender">
                    <el-radio :value="1">男</el-radio>
                    <el-radio :value="2">女</el-radio>
                  </el-radio-group>
                </el-form-item>
              </div>

              <div class="frow">
                <el-form-item label="传承级别" prop="level">
                  <el-select v-model="form.level" placeholder="选择级别" style="width: 100%">
                    <el-option label="国家级" :value="1" />
                    <el-option label="省级" :value="2" />
                    <el-option label="市级" :value="3" />
                    <el-option label="县级" :value="4" />
                  </el-select>
                </el-form-item>
                <el-form-item label="所属地区" prop="region">
                  <el-input v-model="form.region" maxlength="50" placeholder="如：云南省玉溪市红塔区" />
                </el-form-item>
              </div>
            </div>

            <div class="fsec">
              <h2>传承项目与资质证明</h2>
              <div class="frow">
                <el-form-item label="关联非遗项目" prop="projectId">
                  <el-select v-model="form.projectId" placeholder="选择您传承的非遗项目" filterable style="width: 100%">
                    <el-option v-for="p in projects" :key="p.id" :label="p.projectName" :value="p.id" />
                  </el-select>
                </el-form-item>
                <el-form-item label="从业年限（年）" prop="craftYears">
                  <el-input-number v-model="form.craftYears" :min="1" :max="100" style="width: 100%" />
                </el-form-item>
              </div>

              <div class="frow">
                <el-form-item label="证书编号（选填）">
                  <el-input v-model="form.certNo" maxlength="50" placeholder="如：YN-YX-0001" />
                </el-form-item>
                <el-form-item label="联系方式" prop="contact">
                  <el-input v-model="form.contact" maxlength="50" placeholder="联系电话或微信" />
                </el-form-item>
              </div>

              <el-form-item label="证书图片（选填）">
                <div class="upload-row">
                  <el-upload :show-file-list="false" :http-request="doUploadCert" accept="image/*">
                    <el-button type="primary" plain>上传证书图片</el-button>
                  </el-upload>
                  <el-input v-model="form.certImg" placeholder="或粘贴证书图片 URL" class="url-input" />
                </div>
              </el-form-item>
            </div>

            <div class="fsec">
              <h2>人物传略与代表作品</h2>
              <el-form-item label="个人介绍" prop="intro">
                <el-input v-model="form.intro" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="请介绍您的传承经历、师承脉络与技艺特点" />
              </el-form-item>
              <el-form-item label="代表作品（选填）">
                <el-input v-model="form.works" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="代表作品、参展获奖或传习成果" />
              </el-form-item>
            </div>

            <div class="apply__ops">
              <button v-if="status !== 1" type="button" class="btn" :disabled="loading" @click="submit">
                {{ loading ? '提交中…' : '提交认证申报' }}
              </button>
              <button v-if="status === 2 || status === 0" type="button" class="btn btn--ghost" @click="loadStatus">
                刷新审核状态
              </button>
            </div>
          </el-form>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
.apply { padding: clamp(24px, 3.5vw, 44px) 0 clamp(64px, 8vw, 108px); }
.apply__crumb {
  display: flex; gap: 8px; font-size: var(--fs-2xs); color: var(--ink-400); letter-spacing: .1em;
  padding-bottom: 18px; border-bottom: 1px solid var(--line); margin-bottom: clamp(24px, 3.4vw, 40px);
}
.apply__crumb a:hover { color: var(--cinnabar); }
.apply__crumb .is-current { color: var(--ink-700); }

.apply__grid { display: grid; grid-template-columns: 320px minmax(0, 1fr); gap: clamp(28px, 4.5vw, 56px); align-items: start; }

.apply__guide { position: sticky; top: calc(var(--header-h) + 24px); display: flex; flex-direction: column; gap: 22px; }
.guide-head { display: flex; align-items: center; gap: 14px; }
.guide-head h1 { font-size: clamp(26px, 2.8vw, 32px); letter-spacing: .12em; }
.guide-head p { margin-top: 4px; font-size: var(--fs-xs); color: var(--ink-400); }

.status-card { padding: 18px; background: var(--paper-50); border: 1px solid var(--line); border-left: 3px solid var(--gold); }
.status-card.is-ok { border-left-color: var(--pine); }
.status-card.is-rej { border-left-color: var(--cinnabar); }
.status-card__top { display: flex; justify-content: space-between; align-items: baseline; }
.status-card__top span { font-size: 11px; color: var(--ink-400); letter-spacing: .12em; }
.status-card__top strong { font-family: var(--font-serif); font-size: var(--fs-md); color: var(--ink-900); }
.status-card.is-ok strong { color: var(--pine); }
.status-card.is-rej strong { color: var(--cinnabar); }
.status-card p { margin-top: 8px; font-size: var(--fs-xs); line-height: 1.75; color: var(--ink-500); }

.guide-steps { display: flex; flex-direction: column; gap: 14px; }
.guide-steps li { display: grid; grid-template-columns: 30px minmax(0, 1fr); gap: 10px; padding-bottom: 14px; border-bottom: 1px solid var(--line-soft); }
.guide-steps li > span { font-family: var(--font-mono); font-size: 12px; color: var(--cinnabar); padding-top: 2px; }
.guide-steps strong { font-family: var(--font-serif); font-size: var(--fs-sm); color: var(--ink-900); }
.guide-steps p { margin-top: 4px; font-size: var(--fs-xs); line-height: 1.7; color: var(--ink-500); }

.apply__paper {
  background: var(--paper-50);
  border: 1px solid var(--line);
  border-top: 2px solid var(--ink-800);
  padding: clamp(24px, 3.2vw, 38px);
}
.fsec + .fsec { margin-top: 24px; padding-top: 24px; border-top: 1px solid var(--line-soft); }
.fsec h2 { font-size: var(--fs-lg); letter-spacing: .1em; margin-bottom: 18px; color: var(--ink-900); }
.frow { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 4px 22px; }
.upload-row { display: flex; gap: 10px; width: 100%; }
.url-input { flex: 1; }
.apply__ops { margin-top: 24px; padding-top: 20px; border-top: 1px solid var(--line-gold); display: flex; flex-wrap: wrap; gap: 14px; }

@media (max-width: 960px) {
  .apply__grid { grid-template-columns: 1fr; }
  .apply__guide { position: static; }
}
@media (max-width: 640px) {
  .frow { grid-template-columns: 1fr; }
  .upload-row { flex-direction: column; }
}
</style>
