# 本机开发环境与 IDE 适配检查报告

- 检查日期：2026-12-06
- 项目目录：`D:\新建文件夹\毕业设计`
- 检查性质：**只读盘点**。本轮未安装/卸载/更新任何软件，未修改环境变量、注册表、用户配置或项目文件，未执行任何 Git 写操作，未启动/停止现有服务，未连接正式 MySQL。
- 说明：以下版本与路径均来自本机实际命令与文件探测；无法从本机直接证实的项已单独标注。

## 一、电脑开发环境实测

### 1.1 操作系统与硬件

| 项 | 实测结果 |
| --- | --- |
| 操作系统 | Microsoft Windows 11 家庭版 中文版 |
| 系统版本 / 内部版本 | 10.0.26100（Build 26100） |
| 系统架构 | 64 位（x64） |
| CPU | AMD Ryzen 7 7735H with Radeon Graphics |

### 1.2 Java / JDK / Maven

| 工具 | 实测版本 | 路径 / 说明 |
| --- | --- | --- |
| JDK（java） | OpenJDK Temurin 17.0.20.1（64-Bit Server VM） | `D:\biancheng\java\JDK\bin\java.exe` |
| 编译器（javac） | 17.0.20.1 | `D:\biancheng\java\JDK\bin\javac.exe` |
| `JAVA_HOME` | `D:\biancheng\Java\JDK` | 已设置；PATH 含 `D:\biancheng\java\JDK\bin` |
| Maven | 3.9.6（wrapper 解压版）；项目另带 3.9.9 发行版 | `C:\Users\shayin\.m2\wrapper\dists\apache-maven-3.9.6\bin\mvn.cmd`；`tools\apache-maven-3.9.9\bin\mvn.cmd` |
| Maven 系统 PATH | **未配置** | 命令行直接敲 `mvn` 找不到；需用全路径、项目 `tools` 内 Maven 或 IDE 内置 Maven |

> Maven 实测可运行：`mvn -version` 显示 Apache Maven 3.9.6，Java version 17.0.20.1，runtime 指向本机 JDK。

### 1.3 Node.js / npm

| 来源 | node 版本 | npm 版本 | 路径 / 说明 |
| --- | --- | --- | --- |
| 当前 PATH 上生效的 node | v22.23.2 | 10.9.8 | 位于 DoubaoWork 运行时基座目录（`...\sandbox_runtime\bases\...\node`），属临时运行时，**不是持久全局安装** |
| 持久目录内的独立 node | v24.20.0 | 11.19.0 | `D:\biancheng\java\New Folder\node.exe`、`npm.cmd`；**未加入系统 PATH** |
| 标准全局目录 `C:\Program Files\nodejs` | 不存在 | 不存在 | 未在该目录检测到 node/npm |

> 结论：本机没有一套“已固定进系统 PATH 的持久 Node”。当前命令行可用的 node 来自运行时基座，环境变更后可能失效；前端构建前需确认使用的 Node 版本。

### 1.4 Git

| 项 | 实测结果 |
| --- | --- |
| Git 版本 | 2.53.0.windows.1 |
| 可执行路径 | `D:\biancheng\git\Git\cmd\git.exe`，已在 PATH |

### 1.5 数据库 / 缓存

| 组件 | 实测情况 |
| --- | --- |
| MySQL Server 8.0 | 已安装：`C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqld.exe`、`mysql.exe`（本轮未连接、未校验实例状态） |
| Redis | 未检测到 `redis-server` / `redis-cli`；项目本身也未实际连接 Redis（限流与令牌黑名单为进程内内存实现），不阻塞开发 |

### 1.6 环境变量与命令可用性小结

- `JAVA_HOME` 已设置，`java` / `javac` / `git` 在 PATH 上可直接调用。
- `mvn` 不在 PATH；`node` / `npm` 在 PATH 上，但当前生效的是临时基座版本。
- 未修改任何环境变量。

## 二、已安装开发工具盘点

### 2.1 已检测到的 IDE

| 工具 | 版本 | 安装路径（主程序） | 状态判断 |
| --- | --- | --- | --- |
| IntelliJ IDEA | 2026.2.1 | `D:\biancheng\java\IntelliJ IDEA\IntelliJ IDEA 2026.2.1\bin\idea64.exe` | 程序目录完整、可执行文件存在；本轮按约束**未实际启动**验证 |
| VS Code | 1.140.0 | `D:\biancheng\VS Code\Microsoft VS Code\Code.exe` | 程序目录完整、可执行文件存在 |
| PyCharm | 2025.3.1 | `D:\biancheng\python\pycharm\PyCharm 2025.3.1\bin\pycharm64.exe` | 已安装；本项目为 Java/Vue，PyCharm 不适用 |

### 2.2 未检测到安装的工具

