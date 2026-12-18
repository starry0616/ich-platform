# 节点 G：真实图片接入与替换验收报告

> 项目：ich-platform（Spring Boot + Vue）｜仓库：https://github.com/starry0616/ich-platform
> 日期：2026-12-05｜阶段定位：第三阶段「真实图片全站覆盖」——素材下载、前端接入、构建核查与分类清单。
> 衔接：候选线索与许可分级见《节点 F-真实图片候选库与许可分级报告.md》；占位退役规则见《节点 D-占位接入与 AI 图片退役验收报告.md》。

---

## 一、阶段目标与执行边界

### 1.1 目标
按节点 F 候选库，优先 B1、其次 B2，优先云南项目，为 20 个已发布非遗项目与 3 个首页 Banner 补充真实摄影图，减少占位图；下载原图、前端接入、构建核查，并输出分类清单与替换报告。

### 1.2 本轮边界（严格遵守）
- **不修改**后端业务逻辑、数据库表结构、SQL 种子脚本、用户权限及其他无关功能；本轮后端代码与 SQL 未改动。
- **Git 只读**：未切换分支，未执行 `add / commit / push / reset / clean / checkout` 等任何写操作；未清理临时文件。
- 原始既有素材（AI 项目图 `p1–p13.jpg`、Banner 图 `b1–b3.jpg`、遗留目录 `20261204/`）完整保留，不覆盖、不删除。
- 资讯、活动演示数据继续使用占位图，**不复用项目实景图冒充真实新闻或活动**；未取得授权前不上传承人人像。
- 找不到对应真实照片的配图位继续占位，**不用无关图片凑数**；来源或许可不明确的一律标注「待核实」，不标记为已授权，不伪造作者、来源与日期。

### 1.3 目录与命名约定
- 真实素材统一存放：`backend/uploads/real/`（后端 `WebConfig` 已将 `/uploads/**` 映射到 `uploads` 目录，子目录可直接访问）。
- 项目图命名：`project-<id 两位>-<slug>.<ext>`；Banner 图命名：`banner-<id>-<slug>.<ext>`。文件名清晰、稳定、便于维护。
- 前端映射文件：`frontend/src/utils/realImages.js`，导出 `PROJECT_IMAGES`、`BANNER_IMAGES` 及解析函数 `resolveProjectCover(project)`、`resolveBannerImage(banner)`。

---

## 二、前端接入方案与改动清单

### 2.1 映射解析逻辑
- `resolveProjectCover(project)`：映射表中登记了项目 id 时返回 `/uploads/real/<文件名>`，否则回退数据库 `coverUrl`。
- `resolveBannerImage(banner)`：同上，按 Banner id 解析。
- 渲染点先经映射解析，再交既有 `shouldUsePlaceholder()` 判定；退役 AI 图与遗留目录仍按节点 D 规则拦截走占位。
- 映射**只覆盖项目封面与首页 Banner**；资讯、活动、传承人头像不在映射范围。

### 2.2 改动文件
| 文件 | 改动内容 |
|---|---|
| `frontend/src/utils/realImages.js` | 新建。项目/Banner 真实图 id→文件名映射与解析函数。 |
| `frontend/src/views/home/Home.vue` | 引入映射；Banner 与「热门非遗项目」卡片封面改用 `resolveBannerImage / resolveProjectCover` 解析。 |
| `frontend/src/views/project/ProjectList.vue` | 引入映射；项目列表卡片封面改用 `resolveProjectCover` 解析。 |
| `frontend/src/views/project/ProjectDetail.vue` | 引入映射；项目详情主封面改用 `resolveProjectCover` 解析（相关体验活动封面保持原 `coverUrl`，不映射）。 |
| `frontend/src/views/admin/AdminBanners.vue` | 引入映射；后台 Banner 列表缩略预览改用 `resolveBannerImage` 解析；编辑表单 `imageUrl` 录入态保持原样。 |

### 2.3 未接入映射的页面（保持占位）
`ActivityList.vue`、`ActivityDetail.vue`、`ArticleList.vue`、`ArticleDetail.vue`、`InheritorDetail.vue` 等页面的活动/资讯/传承人封面，继续按既有 `coverUrl` 走占位判定，未引入真实项目图。

