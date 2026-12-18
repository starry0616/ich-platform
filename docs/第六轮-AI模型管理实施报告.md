# 第六轮：后台 AI 模型管理 —— 实施报告

> 项目：基于 Spring Boot 与 Vue 的非遗文化传承与互动平台（ich-platform）
> 日期：2026-10-21
> 范围：在第五轮 AI 问答模块基础上，实现管理员后台可配置 / 可切换 AI 模型服务商、Base URL、模型名、API Key 与启停状态；配置保存后运行时立即生效，无需改代码、无需重启后端。本轮在既有架构上增量实施，未推倒重写。

---

## 一、实施结论

| 维度 | 结果 |
|---|---|
| 配置存储 | 新增 `ai_model_config` 单行运行时配置表；H2 内存库与 MySQL 正式 schema 各一份 DDL，未改动 MySQL 正式种子数据 |
| 密钥保护 | API Key 仅以 AES-GCM 密文入库；主密钥经环境变量 `ICH_AI_CRYPTO_KEY` 注入；明文只存在于内存快照，不入库、不回显前端 |
| 配置优先级 | 数据库已保存配置 > 环境变量 / yml 默认值；DB 记录存在但密文解密失败时，安全停用 AI 并告警，**不静默切换到其他密钥或回退明文** |
| 运行时生效 | 内存快照 `volatile` 整体替换；保存 / 启停后立即 `refresh()`，调用方实时取最新值，无需重启后端 |
| 连接测试 | 复用既有 `AiConnectionTester` 的服务商白名单、SSRF 校验与状态分类；测试失败只回写最近测试状态，**不覆盖原有可用配置** |
| 服务商适配 | 预设 GLM / 硅基流动，另提供可扩展的 CUSTOM（OpenAI 兼容）；调用链路按 OpenAI `/chat/completions` 兼容协议，未把模型调用写死在 GLM |
| 后台页面 | 新增 AI 模型管理表单：服务商下拉、接口地址、模型名、API Key（密码框，留空不改）、启停开关、温度 / token 上限 / 历史轮数、保存、测试连接、运行状态与解密错误告警 |
| 权限与审计 | 配置接口复用 `/api/admin/**` 鉴权链与 `@PreAuthorize("hasRole('ADMIN')")`；变更写入审计日志，审计不记录明文 Key、密文或认证请求头 |
| 业务隔离 | 既有知识检索、多轮对话、来源展示、离线降级链路保留，未影响其他业务 |
| 测试 | AI 包 35 例全绿（本轮新增 10 例）；全量 221 例，失败 7（既有基线，未新增），错误 0；前端生产构建成功 |

> **重要前提（如实说明）**：当前环境**未配置** `ICH_AI_CRYPTO_KEY`，也无真实模型 API Key，系统默认运行于**离线模式**（`ich.ai.enabled=false`）。本轮完成了后台模型管理、配置快照、加密存储、权限审计与离线降级的代码实现与自动化验证；**尚未对真实大模型做在线联调**，未伪造接入成功。接入真实模型所需配置见第六节。

---

## 二、修改文件清单

> 说明：Git 工作区中仍含第五轮及更早轮次遗留、尚未提交的改动；下表只列**本轮第六轮**实际新增或改动的文件。

### 2.1 后端新增（`backend/src/main/java/com/yuxi/ich/ai/`）

| 文件 | 作用 |
|---|---|
| `entity/AiModelConfig.java` | 配置实体，继承 `BaseEntity`，映射 `ai_model_config` 单行记录 |
| `mapper/AiModelConfigMapper.java` | MyBatis-Plus `BaseMapper` |
| `dto/AiModelConfigRequest.java` | 保存 / 测试请求 DTO；服务商、地址、模型名、Key、启停、温度、token 上限、历史轮数，带参数校验 |
| `dto/AiModelConfigView.java` | 脱敏出参 DTO；**类型层面不声明明文 Key 字段**，仅返回 `hasKey` 布尔与 `keyMasked` 脱敏串 |
| `service/SecretCipher.java` | AES-GCM 对称加解密 + 脱敏工具；主密钥来自环境变量；无主密钥时拒绝加密落库；篡改 / 密钥不匹配抛出异常供上层安全停用 |
| `service/AiModelConfigService.java` | 运行时配置服务：快照持有、保存、启停、测试结果回写、服务商清单、加载刷新；解密失败安全停用；变更审计落点 |

