# IDEA 单 IDE 开发环境配置说明与验证报告

- 项目目录：`D:\新建文件夹\毕业设计`
- IDE：IntelliJ IDEA 2026.2.1（旗舰版 IU，build 262.9437.185）
- 配置日期：2026-12-06
- 配置目标：IDEA 打开项目根目录，同一窗口内管理 `backend`（Spring Boot）与 `frontend`（Vue3/Vite），前后端可独立启动、停止、调试。

## 一、配置结果总览

| 维度 | 配置 |
| --- | --- |
| 项目 JDK | `temurin-17`（OpenJDK 17.0.20.1，路径 `D:/biancheng/java/JDK`，IDEA 用户级 JDK 表已存在） |
| 后端构建 | 项目自带 Maven 3.9.9（`tools\apache-maven-3.9.9`），`settings.xml` 指向本地仓库 `tools\m2repo` |
| 后端运行配置 | `Backend: Spring Boot (H2, 8080)`，主类 `com.yuxi.ich.IchPlatformApplication`，profile=h2 |
| 前端 Node | Node.js v24.20.0 / npm 11.19.0（`D:\biancheng\java\New Folder\node.exe`） |
| 前端运行配置 | `Frontend: npm dev (5173)`，脚本 `dev`，Vite 端口 5173，代理 `/api`、`/uploads` → `localhost:8080` |
| 语法支持 | 旗舰内置插件覆盖 Java、Maven、Spring、JavaScript/TypeScript、Vue、CSS、HTML、JSON、Vite、Node.js |

## 二、本次新增的配置文件

> 开工前已确认 `.idea\`、`backend\.idea\`、`frontend\.idea\` 均不存在；以下为新建文件，未覆盖任何既有配置。`.gitignore` 已忽略 `.idea/`、`*.iml`，这些文件不会被 Git 跟踪。

| 文件 | 作用 |
| --- | --- |
| `.idea\misc.xml` | 项目 SDK 绑定 `temurin-17`，语言级别 JDK_17，编译输出指向 `backend/target/classes` |
| `.idea\modules.xml` | 登记两个模块：`backend.iml`、`frontend.iml` |
| `.idea\encodings.xml` | 属性文件默认 UTF-8 |
| `.idea\vcs.xml` | 将项目根映射为 Git 仓库 |
| `backend.iml` | 后端 Java 模块：源码 `src/main/java`、资源 `src/main/resources`、测试 `src/test/java`，排除 `target` |
| `frontend.iml` | 前端 Web 模块：内容根 `frontend`，排除 `node_modules`、`dist` |
| `.idea\runConfigurations\Backend_Spring_Boot_H2.xml` | 后端 Spring Boot 共享运行配置 |
| `.idea\runConfigurations\Frontend_npm_dev_5173.xml` | 前端 npm 共享运行配置 |

## 三、后端配置说明

### 3.1 JDK 与 Maven

- 项目 SDK 复用 IDEA 已注册的 `temurin-17`（本机实测 `java -version` = OpenJDK Temurin 17.0.20.1，`javac 17.0.20.1`）。
- Maven 使用项目自带 3.9.9；实测 `mvn -version`：Apache Maven 3.9.9，Java 17.0.20.1，runtime 指向本机 JDK。
- 依赖本地仓库：`tools\m2repo`；未使用系统全局 Maven（系统 PATH 中无 `mvn`，IDEA 内置 Maven 或项目 Maven 均可）。

### 3.2 Spring Boot 运行配置

| 项 | 值 |
| --- | --- |
| 配置名 | `Backend: Spring Boot (H2, 8080)` |
| 类型 | Spring Boot |
| 模块 | `backend` |
| 主类 | `com.yuxi.ich.IchPlatformApplication` |
| 激活 profile | `h2`（独立 H2 内存库，无需 MySQL） |
| JRE | `temurin-17` |
| 服务端口 | 8080（`application.yml` 内 `server.port=8080`） |
| 前置构建 | Make（编译后启动） |

> 端口 8080 由后端配置文件决定；运行配置不另写端口，避免与 `application.yml` 双口径。H2 profile 启动即建内存库并执行 `schema-h2.sql` / `data-h2-demo.sql`，重启即清空，仅用于开发演示。

## 四、前端配置说明

### 4.1 Node 与依赖

- Node 解释器：`D:\biancheng\java\New Folder\node.exe`（v24.20.0），npm 11.19.0。
- 依赖已安装：`frontend\node_modules` 在位；`vite`、`@vitejs/plugin-vue`、`vue`、`element-plus`、`pinia`、`vue-router`、`axios` 均在位。

### 4.2 npm 运行配置

| 项 | 值 |
| --- | --- |
| 配置名 | `Frontend: npm dev (5173)` |
| 类型 | npm |
| package.json | `$PROJECT_DIR$/frontend/package.json` |
| 命令 / 脚本 | `run` → `dev`（即 `vite`） |
| 端口 | 5173（`vite.config.js`，`host=0.0.0.0`） |
| 代理 | `/api`、`/uploads` → `http://localhost:8080` |

