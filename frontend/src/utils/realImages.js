// 真实摄影素材前端映射（第三阶段：真实图片全站覆盖）
//
// 说明：
// - 本映射覆盖「非遗项目封面」「首页 Banner」「资讯文章封面」三类图片位；
//   活动演示数据与传承人头像不映射，继续走统一占位组件。
// - 项目/Banner 素材存放在后端 uploads/real/，资讯封面存放在 uploads/article/；
//   WebConfig 已将 /uploads/** 映射到 uploads 目录，前端以对应目录路径开头即可访问。
// - 素材来源作品页、作者/供图机构、发布日期、许可与核验状态，
//   详见 docs/ 下本阶段《真实图片接入与替换验收报告》；许可不明者一律标注「待核实」，
//   未取得书面授权前不视为可自由使用。
// - 映射优先于数据库既有封面；未登记真实图的项目/Banner 回退原封面（仍由占位判定拦截退役图）。

const REAL_DIR = '/uploads/real/'

// 项目 id -> 真实图文件名（id 与 data-h2-demo.sql 插入顺序一致）
export const PROJECT_IMAGES = {
  1: 'project-01-qinghua.jpg',      // 玉溪青花瓷烧制技艺
  3: 'project-03-dianju.jpg',        // 滇剧
  4: 'project-04-gaotai.jpg',       // 抬阁（通海高台）
  5: 'project-05-yixiu.jpg',        // 峨山彝族刺绣
  6: 'project-06-huoyaodai.jpg',    // 花腰傣服饰
  7: 'project-07-jingdezhen.png',    // 景德镇手工制瓷技艺
  8: 'project-08-zisha.jpg',        // 宜兴紫砂陶制作技艺
  9: 'project-09-dongge.png',       // 侗族大歌
  10: 'project-10-kunqu.png',       // 昆曲
  13: 'project-13-taiji.jpg',        // 太极拳（杨氏太极拳）
  14: 'project-14-guansuo.png',      // 关索戏
  16: 'project-16-kongque.jpg',      // 傣族孔雀舞
  17: 'project-17-yiju.jpg',         // 彝剧
  18: 'project-18-baiju.jpg',        // 白剧
  19: 'project-19-ashima.jpg',       // 阿诗玛
  20: 'project-20-yanhe.jpg',       // 彝族烟盒舞
  2: 'project-02-huadeng.jpg',       // 玉溪花灯戏
  11: 'project-11-jieqi.jpg',       // 农历二十四节气
  12: 'project-12-zhenfa.jpg',      // 中医诊法
  15: 'project-15-haicaiqiang.jpg', // 彝族海菜腔
  24: 'project-24-yinqi.jpg',      // 鹤庆银器锻制
  25: 'project-25-poshui.jpg',     // 傣族泼水节
  26: 'project-26-munao.jpg',      // 景颇族目瑙纵歌
  27: 'project-27-zaozhi.jpg',     // 傣族/纳西族手工造纸
  28: 'project-28-zhangha.jpg',    // 傣族章哈
  29: 'project-29-dongbahua.jpg',  // 纳西族东巴画
  30: 'project-30-huoba.jpg',      // 彝族火把节
  31: 'project-31-zhitao.jpg',     // 傣族慢轮制陶
  32: 'project-32-meige.jpg',      // 梅葛
  33: 'project-33-raosanling.jpg', // 白族绕三灵
  37: 'project-37-zhenjiu.jpg',    // 针灸
  39: 'project-39-duanwu.jpg',    // 端午节
  44: 'project-44-haozi.jpg',     // 山林号子
  46: 'project-46-pingtan.jpg',   // 苏州评弹
  47: 'project-47-kongzhu.jpg',    // 抖空竹
  50: 'project-50-yiyu.jpg',      // 藏医药浴法
  22: 'project-22-jianshui.jpg',      // 建水紫陶
  23: 'project-23-zharan.jpg',       // 白族扎染
  34: 'project-34-jingju.jpg',       // 京剧
  35: 'project-35-suxiu.jpg',       // 苏绣
  36: 'project-36-guqin.jpg',        // 古琴艺术
  38: 'project-38-xuanzhi.jpg',      // 宣纸制作技艺
  40: 'project-40-longquan.jpg',     // 龙泉青瓷烧制技艺
  41: 'project-41-jianzhi.jpg',      // 蔚县剪纸
  42: 'project-42-zaji.jpg',        // 吴桥杂技
  43: 'banner-4-baishe.jpg',         // 白蛇传传说
  45: 'banner-5-guozhuang.jpg',     // 藏族锅庄舞
  48: 'project-48-nianhua.jpg',       // 杨柳青木版年画
  49: 'project-49-kesi.jpg',          // 缂丝织造技艺
  51: 'project-51-mazu.jpg',         // 妈祖祭典
  52: 'project-52-puxianxi.jpg',     // 莆仙戏
  53: 'project-53-feige.jpg',        // 苗族飞歌
  54: 'project-54-yangge.jpg'        // 胶州秧歌（AI 写实兜底示意，非纪实照片）
}