### 2.2 后端改动（`backend/src/main/java/`）

| 文件 | 本轮改动 |
|---|---|
| `ai/config/AiProperties.java` | 新增 `cryptoKey` 字段及 getter/setter，对应 `ich.ai.crypto-key`（`ICH_AI_CRYPTO_KEY`）；既有字段与默认值不变 |
| `ai/controller/AiAdminController.java` | 注入 `AiModelConfigService`；新增配置读取 / 保存 / 启停 / 测试 / 服务商清单 5 个管理端点；复用既有知识库与日志接口 |
| `ai/service/AiConnectionTester.java` | 服务商枚举新增 `CUSTOM`；新增 `genericValidateBaseUrl`（自定义 OpenAI 兼容地址的通用 SSRF 校验）；新增四参 `test` 重载；保留预设白名单与既有分类逻辑 |
| `ai/service/AiService.java` | 模型开关、历史轮数改从配置快照读取；公开状态 `aiStatus()` 增加 `decryptError`；检索 / 多轮 / 来源 / 降级主链路保留 |
| `ai/service/ModelCaller.java` | 服务商、地址、模型名、温度、token 上限、Key 改从配置快照读取；Key 为空或解密失败时不发起请求，交由上层离线降级；请求体仍为 OpenAI 兼容格式 |
| `admin/service/AuditLogService.java` | 目标类型常量新增 `TARGET_AI_CONFIG = 7`；既有类型不变 |

### 2.3 后端资源与测试

| 文件 | 本轮改动 |
|---|---|
| `backend/src/main/resources/db/schema-h2.sql` | 末尾追加 `ai_model_config` 表 DDL（H2 内存库） |
| `sql/00_schema.sql` | 追加 `ai_model_config` 表 DDL（MySQL）；**仅 DDL，未改动任何正式种子数据** |
| `backend/src/main/resources/application.yml` | `ich.ai` 段新增 `crypto-key: ${ICH_AI_CRYPTO_KEY:}`；既有 `enabled/base-url/api-key/name` 等不变 |
| `backend/src/test/java/com/yuxi/ich/ai/AiModelConfigAdminTests.java` | 新增集成测试 5 例：保存脱敏不回显、未登录 401、普通用户 403、测试失败不覆盖配置、默认离线降级 |
| `backend/src/test/java/com/yuxi/ich/ai/service/SecretCipherUnitTests.java` | 新增加解密单测 5 例：往返一致、随机 IV 两次密文不同、脱敏规则、篡改密文拒绝、无主密钥阻断加密 |

### 2.4 前端（`frontend/src/`）

| 文件 | 本轮改动 |
|---|---|
| `api/admin.js` | 新增 `getAiModelConfig / saveAiModelConfig / toggleAiModelConfig / testAiModelConfig / getAiModelProviders` 5 个封装 |
| `views/admin/AdminAiSettings.vue` | 重写为 AI 模型管理页面：服务商下拉、地址（自定义可填，预设只读）、模型名、Key 密码框（留空不改）、启用开关、生成参数、保存 / 测试连接、测试结果卡片、运行状态与解密错误告警 |
| `components/AdminLayout.vue` | 后台菜单文案由「AI 服务配置」改为「AI 模型管理」；路由路径不变 |

---

## 三、数据库变更

