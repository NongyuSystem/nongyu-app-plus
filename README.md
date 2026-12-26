# 农屿 · 翻新版（nongyu-app-plus）

农屿 App 翻新版的 Android 原生客户端，Kotlin + Jetpack Compose。

> **状态**：已进入功能开发阶段（**17 个能力域、415 个 Kotlin 文件、约 76k 行**，
> 另有 161 个测试文件）。
> 已完成登录（含 WebVPN 校外接入）、课表、皮肤、网络层、全局设置、
> 「我」页（学籍 / 绩点 / 综测 / 二课）、校内网站、探索（校园地图 / 实时聊天）、
> 新手引导、夜间主题、应用内增量更新等；
> 当前版本 `0.0.85test`（versionCode 93）。

## 技术栈

| 项 | 版本 | 说明 |
| --- | --- | --- |
| Gradle | 9.4.1 | AGP 9.x 要求 Gradle 9.1+ |
| Android Gradle Plugin | 9.2.1 | 该版本支持 compileSdk 36 |
| Kotlin | 2.3.0 | AGP 9 内置 Kotlin 支持，无需单独应用 kotlin-android 插件 |
| Compose BOM | 2025.12.00 | **不可直接升级到 2026.x**，见下方说明 |
| JDK | 17（编译目标） | `sourceCompatibility = VERSION_17` |

### 关于 Compose BOM 的版本锁定

`compose-bom:2026.09.00` 中的 `runtime-saveable` 要求依赖方 `compileSdk >= 37`，
而当前开发机的 Android SDK 仅安装到 `android-36`，直接使用会导致构建失败：

```
Dependency 'androidx.compose.runtime:runtime-saveable-android:1.12.1' requires libraries
and applications that depend on it to compile against version 37 or later of the Android APIs.
```

因此本工程锁定 `2025.12.00`。待 SDK 升级到 `android-37` 后，可同步放开该版本。

## 环境要求

- JDK 17 或更高
- Android SDK：`compileSdk = 36`、`build-tools 36.0.0`
- `ANDROID_HOME` 指向 Android SDK 根目录

## 构建与测试

```bash
./gradlew :app:assembleUserRelease      # 普通用户发布包（R8 + 资源收缩 + 不 debuggable）
./gradlew :app:assembleUserDebug         # 调试包
./gradlew :app:testUserDebugUnitTest     # 单元测试（纯 JVM）
```

Windows 下用 `gradlew.bat`。

> 工程有 `user` / `admin` 两个 product flavor，命令必须带 flavor 名；
> 裸 `:app:assembleRelease` 会因变体不唯一而失败。管理端（`admin`）源码不进公开仓库，见 `AGENTS.md`。

测试用例规模见 `app/src/test/`（当前 161 个测试文件），全部通过。

产物位置：
- release：`app/build/outputs/apk/user/release/app-user-release.apk`
- debug：`app/build/outputs/apk/user/debug/app-user-debug.apk`

### 后端地址

`net/NetConfig.kt` 按构建类型分叉：

| 构建类型 | BASE_URL |
| --- | --- |
| debug | `http://127.0.0.1:3000/`（**必须为本地后端**）|
| release | `http://103.236.88.53:57979/`（公网测试后端）|

> **debug 后端配置必须为本地，禁止默认指向公网测试后端**（维护者 2026-12-27 定）。
> 否则本机联调会打到远端、掩盖本地后端问题、污染远端数据，debug/release 的 Redis 也不再隔离。
> 模拟器实例 reverse 不通时可用 `-PdebugBaseUrl=http://10.0.2.2:3000/` 覆盖，仍指向本机。

生产域名尚未落地。release 若留空串，`UrlBuilder.normalize` 会抛带明确文案的异常，不会静默变成坏 URL。

调 debug 包时需把本机 3000 端口映射到设备：`adb reverse tcp:3000 tcp:3000`。

## 包结构

顶层按**能力域**切分（ADR-0008），没有 `ui/` 中间包。域内按 `model / logic / data / ui` 分层，
依赖方向固定 `model ← logic ← data ← ui`，且 `design ← ui`。

`*/model/`、`*/logic/` **禁止** import `android.*` 与 `androidx.compose.*` —— 否则纯 JVM 单测无法覆盖决策逻辑。

