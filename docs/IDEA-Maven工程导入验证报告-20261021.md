# IDEA 后端 Maven 工程导入验证报告（2026-10-21）

- 项目目录：`D:\新建文件夹\毕业设计`
- IDE：IntelliJ IDEA 2026.2.1（build IU-262.9437.185），进程已打开工程根目录
- 本轮目标：将 `backend/pom.xml` 正式导入 IDEA Maven 工程模型（Add as Maven Project），等待依赖解析与索引完成，核验 Maven 工具窗口、第三方依赖识别、Java 文件报红情况，并确认原有两个运行配置保留。
- 关联基线：《IDEA部署运行验证报告-20261207.md》第八节"待确认/补救项"第 1 条，本轮闭环。

## 一、结论概览

| 核验项 | 状态 | 证据 |
| --- | --- | --- |
| 1. `backend/pom.xml` 加入 IDEA Maven 工程模型 | 已完成 | `.idea\misc.xml` 的 `MavenProjectsManager` 登记 `$PROJECT_DIR$/backend/pom.xml`；项目树 `backend [ich-platform]`，pom.xml 图标为蓝色 Maven `m` |
| 2. Maven 依赖解析与 IDEA 索引 | 已完成 | Maven 插件解析出具体版本；本地仓库核心 jar 在位；`mvn -o compile` 退出码 0；主类注解已解析、main 入口绿色三角就位 |
| 3. Maven 工具窗口出现 backend 工程及生命周期 | 已完成 | 右侧 Maven 工具窗口 `ich-platform` 节点，含「生存期、插件、依赖项、仓库」四个子项 |
| 4. Spring Boot / Spring Security / MyBatis-Plus / JWT 等依赖正常识别 | 已完成 | 本地仓库对应 jar 全部在位（版本见第三节），离线编译全量通过 |
| 5. 主要 Java 文件无因缺依赖导致的报红 | 已完成 | 主类编辑器无红色波浪线、无红色字体；命令行全量编译 exit 0 兜底覆盖 136 个 Java 源文件 |
| 6. 原有两个运行配置保留 | 已完成 | 两个运行配置 XML 文件完好、本轮未被改写；前端配置在顶部下拉可见 |

## 二、导入方式与过程说明

- 自动化通道对 IDEA 自绘控件（项目树、上下文菜单、意图弹层、工具窗口、下拉弹层）的无障碍树仅暴露窗口/面板骨架，无控件索引；合成右键事件、合成键盘快捷键（`Ctrl+Shift+A`、`Ctrl+Shift+O`、双击 Shift、`Alt+Enter`）在本实例不被 IDEA 接收，且屏幕 125% 缩放下坐标点击存在系统性偏移，无法在自动化内完成「Add as Maven Project」菜单点击。
- 按安全要求，**未修改任何业务代码、pom.xml、数据库或演示数据来绕过问题**；Maven 绑定由用户在 IDEA 图形界面手动完成，随后由助手进行只读复核与验证。
- 导入后工程模型已持久化到磁盘（见第四节），重启 IDEA 后绑定仍然保留。

## 三、依赖识别核验（本地仓库 `tools\m2repo`）

| 依赖 | 本地仓库 jar 版本 | 结果 |
| --- | --- | --- |
| spring-boot-starter-web | 3.2.5 | 在位 |
| spring-boot-starter-security | 3.2.5 | 在位 |
| mybatis-plus-spring-boot3-starter | 3.5.7 | 在位 |
| jjwt-api | 0.12.5 | 在位 |
| jjwt-impl | 0.12.5 | 在位 |
| h2 | 2.2.224 | 在位 |

- 离线编译：`tools\apache-maven-3.9.9\bin\mvn.cmd -o -q -f backend\pom.xml compile`，退出码 **0**，无错误输出。
- Maven 工具窗口「插件」节点已解析出版本：clean 3.3.2、compiler 3.11.0、deploy 3.1.1、install 3.1.1、jar 3.3.0、resources 3.3.1、site 3.12.1、spring-boot-maven-plugin 3.2.x、surefire 3.1.2。

## 四、工程模型落盘证据（只读）

### 4.1 `.idea\misc.xml`

