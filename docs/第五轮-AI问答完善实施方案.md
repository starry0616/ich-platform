# 第五轮：AI 非遗辅助问答完善与大模型接入 —— 实施方案

> 项目：基于 Spring Boot 与 Vue 的非遗文化传承与互动平台（ich-platform）
> 日期：2026-12-05
> 目标：在现有架构上完善知识库检索、权重排序与相关性判断；将检索结果作为上下文接入真实大模型 API；回答尽量基于知识库、避免编造；检索不到可靠资料时明确提示；支持多轮对话、加载态、异常 / 超时 / 无结果提示；前端展示回答与可追溯来源；密钥安全配置；AI 不可用时其余业务正常。

---

## 一、现有代码审查结论

### 1.1 后端已有实现（可复用，不重写）

| 模块 | 文件 | 现状 |
|---|---|---|
| 前台接口 | `ai/controller/AiController.java` | `POST /api/ai/chat`、`GET /chat/history`、`POST /chat/{id}/feedback`、`GET /chat/{id}/refs` |
| 服务编排 | `ai/service/AiService.java` | 限流 → 关键词检索 → 打分排序 → 组装引用 → 模型/模板回答 → 落库；含历史、反馈、来源、管理端知识库 CRUD、分块、无结果清单 |
| 模型调用 | `ai/service/ModelCaller.java` | OpenAI 兼容 `/chat/completions`；system prompt 限定仅依据资料；连接 10s / 请求 30s 超时；非 200 或异常返回 `null`，由调用方降级 |
| 连接测试 | `ai/service/AiConnectionTester.java` | 服务商白名单防 SSRF、Key 不回显、状态码分类、不跟随重定向 |
| 配置 | `ai/config/AiProperties.java` + `application.yml` | `ich.ai.*` 由环境变量注入：`enabled / base-url / api-key / name / top-k / min-score / guest-limit-per-minute`；默认 `enabled=false` 离线；密钥不硬编码 |
| 检索 Mapper | `ai/mapper/AiKnowledgeMapper.java` | LIKE 标题/内容召回，SQL 权重排序（标题 2、内容 1） |
| 数据表 | `schema-h2.sql` | `ai_knowledge`（文档）、`ai_knowledge_chunk`（切片）、`ai_chat`（问答记录） |
| 既有测试 | `ai/` 测试目录 | 回答长度保护、知识正文长度校验、连接测试白名单/分类纯逻辑 |

### 1.2 已识别缺口

1. **知识库覆盖面窄**：H2 种子仅 5 篇文档；第四轮核验入库的 21 个项目、8 位传承人尚未进入知识库，检索召回有限。
2. **检索排序偏粗**：
   - 中文未分词，LIKE 连续匹配，词序 / 近义词召回弱；
   - `scoreOf` 以 `question.contains(title)` 为主，方向与关键词命中统计不一致；
   - 已分块但检索只打文档表，未利用切片；
   - `minScore` 阈值未在问答流程中用于「未命中」判定（只要有召回即进入上下文）。
3. **多轮上下文未传给模型**：`sessionId` 落库归组，但调用模型只带 system + 本轮问题，未携带历史问答。
4. **置信度兜底不足**：低相关命中仍进入模型上下文；模型返回空时虽有模板兜底，但未区分「离线模板 / 模型生成 / 降级」。
5. **前端体验**：反馈布尔映射有误（`score >= 4` 恒为 false）；异常直接上屏 `e.message`；未区分超时 / 服务不可用 / 无命中；历史只回显最近 3 条且仅渲染助手回答；来源片段未展示。
6. **可观测性**：前端无法获知当前是否为模型在线模式；`token_used` 未回填。

### 1.3 当前密钥现状（如实记录）

- 环境变量中**无** `ICH_AI_API_KEY` 等模型密钥；项目内无本地密钥配置文件。
- 系统当前处于**离线模式**（`ich.ai.enabled=false`）：基于知识库检索 + 模板拼装回答，不调用外部大模型。
- 本轮不伪造接入成功：模型调用代码按 OpenAI 兼容接口就绪，真实调用需后续配置密钥（见第六节）。

---

## 二、实施范围与边界

### 2.1 本轮要做

