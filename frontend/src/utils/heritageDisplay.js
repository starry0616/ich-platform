// 前台展示层语义与视觉适配工具（仅用于前端呈现，不修改后端与数据库）
import { resolveProjectCover, resolveArticleCover } from './realImages'
import { shouldUsePlaceholder } from './placeholder'

/**
 * 清洗展示层中的演示标记（如“（示例数据）”“（平台演示档案）”），
 * 仅在界面文案层面去除标注前缀，保持真实非遗正文不变。
 */
export function cleanDisplayCopy(text) {
  if (!text) return ''
  return String(text)
    .replace(/[（(]\s*(?:示例数据|平台演示档案|演示数据|测试数据)\s*[）)]\s*/g, '')
    .replace(/\s{2,}/g, ' ')
    .trim()
}

/**
 * 已知本地真实项目图的分辨率与构图特征，用于防止低清图暴力拉伸
 * 以及防止竖幅刺绣/年画在横框中被截断主体。
 */
export const PROJECT_MEDIA_META = {
  1:  { w: 1200, h: 800,  orientation: 'landscape', lowRes: false, position: 'center' },
  2:  { w: 1200, h: 900,  orientation: 'landscape', lowRes: false, position: 'center' },
  3:  { w: 1216, h: 768,  orientation: 'landscape', lowRes: false, position: 'center' },
  4:  { w: 800,  h: 534,  orientation: 'landscape', lowRes: false, position: 'center 25%' },
  5:  { w: 371,  h: 1200, orientation: 'tall',      lowRes: true,  position: 'center 18%' },
  6:  { w: 600,  h: 400,  orientation: 'landscape', lowRes: true,  position: 'center 25%' },
  7:  { w: 830,  h: 553,  orientation: 'landscape', lowRes: false, position: 'center' },
  8:  { w: 400,  h: 256,  orientation: 'landscape', lowRes: true,  position: 'center' },
  9:  { w: 569,  h: 320,  orientation: 'landscape', lowRes: true,  position: 'center' },
  10: { w: 277,  h: 187,  orientation: 'landscape', lowRes: true,  position: 'center' },
  11: { w: 1200, h: 900,  orientation: 'landscape', lowRes: false, position: 'center' },
  12: { w: 1200, h: 900,  orientation: 'landscape', lowRes: false, position: 'center' },
  13: { w: 1280, h: 757,  orientation: 'landscape', lowRes: false, position: 'center' },
  34: { w: 2048, h: 1536, orientation: 'landscape', lowRes: false, position: 'center' },
  35: { w: 800,  h: 1200, orientation: 'portrait',  lowRes: false, position: 'center 20%' },
  48: { w: 823,  h: 1200, orientation: 'portrait',  lowRes: false, position: 'center 20%' },
  49: { w: 659,  h: 1200, orientation: 'portrait',  lowRes: false, position: 'center 20%' },
  51: { w: 1280, h: 1707, orientation: 'portrait',  lowRes: false, position: 'center 20%' }
}

export function getProjectMediaMeta(project) {
  const id = project && project.id
  return PROJECT_MEDIA_META[id] || { w: 1200, h: 800, orientation: 'landscape', lowRes: false, position: 'center' }
}

// 项目 -> 配套作坊/生态图版（已有本地 1280x720 素材，用于展厅展柜与传承人技艺实景）
const PROJECT_WORKSHOP_PLATES = {
  1:  { url: '/uploads/article/article-1.jpg',  caption: '玉溪青花瓷 · 手工青花绘纹作坊资料图' },
  4:  { url: '/uploads/article/article-2.jpg',  caption: '通海高台 · 街头抬阁巡游资料图' },
  5:  { url: '/uploads/article/article-3.jpg',  caption: '峨山彝族刺绣 · 手工挑花刺绣资料图' },
  7:  { url: '/uploads/article/article-18.jpg', caption: '传统制瓷 · 窑作器物工艺资料图' },
  8:  { url: '/uploads/article/article-10.jpg', caption: '传统制陶 · 手工拍打成型资料图' },
  10: { url: '/uploads/real/project-34-jingju.jpg', caption: '传统戏台 · 戏曲演出舞台资料图' },
  22: { url: '/uploads/article/article-10.jpg', caption: '建水紫陶 · 刻填打磨资料图' },
  23: { url: '/uploads/article/article-11.jpg', caption: '白族扎染 · 蓝靛浸染资料图' },
  36: { url: '/uploads/article/article-17.jpg', caption: '古琴艺术 · 琴室抚琴资料图' }
}