---

## 三、图片分类清单

> 许可状态口径：本轮 17 张已接入图**均未取得书面授权，也未核验到开放 CC 许可**，许可状态一律为「待核实」，不得视为可自由使用。相关性存疑者单独标注。

### 3.1 已下载并接入 · 项目封面（15 张）

| # | 项目（id） | 本站文件名 | 作品页 URL | 原图直链 | 作者 / 机构 | 发布日期 | 许可状态 | 核验状态 |
|---|---|---|---|---|---|---|---|---|
| 1 | 滇剧（3） | `project-03-dianju.jpg` | http://www.ynich.cn/collab/show/3465.html | http://www.ynich.cn/files/old/attached/image/20240928/20240928124021_27660.jpg | 云南省非遗保护中心供图；摄影 吴昭红 / 阮坤瑾 / 马秀娟；撰稿 王海 | 2024-09-28 | 机构版权，待核实 | 已核验：《哪吒闹海》舞台群像，与项目相符。 |
| 2 | 抬阁（通海高台）（4） | `project-04-gaotai.jpg` | https://m.yunnan.cn/system/2024/02/10/032942146.shtml | https://m.yunnan.cn/pic/003/060/060/00306006093_df0d4fc2.jpg | 通讯员 佟薇 / 钱国有 / 杨川 / 吴文汝 摄影；云南网 | 2024-02-10 | 媒体版权，待核实（画面带水印） | 已核验：孩童戏剧行头立于高台巡游。 |
| 3 | 峨山彝族刺绣（5） | `project-05-yixiu.jpg` | http://m.yuxi.gov.cn/yxs/zxdt/20260209/1648271.html | http://www.yuxi.gov.cn/u/cms/yxs/202602/091106192ego.jpg | 记者 饶平 文/图；玉溪市政府 | 2026-02-09 | 政府版权，待核实 | 已核验：长条围腰绣片特写，无人像。 |
| 4 | 傣族服饰（花腰傣服饰）（6） | `project-06-huoyaodai.jpg` | https://dct.yn.gov.cn/ztzl/2022n/zayn/202204/t20220426_1822806.html | https://culture.yunnan.cn/pic/003/046/638/00304663884_bf1831e2.jpg | 新平县融媒体中心供图；云南省文旅厅 | 2022-04-26 | 机构版权，待核实 | 已核验：稻田边少女群舞、银饰服饰。 |
| 5 | 景德镇手工制瓷技艺（7） | `project-07-jingdezhen.png` | https://www.news.cn/politics/20260725/cd0b35c01d9a43c59b1c6026da70c186/c.html | https://www.news.cn/politics/20260725/cd0b35c01d9a43c59b1c6026da70c186/20260725cd0b35c01d9a43c59b1c6026da70c186_2026072514b1b81379e24a5eba27332debb91cc8.png | 新华网 / 新华社；作者以候选库 F7-2 万象 / 刘天宇为准，本图作者待核 | 2026-07-25 | 媒体版权，待核实 | 已核验：柴窑灰瓦长屋外景、廊下制瓷晾坯。 |
| 6 | 宜兴紫砂陶制作技艺（8） | `project-08-zisha.jpg` | http://paper.people.com.cn/hwbwap/html/2024-07/16/content_26069335.htm | http://paper.people.com.cn/hwbwap/images/1/20240716/1721070770823_1.jpg | 受访者供图；人民日报海外版 | 2024-07-16 | 媒体版权，待核实 | 已核验：朱泥提梁壶与杯器物特写。 |
| 7 | 侗族大歌（9） | `project-09-dongge.png` | https://whhly.guizhou.gov.cn/xwzx/tt/202312/t20231220_83377254.html | https://whhly.guizhou.gov.cn/xwzx/tt/202312/W020231220593436135488_ORIGIN.png | 龙建睿 摄；贵州省文旅厅转载新华网 | 2023-12-20 | 媒体 / 机构版权，待核实 | 已核验：肇兴侗寨稻田田埂列队合唱航拍。 |
| 8 | 昆曲（10） | `project-10-kunqu.png` | http://wglj.suzhou.gov.cn/show/index.aspx?page=29&tagid=2016110711102504 | http://wglj.suzhou.gov.cn/UploadFile/2023/12/s1_2023120518345132.JPG | 冷文 摄；苏州市文旅局图片中心 | 2023-12-05 | 机构版权，待核实 | 已核验：舞台两人对手戏剧照（画面偏小偏暗）。 |
| 9 | 太极拳（杨氏太极拳）（13） | `project-13-taiji.jpg` | https://www.hdyn.gov.cn/doc/2024/03/22/115059.shtml | https://www.hdyn.gov.cn/uploadfiles/202403/22/2024032215544370516868.jpg | 永年区人民政府 | 2024-03-22 | 政府版权，待核实 | 已核验：广府古城太极大会开幕式百人群像航拍。 |
| 10 | 关索戏（14） | `project-14-guansuo.png` | http://www.yncj.gov.cn/cjxzfxxgk/cjswhhlyj/20251223/1640474.html | http://www.yncj.gov.cn/u/cms/cjxzfxxgk/202512/2310495304yz.png | 澄江市政府（澄江市文化馆供稿） | 2025-12-23 | 政府版权，待核实 | 已核验：面具彩绘工序特写，手部入镜、无人脸。 |
| 11 | 傣族孔雀舞（16） | `project-16-kongque.jpg` | http://www.ynich.cn/resource/photos/1933.html | http://www.ynich.cn/files/old/attached/image/20150430/20150430175706_36619.jpg | 云南省非遗保护中心 · 非遗图集 | 2015-04-30 | 机构版权，待核实 | 已核验：绿舞服女子展孔雀羽翼道具，湖畔草地。 |
| 12 | 彝剧（17） | `project-17-yiju.jpg` | http://m.yizuren.com/art/yyhd/47688.html | https://www.yizuren.com/d/file/p/2024/10/1729562913401307.jpg | 大姚县文化艺术团；彝族人网转载 | 2024-10-22 | 站点版权，待核实 | 已核验：彝剧《过桥》舞台对戏剧照。 |
| 13 | 白剧（18） | `project-18-baiju.png` | http://m.daliwenlv.com/p/4530.html | http://img.wenlvnews.com/a/10017/202206/9d703d3cf6ab2b6cfa3d3742b4fd5bc4.png | 大理州白剧团 /「大理白剧」公众号，作者 杨奥；大理文旅 | 2022-06-22 | 机构版权，待核实 | 已核验：白剧小戏《老犟叔告状》舞台群像。 |
| 14 | 阿诗玛（19） | `project-19-ashima.jpg` | http://natural.shilin.com.cn/public/natural/zh-CHS/detail-383-34091.html | http://files.shilin.com.cn/group1/M00/05/49/wKiqYmp5fZiAf9_wAAU1QtNiJL8103.jpg | 石林风景名胜区管理局 | 日期未注明 | 机构版权，待核实；**相关性待核** | 已核验：石林实景剧撒尼古装群演表演；属实景剧关联素材，非民间文学本体影像，使用前须二次确认。 |
| 15 | 彝族烟盒舞（20） | `project-20-yanhe.jpg` | http://www.yizuren.com/tradition/yzctyywd/49213.html | https://www.yizuren.com/d/file/p/2025/06/1748958925632834.jpg | 云报文旅全媒体；彝族人网转载 | 2025-06 | 站点版权，待核实 | 已核验：三人对跳，女子持红烟盒、男子抱四弦。 |