### 4.3 语法支持核对

IDE 旗舰内置插件清单中已包含：`java`、`maven-plugin`、`Spring`、`spring-boot-plugin`、`nodeJS`、`vuejs-plugin`、`javascript-plugin`、`vitejs`、`webpack`、`html-tools`、`postcss-plugin`、`sass-plugin`、`less`、`json`、`markdown`。即 Vue 单文件组件、JavaScript/TypeScript、CSS/SCSS/Less、HTML、JSON 在 IDEA 内可获得语法高亮、补全与基础检查；无需额外安装前端语言插件。

## 五、前后端独立启停与调试

### 5.1 启动顺序

1. 先启动后端运行配置 `Backend: Spring Boot (H2, 8080)`，等待 Tomcat 8080 就绪。
2. 再启动前端运行配置 `Frontend: npm dev (5173)`，浏览器访问 `http://localhost:5173/`。
3. 前端 `/api`、`/uploads` 自动代理到后端 8080，无需跨域额外配置。

### 5.2 停止与调试

- 停止：在 IDEA 运行工具窗口分别点红色停止按钮，前后端互不影响，可单独停掉其中一个。
- 调试：后端在 IDEA 内对 Java 代码打断点，以 Debug 方式启动后端即可命中断点；前端如需断点，可用 IDEA 内置 JavaScript 调试器绑定 5173 页面。
- 两个运行配置相互独立，可同时常驻，也可只启其一。

## 六、实际验证结果

### 6.1 前端 dev（Node 24.20.0 + Vite 5.4.21）

| 检查项 | 结果 |
| --- | --- |
| dev 启动 | `VITE v5.4.21 ready in 843 ms`，监听 5173（PID 5796） |
| 首页访问 | `http://localhost:5173/` → HTTP 200，返回 index HTML（399 字节） |
| 接口代理 | `GET /api/stats/overview`（经 5173 代理到 8080）→ HTTP 200；返回 projects 53、inheritors 23、articles 27、activities 15、signups 46、favorites 93、comments 38 |
| 图片代理 | `/uploads/b1.jpg` → HTTP 200，393165 字节，`image/jpeg`；`/uploads/p1.jpg` → HTTP 200，336927 字节，`image/jpeg` |

### 6.2 后端 H2 实例（Maven 3.9.9 + JDK 17）

> 因 8080 已被历史遗留后端实例占用，本次验证在临时端口 18080 新起一个 H2 实例，等价于后端运行配置所执行的 `spring-boot:run` 链路；未停止历史实例。

| 检查项 | 结果 |
| --- | --- |
| 启动 profile | `The following 1 profile is active: "h2"` |
| 数据源 | HikariPool 连接 `jdbc:h2:mem:ich`，user=SA；H2 console `/h2-console` 可用 |
| 启动耗时 | `Started IchPlatformApplication in 4.067 seconds`，Tomcat 监听 18080 |
| 接口验证 | `GET /api/stats/overview` → HTTP 200；返回 projects 53、inheritors 23、articles 27、activities 14、signups 45、favorites 92、comments 35（独立内存库口径，与另一实例计数略有差异属正常） |

