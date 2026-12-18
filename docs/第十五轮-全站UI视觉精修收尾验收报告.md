# 第十五轮：全站 UI 视觉精修收尾验收报告

> 项目：基于 Spring Boot 与 Vue 的非遗文化传承与互动平台（ich-platform）
> 日期：2026-10-21
> 范围：对第十四轮全站 UI 视觉精修做最后一轮针对性验收。在真实浏览器视口下核查桌面 1440×900（前台首页 / 列表 / 详情 / AI 问答、后台仪表盘 / 管理列表）与手机 375×812（导航 / 卡片 / 图片 / 分页 / 表格 / 后台菜单 / 横向溢出 / 错位），以及后台项目管理新增 / 编辑弹窗；发现问题先记录截图与位置，再做最小范围修复。
> 边界：不重新设计、不做大规模修改；不改业务逻辑、接口、数据库、演示数据与 AI 功能；不执行 Git 提交 / 推送 / 切分支 / 清理 / 覆盖；保留既有未提交工作、`.review/`、`.tmp-build/` 与历史备份。

---

## 一、验收结论总览

| 验收维度 | 视口 | 结果 | 说明 |
|---|---|---|---|
| 前台首页 | 1440×900 / 375×812 | ✅ 通过 | 导航、Banner、统计卡、门类卡片对齐规整；手机端导航折叠为汉堡 + 头像，统计卡 3+2 两行、门类双列，无整页横向溢出 |
| 前台项目列表 | 1440×900 / 375×812 | ✅ 通过 | 筛选区、卡片网格、分页在两档视口下堆叠正常 |
| 前台项目详情 | 1440×900 / 375×812 | ✅ 通过 | 桌面两栏；≤900px 侧栏单列下移，图片与正文无错位 |
| AI 问答页 | 1440×900 | ✅ 通过 | 欢迎语、会话区、输入区布局正常；本轮未复测真实 GLM 在线对话（见「未验证项」） |
| 后台仪表盘 | 1440×900 / 375×812 | ✅ 通过 | 统计卡深色数字、白底细边；手机端菜单抽屉化，顶栏无重叠 |
| 后台项目管理列表 | 1440×900 | ✅ 通过 | 表格按钮组、操作列、分页对齐规整 |
| 后台项目管理列表 | 375×812 | ⚠️ 发现问题 → ✅ 已修复复测通过 | 见 P1、P2 |
| 后台新增项目弹窗 | 1440×900 / 375×812 | ⚠️ 发现问题 → ✅ 已修复复测通过 | 见 P3 |
| 后台编辑项目弹窗 | — | ⛔ 未验证 | 当前代码无编辑入口 / 编辑弹窗，无可测对象（见「未验证项」） |
| 生产构建 | — | ✅ 通过 | `npm run build` exit 0，1749 模块，9.62s |

> 本轮共记录 3 项窄屏问题（P1 后台表格裁切、P2 后台顶栏文字重叠、P3 弹窗窄屏裁切与 footer 不可达），均为纯样式最小修复，未触及组件逻辑、接口与数据。

---

## 二、验收环境与方法

### 2.1 运行环境

- 前端：Vue 3.4.27 + Element Plus 2.7.5 + Pinia + Vite 5.4.21，Node v22.23.2 / npm 10.9.8。
- 后端：Spring Boot 3.2.5 / Java 17 / H2 内存库，端口 8080；演示账号 `admin/123456`。
- 验收期间前端 dev 实例曾运行于 5173 / 5174；构建前已停止这两个 dev 实例与残留 esbuild 服务以释放内存，后端 8080 未中断。

### 2.2 视口实测方式

- 本机可用的内置浏览器（GAC `bu.cdp`）其 Page / Runtime 级 CDP 会话返回 `-32001 Session with given id not found`，不可用于视口切换；其内置视口固定 718px，本轮**未**用它的固定视口结果代替验收。
- 本轮改用独立 Chrome 158（`--remote-debugging-port=9333` + 独立 user-data-dir），由 Node 内置 `WebSocket` / `fetch` 直连 CDP，通过 `Emulation.setDeviceMetricsOverride` 设定真实视口，并回读 `innerWidth / innerHeight` 与 `documentElement.scrollWidth` 复核：
  - 桌面档：`innerWidth=1440, innerHeight=900`；
  - 手机档：`innerWidth=375, innerHeight=812`。