### 3.2 已下载并接入 · 首页 Banner（2 张）

| # | Banner（id） | 本站文件名 | 作品页 URL | 原图直链 | 作者 / 机构 | 发布日期 | 许可状态 | 核验状态 |
|---|---|---|---|---|---|---|---|---|
| 1 | 通海高台巡游展演（2） | `banner-2-gaotai.jpg` | https://m.yunnan.cn/system/2024/02/10/032942146.shtml | https://m.yunnan.cn/pic/003/060/060/00306006097_f37422af.jpg | 通讯员 佟薇 / 钱国有 / 杨川 / 吴文汝；云南网 | 2024-02-10 | 媒体版权，待核实 | 已核验：三层高台立于彩车、两侧夹道观众的街道横全景。 |
| 2 | 昆曲：百戏之祖（3） | `banner-3-kunqu.png` | http://wglj.suzhou.gov.cn/show/index.aspx?page=29&tagid=2016110711102504 | http://wglj.suzhou.gov.cn/UploadFile/2023/12/s1_2023120518085747.JPG | 冷文 摄；苏州市文旅局图片中心 | 2023-12-05 | 机构版权，待核实 | 已核验：昆曲舞台一排持道具演员围坐、中央红袍靠座的横场面。 |

### 3.3 许可待核实汇总

