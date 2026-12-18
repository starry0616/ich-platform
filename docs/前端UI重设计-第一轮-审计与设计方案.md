# 前端 UI/UX 视觉重设计 · 第一轮：项目审计与设计方案

> 项目：基于 Spring Boot 与 Vue 的非遗文化传承与互动平台
> 范围：前台（公众端）。后台管理端保持专业、简洁的管理风格，本轮不改。
> 日期：2026-12-13

---

## 0. Skill 安装核验

| 检查项 | 结果 |
|---|---|
| 项目 `.agents/skills/` 原有 Skill | `database-er-design`、`ich-project-analysis`、`se-diagram-design`、`thesis-final-audit` |
| `frontend-design` 是否已安装 | **未安装**（项目内、用户目录 `~/.codex/skills`、插件缓存均无） |
| 处理 | 从公开仓库 `anthropics/skills` 下载并安装到 `.agents/skills/frontend-design/`，含 `SKILL.md`（9390 B）与 `LICENSE.txt`（Apache-2.0，10174 B） |
| 是否完整读取 | 已完整读取，并按其"两遍工作法"执行：先出设计令牌方案 → 用其"AI 生成默认清单"自检 → 再写代码 |

本轮不是"参考名字"，而是把 Skill 的三条硬性要求落到了实现里：

1. **先方案后编码**：先确定色彩/字体/布局/原则四类令牌，再动文件；
2. **反默认自检**：把方案逐条对照 Skill 列出的 6 类"生成感"特征，凡属默认项一律改掉（见 §2.7）；
3. **克制与自评**：全页只保留一个"记忆点"（竖排书法首屏），其余全部压低；每轮改完即截图复看。

---

## 1. 现状审计

### 1.1 前端工程结构

```
frontend/
  src/
    api/            10 个模块的 axios 封装（全部保留，未改动）
    router/         路由 + 登录/管理员守卫（仅新增 scrollBehavior）
    stores/user.js  Pinia 用户态（未改）
    utils/          request(JWT 拦截器) / auth / format / placeholder / realImages（未改）
    components/     FrontLayout / AdminLayout / IchPlaceholder
    views/          前台 8 组页面 + 个人中心 5 页 + 后台 11 页
```

技术栈保持不变：**Vue 3 + Vite 5 + Element Plus 2.7 + Pinia + Vue Router**；后端 **Spring Boot 3 + JWT + MyBatis-Plus** 未触碰。

### 1.2 前台路由（全部保留）

| 路径 | 页面 | 守卫 |
|---|---|---|
| `/` | 首页 | 公开 |
| `/projects`、`/projects/:id` | 项目列表 / 详情 | 公开 |
| `/inheritors`、`/inheritors/:id` | 传承人列表 / 详情 | 公开 |
| `/inheritor-apply` | 传承人认证申请 | 需登录 |
| `/articles`、`/articles/:id` | 资讯列表 / 详情 | 公开 |
| `/activities`、`/activities/:id` | 活动列表 / 详情 | 公开 |
| `/ai` | AI 智能问答 | 公开（登录后保存历史） |
| `/profile`、`/my-favorites`、`/my-articles`、`/my-activities`、`/messages` | 个人中心 | 需登录 |
| `/admin/*` | 后台 11 页 | 需登录 + 管理员 |

### 1.3 接口（全部保留，本轮零改动）

认证 `/auth/*`（含 refresh、me、logout）；项目 `/project/*`（list/hot/detail/stats/审核）；传承人 `/inheritor/*`；资讯 `/article/*`；活动 `/activity/*`（含报名、取消、签到）；互动 `/interaction/*`（收藏/点赞/评论）；AI `/ai/*`（chat/history/feedback/refs/status）；媒体 `/media/*`；用户 `/user/*`；消息 `/message/*`；统计 `/stats/overview`；推荐位 `/banner/list`。

### 1.4 原视觉的问题