- 每页先做溢出诊断（`overflow`、`scrollWidth` vs `clientWidth`），再截图人工复核导航、卡片、图片、分页、表格、菜单与错位情况。

### 2.3 溢出判定口径

- 整页横向溢出：`documentElement.scrollWidth > innerWidth` 且 `overflowX` 未隐藏时判为溢出。
- 后台表格：宽表允许在卡片容器内部横向滚动（容器 `overflow-x: auto`），不允许整页横向溢出，也不允许固定操作列悬浮压在名称列上。

---

## 三、1440×900 桌面批次实测

| 页面 | 路由 | 整页溢出诊断 | 复核结论 |
|---|---|---|---|
| 前台首页 | `/` | `overflow:false`，`scrollWidth≈1432/1440` | ✅ 顶部导航、Banner 轮播、五张统计卡、十大门类卡片对齐规整 |
| 前台项目列表 | `/projects` | 无整页溢出 | ✅ 筛选区、卡片网格、分页正常 |
| 前台项目详情 | `/projects/54` | 无整页溢出 | ✅ 左正文右信息栏两栏对齐，图片与标签正常 |
| AI 问答 | `/ai` | 无整页溢出 | ✅ 欢迎语、示例、会话区、输入区布局正常 |
| 后台仪表盘 | `/admin` | 无整页溢出 | ✅ 统计卡深色数字、白底细边；侧栏菜单与主区对齐 |
| 后台项目列表 | `/admin/projects` | 无整页溢出 | ✅ 表头、行内按钮组（通过 / 驳回 / 上架 / 下架 / 删除）、分页对齐规整 |

> 首页轮播未激活 slide 定位在屏外，属于轮播组件正常行为，不作为缺陷记录。

### 桌面批次截图

| 页面 | 截图路径（`.review/ui/round15/` 下） |
|---|---|
| 首页连通探针 | `probe-1440.png` |
| 前台首页 | `d1440-home.png` |
| 前台项目列表 | `d1440-projects.png` |
| 前台项目详情 | `d1440-detail.png` |
| AI 问答 | `d1440-ai.png` |
| 后台仪表盘 | `d1440-admin.png` |
| 后台项目列表 | `d1440-admin-projects.png` |

---

## 四、375×812 手机批次实测

### 4.1 通过项

| 页面 | 复核结论 | 截图 |
|---|---|---|
| 前台首页 | 导航折叠为 logo + 汉堡 + 消息 + 头像下拉；统计卡 3+2 两行；门类双列；无整页横向溢出 | `m375-home.png` |
| 前台项目列表 | 筛选控件全宽堆叠，卡片单列 / 双列堆叠，分页可换行 | `m375-projects.png` |
| 前台项目详情 | 信息侧栏 ≤900px 单列下移，图片与正文无错位 | `m375-detail.png` |
| 后台仪表盘 | 侧栏抽屉化；顶栏窄屏隐藏标题与昵称文字后单行不重叠 | `m375-admin-fix.png` |
| 后台项目列表（修复后） | 宽表在卡片容器内横向滚动；滚到右侧后收藏量 / 操作列完整可见，按钮分组清晰；整页 `scrollWidth=375` 无溢出 | `m375-admin-projects-fix.png`、`m375-admin-projects-scroll.png` |

### 4.2 修复前留档截图

| 问题对应 | 修复前截图 |
|---|---|
| 后台仪表盘顶栏文字换行重叠 | `m375-admin.png` |
| 后台项目列表表格裁切、操作列悬浮压名称 | `m375-admin-projects.png` |
| 弹窗窄屏第二列出屏、footer 不可达 | `m375-dialog.png` |

---

## 五、发现的问题与最小范围修复

> 三处修复均为纯样式（CSS / 组件 scoped 样式），未改动任何 Vue 方法、接口调用、表单字段、演示数据或 AI 逻辑。

### P1 后台项目列表：窄屏表格被裁切、固定操作列悬浮压名称

- **位置**：`/admin/projects`，375×812。
- **现象（修复前）**：表格容器宽约 310px，`body-wrapper` 不产生横向滚动且 `overflowX:hidden`，列总宽约 950px 被裁切；`fixed="right"` 的操作列脱离主表悬浮，压在项目名称上。诊断列位：ID x33/w60、名称 x93/w200、门类 x293/w110、级别 x403/w90、浏览 x493/w80、收藏 x573/w80、状态 x653/w100、操作 x112/w230。
- **修复**（`frontend/src/assets/styles/global.css`，≤768px 媒体块）：
  - `.el-card__body { overflow-x: auto; }`
  - `.el-card__body .el-table { min-width: 860px; }`