export function resolveProjectWorkshopPlate(project) {
  if (!project) return null
  return PROJECT_WORKSHOP_PLATES[project.id] || null
}

/**
 * 解析传承人主视觉：
 * 1) 若后端有真实 avatar，优先展示本人肖像；
 * 2) 若 avatar 为空，不渲染空白或假首字圆，改用对应技艺的作坊/展演实景图版，
 *    并显式标记 caption 与 isPortrait=false，诚实区分「技艺实景」与「个人肖像」。
 */
export function resolveInheritorVisual(inheritor) {
  if (!inheritor) return { url: '', caption: '', isPortrait: false, position: 'center' }
  if (inheritor.avatar && !shouldUsePlaceholder(inheritor.avatar)) {
    return {
      url: inheritor.avatar,
      caption: `${inheritor.name} · 传承人肖像`,
      isPortrait: true,
      position: 'center top'
    }
  }
  const craft = String(inheritor.projectName || '')
  const rel = Array.isArray(inheritor.relatedProjects) ? inheritor.relatedProjects[0] : null
  const pid = inheritor.projectId || (rel && rel.id)

  if (pid === 1 || craft.includes('青花')) {
    return {
      url: '/uploads/article/article-1.jpg',
      caption: '技艺实景 · 玉溪青花瓷手绘工序',
      isPortrait: false,
      position: '42% center'
    }
  }
  if (pid === 5 || craft.includes('刺绣') || craft.includes('彝族')) {
    return {
      url: '/uploads/article/article-3.jpg',
      caption: '技艺实景 · 峨山彝族手工刺绣',
      isPortrait: false,
      position: '38% center'
    }
  }
  if (pid === 4 || craft.includes('高台') || craft.includes('抬阁')) {
    return {
      url: '/uploads/article/article-2.jpg',
      caption: '技艺实景 · 通海高台民俗巡游',
      isPortrait: false,
      position: 'center 25%'
    }
  }
  if (pid) {
    const cover = resolveProjectCover({ id: pid, coverUrl: rel && rel.coverUrl })
    if (cover && !shouldUsePlaceholder(cover)) {
      return {
        url: cover,
        caption: `代表项目 · ${craft || '非遗馆藏'}`,
        isPortrait: false,
        position: 'center'
      }
    }
  }
  return { url: '', caption: '', isPortrait: false, position: 'center' }
}

/**
 * 传承人年表节点（严格依据已有真实字段推导，缺项跳过，不编造履历）
 */
export function buildInheritorTimeline(inheritor) {
  if (!inheritor) return []
  const items = []
  const currentYear = new Date().getFullYear()
  if (inheritor.birthYear) {
    items.push({
      year: String(inheritor.birthYear),
      label: '生年记事',
      detail: `出生于 ${inheritor.region || '当地'}，与地方传统技艺结缘。`
    })
  }
  if (inheritor.craftYears) {
    const startYear = currentYear - Number(inheritor.craftYears)
    items.push({
      year: `约 ${startYear}`,
      label: '入行学艺',
      detail: `投身「${inheritor.projectName || '非遗技艺'}」实践，迄今坚守 ${inheritor.craftYears} 年。`
    })
  }
  const rel = Array.isArray(inheritor.relatedProjects) ? inheritor.relatedProjects[0] : null
  if (rel && rel.announceYear) {
    items.push({
      year: String(rel.announceYear),
      label: '名录公布',
      detail: `所承项目「${rel.projectName || inheritor.projectName}」列入代表性项目名录。`
    })
  }
  if (inheritor.certNo) {
    const lvlMap = { 1: '国家级', 2: '省级', 3: '市级', 4: '县级' }
    const lvl = lvlMap[inheritor.level] || ''
    items.push({
      year: '在册传承',
      label: `${lvl}代表性传承人`,
      detail: `证书编号 ${inheritor.certNo}，持续开展技艺传授与活态展示。`
    })
  }
  return items
}