原 `global.css` 已经有一套"朱砂/米白/哑金"的令牌，方向并不错，但**实现方式是通用模板**：

| 问题 | 具体表现 |
|---|---|
| 卡片模板化 | `.ich-card` 统一圆角 + 统一阴影 + 统一 hover 上浮，首页 6 个项目、4 个资讯、4 个活动全是同一种卡片 |
| 首页结构 = 内容堆叠 | Hero 是"左文右轮播"的通用分栏，下面依次是门类九宫格、Bento、资讯两栏、活动两栏、AI 入口条 |
| 登录页无叙事 | 居中 400px 白卡 + 两个输入框，任何后台模板都能套 |
| 字体没有性格 | 标题与正文都走 `Noto Serif SC / PingFang`，缺少书法/笔意的辨识度 |
| 动效是"通用淡入" | `fadeInUp` + 卡片 hover 上浮，属于 Skill 明确点名的默认做法 |
| 传承人用首字圆形头像 | 假头像（"李""王"首字圆），既不像人也不像档案 |

### 1.5 顺带修复的既有缺陷

| 缺陷 | 原因 | 修复 |
|---|---|---|
| 首页"传承人"区块从不显示 | `getInheritorList` 返回分页对象，原代码 `inheritors.value = iR.data \|\| []` 把对象当数组，`.length` 恒为 undefined | 改为 `(iR.data && iR.data.records) \|\| iR.data \|\| []` |
| 全站主按钮回退成默认蓝 | Element Plus 按需注入的 base 样式在 `:root` 上重定义了 `--el-color-primary`，覆盖了主题 | 主题变量改用 `html:root` 提升特异性 |
| 移动端菜单打不开全屏 | 菜单挂在带 `backdrop-filter` 的 header 内，fixed 定位被当作包含块 | 菜单 `Teleport` 到 body |

---

## 2. 设计方案

### 2.1 主题与叙事

**"宣纸上的山水长卷"**——把前台当作一座可以走进去的数字非遗馆：页面是纸，内容按"册页"装裱；朱砂只做印与批注，金只做裱边，墨绿做暗室（AI 问询处）。首屏用一张真实戏台实景压住全场，标题以**竖排书法**落在右侧，像画上的题跋。

一句话原则：**只让一处抢眼，其余全部让路。**

### 2.2 色彩

| 名称 | 色值 | 用途 |
|---|---|---|
| 宣纸 `paper-100` | `#F5EDDD` | 页面底色（带纤维噪点） |
| 素纸 `paper-50` | `#FCF8F0` | 纸面、反白文字 |
| 朱砂 `cinnabar` | `#A52B26` | 印章、主按钮、活动状态、强调线 |
| 朱砂深 `cinnabar-deep` | `#7A1A18` | 悬停、深色朱砂 |
| 古金 `gold` | `#A8853F` | 裱边细线、次级标签、暗底点缀 |
| 墨绿 `pine-deep` | `#13241F` | 页脚、AI 面板（暗室） |
| 松烟墨 `ink-900` | `#12171A` | 正文与标题（不用纯黑） |

纪律：**朱砂面积不超过一屏的 8%**；金色只出现在 1px 线与 11px 以下小字；墨绿只用于两块"暗室"（页脚、AI）。

### 2.3 字体

| 角色 | 字体 | 说明 |
|---|---|---|
| 书法（仅标题） | `Ma Shan Zheng`（子集 22 KB） | 首屏竖排标题、门类单字、页脚"守艺传心"、AI"问" |
| 宋体（标题/人名） | `Noto Serif SC` → `Songti SC` → `SimSun` | 章节标题、项目名、传承人名 |
| 无衬线（正文） | `-apple-system` → `PingFang SC` → `Microsoft YaHei` | 正文、导航、表单、元信息 |
| 等宽（编号） | `SFMono / Cascadia Mono` | 项目编号、报名人数 |

字阶：11 / 12.5 / 13.5 / 15 / 17 / 20 / 25 / 32 / 42 / 56，正文 15px、行高 1.75–1.95，正文行长 ≤ 34em。