- **待核实素材合计：17 张**（项目 15 + Banner 2）。
- 本轮**无一张**取得权利人书面授权，**未核验到** CC0 / CC BY / CC BY-SA 等开放许可素材。
- 开放图库（Wikimedia Commons、Flickr、Internet Archive、Pinterest）在本环境不可达，无法补核 CC 版本、作者与署名义务；待网络可达后须逐条回填节点 F 第七节模板。
- 上表「作者 / 机构」「日期」均来自作品页或图片说明，未明确者标注待核，未做推断填充。

### 3.4 仍使用占位图的配图位（5 项目 + 1 Banner）

| 配图位（id） | 项目 / Banner | 未接入原因 |
|---|---|---|
| 项目 1 | 玉溪青花瓷烧制技艺 | F1-1 玉溪市文化馆页面为 JS 渲染、无静态图直链；F1-2 头条页面防盗链；无可用当代烧制技艺纪实图。 |
| 项目 2 | 玉溪花灯戏 | F2-2 搜狐 CDN 防盗链，仅返回 311 字节错误页；F2-3 新华网正文图由 JS 渲染、静态 HTML 无直链；F2-4 云南日报正文图为报纸版式拼图且含清晰人像，按排除清单不接入。 |
| 项目 11 | 农历二十四节气 | 唯一候选为中国农业博物馆馆藏木版年画文物影像，属藏品影像、非当代节气民俗纪实，按排除清单不当代纪实摄影入库。 |
| 项目 12 | 中医诊法 | 候选为市级传承人诊脉个案人像，与国家级「中医诊法」口径相关性待核，且肖像权未确认；按口径不上人像。 |
| 项目 15 | 彝族海菜腔 | 候选均为姐弟 / 单人清晰人像或片头版式图，无可用群唱 / 舞台全景；人像授权前不上。 |
| Banner 1 | 玉溪青花瓷 | 随项目 1，无可用 Banner 大图。 |

---

## 四、构建与运行时核查结果

### 4.1 生产构建
- 命令：`vite build`；结果：**成功**，1749 个模块转换完成，`realImages` 映射模块已打包入产物（`realImages-*.js`），无编译错误、无打包告警。
- 构建过程中 esbuild 在系统 TEMP 目录删除临时文件偶发 `Access is denied`；将 esbuild 临时目录指向项目内 `.tmp-build/tmp` 后构建通过。该问题为临时目录权限 / 占用所致，与业务代码无关。

### 4.2 静态资源访问（后端 `uploads` 映射）
- 17 张真实图经 `http://localhost:8080/uploads/real/<文件名>` 逐一核验：**全部 HTTP 200**，`Content-Type` 与扩展名一致（JPEG / PNG），下载字节数与本地文件一致，无 404 / 防盗链错误页。

### 4.3 页面渲染核查（dev server，代理 8080）
| 核查项 | 结果 |
|---|---|
| 首页 Banner | Banner 2（高台）、Banner 3（昆曲）出图成功；Banner 1（青花）正确走占位组件「实景图片待补充」。 |
| 首页热门项目卡片 | 已映射项目封面出图成功，自然宽高 > 0。 |
| 项目列表页 | 已映射项目封面出图成功；未映射项目走占位组件。 |
| 项目详情页 | 主封面出图成功（抽查项目 14 关索戏，1080×608 加载完成）。 |
| 图片加载状态 | 抽查图片 `complete=true`、`naturalWidth>0`；网络请求无 4xx / 5xx。 |
| 错配检查 | 经详情接口按 id 逐一核对 id ↔ 项目名 ↔ 前端映射，全部一致；无张冠李戴。 |
| 重复复用检查 | 无两个项目复用同一文件；Banner 2 与项目 4 为同一作品页不同候选图，Banner 3 与项目 10 来源不同，不构成重复复用。 |
| 控制台错误 | 页面控制台无业务报错（仅 Vite 连接 debug 日志）。 |
| 移动端显示 | 本轮未改动图片容器比例与既有响应式媒体查询；卡片 4:3、Banner 2.4:1、详情 16:9 比例沿用现状，断点规则未变，窄屏收缩由既有 CSS 控制。 |