### 3.1 新表 `ai_model_config`（单行运行时配置）

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT 自增主键 | — |
| `provider_code` | VARCHAR(32) | `glm` / `siliconflow` / `custom`，默认 `glm` |
| `base_url` | VARCHAR(255) | OpenAI 兼容接口地址；预设服务商由后端固定，自定义地址经 SSRF 校验 |
| `model_name` | VARCHAR(100) | 模型名；留空用服务商默认模型 |
| `api_key_ciphertext` | VARCHAR(512) | AES-GCM 密文（含随机 IV），**绝不存明文** |
| `api_key_masked` | VARCHAR(64) | 脱敏展示串，仅供后台回显 |
| `enabled` | TINYINT | 0 停用（离线模板）/ 1 启用外部模型，默认 0 |
| `temperature` | DECIMAL(3,2) | 采样温度，默认 0.30 |
| `max_tokens` | INT | 单次回答 token 上限，默认 800 |
| `max_history` | INT | 传入模型的历史轮数，默认 4 |
| `last_test_stage` | VARCHAR(32) | 最近一次连接测试结果分类 |
| `last_test_message` | VARCHAR(255) | 最近一次测试说明 |
| `last_test_time` | DATETIME | 最近一次测试时间 |
| `update_by` | BIGINT | 最近修改管理员 |
| `create_time / update_time / deleted` | 审计与逻辑删除字段 | 与既有表口径一致 |

### 3.2 兼容性与边界

- H2（`schema-h2.sql`）与 MySQL（`sql/00_schema.sql`）两份 DDL 字段一致，分别适配各自方言。
- 仅追加建表语句，**未修改 MySQL 正式种子数据**；既有业务表与演示数据未动。
- 配置为单行记录：后台保存时存在即 `updateById`，不存在即 `insert`。

---

## 四、接口说明

> 前缀 `/api/admin/ai`，全部需**管理员**身份（未登录 401，普通用户 403）。鉴权复用既有安全链，控制器叠 `@PreAuthorize("hasRole('ADMIN')")`。

| 方法 | 路径 | 作用 | 关键返回 / 行为 |
|---|---|---|---|
| GET | `/config` | 读取当前模型配置（脱敏） | 返回服务商、地址、模型名、启停、`hasKey`、`keyMasked`、生成参数、最近测试状态、`decryptError`、离线提示；**不含明文 Key、密文** |
| PUT | `/config` | 保存 / 更新配置，保存后立即刷新运行时快照 | Key 留空保留旧密文；非空才加密覆盖；返回保存后的脱敏视图；写审计 |
| POST | `/config/toggle` | 启用 / 停用外部模型 | 请求体 `{"enabled": true|false}`；停用即回离线模板；写审计 |
| POST | `/config/test` | 用表单值或已存配置做连接测试 | Key 留空取已存密文解密结果；失败**不覆盖**原配置，仅回写最近测试状态；返回分类 / HTTP 状态 / 耗时 / 模型 |
| GET | `/config/providers` | 预设服务商清单 | 每项含 `code / label / baseUrl / defaultModel`，供后台下拉 |

### 4.1 配置优先级与降级

1. **DB 已保存记录**：字段优先取数据库；温度 / token / 历史轮数若 DB 为空则回退环境变量默认。
2. **DB 无记录**：整体使用 `AiProperties`（环境变量 / yml 默认值）。
3. **DB 记录存在但密文解密失败**：快照 `apiKey=null`、`decryptError=true`、`enabled=false`，记录告警日志；**不静默回退其他密钥、不回退明文**；模型调用链检测到无有效 Key 不发请求，走离线模板。

### 4.2 服务商预设

| code | 展示名 | 默认地址 | 默认模型 |
|---|---|---|---|
| `glm` | 智谱 GLM | `https://open.bigmodel.cn/api/paas/v4` | `glm-4-flash` |
| `siliconflow` | 硅基流动 | `https://api.siliconflow.cn/v1` | `Qwen/Qwen2.5-7B-Instruct` |
| `custom` | 自定义 OpenAI 兼容 | 由管理员填写（经通用 SSRF 校验） | 由管理员填写 |

---

## 五、安全措施

### 5.1 密钥加密与存储

