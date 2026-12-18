# 节点 D：统一占位组件接入与 AI 图片退役验收报告

> 阶段：第三阶段图片优化 · 第二步（全站退役 AI 图片并接入统一占位组件）
> 口径：套 A「纸韵金纹」统一用于项目卡片、资讯卡片、活动卡片与首页 Banner；套 B 样稿保留不接入。
> 约束遵守：只改前端展示层与必要 SVG/占位资源；未改后端业务逻辑、数据库结构与 MySQL 种子；未执行任何 Git 写操作；未清理 `frontend/.tmp-build/`。

## 一、改造范围

### 1. 新增文件（2 个）

| 文件 | 作用 |
|---|---|
| `frontend/src/components/IchPlaceholder.vue` | 统一非遗占位图组件。支持 `4:3`（竖卡）、`16:9`（横卡/详情主图）、`2.4:1`（首页 Banner）三种比例；`mini` 模式用于列表内小缩略图。动态注入项目/资讯/活动名称首字、门类标签；占位说明固定为「实景图片待补充」。 |
| `frontend/src/utils/placeholder.js` | 退役演示/遗留图片判定工具。`isRetiredDemoImage(url)` 识别 p1–p13.jpg、b1–b3.jpg 及 `20261204/` 目录遗留动漫图；`shouldUsePlaceholder(url)` 空值或命中退役名单时走占位。 |

### 2. 修改文件（9 个，均为前端展示接入）

| 文件 | 接入位置 | 比例 / 模式 |
|---|---|---|
| `frontend/src/views/home/Home.vue` | 首页 Banner、热门项目卡片、最新资讯卡片 | Banner 2.4:1；项目 4:3；资讯 16:9 |
| `frontend/src/views/project/ProjectList.vue` | 项目列表卡片 | 4:3 |
| `frontend/src/views/project/ProjectDetail.vue` | 项目主图、关联体验活动缩略图 | 主图 16:9；关联活动 mini |
| `frontend/src/views/article/ArticleList.vue` | 资讯列表卡片 | 16:9 |
| `frontend/src/views/article/ArticleDetail.vue` | 资讯主图 | 16:9 |
| `frontend/src/views/activity/ActivityList.vue` | 活动列表卡片 | 4:3 |
| `frontend/src/views/activity/ActivityDetail.vue` | 活动主图 | 16:9 |
| `frontend/src/views/inheritor/InheritorDetail.vue` | 传承人详情关联活动缩略图 | mini |
| `frontend/src/views/admin/AdminBanners.vue` | 后台横幅列表缩略图退役拦截 | 后台缩略，不接装饰占位 |

### 3. 未改动项（确认）

- 后端 Java 代码、表结构、MyBatis 映射、MySQL 种子脚本（`sql/00_schema.sql`、`10_ich_seed_data.sql`、`11_ich_project_inheritor.sql`）均未修改。
- H2 演示脚本 `data-h2-demo.sql` 为节点 B 遗留改动，本轮未再改动。
- 传承人、用户头像继续使用文字首字头像，未接入人像占位；传承人表无人像照片字段。
- 演示资讯、演示活动统一走占位图，未复用项目实景图，未冒充真实新闻/活动照片。
- 套 B「黛青云纹」样稿文件保留于 `docs/placeholders/`，未接入前端。

## 二、比例分配（不强制裁切变形）

| 场景 | 比例 | 组件模式 |
|---|---|---|
| 项目卡片（列表/首页热门） | 4:3 | normal |
| 活动卡片（列表/首页） | 4:3 | normal |
| 资讯卡片（列表/首页） | 16:9 | normal |
| 项目/资讯/活动详情主图 | 16:9 | normal |
| 首页 Banner | 2.4:1 | normal |
| 列表/详情内关联活动小缩略图 | 16:9 | mini |

## 三、构建结果

