# AGENTS.md — nongyu-app-plus

本文件给在本仓库工作的 AI Agent 提供约定。**只写事实与规则，不写教程。**

## 项目概况

- **这是什么**：农屿 App 翻新版的 Android 原生客户端，Kotlin + Jetpack Compose。
- **技能套件**：本仓库使用 mattpocock-skills 工程技能套件，配置见 `docs/agents/`。

## UI 实施纪律（强制，2026-11-27 维护者定）

**写 UI 必须一步一步做，每步做完装机给维护者看过、确认后，才能做下一步。**

具体约束：

1. **一次只做一个可视步**：一节动画、一个手势、一颗果实、一个页面。不把多步攒在一次提交里。
2. **每步必须装机可见**：`assembleDebug` → 装到蓝叠 → 维护者亲眼看。**编译通过、单测绿、assemblesRelease 成功都不算完成**。
3. **未经确认不得继续**：上一步没被维护者认可，绝不写下一步的代码。
4. **视觉由维护者判断**：形状、位置、动效、手感一律以装机观感为准，不以「规格这么写的」为由辩护。
5. 每一步的提交信息要写明这是「第 N 步」，便于回退到任意一步。
6. **新页面先定 SSOT 页面码（2026-12-11 维护者定）**：做任何新页面或子页面之前，必须先在 `Page` / `AppPageId` / `PageCodec` / `PageNavigation` / `CurrentPageHolder` 中定义并接入对应的 SSOT 页面码与深链路由（`nongyu://page/<path>`），方便深链直达与调试。

> 背景：规格 #111 的个人主页曾一次性实现 8 张票（数据层 + 全部 UI），
> 编译测试全绿但装机后视觉完全不对，即删掉重做。数据层与纯函数逻辑可先行，
> **UI 不行**——UI 的正确性只有装机才看得见。

## 构建与验证

```bash
./gradlew :app:assembleRelease        # 发布包（R8 + 资源收缩 + 不 debuggable）
# 产物：app/build/outputs/apk/release/app-release.apk
```

调试时仍可用 `./gradlew :app:assembleDebug`（不收缩、断点/堆栈可读），但**对外发布的产物必须是 release 包**。

Windows 下用 `gradlew.bat`。详细版本约束与踩坑见 `README.md`（尤其 Compose BOM 版本锁定的原因）。

### 打包发布流程（强制）

**每次打包都必须同时做三件事，缺一不可**：

1. **递增版本号**：`app/build.gradle.kts` 的 `versionCode` 与 `versionName` 都要更新（`versionCode` 必须严格递增才能覆盖安装）。
2. **提交到 GitHub**：按全局 AGENTS.md 的提交规范 `git add .` + `git commit`，然后推送。
   - 本机 `git push` 可能被重置（`Recv failure: Connection was reset`）。此时用 `gh api` 走 GitHub Git Data API：
     建 blob → create tree（`base_tree` = 远端 HEAD 的 tree sha）→ create commit（`parents` = 远端 HEAD）→ PATCH `git/refs/heads/master`。
     文件用 `content=base64` + `encoding=base64`，必须经 `--input JSON 文件` 提交（`-f` 会把内容当字面量）。
   - 可复现命令见 `docs/research/build-0.0.1test.md`。
3. **建 GitHub Release 并上传 APK**：`gh release create v<versionName> app/build/outputs/apk/release/app-release.apk --target master`，tag 用 `v<versionName>`。

版本号、Release tag、APK 三者必须一一对应。

**切 release 后必须实装验证不崩**：R8 的风险不是「构建失败」（那会立刻报错），而是「构建成功但运行时某个入口崩」——只有装到设备上才发现。发版前至少手工过一遍：四个 Tab 切换、AI 球（长按/点按/返回）、输入框展开收起、返键退出。`proguard-rules.pro` 里已写明「将来引入反射 / 序列化 / JNI / XML 自定义 View 时必须回来补 keep」。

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

## 网络层

规格与实施记录在 `docs/specs/`（`网络层.md` 是唯一真源）。改网络层前先读它。
纯逻辑层（`net/core`）**不得 import `android.*`** —— 否则纯 JVM 单测无法覆盖决策逻辑，
详见 `docs/specs/网络层-N2-N5-实施记录.md` §3.1。
响应形状见规格 §3.2.1「响应形状地图」：本后端成功响应**无 Result 信封**，
必须按端点各自解，禁止写通用解包器。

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