- `ExternalStorageConfigurationManager enabled="true"`：后端模块与 Maven 依赖库走 IDEA 外部存储管理。
- `MavenProjectsManager → originalFiles` 登记 `$PROJECT_DIR$/backend/pom.xml`。
- `ProjectRootManager`：语言级别 `JDK_17`，项目 SDK `temurin-17`，编译输出 `backend/target/classes`。

### 4.2 `.idea\modules.xml`

- 现仅登记 `frontend.iml`；`backend.iml` 仍在磁盘，但后端模块改由 Maven 外部存储接管。

### 4.3 `backend.iml`

- 仅保留 `inheritedJdk` 与三条 `sourceFolder`（main/java、main/resources、test/java）及 `target` 排除项；**未出现手写 library 条目**。
- 说明：这是 2026.2 版本在 `ExternalStorageConfigurationManager` 开启下的正常表现——Maven 依赖库不写入项目 `.idea\libraries`、也不写进项目 iml，而是由 IDEA 外部缓存管理；与导入失败无关，判断依据以 `misc.xml` 的 `MavenProjectsManager` 登记、Maven 工具窗口节点和编译通过为准。

## 五、编辑器报红核验

- 打开后端主类 `com.yuxi.ich.IchPlatformApplication`：
  - 窗口标题与标签页显示 `IchPlatformApplication.java [ich-platform]`，模块归属 `ich-platform`。
  - `@SpringBootApplication`、`@EnableTransactionManagement` 注解类已解析（注解后关联出 VCS 作者标识）。
  - 类左侧与 `main` 方法左侧出现绿色运行三角，IDEA 已识别为可运行 Spring Boot 主类。
  - 代码无红色波浪线、无红色字体；编辑器右上角仅有 1 条意图/告警提示（黄色灯泡标 `1`），非编译错误。
- 兜底核验：离线编译在完整 Maven classpath 下通过，覆盖全部后端 Java 源文件，不存在因缺依赖导致的编译型报红。

## 六、运行配置保留核验（只读）

| 配置名 | 类型 | 关键项 | 文件状态 |
| --- | --- | --- | --- |
| `Backend: Spring Boot (H2, 8080)` | Spring Boot | 模块 `backend`；主类 `com.yuxi.ich.IchPlatformApplication`；`ACTIVE_PROFILES=h2`；JRE `temurin-17`；前置 Make | `.idea\runConfigurations\Backend_Spring_Boot_H2.xml` 完好，最后修改 2026/12/6 16:45，本轮未改写 |
| `Frontend: npm dev (5173)` | npm（`js.build_tools.npm`） | `package.json=$PROJECT_DIR$/frontend/package.json`；命令 `run`，脚本 `dev`；Node 指向 v24.20.0 | `.idea\runConfigurations\Frontend_npm_dev_5173.xml` 完好，最后修改 2026/12/6 16:45，本轮未改写 |

- 顶部运行配置下拉当前显示 `Frontend: npm dev (5173)`，前端配置已被 IDEA 加载；后端配置 XML 在位且模块指向 `backend`，随工程一并加载。

## 七、Git 与合规复核（只读）

- 分支：`main`；未提交改动 **105** 项，与导入前一致，全部保留；暂存区 **0** 项。
- 最近提交未变化：`0375f7e docs: update backend README ...`。
- 本轮未执行 add / commit / push / 切分支 / reset / clean / stash；未删除任何文件；未连接正式 MySQL（演示仍走 H2 内存库）。

## 八、受限与遗留说明

1. Maven 工具窗口「依赖项」子列表在自动化中未能展开（自绘箭头受坐标偏移限制）；该子项是否逐条列出以本地仓库 jar 在位 + 编译通过作为识别依据。
2. 顶部运行配置下拉弹层在自动化中未能展开逐项查看；后端配置以离线 XML 核验为准。
3. 本轮前后端命令行实例均未运行（8080 / 5173 无监听），未重新启动服务；如需在 IDEA 界面内启动，先确认对应端口未被占用。
4. 索引全部完成后，可在 Maven 工具窗口点一次刷新按钮做最终确认；如个别文件短暂提示报红，多为索引未完成，等待后台进度结束即可。

## 九、附图

- `docs\screenshot-maven-import-20261021.png`：当前 IDEA 界面——右侧 Maven 工具窗口 `ich-platform`（生存期 / 插件 / 依赖项 / 仓库），中部主类 `IchPlatformApplication.java`，注解解析、main 入口绿色三角就位，无红色报红。