- 算法 `AES/GCM/NoPadding`：12 字节随机 IV、128 bit 认证标签；存储格式 `Base64(IV || 密文+认证标签)`。
- 主密钥口令经 SHA-256 派生 256 bit AES 密钥；主密钥来自环境变量 `ICH_AI_CRYPTO_KEY`，**不入库、不进代码库、不出现在日志**。
- 无主密钥时，`SecretCipher.encrypt` 直接拒绝写入新的明文 Key（业务异常）；已有密文在解密失败时安全停用。
- 明文 Key 仅存在于内存 `Snapshot`，离开服务层即不可达；出参 DTO 物理上不声明明文字段，杜绝序列化到前端。

### 5.2 脱敏口径

- 长度 > 7：前 3 位 + `****` + 后 4 位；长度 ≤ 7：整体掩码为 4 个 `*`。
- 前端密码框占位提示已配置状态与脱敏串；再次保存时 Key 留空表示不修改。

### 5.3 SSRF 防护（保留并扩展）

- 预设服务商：地址取自后端白名单枚举，二次校验协议 / 主机 / 端口；白名单主机 `open.bigmodel.cn`、`api.siliconflow.cn`。
- 自定义地址（CUSTOM）：通用校验——仅 HTTPS、标准 443 端口；拒绝 IP 字面量、`localhost`、内网段、`.local` / `.internal` 保留后缀。
- 连接测试与模型调用均**不跟随 HTTP 重定向**，避免白名单被 30x 绕过。

### 5.4 测试失败保护

- 连接测试为临时探测，不保存 Key；测试结果只写入 `last_test_stage / message / time`。
- 测试失败**不覆盖**服务商、地址、模型名、Key、启用状态；原可用配置保持不变。

### 5.5 权限与审计

- 安全链 `/api/admin/**` 要求 `ADMIN` 角色；控制器方法再叠 `@PreAuthorize` 双重校验。
- 配置保存、启停变更写审计（目标类型 `TARGET_AI_CONFIG=7`）；审计备注只记录服务商、模型、启停状态、密钥是否变更，**不记录明文 Key、密文、Authorization 请求头**。
- 公开状态接口 `/api/ai/status` 不返回密钥、地址、模型名等敏感配置，仅返回模型开关、检索条数、解密错误标记与离线提示。

### 5.6 日志口径

- 连接测试 / 模型调用日志只记分类、状态码、耗时与异常类别；不打印 Key、认证头、供应商原始响应全文。

---

## 六、需要提供的配置（当前缺失项）

本轮不依赖密钥的部分已完成并验证；要接通真实大模型，需在运行环境注入以下配置：

| 配置 | 是否必需 | 说明 |
|---|---|---|
| `ICH_AI_CRYPTO_KEY` | **必需** | 落库加密主密钥，建议足够长的随机串（如 32 字节以上 Base64 / 十六进制）；未配置时后台无法保存新的 API Key |
| `ICH_AI_API_KEY` | 可选 | 服务商密钥；仅在 DB 无配置记录时作为默认值；后台保存 DB 配置后以 DB 为准 |
| `ICH_AI_BASE_URL` | 可选 | OpenAI 兼容地址（白名单服务商） |
| `ICH_AI_MODEL` | 可选 | 默认模型名 |
| `ICH_AI_ENABLED` | 可选 | 模型开关，默认 `false`（离线） |

> 生产环境密钥、JWT 密钥、CORS 来源等均应通过环境变量 / 配置中心注入；当前代码内默认值仅用于本地开发与演示。

---

## 七、测试与联调结果

### 7.1 后端自动化测试

**AI 包本轮复跑（35 例，全部通过）：**

| 测试类 | 用例数 | 结果 |
|---|---|---|
| `AiModelConfigAdminTests`（本轮新增） | 5 | 0 失败 0 错误 |
| `SecretCipherUnitTests`（本轮新增） | 5 | 0 失败 0 错误 |
| `AiConnectionAdminTests` | 4 | 0 失败 0 错误 |
| `AiConnectionTesterUnitTests` | 9 | 0 失败 0 错误 |
| `AiKnowledgeContentValidationTests` | 3 | 0 失败 0 错误 |
| `AiAnswerLengthUnitTests` | 4 | 0 失败 0 错误 |
| `AiRetrievalUnitTests` | 5 | 0 失败 0 错误 |