- 命令：`npm run build`（Vite 5.4.21，Node v22.23.2，npm 10.9.8）
- 结果：✓ 1748 个模块转换成功，✓ built in 9.48s，无编译错误、无构建告警。
- 产物：`frontend/dist/`，含 `IchPlaceholder` 组件与 `placeholder` 工具独立分包。
- 备注：构建时 esbuild 临时目录在系统 Temp 下存在占用/权限拒绝，已将 `TMP/TEMP/TMPDIR` 重定向到 `frontend/.tmp-build/esbuild-tmp` 后构建通过；`.tmp-build/` 未清理。

## 四、页面与响应式核查

运行环境：后端 H2 实例（8080），前端 Vite 开发实例（5174）。

### 1. 逐页核查（移动端视口 511px 宽）

| 页面 | 核查结果 |
|---|---|
| 首页 | Banner 占位、热门项目卡片、资讯卡片占位正常；代表性传承人为文字首字头像；活动卡片为日期块，无封面图。 |
| 项目列表 | 4:3 竖卡占位，首字/门类/名称/说明完整。 |
| 项目详情 | 主图 16:9 占位；关联活动 mini 缩略图正常。 |
| 资讯列表 | 16:9 横卡占位正常。 |
| 资讯详情 | 主图 16:9 占位正常。 |
| 活动列表 | 4:3 竖卡占位正常。 |
| 活动详情 | 主图 16:9 占位正常。 |
| 传承人列表 | 文字首字头像，无人像图。 |
| 传承人详情 | 文字头像；关联活动 mini 缩略图正常。 |

### 2. 桌面宽度（1280px）

- 顶部导航横排、统计卡片横排、项目卡片三列栅格正常；占位卡片内长名称（如「宜兴紫砂陶制作技艺」）正常显示，无文字溢出或裁切。

### 3. 运行时网络核查

- 前台页面未再发起任何指向 `p1–p13.jpg`、`b1–b3.jpg` 的图片请求；页面媒体请求为空。
- 浏览器控制台无前端报错/告警。

## 五、原始素材保留确认

- 退役 AI 图片 16 张全部保留于 `backend/uploads/`：`p1.jpg`–`p13.jpg`、`b1.jpg`–`b3.jpg`，未删除、未覆盖。
- 孤立遗留动漫图 2 张保留于 `backend/uploads/20261204/`，未启用、未删除。

## 六、Git 工作区状态

- HEAD 未变化：`0375f7e82971c7dfff3d05167e2876e2b61512a2`。
- 本轮未执行 `add / commit / push / reset / checkout / clean` 等任何 Git 写操作。
- 工作区中其余 `M` 文件为第一、二阶段遗留未提交成果，本轮未触碰。

## 七、遗留与未闭环项（转入后续阶段）

1. **真实图片来源复核（第三步）**：当前环境无法访问 Wikimedia Commons 等开放图库；待网络可访问时逐张核对原始来源、作者、许可类型、署名要求与授权条件，不能确认许可的图片不使用。
2. H2 内存库为旧版数据快照；节点 B 补充的真实项目/传承人以源码脚本与后续数据库为准。
3. 白剧保护单位、张玉英出生年份/批次/编号等个别字段仍待官方名录终核（见节点 A/B 报告）。

## 八、截图留存

核查截图存放于 `.review/step2-shots/`（移动端视口 511px，桌面视口 1280px）：

**移动端**
- `mobile-home.png`：首页 Banner 占位、统计、门类卡片
- `mobile-projects-list.png`：项目列表 4:3 竖卡
- `mobile-project-detail.png`：项目详情主图 16:9
- `mobile-project4-relact.png`：项目 4 关联体验活动 mini 缩略图
- `mobile-articles-list.png`：资讯列表 16:9 横卡
- `mobile-article-detail.png`：资讯详情主图 16:9
- `mobile-activities-list.png`：活动列表 4:3 竖卡
- `mobile-activity-detail.png`：活动详情主图 16:9
- `mobile-inheritors-list.png`：传承人列表文字首字头像
- `mobile-inheritor-detail.png`：传承人详情文字头像 + 主理活动 mini 缩略图

**桌面端**
- `desktop-home.png`：首页导航横排、统计横排、多列栅格
- 项目列表桌面三列栅格与长名称显示见本轮核查记录（`projects-desktop-chrome.png`，临时目录）。