```text
app/src/main/java/com/nongyu/appplus/
├── MainActivity.kt    单 Activity 入口
├── NongyuApp.kt       Compose 根（挂弹窗宿主、主题、页面栈）
├── design/        主题 token（CompositionLocal 承载）、UI 尺度、纯文字 Toast（扁平，无子包）
├── explore/       探索页：校园地图、入口、内容流与实时聊天
├── guide/         新手引导覆盖层：配置下发 / 已看版本 / 锚点 / UI
├── icon/          图标几何与内置矢量图回落
├── login/         统一身份认证：data / model / session / ui
├── map/           地图能力：栅格瓦片与坐标换算
├── net/           网络层：api / auth / core / model / profile / push / sign
├── profile/       「我」页：学籍 / 绩点 / 综测 / 二课 / 设置 / 关于 / 收件箱
├── school/        校内能力：校内网站清单与 cookie 指引
├── secondclass/   二课（i川农平台）：数据回落与 PU 登录弹窗
├── settings/      全局设置：model / logic / ui
├── shell/         应用外壳与底部栏：bar / content / dialogs / geometry / intent / logic / model / orb / overlay / state
├── skin/          皮肤包：加载、校验、色值与资源通道
├── timetable/     课表：data / logic / model / ui
├── update/        应用内版本更新：整包 + hdiff 增量补丁
├── webpage/       内嵌网页：model / logic（无自己的 ui，复用 shell）
└── webvpn/        校外接入：data / logic / model / ui
```

> `webpage` 目前只有 `model / logic` 两层——它不渲染自己的界面，
> 由 `shell` 承载 WebView 容器。域内分层按需，不强求四层齐全。

## 已实现能力

### 登录
统一身份认证（账密 / 短信 / 微信三种方式），登录态由 `SessionStore` 持久化，
圆形揭示转场；token 加密存储于 Keystore。

### 课表
- **本地优先**：本地有数据时**完全不请求后端**，断网也能看
- 读路径三级回落：本地 → 后端缓存 → `cache_miss` 时**自动抓取教务并回传**
- 「更新课表」沿用后端下发的取数配方（地址 / 方法 / Cookie / 解析器名全部由后端给，客户端不写死）
- 日/周视图切换、课程详情、日程添加、时间条拖拽

### 数据回落：三级链路（课表 / 成绩 / 二课共用形态）

```text
① 本地缓存命中        → 直接渲染（秒显，断网可用）
② 后端缓存命中        → 用后端那份，同时回填本地
③ 后端 cache_miss     → 拿到「配方」→ 客户端自己抓上游 HTML/JSON
                      → 解析 → POST 回传后端 → 渲染
```

**为什么由客户端抓上游**：教务站点只在校内可达，二课要客户端换来的 token；
后端不代抓，只负责下发「怎么抓」和保管结果。所以 `cache_miss` 的响应里带的是
`address` / `method` / `cookies` / `headers` / `parser` 名。

两个必须记住的判断点：

- `cache_miss` 是 **HTTP 200**，不是 4xx。必须看响应体的 `code` 字段，
  只看 `isSuccessful` 会把「未命中」当成「命中」。
- 解析失败不要造数据。形状不符就返回 `null` / 空列表，UI 显示「暂无」，
  而不是拿假数据顶上（见 `AGENTS.md` 契约纪律）。

### 皮肤
- 色值通道走数据库目录接口，资源通道走皮肤包（ADR-0003/0004）
- 冷启动只读本地皮肤包、不碰网络（ADR-0006）
- 图标可由皮肤包位图覆盖，未覆盖则回落 `res/drawable` 矢量图（ADR-0009）

### 全局设置
课表工具条齿轮入口，右侧滑入面板（占屏 90%，左侧留 10%），齿轮克隆跟随动画。
设置按「分区 → 条目」组织，面板只消费 `SettingsContent`，**新增模块设置无需改面板**。

### WebVPN 校外接入
校外访问校园功能的入口。**不使用 WebView**，纯 HTTP 换网关票：

```
本地表单（账密 / 短信 / 微信） → 后端网关登录接口 → 网关票 → 后续请求自动带票
```

- 三种方式**按方式分别记忆**最近一次输入
- 凭据经 Keystore + AES/GCM 加密持久化，**登录成功才落盘**
- `PendingCampusCredential` 只活在内存（本次会话刚输入过什么），杀进程即丢
- 启动后探测教务域名可达性，判定校内/校外并上报 presence；校外缺票/过期时驱动登录弹窗
- 详见 `docs/specs/WebVPN接入-20261118.md` 与 ADR-0010

### 「我」页
折叠式头部（头像 + 用户名）+ 信息面板 + 数据卡，向下可进各子窗体。

