# AGENTS.md — nongyu-app-plus

本文件给在本仓库工作的 AI Agent 提供约定。**只写事实与规则，不写教程。**

## 项目概况

- **这是什么**：农屿 App 翻新版的 Android 原生客户端，Kotlin + Jetpack Compose。
- **技能套件**：本仓库使用 mattpocock-skills 工程技能套件，配置见 `docs/agents/`。
- **架构与公用 API 索引**：开发前必读 [`docs/agents/architecture-and-apis.md`](docs/agents/architecture-and-apis.md)，标准化链路与提问模板见 [`docs/agents/workflow-checklist.md`](docs/agents/workflow-checklist.md)。

## 团队开发链路与 AI 协作纪律（强制，2026-12-21 维护者定）

1. **开工前先拉取**：开始任何新任务前，必须先执行 `git pull` 同步远端最新代码（有未提交改动时先确认或 `stash`），防止多人直接推送产生冲突。
2. **先查已有 API，严禁重复造轮子**：新增页面、接口、弹窗、样式或工具前，必须先查阅 `docs/agents/architecture-and-apis.md` 并检索对应包（`design` / `icon` / `net` / `shell` 等）；动手前先列出「复用了哪些已有能力 / 为何需要新增」。
3. **Push 前门禁（人工放行制）**：本仓库采用直接 push，但 **AI 严禁在未获人工确认前执行 `git push`**。每次推送前必须依次完成：
   - **提交物自检**：确认 `git status` / `git diff --cached --name-only` 不含 `app/src/admin/`、`app/src/testAdmin/`、密钥文件或调试截图/日志等非源码临时产物。
   - **全量纯 JVM 单测**：执行 `./gradlew :app:testUserDebugUnitTest`（Windows 用 `gradlew.bat`），全部通过。
   - **Debug 构建与装机实测**：执行 `./gradlew :app:assembleUserDebug`（若改动了 `admin` 源集，额外执行 `:app:compileAdminDebugKotlin -x :app:processAdminDebugGoogleServices`），装入设备/蓝叠；**人工验证前，AI 必须先用深链（如 `adb shell am start -a android.intent.action.VIEW -d "nongyu://page/<path>" -n com.nongyu.appplus/.MainActivity`）或 UI 操作跳转到本次改动对应的页面，确认页面能打开且无崩溃；有必要时可执行 `adb exec-out screencap -p > shot.png` 截屏留存或发给维护者确认，并停留在本次待测界面**，再由开发者人工测试确认，确认后方可 `git push`。
4. **基础设施锁定保护**：未获维护者明确授权，**禁止**修改 `app/build.gradle.kts` 中的依赖版本（尤其是锁定的 `Compose BOM 2025.12.00`）、`gradle.properties`、`.github/workflows/*` 与 `.gitignore`。
5. **单测与验收底线**：涉及 `*/logic/` 或 `net/core/` 的新增或修改，必须同步补充纯 JVM 单元测试；严禁用 `@Ignore`、删减断言或吞异常的方式让测试通过。
6. **AI 统一汇报格式**：每次完成任务后，必须按固定三段汇报：① **复用的已有 API 与修改文件清单** → ② **执行的构建/测试命令及真实结果** → ③ **需要人工装机验证的操作步骤**。

## UI 实施纪律（强制，2026-11-27 维护者定）

**写 UI 必须一步一步做，每步做完装机给维护者看过、确认后，才能做下一步。**

具体约束：

