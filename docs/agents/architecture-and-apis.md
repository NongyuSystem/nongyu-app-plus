# 项目结构框架与公用 API 速查（AI 开发前必读）

> 目的：防止重复造轮子、确保分层与依赖方向正确。新增页面、接口、弹窗、UI 组件或工具类前，必须先查阅本文并在对应包检索已有实现。

## 一、顶层能力域与分层规则

包根目录：`app/src/main/java/com/nongyu/appplus/`（单 `:app` Gradle 模块，ADR-0008）

- 入口文件：`MainActivity.kt`（单 Activity 入口）、`NongyuApp.kt`（Compose 根：弹窗宿主、主题、页面栈）
- 域内分层：`model ← logic ← data ← ui`，且 `design ← ui`
- 硬性隔离：`*/model/`、`*/logic/` 与 `net/core/` **禁止** import `android.*` 与 `androidx.compose.*`（保证纯 JVM 单测可运行）
- 按需分层：如 `webpage` 仅含 `model / logic`，由 `shell` 承载 WebView 容器

| 能力域 | 职责 | 关键子包 / 说明 |
| --- | --- | --- |
| `design` | 主题 Token、UI 尺度、通用基础组件 | 扁平结构，无子包 |
| `icon` | 图标几何与内置矢量回落 | `BuiltInIcons`、`NavIconPainter` 等 |
| `net` | 网络请求、签名、认证、画像缓存、推送 | `api` / `auth` / `core` / `model` / `profile` / `push` / `sign` |
| `shell` | 应用外壳、底部栏、星云球、页面栈与弹窗宿主 | `bar` / `content` / `dialogs` / `geometry` / `intent` / `logic` / `model` / `orb` / `overlay` / `state` |
| `login` | 统一身份认证（账密 / 短信 / 微信） | `data` / `model` / `session` / `ui` |
| `timetable` | 课表（本地优先 + 三级回落 + 日/周视图） | `data` / `logic` / `model` / `ui` |
| `profile` | 「我」页（学籍 / 绩点 / 综测 / 二课 / 设置 / 关于 / 收件箱） | — |
| `explore` | 探索页（校园地图、入口、内容流、实时聊天） | — |
| `map` | 地图能力（栅格瓦片与坐标换算） | — |
| `school` | 校内能力（校内网站清单与 Cookie 指引） | — |
| `secondclass` | 二课（i川农数据回落与 PU 登录弹窗） | — |
| `webvpn` | 校外接入 | `data` / `logic` / `model` / `ui` |
| `webpage` | 内嵌网页逻辑 | `model` / `logic`（复用 `shell` 渲染） |
| `skin` | 皮肤包（加载、校验、色值与资源通道） | — |
| `settings` | 全局设置 | `model` / `logic` / `ui` |
| `guide` | 新手引导覆盖层 | — |
| `update` | 应用内更新（整包 + hdiff 增量补丁） | — |

---

## 二、已有公用 API 清单（禁止重复实现）

### 1. 页面路由与深链（`shell`）

新增任何页面或子页面前，必须先定义 SSOT 页面码并接入深链路由（`nongyu://page/<path>`）：

- `shell/model/Page.kt`：`Page`（sealed interface，SSOT 页面状态）、`GlobalDialog`、`OrbLayer`
- `shell/model/AppPageId.kt`：`AppPageId`（页面唯一标识常量）
- `shell/model/PageCodec.kt`：`PageCodec`（页面与路由编解码）
- `shell/model/PageNavigation.kt`：`PageNavigationRequest`、`ParsedPageTarget`、`PageNavigationParser`
- `shell/model/DeepLinkParser.kt`：深链解析
- `shell/state/PageNavigator.kt`：`PageNavigator`（统一导航入口）
- `shell/state/CurrentPageHolder.kt`：`CurrentPageHolder`（当前页面状态持有）
- `shell/logic/PageBackStack.kt`：页面返回栈纯逻辑

### 2. 主题、尺度与通用 UI（`design`）