- 后端：检索召回与权重排序增强、相关性阈值判定、多轮历史上下文接入、模型调用稳健性与用量回填、公开模式状态接口、H2 知识库种子扩充（真实可追溯资料）。
- 前端：多轮消息维护、加载态、异常 / 超时 / 无结果友好提示、回答与来源片段展示、反馈映射修正、模式标识。
- 测试：保留既有 AI 测试不破坏；补充打分 / 历史截断 / 阈值判定纯逻辑单测；全量回归对比基线。

### 2.2 本轮不做 / 禁止

- 不把普通关键词搜索包装成大模型回答；不伪造模型返回或模拟 AI 结果。
- 不修改 MySQL 正式种子（`sql/10_ich_seed_data.sql` 等）；不破坏既有用户、权限与业务功能。
- 不改既有表结构（复用 `ai_knowledge / chunk / ai_chat`）；不引入向量库与外部依赖。
- 不执行未经授权的 Git 操作（add / commit / push / reset / clean / checkout）；保留 `.review/`、`frontend/.tmp-build/`。
- 不放开既有登录拦截（前端 AI 页登录要求沿用现状，属既有权限设计）。

---

## 三、后端设计

### 3.1 配置扩展（`AiProperties` / `application.yml`）

| 配置项 | 环境变量 | 默认值 | 说明 |
|---|---|---|---|
| `maxHistory` | `ICH_AI_MAX_HISTORY` | 4 | 传入模型的最近历史轮数（user/assistant 成对截断） |
| `temperature` | `ICH_AI_TEMPERATURE` | 0.3 | 模型采样温度，低温保证忠于资料 |
| `maxTokens` | `ICH_AI_MAX_TOKENS` | 800 | 单次回答上限 token |

既有 `enabled / base-url / api-key / name / top-k / min-score / guest-limit-per-minute` 保持不变；新增项均有默认值，不配置也能离线运行。

### 3.2 检索与相关性判定

1. **召回**：保留 Mapper LIKE 标题/内容通道；补充切片通道——对 `ai_knowledge_chunk` 做 LIKE 命中，收集所属 `knowledge_id` 并入候选集（去重）。
2. **打分**（`AiService` 包级可见方法，便于单测）：
   - 关键词命中统计：标题命中词权重 ×3，正文命中词权重 ×1；
   - 标题与问题互相包含给予加分；
   - 归一化到 0–1；按总分降序，截断 `topK`。
3. **阈值判定**：最高相关分 `topScore < minScore` 视为未命中，直接返回无结果提示，**不进入模型上下文**；避免低相关资料被模型引申发挥。
4. 未命中文案：明确说明知识库暂未收录，引导更换问法或浏览项目 / 传承人名录，不编造。

### 3.3 多轮对话上下文

- 按 `sessionId` 从 `ai_chat` 取最近 `maxHistory` 条记录，按时间正序压缩为 `role=user / assistant` 交替消息。
- 消息序列：`system`（角色与约束）→ 历史问答 → 本轮 user（资料片段 + 当前问题）。
- 历史仅作为上下文，不把历史问题重复塞入检索；本轮检索只针对当前问题。

### 3.4 模型调用（`ModelCaller`）

- 请求体：`model / stream=false / temperature / max_tokens / messages`；鉴权 `Authorization: Bearer <key>`。
- 返回结构化结果：`answer`（模型正文，去空白）+ `tokenUsed`（取 `usage.completion_tokens`，缺省 0）。
- 失败分类：HTTP 非 200、响应无有效内容、网络 / 超时 / 解析异常 → 返回 `answer=null`，由 `AiService` 降级离线模板；日志只记分类与耗时，不打印 Key 与原始响应全文。
- 降级链路：未命中 → 无结果文案；命中但模型不可用 / 返回空 → 离线模板拼装（含 [n] 引用角标）。

### 3.5 问答落库与回填

- 记录 `question / answer / refs / topScore / hitCount / tokenUsed / costMs / sessionId / reviewStatus=0`。
- `tokenUsed`：模型在线取用量；离线 / 模板为 0。
- 回答长度保护沿用既有 `assertAnswerLength`（8000 字上限，超长按 400 业务异常，不静默截断）。

### 3.6 公开模式状态接口

- `GET /api/ai/status` → `{ modelEnabled, topK, offlineHint }`；**不返回** `api-key / base-url / name` 等敏感或配置细节，供前端标识「知识库离线模式 / 大模型在线模式」。