// Banner id -> 真实图文件名
export const BANNER_IMAGES = {
  1: 'project-01-qinghua.jpg',      // 玉溪青花瓷烧制技艺
  2: 'banner-2-gaotai.jpg',          // 通海高台巡游展演
  3: 'banner-3-kunqu.png',           // 昆曲：百戏之祖
  4: 'banner-4-baishe.jpg',          // 白蛇传传说
  5: 'banner-5-guozhuang.jpg'       // 锅庄舞篝火联欢体验
}

// 资讯封面目录（AI 生成的资讯专属横版封面）
const ARTICLE_DIR = '/uploads/article/'

// 资讯文章 id -> 封面文件名（id 与 data-h2-demo.sql 已发布资讯顺序一致）
export const ARTICLE_IMAGES = {
  1: 'article-1.jpg',     // 玉溪青花瓷烧制技艺
  2: 'article-2.jpg',     // 通海高台（抬阁）
  3: 'article-3.jpg',     // 峨山彝族刺绣
  5: 'article-5.jpg',     // 非物质文化遗产法（政策文书）
  6: 'article-6.jpg',     // 第一批国家级非遗名录通知
  7: 'article-7.jpg',     // 第二批国家级非遗名录通知
  8: 'article-8.jpg',     // 第五批国家级非遗名录通知
  9: 'article-9.jpg',     // 文化和自然遗产日批复
  10: 'article-10.jpg',   // 建水紫陶
  11: 'article-11.jpg',   // 周城白族扎染
  12: 'article-12.jpg',   // 鹤庆银器锻制
  13: 'article-13.jpg',   // 傣族泼水节
  14: 'article-14.jpg',   // 景颇族目瑙纵歌
  15: 'article-15.jpg',   // 纳西族东巴纸与东巴画
  16: 'article-16.jpg',  // 彝族梅葛
  17: 'article-17.jpg',  // 古琴艺术
  18: 'article-18.jpg',  // 龙泉青瓷
  19: 'article-19.jpg',  // 白蛇传传说
  20: 'article-20.jpg',  // 藏族锅庄舞
  21: 'article-21.jpg',  // 苏州评弹
  22: 'article-22.jpg',  // 杨柳青木版年画
  23: 'article-23.jpg',  // 缂丝织造
  24: 'article-24.jpg',   // 藏医药浴法
  25: 'article-25.jpg',  // 妈祖祭典
  26: 'article-26.jpg',   // 莆仙戏
  27: 'article-27.jpg',   // 苗族飞歌
  28: 'article-28.jpg'    // 胶州秧歌
}

// 解析项目封面：有真实图用真实图，否则回退数据库 coverUrl
export function resolveProjectCover(project) {
  if (!project) return ''
  const file = PROJECT_IMAGES[project.id]
  if (file) return REAL_DIR + file
  return project.coverUrl || ''
}

// 解析 Banner 图：有真实图用真实图，否则回退数据库 imageUrl
export function resolveBannerImage(banner) {
  if (!banner) return ''
  const file = BANNER_IMAGES[banner.id]
  if (file) return REAL_DIR + file
  return banner.imageUrl || ''
}

// 解析资讯封面：有登记封面用 AI 专属封面，否则回退数据库 coverUrl
export function resolveArticleCover(article) {
  if (!article) return ''
  const file = ARTICLE_IMAGES[article.id]
  if (file) return ARTICLE_DIR + file
  return article.coverUrl || ''
}