- **复测（修复后）**：表格外层 card body `scrollWidth=900 / clientWidth=350`、`overflow-x=auto`；横向滚到 `scrollLeft≈550` 后收藏量与操作列完整可见，通过 / 驳回 / 上架 / 下架 / 删除分组清晰；整页 `documentElement.scrollWidth=375`，无整页横向溢出。截图 `m375-admin-projects-fix.png`、`m375-admin-projects-scroll.png`。

### P2 后台顶栏：窄屏标题与昵称换行重叠拥挤

- **位置**：后台布局顶栏，375×812。
- **现象（修复前）**：标题「非遗文化传承与互动平台 · 管理后台」在 375 下换行成两行，与右侧「平台管理员」昵称区拥挤重叠。
- **修复**（`frontend/src/components/AdminLayout.vue`，`@media (max-width:900px)` 内）：
  - `.header-title { display: none; }`
  - `.admin-user > span { display: none; }`（仅隐藏昵称文字，保留头像与下拉箭头；桌面端保持原样）
- **复测（修复后）**：顶栏只剩汉堡 / 菜单按钮、头像与箭头，单行排布，无换行重叠。截图 `m375-admin-fix.png`。

### P3 后台新增项目弹窗：窄屏第二列出屏、底部按钮不可达

- **位置**：`/admin/projects` → 「新增项目」弹窗，375×812。
- **现象（修复前）**：弹窗 `width="720px"` 固定，375 下第二列（项目编号 / 级别 / 批次 / 项目类型）被裁出屏；弹窗 body 未设纵向滚动，footer「取消 / 保存（直接发布）」被推出视口不可达（`footerTop=1159`、`bodyScrollable=false`、`bodyOx=visible`）。
- **修复**：
  - `frontend/src/assets/styles/global.css`
    - 全局弹窗规范：`.el-overlay-dialog` 弹性居中；`.el-dialog` 限高 `calc(100vh - 32px)`、`display:flex; flex-direction:column`；header / footer `flex:0 0 auto`；body `flex:1 1 auto; overflow-y:auto`。
    - ≤768px：`.el-dialog { width: calc(100vw - 24px) !important; max-width:720px; margin:12px auto; max-height:calc(100vh - 24px); }`；`.el-dialog .el-row { flex-direction:column; }`；`.el-dialog .el-row .el-col { max-width:100%; flex:0 0 100%; }`；`.upload-row { flex-wrap:wrap; }`；`.upload-row .url-input { flex:1 1 100%; }`。
  - `frontend/src/views/admin/AdminProjects.vue`（scoped 内补同名窄屏规则，因全局规则被 scoped 特异性压住）：
    - `@media (max-width:768px){ .upload-row{flex-wrap:wrap} .url-input{flex:1 1 100%} }`
- **复测（修复后）**：
  - 1440×900：弹窗保持两列对齐（左列 left≈396、右列 left≈722，列宽≈314，控件宽≈204）；footer `footerTop=807 / bottom=868`（视口高 900），可见。截图 `d1440-dialog-fix.png`。
  - 375×812：两列堆叠为单列，控件全宽在屏内；封面行「上传封面」按钮与 URL 输入换行占满；footer `footerTop=723 / bottom=784`（视口高 812），「取消 / 保存（直接发布）」完整可见、按钮间距正常，body 可纵向滚动。截图 `m375-dialog-fix.png`、`m375-dialog-footer.png`。

### 本轮改动文件清单

| 文件 | 改动性质 |
|---|---|
| `frontend/src/assets/styles/global.css` | 窄屏表格横滚规则、弹窗窄屏自适应与单列堆叠、全局弹窗 flex 纵向滚动规范 |
| `frontend/src/components/AdminLayout.vue` | ≤900px 顶栏隐藏标题与昵称文字 |
| `frontend/src/views/admin/AdminProjects.vue` | scoped 内补封面行 / URL 输入的窄屏换行规则 |

---

## 六、生产构建复核