- **学籍面板**：姓名 / 学号 / 班级 / 专业 / 年级 / 学院，来自学校同步的学籍档案
- **成绩卡**：显示**综测分数**（二课 `myReportCard` 的 `totalPerScore`），
  不是课程 GPA —— 这是两回事：GPA 由课程按绩点加权算（在成绩子窗体里按学期看），
  综测是二课平台按各育修分算出的总分。卡右上角有「全部加权 / 有效必修」切换胶囊，
  点开进成绩子窗体
- **排名**：两种加权排名并列展示（全部成绩加权 / 有效必修加权），本地有缓存时秒显，再联网刷新
- **二课分卡**：累计/本季学时 + 各育占比环形图（引线标注连到图例）
- 子窗体：成绩明细（按学期分组、含 GPA 小计）、二课、设置、关于、收件箱
- 数据回落：本地缓存 → 后端缓存 → `cache_miss` 时照配方抓取并回传

### 二课（i川农平台）
二课数据来自公网 `jk.sicau.edu.cn`，与教务/WebVPN 是**另一套协议**：POST 表单 + JSON +
`x-access-token` 头。

- **token 由后端托管，客户端不持有**：客户端用账号密码向 i川农换取 token 后
  `POST /school/secondclass-session` 交给后端，之后由后端把 token 注入配方 headers 下发
- 登录弹窗是**原生表单**（不是 WebView），失败文案区分「密码错误」「用户不存在」「格式不对」
- 响应外壳统一是 `{code, message, content}`，业务数据在 `content`；
  **`code` 是字符串 `"0"`**，用整数比较会永远失败
- 已覆盖 dataType：学分、申请类学分、学分规则、诚信值、记录明细、综测、排名、
  成绩单（含设置/预览）、成绩单按类型明细，以及活动域（列表 / 详情 / 成员 / 评价 / 题库 / 三类字典）

### 校内网站
校内站点清单 + cookie 指引；判定当前是否需要 WebVPN 票，需要时引导登录。
详见 `docs/specs/校内网站浏览器-20261204.md`。

### 探索
校园地图与入口聚合（ADR-0017）；内容流（`/feed`）与实时聊天（会话列表 / 单聊 / 群聊）。
下拉刷新先刷新二课并回灌内容流，再重新请求 `GET /feed`。

### 主题
`NongyuColors` 是配色唯一真源，经 `LocalNongyuColors` 下发。含 `Green`（亮色）与 `Dark`（夜间）两套。
夜间模式三态：**跟随系统**（默认）/ 开 / 关，由 `NightModeHolder` 从设置层广播到根主题，切换即整 App 换色。
皮肤资源走独立通道，与主题色板并存。

### 新手引导
按 `guideKey` 从后端下发多步配置（遮挡 / 高亮锚点 / 说明文字框 / 确认按钮），
`GuideConfigDto` 是契约真源；已看版本按用户持久化，本地版本落后才展示。

### 应用内更新
`update/` 域支持整包与 hdiff 增量补丁：从后端取版本清单，匹配当前版本后的补丁链，
逐补丁下载应用；发布流程由 CI 为最近 10 个旧版本生成补丁。

### 网络层
`net/api/` 目前定义 **18** 个子域：`Identity` / `School` / `Cache` / `WebVpn` / `Presence` /
`Announcement` / `Message` / `Post` / `About` / `Classroom` / `Publish` / `Release` /
`SchoolSite` / `SecondClass` / `SecondClassSession` / `Weather` / `Feed` / `Social`。
请求准入、签名、错误码分类见 `docs/specs/网络层.md`。

响应形状**按端点各自解**，不写通用解包器（本后端成功响应没有统一 Result 信封）。
缓存类端点尤其要注意：`GET cache/:dataType` 命中与未命中**都是 200**，
必须靠响应体里的 `code=cache_miss` 区分，不能只看 HTTP 状态码。

## 版本与发布

`app/build.gradle.kts` 的 `versionCode` / `versionName` 每次打包必须递增，且与 Release tag 一一对应。

> 工程有两个 product flavor 的版本号：正式线（`user`）当前 `versionCode 93 / 0.0.85test`，
> admin 线 `versionCode 999 / 9.9.9admin`（`com.nongyu.appplus.admin`，管理端调试用）。
> 递增时要认准改哪一个，别把 admin 的 999 当成正式版本。

发布流程（2026-12-18 起有 CI 自动化）：