不要自建颜色常量、Toast、遮罩或头像组件，统一复用 `design/`：

- 主题与配色：`design/Theme.kt`（`NongyuAppPlusTheme`、`NongyuTheme`、`LocalNongyuColors`、`LocalNongyuFontFamily`）、`design/NongyuColors.kt`（`NongyuColors`）、`design/SkinFontFamilyFactory.kt`
- 响应式尺度：`design/UiScale.kt`（`uiScaleFor`、`responsiveRailWidthDp`、`responsiveBubbleMaxWidthDp`、`responsiveBottomBarClearanceDp`）
- 轻提示：`design/TextToast.kt`（`showTextToast(...)`）
- 弹窗遮罩：`design/ModalScrim.kt`（`ModalScrim(...)`）
- 用户头像与资料入口：`design/UserAvatar.kt`（`UserAvatar`、`LocalAvatarBitmapLoader`、`LocalUserDetailOpener`）
- 卡片展开动效：`design/CardExpandTransition.kt`（`CardExpandOrigin`、`CardExpandCoordinator`、`rememberCardExpandBounds`、`CardExpandTransitionContainer`）
- 全局网络状态浮层：`design/GlobalNetworkOverlay.kt`（`GlobalNetworkOverlay()`）

### 3. 图标系统（`icon`）

- `icon/BuiltInIcons.kt`：`BuiltInIcons`（内置矢量图标）
- `icon/NavIconPainter.kt`：`NavIconPainter`（结合皮肤资源通道与内置图标回落的绘制器）
- `icon/NavIconGeometry.kt`、`icon/NavIconStrokes.kt`：图标几何与描边定义

### 4. 全局弹窗与外壳状态（`shell/state` & `shell/dialogs`）

- 弹窗调度：`shell/state/GlobalDialogScheduler.kt`（`GlobalDialogRequest` 等）、`shell/state/DialogToggles.kt`
- 既有弹窗宿主：`shell/dialogs/AppUpdateDialogHost.kt`、`CourseDialogHost.kt`、`CourseDialogs.kt`、`UserDetailDialog.kt`

### 5. 网络、认证与缓存（`net`）

**禁止另起 `OkHttpClient` / Retrofit / 通用 Result 解包器或自建日志工具**：

- 请求执行与错误处理：`net/core/ApiCall.kt`（`ApiCall`）、`net/core/ApiFailure.kt`（`ApiFailure`）、`net/core/ApiErrorCode.kt`
- 重试与限流：`net/core/RetryPolicy.kt`、`net/core/RateLimitPolicy.kt`
- URL 与取数配方：`net/core/UrlBuilder.kt`（`UrlBuilder`）、`net/core/RecipeFetcher.kt`
- 日志（脱敏规范）：`net/core/NongyuLogger.kt`（`NongyuLogger`）、`net/api/http/SafeLoggingInterceptor.kt`
- JSON 序列化：`net/model/NetJson.kt`（`NetJson`）
- 鉴权与会话：`net/auth/SessionStore.kt`（`SessionStore`）、`net/auth/AuthTokenProvider.kt`
- 用户画像缓存：`net/profile/ProfileStore.kt`（`ProfileStore`）
- 端到端 HTTP 工厂与环境配置：`net/api/http/OkHttpFactory.kt`、`net/NetConfig.kt`（debug/release 默认均为公网测试后端 `http://103.236.88.53:57979/`；本机联调可用 `-PdebugBaseUrl` 覆盖 debug）
- 既有业务接口目录（`net/api/`）：`AboutApi`、`CacheApi`、`ClassroomApi`、`ConfigApi`、`FeedApi`、`IdentityApi`、`MessageApi`、`PostApi`、`PresenceApi`、`PublishApi`、`ReleaseApi`、`SchoolApi`、`SchoolSiteApi`、`SecondClassApi`、`SecondClassSessionApi`、`SocialApi`、`TasksApi`、`WeatherApi`、`WebVpnApi`