/**
 * 项目详情「观展导览 · 技艺脉络」：
 * 严格依据项目所属门类与真实摘要生成可读结构，不杜撰虚构历史事件。
 */
export function buildProjectExhibitionSteps(project) {
  if (!project) return []
  const name = String(project.projectName || '')
  const cat = String(project.categoryName || '')
  const summary = cleanDisplayCopy(project.summary || '')

  if (name.includes('青花') || name.includes('制瓷') || name.includes('青瓷')) {
    return [
      { step: '壹', name: '选矿练泥', desc: '甄选本土高岭土与瓷石，淘洗陈腐、揉泥排空，使坯泥细腻柔韧。' },
      { step: '贰', name: '拉坯利坯', desc: '轮制拉出器物雏形，半干后以利坯刀修整器壁厚薄与圈足弧度。' },
      { step: '叁', name: '青花绘纹', desc: '以传统钴料在素坯上勾线分水，花鸟山水随笔锋浓淡生韵。' },
      { step: '肆', name: '施釉装匣', desc: '浸釉或吹釉使器表匀净，装入匣钵以隔绝窑火落灰。' },
      { step: '伍', name: '高温烧成', desc: '入窑控温一次烧成，釉色青中泛蓝、温润透亮。' }
    ]
  }
  if (name.includes('紫砂') || name.includes('紫陶') || name.includes('制陶')) {
    return [
      { step: '壹', name: '采泥陈腐', desc: '取当地特有陶土风化粉碎、过筛调和并长期陈腐养泥。' },
      { step: '贰', name: '拍打成型', desc: '以泥片拍打镶接或慢轮盘筑成型，讲究器型端庄匀称。' },
      { step: '叁', name: '修整铭刻', desc: '精修口盖流把，或施以阴刻填泥装饰，气韵古朴。' },
      { step: '肆', name: '入窑烧炼', desc: '控温窑变烧成，成品透气性佳、叩之有金石之声。' }
    ]
  }
  if (name.includes('刺绣') || name.includes('苏绣') || name.includes('服饰') || name.includes('扎染') || cat.includes('美术')) {
    return [
      { step: '壹', name: '取象构图', desc: '从山川草木、日月花鸟与族群记忆中提炼吉祥纹样。' },
      { step: '贰', name: '备料设色', desc: '选配棉麻丝线或天然草木染材，形成明快沉稳的色彩层级。' },
      { step: '叁', name: '针法走线', desc: '综合挑花、平绣、盘金、绞缬等传统手法，针脚细密均匀。' },
      { step: '肆', name: '成衣器用', desc: '融入节庆盛装与日常织物，成为穿戴在身上的文化谱系。' }
    ]
  }
  if (cat.includes('戏剧') || name.includes('昆曲') || name.includes('滇剧') || name.includes('花灯')) {
    return [
      { step: '壹', name: '声腔板式', desc: '以地方传统曲牌与板腔为核心，依字行腔、抑扬顿挫。' },
      { step: '贰', name: '行当程式', desc: '生旦净丑分工严谨，唱念做打皆有世代相传的规范法度。' },
      { step: '叁', name: '服饰砌末', desc: '戏装脸谱与舞台器物高度写意，一桌二椅即可化生万象。' },
      { step: '肆', name: '经典剧目', desc: '以历代传演剧目承载地方审美与礼俗，在舞台上活态延续。' }
    ]
  }
  if (cat.includes('音乐') || name.includes('大歌') || name.includes('古琴')) {
    return [
      { step: '壹', name: '音律调式', desc: '保留原生民间多声部或传统五声音阶体系，声韵自然谐和。' },
      { step: '贰', name: '口传心授', desc: '依托歌师与乐人世代口耳相传，以歌记史、以乐抒情。' },
      { step: '叁', name: '场域共鸣', desc: '与节庆聚会、鼓楼歌堂或文人雅集相伴而生，人声与自然呼应。' },
      { step: '肆', name: '活态录存', desc: '借助数字化采集与传习展示，让古老声景被更多当代听众听见。' }
    ]
  }
  if (cat.includes('医药') || name.includes('中医')) {
    return [
      { step: '壹', name: '整体辨证', desc: '以阴阳五行与藏象经络为理论基础，四诊合参审证求因。' },
      { step: '贰', name: '理法方药', desc: '结合针灸、推拿、汤液或炮制技艺，因人因时因地施治。' },
      { step: '叁', name: '师承临证', desc: '注重跟师临诊与典籍研读并重，在临床实践中薪火相传。' },
      { step: '肆', name: '治未病观', desc: '将顺时养生融入起居饮食，体现东方生命智慧。' }
    ]
  }
  if (cat.includes('体育') || name.includes('太极')) {
    return [
      { step: '壹', name: '身法桩功', desc: '讲究中正安舒、松静自然，以呼吸吐纳引导周身劲力。' },
      { step: '贰', name: '招式套路', desc: '以掤捋挤按等核心技法串连成势，动静相兼、刚柔相济。' },
      { step: '叁', name: '推手体悟', desc: '在双人听劲化劲中领会借力打力与中和之道。' },
      { step: '肆', name: '修身传习', desc: '兼顾技击原理与康养价值，在日常习练中代代延续。' }
    ]
  }
  if (cat.includes('民俗') || name.includes('高台') || name.includes('节气')) {
    return [
      { step: '壹', name: '时令缘起', desc: '源于先民对天时物候与乡土礼俗的长期观察与共同记忆。' },
      { step: '贰', name: '器作筹备', desc: '邻里匠人协力扎制器具、备齐仪仗或顺时筹措节物。' },
      { step: '叁', name: '展演仪程', desc: '于街巷广场或时节节点展开巡游展演与民俗共庆，凝聚乡情。' },
      { step: '肆', name: '当代传承', desc: '依托地方保护单位与社区参与，让传统仪礼在当下焕发活力。' }
    ]
  }
  return [
    { step: '壹', name: '源流考据', desc: summary || `植根于${project.region || '本土'}文化土壤，形成鲜明地域风貌。` },
    { step: '贰', name: '核心技法', desc: `围绕「${name}」形成系统技艺规范与审美范式。` },
    { step: '叁', name: '保护体系', desc: `由${project.protectionUnit || '地方非遗保护机构'}开展档案整理与传习保护。` },
    { step: '肆', name: '当代转化', desc: '通过数字展陈、体验课堂与公众互动走进当代生活。' }
  ]
}