1. **一次只做一个可视步**：一节动画、一个手势、一颗果实、一个页面。不把多步攒在一次提交里。
2. **每步必须装机可见**：`assembleDebug` → 装到蓝叠 → **先用深链或 UI 操作跳到本次改动对应页面，确认无崩溃、必要时截屏，并停留在待测界面** → 维护者亲眼看。**编译通过、单测绿、assemblesRelease 成功都不算完成**。
3. **未经确认不得继续**：上一步没被维护者认可，绝不写下一步的代码。
4. **视觉由维护者判断**：形状、位置、动效、手感一律以装机观感为准，不以「规格这么写的」为由辩护。
5. 每一步的提交信息要写明这是「第 N 步」，便于回退到任意一步。
6. **新页面先定 SSOT 页面码（2026-12-11 维护者定）**：做任何新页面或子页面之前，必须先在 `Page` / `AppPageId` / `PageCodec` / `PageNavigation` / `CurrentPageHolder` 中定义并接入对应的 SSOT 页面码与深链路由（`nongyu://page/<path>`），方便深链直达与调试。

> 背景：规格 #111 的个人主页曾一次性实现 8 张票（数据层 + 全部 UI），
> 编译测试全绿但装机后视觉完全不对，即删掉重做。数据层与纯函数逻辑可先行，
> **UI 不行**——UI 的正确性只有装机才看得见。

## 构建与验证

### 本地后端启动（强制，2026-12-16 维护者定）

**本机联调/装机验证需要后端时，一律用后端仓库自带的官方脚本，不要自己拼 `go run` 或写临时启动脚本。**

```powershell
# 在后端仓库根目录（../nongyu-backend-plus）执行
.\scripts\dev-start.ps1            # Windows（读 .env + 装配摘要 + 端点探测）
.\scripts\dev-start.ps1 -Stop      # 停止
.\scripts\dev-start.ps1 -ProbeOnly # 只探测
```

（macOS/Linux 用 `scripts/dev-start.sh`，Windows cmd 用 `scripts/dev-start.bat`）

原因（实测踩过）：

- `go run ./cmd/server` **不读 `.env`**，漏掉 `AUTH_KEY` 会让认证中间件不启用
  （启动日志「认证中间件不启用」），App 的所有会话变 401、被打回登录页。
- 官方脚本负责读 `.env`、打印「已设置/未设置」、给出装配摘要与端点探测。
- 改了后端 `internal/school/secondclass/schema/*.json` 后必须**重启**服务
  （schema 是 `go:embed` 进二进制的，运行中不会热加载）。
- 不要新建 `dev-run.ps1` 之类的并行启动脚本。

```bash
./gradlew :app:assembleUserRelease      # 普通用户发布包（R8 + 资源收缩 + 不 debuggable）
# 产物：app/build/outputs/apk/user/release/app-user-release.apk
```

调试时仍可用 `./gradlew :app:assembleUserDebug`（不收缩、断点/堆栈可读），但**对外发布的产物必须是 release 包**。

Windows 下用 `gradlew.bat`。详细版本约束与踩坑见 `README.md`（尤其 Compose BOM 版本锁定的原因）。

### 发版须知（强制）

- **只有推送 `v<versionName>` 标签才会发版**；tag 必须与 `app/build.gradle.kts` 的 `versionName` 一致（如 `v0.0.85test`，由 `.github/workflows/release.yml` 强制校验）。普通 push `master` 只跑 `.github/workflows/ci.yml`，不会发布。
- **发版前必做链路**：
  1. 递增 `app/build.gradle.kts` 的 `versionCode` 与 `versionName`。
  2. 本地跑通 `./gradlew :app:testUserDebugUnitTest :app:assembleUserRelease`。
  3. 将 `app/build/outputs/apk/user/release/app-user-release.apk` 装机做**人工冒烟测试**（注意 release 连公网测试后端 `http://103.236.88.53:57979/`，与 debug 的本地后端 Redis 数据完全隔离）。
  4. 人工确认无误后推送 `master` 并确认 `ci.yml` 全绿，再推送 `v<versionName>` 标签触发自动发版。


## Kotlin 代码规则

- **KDoc / 块注释里不得出现 `/*`。** Kotlin 的块注释**支持嵌套**（Java 不支持），
  KDoc 里写路径通配（`/school/*`、`src/**/*.kt`）或任何含 `/*` 的文本，
  都会新开一层注释并报 `Syntax error: Unclosed comment`，
  且**报错行号指向文件末尾**，与真正的元凶相隔很远。
  写法：改写成 `/school/` 或改用 `//` 行注释。