> 书法字体做成了**子集**：只保留当前页面实际使用的 34 个字符，体积从 5.59 MB 降到 22 KB。若后续新增书法文案，需重新生成子集（源文件来自 Google Fonts `ofl/mashanzheng`，OFL 许可）。

### 2.4 布局

**首页（1440 宽）**

```
┌──────────────────────────────────────────────────────────────────┐
│ [印] 非遗数字博物馆     首页 非遗项目 传承人 文化资讯 传承活动 AI问答  登录 注册 │
├──────────────────────────────────────────────────────────────────┤
│ ▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓ 全幅戏台实景（推近 + 滚动视差）▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓ │
│ ▓                                                        传    ▓ │
│ ▓  一座可以走进去的非遗馆。                                 承    ▓ │
│ ▓  五千年的技艺，正在你眼前发生。              [印]          华    ▓ │
│ ▓  已收录 13 项非遗、3 位传承人…                              夏    ▓ │
│ ▓  [进入馆藏]   查看近期活动                                  文    ▓ │
│ ▓                                                          明    ▓ │
├──────────────────────────────────────────────────────────────────┤
│ 本馆展讯 — 玉溪青花瓷烧制技艺  通海高台巡游展演  昆曲：百戏之祖    向下浏览 │
└──────────────────────────────────────────────────────────────────┘
   十大门类：十根竖排"竹简"，单字（文/乐/舞/戏…）+ 竖排名
   精选馆藏：1 大（图 16:10 + 文）+ 3 小（4:3 + 细线）
   传承人名录：单列名录，大字姓名 + 级别 + 技艺 + 地区 + 箭头
   文化资讯：左图右文主稿 + 右侧 3 条题签
   近期活动：左侧金线时间轴，菱形节点，月/日分栏
   AI 问答：墨绿暗室，金线内框，书法"问"，真实输入框
   页脚：墨绿，左文右链接，竖排"守艺传心"
```

**登录 / 注册**

```
┌───────────────────────────┬────────────────────────────────┐
│                           │  [印] 非遗数字博物馆              │
│   彝族刺绣绣片（满幅）      │                                │
│   缓慢推近 + 金线裱边       │  登录                           │
│                           │  继续你的非遗之旅                 │
│                           │                                │
│                           │  用户名                         │
│                           │  ─────────────────────────────  │
│   守 艺                    │  密码                           │
│   一针一线，皆是光阴。       │  ─────────────────────────────  │
│                           │  [           登 录            ]  │
│                           │  还没有账号？立即注册              │
└───────────────────────────┴────────────────────────────────┘
```

### 2.5 动效

| 动效 | 实现 | 触发 | 约束 |
|---|---|---|---|
| 首屏缓慢推近 | GSAP `fromTo(scale 1.14 → 1.04)` | 载入一次 | 2.6s，`power3.out` |
| 首屏滚动视差 | GSAP + ScrollTrigger（scrub） | 滚动 | 位移 ≤ 8%，只动 transform |
| 标题逐字入场 | CSS `char-in` + 逐字 delay 0.11s | 载入一次 | 6 字，共 1.0s |
| 印章落印 | CSS `seal-stamp` | 标题后 1.55s | 0.7s，带 1.6→1 回弹 |
| 滚动揭示 | `IntersectionObserver` 指令 `v-reveal` | 进入视口 10% | 只触发一次，位移 ≤ 28px |
| 图片揭示 | 纸色遮罩自右向左拉开 + 内图 1.1→1 | 进入视口 | 1.1s |
| 平滑滚动 | Lenis 1.3 | 全程 | `lerp .09`，路由切换回顶 |
| 页面转场 | Vue `<transition mode="out-in">` | 路由切换 | 0.5s 淡入 + 14px 上移 |
| 导航下划线 | `scaleX` 从左展开 | hover / active | 0.4s |
| 按钮微交互 | 伪元素纸色/墨色反向填充 + 文字变色 | hover | 0.45s |
| 门类竖简 | 顶部 2px 朱砂线展开 + 单字上移 | hover | 0.45s |