- 命令：在 `frontend/` 目录执行 `npm run build`（构建前将 `TEMP/TMP` 指向 `frontend/.esbuild-tmp`，避免 esbuild 临时文件占用）。
- 结果：**exit 0**，`✓ 1749 modules transformed`，`✓ built in 9.62s`，无编译 / CSS 报错。
- 构建日志：`.review/ui/round15/build.log`。
- 构建过程排障记录：连续两次构建在 transform 阶段报 esbuild / V8 `Fatal process out of memory: Zone`（exit -2147483645）；定位为前端 dev 实例与残留 esbuild 服务占用、临时目录缓存异常。停止两个前端 dev 实例与残留 esbuild 服务、清理 `node_modules/.vite` 与 `.esbuild-tmp` 后重建通过。该 OOM 属环境内存 / 进程占用问题，非本轮 CSS 改动引入（第十四轮同机构建曾通过）。后端 8080 进程全程保留未动。

---

## 七、未验证 / 受限项（如实标注，不作为通过结论）

1. **后台「编辑」弹窗未验证**：`AdminProjects.vue` 当前仅有「新增非遗项目」弹窗（`openCreate`），行内操作只有通过 / 驳回 / 上架 / 下架 / 删除，**不存在编辑入口与编辑弹窗**；本轮没有可测的编辑弹窗对象，该项不计入通过。
2. **其余后台列表页未逐页深核**：后台用户 / 资讯 / 活动 / 传承人 / 评论 / 知识 / 分类 / 轮播 / 日志等列表页的表格与弹窗，沿用本轮同一套全局 CSS 规则，但本轮未逐页截图复核其窄屏表现；如需覆盖，应另起一轮逐页验收。
3. **内置浏览器固定视口未采用**：GAC 内置浏览器视口固定 718px 且其 Page/Runtime CDP 会话失效；本轮验收基于独立 Chrome 158 的 1440×900 与 375×812 真实视口。
4. **AI 在线对话未复测**：本轮聚焦 UI 视觉验收，未复测真实 GLM 在线问答；历史待办（填写可用 Key 后联调与专项问答测试）仍为 pending，未用 Mock 结果冒充在线结论。
5. **跨浏览器兼容未覆盖**：本轮仅在 Chrome 158 下验证，未覆盖 Safari / Firefox / Edge 内核差异。

---

## 八、边界遵守声明

- 业务逻辑、接口、库表结构、H2 演示种子数据、上传图片与 AI 问答链路本轮**零改动**。
- 未执行任何 Git 写操作：无 `commit / push / checkout / switch / reset / clean`，未删除或覆盖用户文件。
- 既有未提交工作全部保留；`.review/`、`frontend/.tmp-build/`、`backup/`、`docs/`、`backend/uploads/` 与历史备份原样未动。
- 本轮仅修改上文第五节列出的 3 个前端样式 / 组件文件。

---

## 九、截图与产物索引（`.review/ui/round15/`）

### 9.1 桌面 1440×900

| 文件 | 内容 |
|---|---|
| `probe-1440.png` | 首页连通探针 |
| `d1440-home.png` | 前台首页 |
| `d1440-projects.png` | 前台项目列表 |
| `d1440-detail.png` | 前台项目详情 |
| `d1440-ai.png` | AI 问答 |
| `d1440-admin.png` | 后台仪表盘 |
| `d1440-admin-projects.png` | 后台项目列表 |
| `d1440-dialog.png` | 新增弹窗（修复前首屏） |
| `d1440-dialog-fix.png` | 新增弹窗（修复后，两列对齐 + footer 可见） |

### 9.2 手机 375×812

| 文件 | 内容 |
|---|---|
| `m375-home.png` | 前台首页 |
| `m375-projects.png` | 前台项目列表 |
| `m375-detail.png` | 前台项目详情 |
| `m375-admin.png` | 后台仪表盘（修复前） |
| `m375-admin-fix.png` | 后台仪表盘（修复后） |
| `m375-admin-projects.png` | 后台项目列表（修复前） |
| `m375-admin-projects-fix.png` | 后台项目列表（修复后首屏） |
| `m375-admin-projects-scroll.png` | 后台项目列表（横滚后操作列） |
| `m375-dialog.png` | 新增弹窗（修复前） |
| `m375-dialog-fix.png` | 新增弹窗（修复后单列堆叠） |
| `m375-dialog-footer.png` | 新增弹窗（修复后 footer 可见） |

### 9.3 诊断与构建产物

| 文件 | 内容 |
|---|---|
| `exp-table-mobile.png` | 表格窄屏实验诊断截图 |
| `build.log` | 最终通过的生产构建日志（1749 模块 / 9.62s） |
