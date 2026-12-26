# 团队标准化开发链路与 AI 协作清单

> 适用对象：本仓库 4 人开发团队及所有 AI 编程工具。不熟悉 AI 提示词的同学，可直接按本文步骤操作或复制「标准提问模板」。

---

## 一、标准开发链路（4 步走）

### 第 1 步：开工前拉取最新代码（防冲突）
开始任何新任务前，必须先同步远端最新提交：
```powershell
git pull
```
（若本地有未提交改动，先确认或 `git stash` 后再 `pull`。）

### 第 2 步：先查已有 API，再编码
1. 查阅 `docs/agents/architecture-and-apis.md`，确认是否已有现成页面、组件、网络接口或工具类。
2. 遵循分层规则：`*/model/`、`*/logic/`、`net/core/` 不得引入 `android.*` 与 `androidx.compose.*`。
3. 如涉及 UI 改动，严格遵守 `AGENTS.md` 中的「一次只做一个可视步 → 装机确认后再做下一步」。

### 第 3 步：Push 前门禁（Debug 构建 + 全量单测 + 人工实测）
本仓库采用**直接 push** 协作模式，但 **AI 严禁在未获人工确认前直接 `git push`**。推送前必须依次完成：
1. **红线自检**：`git status` 与 `git diff --cached --name-only` 中不得包含 `app/src/admin/`、`app/src/testAdmin/`、密钥文件或非源码临时文件（如调试截图/日志）。
2. **纯 JVM 单测**：
   ```powershell
   .\gradlew.bat :app:testUserDebugUnitTest
   ```
3. **Debug 构建**：
   ```powershell
   .\gradlew.bat :app:assembleUserDebug
   ```
   （若改动了本地 `admin` 源集，额外执行 `.\gradlew.bat :app:compileAdminDebugKotlin -x :app:processAdminDebugGoogleServices`）
4. **AI 自动装机与跳转预检 → 人工实测**：
   ```powershell
   adb install -r app\build\outputs\apk\user\debug\app-user-debug.apk
   # 用深链直达本次改动页面（示例）
   adb shell am start -a android.intent.action.VIEW -d "nongyu://page/<path>" -n com.nongyu.appplus/.MainActivity
   # 必要时截屏留存或发给维护者确认
   adb exec-out screencap -p > shot.png
   ```
   - 如需连本地后端，在 `../nongyu-backend-plus` 运行 `.\scripts\dev-start.ps1`，并执行 `adb reverse tcp:3000 tcp:3000`。
   - **人工验证前，AI 必须先用深链或 UI 操作跳转到本次改动对应的页面，确认页面能打开且无崩溃，必要时截屏，并把画面停留在本次待测界面交给人看。**
   - **必须由开发者/维护者亲眼在设备/蓝叠上验证通过，并明确回复「确认推送」后，AI 才能执行 `git push`。**

### 第 4 步：发版链路（对齐 `.github/workflows/ci.yml` 与 `release.yml`）
发版前必须完成 Release 本地构建与人工测试：
1. **递增版本号**：修改 `app/build.gradle.kts` 中的 `versionCode` 与 `versionName`（例如 `0.0.85test` → `0.0.86test`）。
2. **本地单测 + Release 构建**：
   ```powershell
   .\gradlew.bat :app:testUserDebugUnitTest :app:assembleUserRelease
   ```
3. **Release 装机人工冒烟**：
   ```powershell
   adb install -r app\build\outputs\apk\user\release\app-user-release.apk
   ```
   - 验证 R8 混淆、资源收缩后核心流程不崩溃。
   - 注意：`release` 默认连接公网测试后端 `http://103.236.88.53:57979/`；`debug` 默认也连该公网测试后端（真实网络连接），本机联调可用 `-PdebugBaseUrl=http://127.0.0.1:3000/` 覆盖回本地后端。
4. **推送 `master` 并等待 CI 通过**：人工确认 Release 测试无误后，提交版本号改动并推送到 `master`，确认 GitHub Actions `CI`（`ci.yml`）全绿。
5. **打 Tag 触发自动发版**：
   ```powershell
   git tag v<versionName>
   git push origin v<versionName>
   ```
   - `release.yml` 会严格校验 `tag == "v" + versionName`，随后构建签名 APK、创建 GitHub Release、同步 `release-assets` 分支并触发 Gitee Go 增量补丁发布。

---

## 二、给队友的 AI 标准提问模板（直接复制填空）

### 模板 A：开发新功能 / 新页面
> 请先 `git pull` 同步代码，并阅读 `AGENTS.md` 与 `docs/agents/architecture-and-apis.md`。
> 我要实现：【描述需求，例如：在个人页增加某某入口】。
> 要求：
> 1. 先检索项目中已有的 API、组件和路由，列出准备复用的部分，禁止重复造轮子；
> 2. 如果是新页面，先定义 SSOT 页面码和深链路由；
> 3. UI 按一步一个可视步推进，不要一次性改完所有页面；
> 4. 完成后不要直接 `git push`，先跑单测和 Debug 构建，自动装机并用深链/UI 跳转到改动页面确认无崩溃（必要时截屏），最后停留在待测界面等我人工确认。

### 模板 B：排查与修复 Bug
> 请先 `git pull` 同步代码。
> 目前遇到的问题是：【贴报错信息 / 复现步骤 / 截图说明】。
> 请先定位根因并说明涉及到哪些文件和已有 API，给出修复方案后再改代码。修完后请补充对应的纯 JVM 单元测试（如涉及 `logic/` 或 `net/core/`），跑通 `:app:testUserDebugUnitTest` 和 `:app:assembleUserDebug`，自动装机并用深链/UI 跳转到对应页面确认无崩溃（必要时截屏），停留在待测界面等我装机验证后再 push。

### 模板 C：准备推送前自检
> 请帮我做推送前检查：
> 1. 检查 `git status` 确保没有 `admin` 源码、密钥或临时截图文件；
> 2. 依次运行 `:app:testUserDebugUnitTest` 和 `:app:assembleUserDebug`，装机后用深链/UI 跳转到改动页面确认无崩溃（必要时截屏），并停留在待测界面；
> 3. 按统一格式汇报改动清单、测试结果和需要我装机测试的步骤。**不要直接 `git push`，等我确认。**

### 模板 D：准备发版
> 准备发新版 `v<版本号>`（versionCode `<数字>`）。
> 请按 `AGENTS.md` 和 `release.yml` 规则执行：
> 1. 更新 `app/build.gradle.kts` 的 `versionCode` 和 `versionName`；
> 2. 跑通 `:app:testUserDebugUnitTest` 和 `:app:assembleUserRelease`；
> 3. 给出 `app-user-release.apk` 的装机冒烟检查清单，等我人工测试确认后再推进推送和打 tag。