**全量回归：221 例，失败 7，错误 0。** 7 个失败均为既有历史技术债（与第五轮基线同名同根因），本轮未新增失败：

- 待审核项目 id 漂移：`pendingProjectNotVisible`、`cannotInteractWithPending`、`unpublishedAndDeletedProjectsAreHidden`、`createWithPendingProject`；
- 预置收藏与测试开关冲突：`favoriteVisibleOnBothEndpoints`、`favoriteToggleIdempotent`；
- 历史总数断言过时：`projectListPaging`。

**本轮新增用例覆盖的需求点：**

| 需求点 | 覆盖用例 |
|---|---|
| 配置保存并持久化 | `adminSavePersistsAndMasks`（保存后读取，启用 / 已配 Key 持久化） |
| 密钥加解密 | `SecretCipherUnitTests` 往返一致、随机 IV、篡改拒绝 |
| 脱敏不回显 | `adminSavePersistsAndMasks`（响应不含明文，`keyMasked` 非空） |
| 权限校验 | `anonymousRejected`（401）、`plainUserRejected`（403） |
| 运行时刷新 | 保存后 `refresh()`，读取接口返回最新快照（`adminSavePersistsAndMasks`） |
| 模型切换 | `failedTestDoesNotOverwriteConfig`（GLM → 硅基流动，服务商持久化） |
| 测试失败保护 | `failedTestDoesNotOverwriteConfig`（429 后原启用状态 / 服务商 / Key 未被覆盖） |
| 离线降级 | `offlineFallbackByDefault`（无 DB 配置时命中问题走 `TEMPLATE`） |

### 7.2 前端构建

- `npm run build`（vite 5）成功，1749 个模块转换完成，约 9.96s；`AdminAiSettings` 分包正常产出，无语法 / 编译错误。

### 7.3 未做的联调项（如实记载）

- 本轮未启动真实 H2 jar 进程做接口探针（`GET /api/ai/status`、命中 / 无命中在线链路）；离线降级链路由集成测试 `offlineFallbackByDefault` 覆盖。
- 真实模型在线生成、usage 回填、超时 / 限流 / 降级的在线路径，需配置真实 Key 后实测。

---

## 八、尚未完成与后续事项

1. **真实模型在线联调（前置条件）**：需提供 `ICH_AI_CRYPTO_KEY` 与可用模型 API Key；在线回答质量、token 用量、超时与降级路径待配置后实测，本轮未伪造成功。
2. **进程级联调探针**：补跑后端启动后的 `/api/ai/status` 与问答命中 / 无命中接口验证；当前以集成测试代替。
3. **既有测试技术债**：7 个历史失败建议按前轮报告修复（动态查待审核 id、改用未预置收藏目标、去掉硬编码总数断言），本轮未改动。
4. **检索能力增强（沿用第五轮局限）**：当前为 LIKE + 词权重，未接中文分词与向量检索；近义词、长尾问法召回有限。
5. **代词消解 / 多轮指代（沿用第五轮局限）**：离线模板不解析“他 / 该项目”等指代；在线模型结合历史可缓解。
6. **前端 AI 页登录拦截**：沿用现状未放开，与后端游客可体验口径不一致，本轮未处理。
7. **MySQL 正式环境同步**：新表 DDL 已在 `sql/00_schema.sql` 提供；正式库需在部署时执行建表，本轮未连接、未修改正式 MySQL 数据。

---

## 九、边界遵守自查

- ✅ 在第五轮 AI 模块基础上增量实施，未推倒重写；复用既有连接测试器、权限链、审计服务与降级链路。
- ✅ API Key 未硬编码、未返回前端；自定义 Base URL 保留 SSRF 防护；未连接或修改正式 MySQL 数据。
- ✅ 未执行未经授权的 Git add / commit / push / reset / clean / checkout；`.review/`、`frontend/.tmp-build/` 保留；未擅自删除或覆盖现有文件。
- ✅ 缺密钥时如实标注离线前提，未伪造接入成功；未开展图片优化等无关任务。