**降级**：`prefers-reduced-motion: reduce` 时关闭 Lenis、GSAP、所有 transition/animation，所有 `.reveal` 直接置为可见。

### 2.6 组件规范

| 组件 | 规范 |
|---|---|
| 按钮 `.btn` | 高 46px（大 54 / 小 38），字距 .16em，直角，hover 纸色反填充 |
| 印章 `SealMark` | 方形，朱砂底 + 纸色字，内缩 1px 白线，倾斜 -1.4°，三色（朱砂/墨绿/古金） |
| 标签 `.tag` | 高 22px，1px 描边，字距 .12em，三种色（朱砂/金/墨绿） |
| 章节头 `.sec-head` | 朱砂方印 + 宋体标题 + 说明 + 右侧链接，下方 1px 金线 |
| 卡片 | **无统一卡片**：项目用"图 + 细线 + 留白"，资讯用"题签行"，活动用"时间轴行" |
| 输入 `.auth-input` | 无边框，仅底部 1px 线，聚焦变朱砂 |
| 图文比 | 首屏 cover；项目 4:3 / 16:10；资讯 4:3 |

### 2.7 反默认自检（对照 Skill 的校准清单）

| Skill 点名的"生成感"默认项 | 本方案的处理 |
|---|---|
| 米白底 + 高对比衬线 + 陶土色（`#D97757`） | 保留米白与衬线（这是 brief 明确要求），但**主色改为朱砂 `#A52B26`**（更冷、更矿物），并加入墨绿作为结构色，而非陶土 |
| 近黑底 + 单一酸性绿/朱红 | 未使用。暗室用**墨绿 `#13241F`**，且只出现在页脚与 AI 两处 |
| 报纸式细线分栏、零圆角 | 只取"细线"与"直角"，**不做等宽分栏**；版式用 1 大 3 小、竖排、时间轴等非对称结构 |
| SaaS 卡片套件（统一圆角 + 同款阴影 + 渐变） | **取消统一卡片**：项目/资讯/活动三种内容三种版式；阴影只在 hover 时出现一次 |
| 通用 chrome：全大写 eyebrow、中点分隔、`WORD — fragment`、等宽小标签、`→` 后缀 | 无 eyebrow、无中点串、无破折号标签；箭头只用于"可点击的行"，且是 `→` 单独成列而非缀在文字后 |
| 每段都 fade-and-slide-up、每张卡片都 hover | 入场只做**一次**首屏编排；滚动揭示只在区块级；hover 只给图片缩放与下划线，不给卡片上浮 |
| 编号装饰（01/02/03） | 仅在移动端菜单使用——导航本身是有顺序的索引；正文区块不编号 |

---

## 3. 本轮实施范围

**已完成**：设计系统（令牌/基础/动效/表单四层）+ 首页 + 登录页 + 注册页 + 前台骨架（导航/页脚/转场/平滑滚动）。

### 新增文件

| 文件 | 作用 |
|---|---|
| `src/assets/styles/tokens.css` | 设计令牌 + 旧 `--ich-*` 别名映射 |
| `src/assets/styles/base.css` | reset、字体、纸纹、排版、按钮、印章、标签、工具类 |
| `src/assets/styles/motion.css` | 关键帧、揭示、页面转场、Lenis 样式、reduced-motion |
| `src/assets/styles/auth.css` | 登录/注册共享表单样式 |
| `src/directives/reveal.js` | `v-reveal` 滚动揭示指令 |
| `src/composables/useLenis.js` | Lenis 封装（含降级） |
| `src/components/front/SealMark.vue` | 朱砂印章 |
| `src/components/front/FrontHeader.vue` | 新导航（含移动端全屏菜单） |
| `src/components/front/FrontFooter.vue` | 新页脚 |
| `src/components/auth/AuthShell.vue` | 登录/注册共用骨架（绣片 + 表单） |
| `src/assets/fonts/MaShanZheng-Subset.ttf` | 书法字体子集（22 KB） |