| 工具 | 探测结果 |
| --- | --- |
| WebStorm | 未在 JetBrains 安装目录与配置中检测到，未安装 |
| Android Studio | 常见安装路径均不存在；仅 `%LOCALAPPDATA%` 下有残留 `Emulator` 目录，未检测到 `studio64.exe` |
| Cursor | 未检测到安装目录与 `cursor.exe` |
| Trae | `D:\biancheng\TRAE\Trae` 下仅有 `debug.log`，未落地主程序；`%APPDATA%\Trae` 存在配置残留；未检测到 `trae.exe` |
| GitHub Copilot（独立/扩展本体） | `%LOCALAPPDATA%\github-copilot` 缓存目录存在，但 `~/.vscode/extensions` 中**未见到 Copilot 扩展本体**；是否可用需在 VS Code 扩展面板进一步确认 |

### 2.3 VS Code 已安装扩展（实测目录）

**前端相关 / 语言**
- `vue.volar` 3.3.12、3.4.0（Vue 官方语言服务，Volar）
- `ms-ceintl.vscode-language-pack-zh-hans`（简体中文包）
- `ms-ceintl.vscode-language-pack-zh-hant`（繁体中文包）
- `yzhang.markdown-all-in-one`（Markdown 辅助）

**AI 辅助类扩展 / 客户端（本机存在）**
- `alibaba-cloud.tongyi-lingma` 2.6.10 / 2.6.11（通义灵码）
- `aminer.codegeex` 2.27.6（CodeGeeX）
- `codeium.codeium` 1.49.2
- `marscode.marscode-extension` 1.7.8（MarsCode）
- `saoudrizwan.claude-dev` 4.1.22 / 4.1.28
- `tencent-cloud.coding-copilot` 4.12.x（腾讯 Coding Copilot）
- 另检测到 `CodeBuddy`、`ZCode`、`cloud-code` 等 AI 辅助相关目录

**缺失的关键扩展**
- 未检测到 Red Hat Java 扩展包（`Extension Pack for Java` / `redhat.java`）；VS Code 内暂无 Java 开发所需的语言支持。
- 未检测到 Vetur（老版 Vue 扩展）；当前以 Volar 为准。

## 三、项目适配情况检查

### 3.1 后端（Spring Boot / Maven）

| 项 | 实测 |
| --- | --- |
| 构建工具 | Maven（`backend\pom.xml`） |
| Spring Boot | 3.2.5 |
| Java 版本 | 17（`java.version=17`），与本机 JDK 17.0.20.1 匹配 |
| 主要依赖 | spring-boot-starter-web / validation / security、MyBatis-Plus 3.5.7、MySQL 驱动（runtime）、H2（compile）、spring-boot-starter-data-redis（预留未连接）、JJWT 0.12.5、spring-boot-starter-test |
| 结构适配 | 标准 Maven 工程（`src/main/java`、`src/main/resources`、`src/test/java`），**适合直接用 IDEA 导入** |
| Maven Wrapper | `backend` 下未检测到 `mvnw` / `.mvn` wrapper；需依赖本机或项目 `tools` 内 Maven，或 IDE 内置 Maven |
| 编译产物 | `backend\target\classes` 已存在（历史编译产物） |

### 3.2 前端（Vue3 / Vite）

| 项 | 实测 |
| --- | --- |
| 框架 | Vue 3.4.27 + Vue Router 4.3.2 + Pinia 2.1.7 |
| 构建工具 | Vite 5.2.11，`@vitejs/plugin-vue` 5.0.4 |
| UI / 网络 | Element Plus 2.7.5、`@element-plus/icons-vue`、Axios 1.7.2 |
| 脚本 | `npm run dev`（vite）、`npm run build`（vite build）、`npm run preview` |
| 结构适配 | 标准 Vite 工程（`index.html`、`src`、`public`、`vite.config.js`），**适合 VS Code（Volar）或 WebStorm 打开** |
| 依赖安装 | `frontend\node_modules` 已存在；`package-lock.json` 已存在 |
| 构建产物 | `frontend\dist` 已存在（历史构建产物） |

### 3.3 IDE 运行配置文件

| 配置位置 | 是否存在 |
| --- | --- |
| 根目录 `.idea` / `.vscode` | 不存在 |
| `backend\.idea` / `backend\.vscode` | 不存在 |
| `frontend\.idea` / `frontend\.vscode` | 不存在 |

> 项目内尚未提交 IDE 运行配置；首次在 IDE 打开后由 IDE 自动生成，或手动补 Run Configuration。

### 3.4 端口与代理

| 服务 | 端口 / 配置 |
| --- | --- |
| 后端 | `server.port=8080`，context-path `/` |
| 前端 dev | Vite `server.port=5173`，`host=0.0.0.0` |
| 前端代理 | `/api`、`/uploads` 代理到 `http://localhost:8080`（`vite.config.js`） |

### 3.5 数据库 profile 与启动口径（只读核对配置）

- 默认激活 `h2` profile：H2 内存库，开箱即用，无需外部 MySQL；控制台 `/h2-console`。
- `mysql` profile：连接 `localhost:3306/dsh_ich`，必须显式提供 `ICH_DB_USER` / `ICH_DB_PASSWORD` / `ICH_JWT_SECRET`，缺失即启动失败。
- Redis starter 仅为多实例扩展预留，当前未实际连接。

### 3.6 Git 状态（只读，未做任何写操作）