## 契约纪律：不向后兼容、不写 mock、不多向兼容（强制，2026-12-07 维护者定）

**后端完整遵守契约。客户端按现行契约一对一实现，不做任何兼容层。**

禁止以下写法：

1. **不向后兼容 / 不兼容旧版**：不为「旧字段名」「旧形状」「旧路径」保留分支或别名。
   后端改了就是改了，客户端跟着改，不留过渡期。
2. **新版不能有任何残留**：改完后旧字段、旧 DTO、旧常量、旧注释里的过时口径必须删干净，
   不留「暂时保留」「将来可能用」的死代码。
3. **不写 mock 兜底**：生产路径不得用假数据顶上（假的课程、假地址、假头像）。
   - **`src/main/` 出现 mock 即为违规**（含 `MOCK_*` 常量、假业务样本、占位假值）。
   - `src/debug/` 与 `src/test/` **允许**有 mock：前者只进 debug 包，后者不进 APK。
   - `main` 只允许「可空注入槽」形态：持有 `var x: T? = null`，真值由 `src/debug` 注入，
     release 恒为 null（如 `DemoProfileHolder` / `MapDataSourceHolder`）。
4. **不多向兼容**：不为「后端可能的多种形状」写联合解析器。
   契约是哪种形状就只认哪种（例：`{data}` 就只认 `data`，不做 `items`/裸数组兜底）。

**发现问题直接报告，不要自己发明兼容层**：

- 后端 DTO / 契约有问题（字段缺失、类型不符、形状矛盾、错误码对不上）时，
  **停下来告诉维护者**，不要写 mock、不要写多形状兼容、不要猜一个能跑的版本。
- 拿不到真实数据不等于可以造假数据。宁可不实现，也不要给假实现。

> 背景：仓库曾出现 `src/main` 里的 `MOCK_COURSES` / `MOCK_TERM_START` 被生产代码
> （桌面小组件、详情卡、设置面板）直接引用，发布包会显示假课表。
> 也曾出现用宽泛 map 解析后端 DTO 以「兼容」多种形状，掩盖了 `id` 是 int64 的真实契约。

## 原型归档纪律（强制，2026-12-14 维护者定）

**所有原型必须放在仓库根目录的 `prototype/` 下，不允许散落在别处。**

具体约束：

1. **唯一位置**：任何演示原型、概念稿、交互验证页（HTML/JS/Canvas/SVG/图片素材等）
   一律放进 `prototype/`，**文件直接平铺**在 `prototype/` 下，命名为 `xxx.html`
   （如 `prototype/explore-me.html`），**不额外套子文件夹**。
2. **不进生产源码树**：`app/src/main/` 下不得放原型或演示页；原型不是产品代码，
   不会被打包进 APK，也不受契约纪律里「main 不许 mock」的约束（它本来就不在 main）。
3. **命名即身份**：原型名直接体现在文件名上，不要靠目录层级区分。
   一个原型若真有多个配套文件（js/素材），才允许建同名目录；单文件原型一律平铺。
4. **原型可独立预览**：原型内要能自洽（相对路径引用素材），用
   `python -m http.server` 在仓库根目录起服务即可打开；不要用 `file://`（ES module 跨域会失败）。
5. **新增原型先想清楚归属**：提交前确认文件落在 `prototype/xxx.html`，
   评审时按「是否只增不删、是否全在 prototype 下、有没有多余子目录」检查。

> 背景：PR #134 一次引入三个原型（个人页演示 `prototype/nongyu_self/`、探索雷达
> `prototype/explore-radar-prototype.html`、既有的 AI 球概念 `prototype/ai-orb-concept.html`）。
> 定此规则防止以后原型散落到 `app/src/main/`、仓库根目录等位置，与生产代码混淆。

## 管理端代码隔离（强制，2026-12-17 维护者定）