### 4.4 数据口径核对
- 项目 id ↔ 项目名对照（H2 种子，共 20 项可见 + 1 项待审核）已逐 id 核验，与 `realImages.js` 映射一致。
- 「某待审核技艺」（audit_status=0）前台不可见，未分配配图。

---

## 五、版权与授权口径声明

1. **网页公开访问 ≠ 默示转载、修改或信息网络传播授权**；摄影作品作者享有复制权、信息网络传播权与改编权。非商业毕业设计不豁免普通版权。
2. 本轮接入的 17 张图来源覆盖官方机构、官媒、地方政府门户与站点转载：**版权分别归原作者 / 发布机构 / 媒体所有**。在取得书面授权（用途、范围、期限、署名方式、是否允许改编）或核验到开放许可前，**不得在其他场合下载、转载、修改或对外展示**。
3. 本报告不填写「网络图片可自由使用」「来源不详」等无依据表述；授权依据、相关性或肖像权任一无法核实的，按缺失处理，维持占位。
4. 版权声明参考链接（沿用节点 C / F 口径）：
   - 中国非物质文化遗产网 · 版权与免责声明：https://www.ihchina.cn/about/206.html
   - 新华网 · 版权声明：https://www.xinhuanet.com/copyrightad.htm
   - 人民网 · 版权声明：http://gonggao.people.com.cn/GB/459726/index.html
   - 央视网 · 新闻作品版权保护声明：https://news.cctv.com/2017/04/26/ARTI9neH8KQH2RzzhkOjEsBZ170426.shtml

---

## 六、覆盖率统计

| 配图位类别 | 总数 | 已接入真实图 | 仍占位 | 真实图覆盖率 |
|---|---|---|---|---|
| 非遗项目封面 | 20 | 15 | 5 | 75.0% |
| 首页 Banner | 3 | 2 | 1 | 66.7% |
| **合计** | **23** | **17** | **6** | **73.9%** |

> 说明：覆盖率为「本站前端实际出图的真实摄影图占比」；不等于「已合法可使用覆盖率」。17 张接入图授权状态均为待核实。

---

## 七、遗留待核事项

1. **授权补全**：17 张接入图须联系对应保护单位 / 院团 / 文化馆或媒体版权部取得书面授权；开放图库待网络可达后复核 CC 素材。
2. **相关性待核**：项目 19 阿诗玛为民间文学，现接入图为实景剧关联素材，与项目本体对应程度须在使用前二次确认。
3. **数据口径遗留（本轮未改数据）**：白剧保护单位名称以文旅部最新公布名单为准；滇剧、侗族大歌保护单位口径与官方名录存在差异；传承人张玉英出生年份、批次、编号留空待核实。
4. **人像与肖像权**：含传承人 / 绣娘 / 演员可识别面部的候选本轮一律未接入；后续取得授权后可优先选用群像、工序、服饰道具、场景类画面。
5. **缺图项目补图**：项目 1、2、11、12、15 与 Banner 1 待检索到合规纪实摄影后再接入；找不到对应照片前继续占位，不以无关图凑数。

---

## 八、Git 与临时文件处置说明

- 本轮**未执行**任何 Git 写操作：未切换分支，未 `add / commit / push / reset / clean / checkout`。
- 未清理 `.review/`、`frontend/.tmp-build/` 等临时文件；下载过程中落盘的作品页 HTML、临时候选图保留在 `.review/real-images/` 备查。
- 既有退役 AI 图 `backend/uploads/p1–p13.jpg`、`b1–b3.jpg` 与遗留目录 `20261204/` 完整保留，未覆盖、未删除。
- 本轮新增交付物：`backend/uploads/real/` 下 17 张真实图；`frontend/src/utils/realImages.js`；本报告。