### 6.3 验证后清理

- 本次为验证临时启动的前端（5173）与后端（18080）实例已停止，对应端口已释放。
- 历史遗留后端实例（8080，PID 8348 及其 Maven 父进程 3564）保持原样，未停止。
- 未连接正式 MySQL；未修改业务代码、演示数据与数据库。

## 七、兼容性与遗留事项

1. **Node 24 兼容性**：Vite 5.4.21 在 Node v24.20.0 下可正常加载并启动 dev 服务；`vite --version` 识别为 `vite/5.4.21 win32-x64 node-v24.20.0`。
2. **生产构建（`vite build`）受限**：本机两次 `vite build` 均在 esbuild 清理临时目录时报 `Access is denied`（`%LOCALAPPDATA%\Temp\esbuild-*` 删除被拒）。1749 个模块已成功转换，报错点在 esbuild 临时文件清理阶段，属本机 Temp 目录权限/占用的环境问题，**非前端代码或 Node 24 兼容问题**；历史 `build-19/21` 曾成功产出 `dist`。后续若需打包，先排查 Temp 权限或安全软件占用，再重试 build。
3. **Maven 未入系统 PATH**：命令行直敲 `mvn` 不可用；在 IDEA 内使用内置 Maven 或指定 `tools\apache-maven-3.9.9` 即可，不影响 IDEA 运行配置。
4. **首次打开 IDEA 的确认项**：
   - 打开项目根目录后，等待 Maven 自动导入 `backend`；若 IDEA 提示未识别 Maven 工程，右键 `backend\pom.xml` → `Add as Maven Project`。
   - Settings → Build → Build Tools → Maven 确认 Maven home 指向 `tools\apache-maven-3.9.9`，User settings file 指向 `tools\settings.xml`。
   - Settings → Languages & Frameworks → Node.js 确认解释器为 `D:\biancheng\java\New Folder\node.exe`；若下拉为空，手动新增该路径。
5. **真实 GLM 在线联调**仍为历史 pending 事项（任务 138/139/140），本轮未涉及，未用 Mock 冒充在线结果。

## 八、边界合规自检

| 约束 | 执行情况 |
| --- | --- |
| 保护现有 102 项未提交改动 | 遵守；未覆盖、未提交、未推送、未切分支、未清理 |
| 不覆盖现有配置 | 遵守；开工前确认无 `.idea`/`*.iml`，配置均为新建 |
| 不改业务代码、演示数据、数据库 | 遵守 |
| 不连接正式 MySQL | 遵守；验证全程使用 H2 内存库 |
| 不做 Git 写操作 | 遵守；仅只读查看分支/远端 |
| 不清理文件 | 遵守；未删除任何项目文件 |
| 新增项目配置前先查重 | 遵守；已逐项确认无既有同名配置 |

## 九、附：关键路径与端口速查

| 项 | 值 |
| --- | --- |
| 项目根 | `D:\新建文件夹\毕业设计` |
| 后端模块 | `backend\`（Maven，Spring Boot 3.2.5 / Java 17） |
| 前端模块 | `frontend\`（Vue 3.4.27 / Vite 5.2.11） |
| JDK | `D:\biancheng\java\JDK`（temurin-17） |
| 项目 Maven | `tools\apache-maven-3.9.9\bin\mvn.cmd` |
| Maven 设置 / 本地仓库 | `tools\settings.xml`、`tools\m2repo` |
| Node / npm | `D:\biancheng\java\New Folder\node.exe`（v24.20.0 / npm 11.19.0） |
| 后端端口 | 8080（H2 profile 默认） |
| 前端端口 | 5173，代理 `/api`、`/uploads` → 8080 |