### 3.7 H2 知识库种子扩充（`data-h2-demo.sql`）

- 基于第四轮已核验入库的项目 / 传承人补充 `ai_knowledge` 文档，`source_type`（1 项目 / 2 传承人）、`source_id`、`category_id`、`region` 对齐业务表。
- 正文提炼自官方项目简介，末尾标注【来源】URL 与检索日期；无法核验的细节不写。
- 同步写入对应 `ai_knowledge_chunk` 切片（与现有分块口径一致）。
- 仅改 H2 种子，不动 MySQL 种子。

---

## 四、前端设计

### 4.1 接口封装（`api/ai.js`）

- 新增 `getAiStatus()` 调用 `/api/ai/status`。
- 既有 `chat / getChatHistory / postFeedback / getChatRefs` 保留。

### 4.2 对话页（`views/ai/AiChat.vue`）

1. **消息维护**：本地 `messages` 保留多轮上下文；`sessionId` 首轮后端生成后回传续用；历史回显成对渲染「问题 + 回答」。
2. **加载态**：发送中展示 typing 动画与禁用发送按钮（沿用现状）。
3. **状态区分**：
   - 正常回答：渲染正文 + 来源卡片；
   - 无命中：使用后端无结果文案，不显示来源；
   - 超时 / 网络 / 服务不可用：友好提示并保留上一轮消息，不直吐堆栈；
   - 反馈：修正映射，「有帮助」→ `useful=true`，「没帮助」→ `useful=false`。
4. **来源展示**：标题可跳转对应项目 / 传承人 / 资讯；展示命中片段 `snippet`；无来源不渲染空卡片。
5. **模式标识**：依据 `/status` 返回，标注当前为「知识库检索回答」或「大模型生成」。
6. 登录拦截沿用现状，不改动权限。

---

## 五、测试与联调计划

1. **回归既有**：4 个 AI 既有测试（回答长度、正文长度、连接白名单 / 分类、长度边界）必须继续通过。
2. **新增纯逻辑单测**（不连库、不发网络）：
   - 关键词命中打分：标题 / 正文命中权重与排序；
   - 历史截断：超过 `maxHistory` 轮数按最近窗口保留；
   - 阈值判定：`topScore < minScore` 判定未命中；
   - 模型结果解析：有效 / 空 choices / 异常 JSON。
3. **联调验证**：
   - H2 启动后检索命中、无命中、离线模板三条链路；
   - 模型关闭状态下其余业务接口正常（AI 故障隔离回归）；
   - 全量 `mvn test` 对比基线：既有 7 个失败（待审核 id 漂移 / 预置收藏冲突 / 历史总数断言）保持原状，**不新增失败**。
4. **模型在线验证条件**：需配置 `ICH_AI_ENABLED=true`、`ICH_AI_API_KEY=sk-...`、`ICH_AI_BASE_URL`、`ICH_AI_MODEL`；无密钥时仅验证离线链路，不宣称在线打通。

---

## 六、上线 / 接入真实模型所需配置

| 环境变量 | 示例 | 说明 |
|---|---|---|
| `ICH_AI_ENABLED` | `true` | 开关，默认 `false` |
| `ICH_AI_API_KEY` | `sk-xxxx` | 服务商密钥，仅环境变量 / 配置中心注入，不入库、不进前端、不入库代码库 |
| `ICH_AI_BASE_URL` | `https://open.bigmodel.cn/api/paas/v4` | OpenAI 兼容地址（智谱 / 硅基流动等白名单服务商） |
| `ICH_AI_MODEL` | `glm-4-flash` | 模型名 |
| `ICH_AI_MAX_HISTORY` / `ICH_AI_TEMPERATURE` / `ICH_AI_MAX_TOKENS` | `4 / 0.3 / 800` | 可选调优 |

> 密钥安全：仅后端持有并在请求头使用；管理端连接测试为临时探测，不保存 Key；日志不打印 Authorization 头与密钥串。

---

## 七、交付物

- 后端：检索 / 排序 / 阈值 / 多轮上下文 / 模型调用 / 状态接口 / H2 知识库种子。
- 前端：对话体验、来源展示、状态标识、反馈修正。
- 报告：修改文件清单、功能实现情况、模型接入方式、配置说明、测试结果、尚未完成事项（含在线模型联调所需密钥条件）。