/**
 * 活动详情「你会经历什么」参与流程（按真实 startTime / endTime 与活动类型切分时段）
 */
export function buildActivityItinerary(activity) {
  if (!activity) return []
  const start = activity.startTime ? new Date(activity.startTime) : null
  const end = activity.endTime ? new Date(activity.endTime) : null
  const validRange = start && !isNaN(start.getTime()) && end && !isNaN(end.getTime()) && end > start

  const fmtClock = (ms) => {
    const d = new Date(ms)
    return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
  }

  const slots = validRange
    ? [0, 0.15, 0.45, 0.82].map((ratio) => fmtClock(start.getTime() + (end.getTime() - start.getTime()) * ratio))
    : ['第一段', '第二段', '第三段', '尾声']

  const addr = activity.address || '活动场地'
  const inh = activity.inheritorName ? `由传承人 ${activity.inheritorName} 亲临引导` : '由现场导师带队讲解'
  const t = Number(activity.activityType)

  if (t === 2) {
    return [
      { time: slots[0], title: '签到核销 · 领取材料', desc: `凭「我的报名」中的报名编号在 ${addr} 签到，领取工具与基础耗材。` },
      { time: slots[1], title: '技艺导赏 · 现场示范', desc: `${inh}，拆解核心手法、材料特性与操作要领。` },
      { time: slots[2], title: '动手实践 · 沉浸体验', desc: '跟随节奏亲手完成一件主题体验作品，导师全程巡场指导。' },
      { time: slots[3], title: '交流点评 · 留影带走', desc: '互赏作品、交流心得，整理个人成果并完成活动签退。' }
    ]
  }
  if (t === 3) {
    return [
      { time: slots[0], title: '入场签到 · 领取讲义', desc: `前往 ${addr} 凭报名编号核销入座，领取本期主题资料。` },
      { time: slots[1], title: '主题讲授 · 脉络梳理', desc: `${inh}，结合真实馆藏影像与实物样本展开系统讲解。` },
      { time: slots[2], title: '案例赏析 · 细节拆解', desc: '近距离观摩代表性器物或文献案例，解析背后工艺与文化语境。' },
      { time: slots[3], title: '互动问答 · 交流合影', desc: '面向听众开放现场提问与延伸阅读推荐。' }
    ]
  }
  if (t === 1) {
    return [
      { time: slots[0], title: '观众集结 · 现场核销', desc: `于 ${addr} 验票入场，提前了解本期展演节目与看点。` },
      { time: slots[1], title: '开场序幕 · 仪程启幕', desc: `${inh}，以传统礼乐与开场剧目拉开活态展演帷幕。` },
      { time: slots[2], title: '核心展演 · 绝活呈现', desc: '集中呈现代表性巡游、唱腔或身段绝技，感受现场张力。' },
      { time: slots[3], title: '近距互动 · 留念散场', desc: '演后开放观众近距离观摩道具服饰并与演职团队交流。' }
    ]
  }
  return [
    { time: slots[0], title: '预约核销 · 步入展厅', desc: `在 ${addr} 出示报名编号核验入场，领取导览手册。` },
    { time: slots[1], title: '策展导览 · 重点赏析', desc: `${inh}，串联核心展品脉络与工艺细节。` },
    { time: slots[2], title: '自由观展 · 互动打卡', desc: '细览图文档案与代表性器物，可结合平台 AI 问询延伸了解。' },
    { time: slots[3], title: '留墨反馈 · 结束行程', desc: '分享观展体会，收藏感兴趣的项目档案。' }
  ]
}