**管理端的东西只能留在本地，绝对不能进 GitHub 公开仓库。**

具体约束：

1. **不进公开仓库**：`app/src/admin/` 与 `app/src/testAdmin/` 是管理端专用源集
   （admin 补丁包用），**不得提交、不得推送、不得出现在任何公开分支/PR 里**。
   这两条路径已在 `.gitignore` 里分别忽略（`/app/src/admin/`、`/app/src/testAdmin/`）。
2. **不要为了提交而放开 ignore**：不要删改 `.gitignore` 里这两条，也不要用 `git add -f` 强加。
   出现「改完 `git status` 是空的」是**预期行为**，不是丢了或忘了 add。
3. **main 只能留接缝**：普通包（`src/main`）不得 import 任何 admin 类型；与 admin 相关的
   只有可空注入接缝（如 `AdminEntryPoint`）。管理端 UI/DTO/Repository 全在 `src/admin`。
4. **验证改动用 admin 源集编译**：`:app:compileAdminDebugKotlin`，
   并跳过 google-services（`-x :app:processAdminDebugGoogleServices`，
   admin 包名不在 google-services.json 里）。
5. **提交前自检**：确认 `git status` 里没有 `src/admin` 的文件、
   `git diff --cached --name-only` 里没有 `src/admin/`；公开 PR 里也不要带。
   如需入库请与维护者确认走 admin 自己的管理方式，而不是公开仓库。

> 背景：admin 源集包含运营管理功能（用户/内容管理、密钥、抓取账号等），按架构只随
> admin 补丁包分发；公开仓库里只能有 `AdminEntryPoint` 这类零 admin 代码的接缝。

## 网络层

规格与实施记录在 `docs/specs/`（`网络层.md` 是唯一真源）。改网络层前先读它。
纯逻辑层（`net/core`）**不得 import `android.*`** —— 否则纯 JVM 单测无法覆盖决策逻辑，
详见 `docs/specs/网络层-N2-N5-实施记录.md` §3.1。
响应形状见规格 §3.2.1「响应形状地图」：本后端成功响应**无 Result 信封**，
必须按端点各自解，禁止写通用解包器。

### 网络层后端地址（强制，2026-12-27 维护者定）

**debug 后端配置必须为本地，禁止默认指向公网测试后端。**

- `debug` 默认 `http://127.0.0.1:3000/`，配 `adb reverse tcp:3000 tcp:3000`；
  模拟器 reverse 不通时用 `-PdebugBaseUrl=http://10.0.2.2:3000/` 覆盖，**仍指向本机**。
- `release` 才连公网测试后端 `http://103.236.88.53:57979/`。
- 禁止把 debug 默认地址改成公网服务器：那会让本机联调打到远端、掩盖本地后端问题、
  污染远端数据，且 debug/release 的 Redis 数据不再隔离。
- `app/src/debug/res/xml/network_security_config.xml` 只放行本地联调地址，
  不加公网测试后端 IP；公网地址的明文放行只在 `src/main` 那份配置里。

> 背景：提交 `ea4b7bc` 曾把 debug 默认改为直连公网测试后端，已撤销（2026-12-27）。

## 包结构（硬约束）

顶层包必须是一个**单数、具名的能力域**（`login` / `timetable` / `skin` / `net` / `shell` / `design` / `icon`），
**没有 `ui/` 中间包**（ADR-0008）。包内按 `model / logic / data / ui` 分层，
依赖方向固定 `model ← logic ← data ← ui`，且 `design ← ui`。

`*/model/`、`*/logic/` **禁止** import `android.*` 与 `androidx.compose.*`（否则无法纯 JVM 测）。
改包结构前先读 `docs/specs/界面层.md`；新增顶层包要先写 ADR。

## Agent skills

### Issue tracker

Issues live as GitHub issues in `NongyuSystem/nongyu-app-plus`, driven by the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

The five canonical triage roles use their default strings, unchanged (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

single-context. See `docs/agents/domain.md`.