| 项 | 实测 |
| --- | --- |
| 当前分支 | `main` |
| 远端 | `origin  git@github.com:starry0616/ich-platform.git`（fetch / push） |
| 未提交改动 | 102 项（历史遗留工作区改动；本轮未提交、未推送、未切分支、未清理） |
| 最近提交（只读） | `0375f7e docs: update backend README...`；`6e7f855 fix: 安全加固...`；`24bba66 fix: harden media upload...` |

## 四、适配结论与建议

### 4.1 哪些工具适合打开和运行本项目

| 模块 | 适合工具 | 说明 |
| --- | --- | --- |
| 后端 Spring Boot / Maven | **IntelliJ IDEA 2026.2.1**（首选） | 标准 Maven 工程，IDEA 内置 Maven 与 JDK 识别最顺；本机 JDK 17 与项目要求匹配 |
| 前端 Vue3 / Vite | **VS Code 1.140.0**（已装 Volar）；WebStorm 亦可但本机未安装 | VS Code 缺 Java 扩展包，不适合承担后端；做前端够用 |
| Python 相关 | PyCharm 2025.3.1 | 本项目无 Python 运行时依赖，不参与主流程 |

### 4.2 推荐工具组合

- **后端开发 / 调试**：IntelliJ IDEA 2026.2.1，导入 `backend`（Maven 工程），JDK 选本机 Temurin 17.0.20.1，Maven 可用 IDE 内置或项目 `tools\apache-maven-3.9.9`。
- **前端开发 / 调试**：VS Code 1.140.0，打开 `frontend`，Volar 已就绪。
- **AI 辅助**：本机已装多款 AI 编码扩展（通义灵码、CodeGeeX、Codeium、MarsCode、Claude Dev、腾讯 Coding Copilot 等），按习惯选用即可；Copilot 本体是否可用需在扩展面板确认。

### 4.3 仍缺少或需补齐的环境 / 配置

1. **持久 Node 未进系统 PATH**：当前 PATH 上的 node 是临时基座版本；建议部署前固定一套 Node（持久目录内 v24.20.0 或另行安装 LTS）并加入 PATH，避免换环境后前端构建找不到命令。
2. **Maven 未进系统 PATH**：命令行直敲 `mvn` 不可用；可在 IDE 内用内置 Maven，或后续把项目 `tools\apache-maven-3.9.9` 配入 PATH（本轮未改）。
3. **VS Code 缺 Java 扩展包**：若打算用 VS Code 看后端，需补 `Extension Pack for Java`；否则后端统一走 IDEA。
4. **无项目级 IDE 运行配置**：`.idea` / `.vscode` 均不存在；首次导入后按需补后端启动配置（主类、JDK 17、profile=h2）与前端 dev 配置。
5. **Redis 未安装**：当前项目未实际依赖，不阻塞；如未来做多实例会话/限流再评估。
6. **MySQL 实例状态未校验**：本机已装 MySQL 8.0 客户端/服务端，但本轮未连接；生产/联调前需确认实例可启动、库表与种子 SQL 已导入。

### 4.4 下一阶段部署方案（按阶段）

**阶段 A：本地开发态（H2 内存库，最快跑通）**
1. 用 IDEA 导入 `backend`，确认 JDK 17、Maven 可用；先执行一次 Maven 编译 / 测试（沿用既有 H2 隔离测试口径）。
2. 用 VS Code 打开 `frontend`，确认 Node/npm 可用后 `npm install`（依赖已存在，可先 `npm run build` 校验）。
3. 启动后端（默认 h2 profile，8080），再启动前端 dev（5173，代理到 8080），浏览器访问前端页面做联调。

**阶段 B：生产 / 联调态（MySQL profile）**
1. 确认 MySQL 8.0 实例运行，按 `sql/00_schema.sql` 与种子 SQL 建库灌数。
2. 配置环境变量 `ICH_DB_USER`、`ICH_DB_PASSWORD`、`ICH_JWT_SECRET`（JWT 密钥不少于 32 字节随机串）。
3. 以 `mysql` profile 启动后端（`start-prod.cmd` 或 `java -jar`），前端 `vite build` 产出 `dist` 后由 Web 服务器托管，跨域来源通过 `ICH_CORS_ORIGINS` 精确配置。

**阶段 C：验收前复核**
1. 复跑后端全量 Maven 测试与前端构建，记录结果。
2. 核对端口、代理、profile 与数据库连接口径；确认未把任何真实凭据 / API Key 提交进仓库。
3. 本轮及历史未提交工作继续保留，部署动作与 Git 提交另行授权后再执行。

## 五、检查边界声明

- 本轮为只读盘点：未安装、卸载、更新软件；未改系统环境变量、注册表、用户配置；未改项目文件；未执行 Git 提交 / 推送 / 切分支 / 清理；未启动或停止现有服务；未连接正式 MySQL。
- 报告未记录任何 API Key、密码或敏感凭据；配置文件中的默认开发密钥不在此复述。
- 工具“能否正常启动”除命令行版本探测外，未实际拉起 IDE 主程序；路径与可执行文件存在性已逐项核实。