/**
 * 活动主视觉（区分真实项目资料图与无图讲座的排印票面）
 */
export function resolveActivityVisual(activity, matchedArticle) {
  if (!activity) return { url: '', caption: '', isTicketGraphic: true }
  const pid = activity.projectId
  if (pid) {
    const workshop = PROJECT_WORKSHOP_PLATES[pid]
    const pMeta = PROJECT_MEDIA_META[pid]
    if (workshop && (Number(activity.activityType) === 2 || (pMeta && (pMeta.orientation === 'tall' || pMeta.lowRes)))) {
      return {
        url: workshop.url,
        caption: `活动资料图 · ${activity.projectName || '非遗技艺体验'}`,
        isTicketGraphic: false
      }
    }
    const pCover = resolveProjectCover({ id: pid })
    if (pCover && !shouldUsePlaceholder(pCover)) {
      return {
        url: pCover,
        caption: `项目资料图 · ${activity.projectName || activity.title}`,
        isTicketGraphic: false
      }
    }
  }
  if (matchedArticle) {
    const aCover = resolveArticleCover(matchedArticle)
    if (aCover && !shouldUsePlaceholder(aCover)) {
      return {
        url: aCover,
        caption: `关联资料图 · ${matchedArticle.title}`,
        isTicketGraphic: false
      }
    }
  }
  return { url: '', caption: '', isTicketGraphic: true }
}