1. 递增版本号并提交到 `master`
2. 推送 `v<versionName>` 标签（如 `v0.0.85test`），GitHub Actions `Release` 工作流会：
   - 跑单测并构建 `app/build/outputs/apk/user/release/app-user-release.apk`；
   - 创建/更新 GitHub Release 并上传 `app-user-release.apk`；
   - 推送 `release-assets` 分支到 Gitee，并触发后端仓库的 Gitee Go 服务端发布
     （登记整包 + 用 hdiffz 为最近 10 个旧版本生成增量补丁）；
   - 也可在 Actions 页面手动 `workflow_dispatch` 指定已有 tag 重跑发布。
   - 仓库 Secrets 需要 `GITEE_USER`、`GITEE_PASS`、`GOOGLE_SERVICES_JSON_B64`、
     `RELEASE_KEYSTORE_B64`、`RELEASE_KEYSTORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`；
   - **固定发布签名**：CI 从上述 Secret 解出 keystore 并用它签名 release 包。
     不要依赖 `debug` 签名发布——GitHub runner 的 debug keystore 是每次/每台机器随机生成的，
     会让新包与旧包签名指纹不同，安装器报「签名不一致」无法覆盖安装。
     当前沿用的 keystore 指纹 `SHA256=5A:7E:A1:FF:88:54:8B:EC:BA:5A:AF:42:ED:C7:3D:5A:4E:44:E8:61:3D:43:77:EE:35:99:DD:8B:38:5A:D9:6B`
     （与 0.0.83 及更早版本一致）。将来更换签名密钥会让老用户无法覆盖安装，必须保留同一证书。
3. **release 包装机验证不崩** —— R8 的风险不是构建失败，而是「构建成功但运行时某个入口崩」

## 文档

- `docs/adr/` —— 架构决策记录（**15 篇**，编号 0001-0017，其中 0012、0013 未落地），
  逐条含依据与取舍
- `docs/specs/` —— 规格与实施记录：`网络层.md`（唯一真源，含 N1-N9 实施记录）、
  `界面层.md`、`WebVPN接入-20261118.md`、`WebVPN登录弹窗.md`、`校内网站浏览器-20261204.md`、
  `应用内自动更新-20261214.md`、`后端新功能对接-20261123.md`、`活动层-H5-节日页.md` 等
- `AGENTS.md` —— 工程约定（包结构硬约束、构建发布流程、Kotlin 注释规则、契约纪律）

### 后端契约文档在另一个仓库

教务/二课的**接口契约与实测记录**在 `nongyu-backend-plus/docs/tech/`，客户端只消费不改写：

| 文档 | 内容 |
| --- | --- |
| `契约-教务成绩七范围实测.md` | 七个成绩页的地址、表头、样例行、解析踩坑清单 |
| `14类回传JSON字段形状清单.md` | 各 dataType 回传体的字段与顶层形状 |
| `决策-二课写类配方契约.md` | 二课写操作（报名/签到）的配方形态 |

> **地址只写在后端**。客户端代码里不出现任何 `.asp` 路径或教务 host，
> 全部由配方下发（`address` / `method` / `cookies` / `headers` / `parser` 名）。

## 应用标识

| 项 | 值 |
| --- | --- |
| applicationId | `com.nongyu.appplus` |
| minSdk | 26 |
| targetSdk / compileSdk | 36 |
| 应用名称 | 农屿 |

## 当前边界

- **生产域名未落地**：release 现指向公网测试后端 `103.236.88.53:57979`，生产地址与 HTTPS 见 issue #70
- **皮肤字体**只构造未消费（issue #54）
- 图标线宽 `iconStrokes` 的调节在图标资源化后对导航图标失效（已知取舍）
- 课表详情卡暂只展示 6 个字段（学分/学时等未进 DTO，按「谁消费谁声明」推迟）
- **成绩范围：数据层已通，界面只接了两种**
  - 已接界面：全部成绩（成绩子窗体）、全部成绩加权排名、有效必修加权排名
  - 仅有数据层（`MeSummaryRepository` 已能取、解析、回传，**未做界面**）：
    有效学分成绩、初修必修加权排名、个人成绩单、创新创业折算成绩
  - 后端这五类的**配方已注册**（`path` + `parser` 名），但解析器实现**在客户端**——
    这是本项目的既定架构：后端只下发地址与解析器名，客户端抓 HTML、解析、再回传 JSON
- **学期筛选未做**：教务「学期」是成绩数据的**一列**（一次返回全部学期），
  不是请求参数；页面上那个「当前学期状态：点击更改」是**全局设置**，
  改它会影响课表/考试/成绩所有页面，因此客户端不把它当筛选器用
- **二课排名位次恒为空**：`myReportCard` 里班级/专业/年级/全校的 `*Top` 上游全返 0，
  当前账号没有排名数据