### 改写文件

| 文件 | 改动 |
|---|---|
| `src/assets/styles/global.css` | 改为 `@import` 四层 + 旧版通用类兼容 + Element Plus 主题映射 |
| `src/main.js` | 注册 `v-reveal` 指令 |
| `src/components/FrontLayout.vue` | 换新导航/页脚，加页面转场、Lenis、路由回顶 |
| `src/views/home/Home.vue` | 全量重写 |
| `src/views/auth/Login.vue` | 全量重写 |
| `src/views/auth/Register.vue` | 全量重写 |
| `src/router/index.js` | 新增 `scrollBehavior` |
| `src/views/ai/AiChat.vue` | 支持 `?q=` 预填提问（首页"问一问"入口） |
| `package.json` | 新增 `gsap ^3.15.1`、`lenis ^1.3.30` |

### 未改动

`backend/**`、`sql/**`、全部 `src/api/**`、`stores/user.js`、`utils/request.js`（JWT 拦截器）、路由守卫、所有业务页面逻辑。

---

## 4. 验收证据

浏览器：Chrome 138（headless，真实渲染），视口 1440×900 / 390×844。

| 截图 | 说明 |
|---|---|
| `preview/ui-redesign/01-首页-首屏-1440.png` | 首屏：戏台实景 + 竖排书法 + 展讯条 |
| `preview/ui-redesign/02-首页-整页-1440.png` | 首页整页（5068px） |
| `preview/ui-redesign/03-登录页-1440.png` | 登录页 |
| `preview/ui-redesign/04-注册页-1440.png` | 注册页 |
| `preview/ui-redesign/05-首页-移动端-390.png` | 移动端首屏 |
| `preview/ui-redesign/06-登录页-移动端-390.png` | 移动端登录 |
| `preview/ui-redesign/07-移动端菜单-390.png` | 移动端全屏菜单 |
| `preview/ui-redesign/08-登录后首页-1440.png` | 登录态导航（头像/昵称/消息） |

功能验证（Chrome 实测）：

| 项 | 结果 |
|---|---|
| `user/123456` 登录 | 通过，跳回首页，导航显示「非遗爱好者」 |
| `/projects`、`/projects/1`、`/inheritors`、`/inheritors/1`、`/articles`、`/articles/1`、`/activities`、`/activities/1`、`/ai` | 全部 200 渲染，导航在位 |
| 首页「问一问」→ `/ai?q=白族扎染` | 通过，AI 自动发出问题并返回知识库答案（带引用来源） |
| 移动端菜单开合 | 通过 |
| 控制台错误 / 失败请求 | 0 |
| `npm run build` | 通过（无报错） |

---

## 5. 下一轮计划（待确认视觉方向后执行）

1. 非遗项目列表：筛选条改为"纸面条 + 细线"，卡片改为非对称图文；
2. 项目详情：通栏大图 + 竖排编号 + 双栏正文 + 侧栏档案卡；
3. 传承人列表/详情：改为"名录/档案"版式，去掉假头像；
4. 资讯列表/详情：题签式列表 + 阅读版式（行长、首字下沉）；
5. 活动列表/详情：日历/时间轴 + 报名面板；
6. AI 问答：对话改为"问询处"界面（左侧竖排问、右侧气泡）；
7. 全站响应式与无障碍复核（键盘焦点、对比度、reduced-motion）。

---

## 6. 约束遵守

- ✅ 未修改 `backend/`、`sql/` 任何文件；
- ✅ 未删除任何现有论文文档与 `论文配图/` 成品；
- ✅ 未执行 `git commit` / `git push`；
- ✅ 保留 Vue3 + Vite、Spring Boot、全部 API、JWT、角色权限、数据库与演示数据；
- ✅ 后台管理端未改动。
