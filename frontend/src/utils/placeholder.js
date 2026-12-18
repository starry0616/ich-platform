// 演示/退役图片判定工具
// 说明：本轮按第三阶段决策，前台不再展示此前 AI 生成的演示封面与两张孤立动漫图。
// 这些原始文件在 backend/uploads/ 下完整保留，不删除、不覆盖；此处仅做前台展示层拦截。
// 规则只作用于已登记的退役文件名与遗留目录，未来真实授权图片（含 /uploads/ 下其它文件）不受影响。

// AI 生成项目封面 p1.jpg ~ p13.jpg
const RETIRED_PROJECT_RE = /^p(1[0-3]?|[1-9])\.jpg$/i
// AI 生成横幅 b1.jpg ~ b3.jpg
const RETIRED_BANNER_RE = /^b[1-3]\.jpg$/i
// 遗留孤立动漫图所在目录（20261204）
const RETIRED_LEGACY_DIR_RE = /\/20261204\//i

function basename(url) {
  if (!url) return ''
  const u = String(url).split('?')[0]
  return u.split('/').pop() || ''
}

// 是否为已退役、不应在前台展示的演示/遗留图片
export function isRetiredDemoImage(url) {
  if (!url) return false
  const raw = String(url)
  const name = basename(raw)
  if (RETIRED_PROJECT_RE.test(name)) return true
  if (RETIRED_BANNER_RE.test(name)) return true
  if (RETIRED_LEGACY_DIR_RE.test(raw)) return true
  return false
}

// 是否应走统一占位图：空值或已退役图片
export function shouldUsePlaceholder(url) {
  return !url || isRetiredDemoImage(url)
}
