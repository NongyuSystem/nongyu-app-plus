# 设置功能接口全量联调记录（2026-12-20）

## 1. 结论摘要

- 设置页直接依赖的后端接口、以及从设置入口一跳可达的「关于 / 版本更新 / 反馈 / 账号安全」接口，已逐条做契约核对；可执行路径均带真实登录态调用。未能安全执行的路径在 §6 单独列出，不冒充已通过。
- 发现 **2 个高优先级问题**：
  1. 「退出当前登录」只清本地会话，完全没调用服务端 `/identity/logout`；服务端会话与学校 TGT 继续有效。
  2. 修改密码、绑定邮箱的客户端校验比后端宽松，而后端把参数校验错误错误地映射成 `401 unauthorized`；客户端拦截器会把它当成会话失效，直接清除登录态。
- 另有 **账号解冻入口缺失、二课「立刻刷新」不失效缓存、WebVPN 畸形票返回 500、隐私开关前后端状态不同步** 等问题。
- 本次没有修改业务代码。

## 2. 联调范围与环境

- App：`nongyu-app-plus`，`0.0.87test` / versionCode `95`。
- 后端：公网测试后端（`103.236.88.53:57979`），App 侧使用 NY1 请求签名 + 真实 App 会话。
- 测试方式：按设置页源码建立接口清单，再逐条发真实 HTTP 请求；本轮不依赖单测结论。另跑了后端相关域单测（identity/flow、identity/user、content/post、extras/about、extras/release，均通过）。
- 设置项中只存在于本地 `SharedPreferences` 的功能（课表显示/提醒/背景、大部分浏览器偏好、皮肤、权限检测、清理本地缓存、恢复默认设置、启动页等）没有后端接口，不计入接口联调；但已检查其是否漏接远端接口。

### 测试账号副作用（已恢复/说明）

- 账号初始状态是**未设置农屿密码**（用给定密码走 `method=password` 返回 `login_method_unbound`），测试中执行了修改密码的成功路径，现已设置农屿密码为你提供的那个密码，可正常用密码登录；无法通过现有接口恢复为「未设置密码」。
- 已完成一次 `冻结 → 解冻 → 重新登录` 闭环，账号最终为正常状态。
- 隐私状态已恢复为测试前值：`searchable=true`、`anonymousMode=false`、`publicFields=[]`。
- 测试创建的反馈帖已删除；测试创建的会话已登出/清理。

## 3. 设置页直接接口与实测结果

| 接口 | 设置入口 | 实测结果 | 结论 |
| --- | --- | --- | --- |
| `GET /healthz` | 软件设置 → 检测后端连接 | 200 `{"status":"ok"}`，免签名免登录 | 通过 |
| `GET /identity/me` | 用户设置 → 凭证有效期 | 200；返回学校档案字段 | 通过 |
| `GET /identity/devices` | 用户设置 → 登录设备 | 200；返回 `items`，时间为 Unix 秒 | 通过 |
| `DELETE /identity/devices/{sessionId}` | 登录设备 → 踢下线 | 200 `revoked=1`，被踢会话随后 `401 session_expired` | 通过 |
| `DELETE /identity/devices` | 登录设备 → 踢下线其他所有设备 | 200 `revoked=1`，当前会话保留 | 通过 |
| `DELETE /identity/devices/{当前会话}` | 登录设备（UI 隐藏当前项） | 409 `conflict`，符合契约 | 预期行为 |
| `DELETE /identity/devices/{不存在}` | 登录设备 | 200 `revoked=0`，不暴露归属 | 预期行为 |
| `POST /identity/email/bind/code` | 用户设置 → 绑定邮箱 → 发送验证码 | 传入 UI 允许的 `abc@def` 返回 **401 `unauthorized`** | **失败，见 P1-2** |
| `POST /identity/email/bind` | 绑定邮箱 → 确认绑定 | 错误验证码返回 401 `bad_credentials`；成功路径未执行（无可用邮箱） | 错误路径通过；成功未验证 |
| `POST /identity/password/change` | 用户设置 → 修改密码 | 6/7 位、含嵌入换行的新密码返回 **401 `unauthorized`**；旧密码错误返回 401 `bad_credentials`；旧密码正确时修改成功 200 | **校验分支失败，见 P1-1** |
| `POST /identity/freeze` | 用户设置 → 冻结账号 | 200 `{"ok":true,"signedOut":true}`，原令牌失效 | 通过 |
| `POST /identity/unfreeze` | 冻结弹窗里的「解冻说明」（实际未接） | 冻结后用学号+密码 200，随后可重新登录；错误密码 401 `bad_credentials` | 后端通过；**客户端未接，见 P1-3** |
| `POST /identity/logout` | 用户设置 → 退出当前登录（未接） | 200；旧令牌随后 401 `session_expired` | 后端通过；**客户端未调用，见 P0** |
| `POST /identity/logout/all` | 无 UI 入口 | 200 `{"ok":true,"revoked":1}`；旧令牌随后 401 | 后端通过；客户端无入口/未调用 |
| `DELETE /identity/me` | 用户设置 → 注销账号 | 未执行（不可逆、会永久停用测试账号） | 未验证，代码路径已核对 |
| `GET /identity/me/nongyu` | 个人页隐私配置卡 | 200，返回 searchable/anonymousMode | 通过 |
| `PUT /identity/me/searchable` | 公开资料配置 → 允许被搜索 | 200；与匿名模式存在联动，见 P2-1 | 接口通过，客户端状态有缺陷 |
| `PUT /identity/me/anonymous-mode` | 公开资料配置 → 完全匿名 | 200，返回联动后的 searchable | 接口通过 |
| `PUT /identity/me/public-fields` | 公开资料配置 → 保存公开设置 | 合法字段 200；非法字段 400 `validation_failed` | 接口通过；客户端不读回服务端值，见 P2-1 |
| `POST /posts/attachments` | 反馈弹窗 → 上传截图 / 日志 | PNG 201、`text/plain` 日志 201，均返回 `key` | 通过 |
| `POST /posts` | 反馈弹窗 → 提交反馈 | 201；`board=feedback` 创建成功（落到 `pending` 审核态） | 通过 |
| `GET /posts?mine=true&limit=30` | 用户设置 → 帖子管理 | 200，返回本人帖子（含待审帖） | 通过 |
| `DELETE /posts/{id}` | 帖子管理 → 删除 | 200；随后 GET 该帖 404 | 通过 |
| `GET /releases/android/latest` | 软件设置 → 版本与更新 / 手动检测 | 200；`currentVersionCode=95` 时无 patch；传 94/93 时返回 `patch.fromVersionCode` | 通过 |
| `GET /releases/android/{versionCode}/pack` | 更新下载 / Range 续传 | `Range: bytes=0-7` 返回 206、`Content-Range` 与整包 sha256 头正常 | 通过（仅测了范围） |
| `GET /releases/android/{versionCode}/patches/{fromVersionCode}` | 增量更新 | `Range: bytes=0-15` 返回 206，`application/octet-stream` | 通过（仅测了范围） |
| `GET /about/history` | 设置 → 关于农屿快捷入口 | 200，`currentVersionCode=95`，`groups=1` | 通过 |
| `GET /about/honors` | 关于农屿 | 200，`items=0` | 通过 |
| `GET /about/contributors` | 关于农屿 | 200，`items=0` | 通过 |
| `GET /about/agreements` | 关于农屿 | 200，`items=4` | 通过 |

> 说明：`/about/*` 是「设置 → 关于农屿」跳转后在关于页发出的接口，不是设置页内直接调用；为满足「设置相关全链路」一并列入。

## 4. 设置动作触发的下游接口（抽查/只读核对）

| 动作 | 下游接口 | 本轮覆盖 | 结论 |
| --- | --- | --- | --- |
| 立即刷新二课 | `GET/POST /school/secondclass/cache/actList`，成功后可能再写 `/feed/secondclass/activities` | 已测 cache 读取（cache_miss）、未知参数 400、空回传 400；未执行真实刷新与回灌 | 缓存刷新实现漏了失效步骤，见 P2-2 |
| 登录爱川农 | 学校侧登录 + `POST /school/secondclass-session` | 已测 `GET /school/secondclass-session` 200；畸形 token 提交 400；真实 token 成功路径未执行（会覆盖现有托管 token） | 鉴权/状态接口通过 |
| 登录 / 刷新 WebVPN | `POST /school/webvpn-session` | 已测 GET 200、DELETE 200、无票代取 409；畸形票 POST 返回 **500 `internal_error`** | 见 P3-1 |
| 考试安排加入课程表 | `GET/POST /school/jiaowu/cache/exam`，miss 时客户端按配方直连教务 | 已测 GET 200（cache_miss）、无 WebVPN 票的 fetch 409、非法 dataType 400；真实导入未执行 | 只读与错误路径通过 |
| 更新课表 | `DELETE/GET/POST /school/jiaowu/cache/course` 等 | 已测 GET 200（命中）、非法 dataType 400；真实失效+重取未执行 | 未发现接口层问题 |
| 版本与更新 | `/releases/android/latest`、`.../pack`、`.../patches/...` | 已测最新版本、补丁命中、整包/补丁 Range | 通过 |
| 提交反馈 | `/posts/attachments`、`/posts`、`DELETE /posts/{id}` | 已测完整上传→发帖→列表→删除 | 通过 |
| 账号安全 | 见上表 | 已测除注销、邮箱绑定成功、真实 PU/WebVPN 凭据外的路径 | 部分缺口见下 |

## 5. 问题定位

### P0：设置页「退出当前登录」没有注销服务端会话

- **现象**：点击「退出当前登录」并确认后，App 只清本地 token（以及本地画像缓存），随后回到未登录状态。
- **服务端事实**：同一测试令牌直接调用 `POST /identity/logout` 返回 200，再调 `/identity/me` 为 401 `session_expired`，说明服务端能力正常。
- **原因定位**：
  - UI 的退出分支只执行 `onDismissHost()`、`profileStore.clear()`、`sessionInvalidListener(context).onSessionInvalid()`，没有调用 `NetHolder.identity(context).logout()`：[UnifiedSettingsView.kt:294](../../app/src/main/java/com/nongyu/appplus/settings/ui/UnifiedSettingsView.kt#L294)。
  - `IdentityApi.logout()` 和 `logoutAll()` 只有声明，生产代码中没有调用点：[IdentityApi.kt:100](../../app/src/main/java/com/nongyu/appplus/net/api/IdentityApi.kt#L100)、[IdentityApi.kt:109](../../app/src/main/java/com/nongyu/appplus/net/api/IdentityApi.kt#L109)。
  - `onSessionInvalid()` 的实现只是 `store.clear()`，不发网络请求：[DefaultSessionInvalidListener.kt:34](../../app/src/main/java/com/nongyu/appplus/net/auth/DefaultSessionInvalidListener.kt#L34)。
- **影响**：服务端会话继续有效到自然过期；「登录设备」里仍会出现这台设备；令牌泄露后仍可用。后端 logout 还会清学校 TGT，现在这一步也不会发生，注销语义明显不完整。
- **修复方向（本轮不改）**：退出时先调用 `/identity/logout`（失败也继续本地清理），并处理响应/超时；若产品需要「退出所有设备」，接 `/identity/logout/all`。

### P1-1：修改密码校验不一致；后端返回 401，客户端会被强制登出

- **前端事实**：文案写「至少 6 位」，点击时只判断 `newPwd.length < 6`：[SettingsSubpages.kt:1378](../../app/src/main/java/com/nongyu/appplus/settings/ui/SettingsSubpages.kt#L1378)、[SettingsSubpages.kt:1397](../../app/src/main/java/com/nongyu/appplus/settings/ui/SettingsSubpages.kt#L1397)。
- **后端事实**：最小长度为 8，校验失败返回 `identity.CodeUnauthorized`：[security_validate.go:17](../../../nongyu-backend-plus/internal/identity/login/security_validate.go#L17)、[security_validate.go:34](../../../nongyu-backend-plus/internal/identity/login/security_validate.go#L34)。`writeIdentityError` 将其映射成 HTTP 401 `unauthorized`：[handler.go:188](../../../nongyu-backend-plus/internal/identity/flow/handler.go#L188)。
- **实测**：新密码 6 位、7 位、含嵌入换行分别返回 `401 {"code":"unauthorized"}`；旧密码错误返回 401 `bad_credentials`（不会走会话失效分支）。
- **客户端后果**：`SessionInvalidRules` 把 `/identity/` 下的 401 `unauthorized` 判为 `CLEAR_SESSION`：[SessionInvalidRules.kt](../../app/src/main/java/com/nongyu/appplus/net/core/SessionInvalidRules.kt)，`SessionInvalidInterceptor` 随即清掉本地登录态。也就是说用户输入 6/7 位密码或异常字符时，界面还在显示「修改失败（HTTP 401）」，登录态已经没了。
- **补充边界**：
  - 后端在 `ChangePassword` 中先 `strings.TrimSpace(newPassword)` 再校验：[security.go:34](../../../nongyu-backend-plus/internal/identity/login/security.go#L34)。实测尾部换行被裁掉后返回 **200**，与契约「不能包含换行/制表符」不一致；嵌入换行才会被拒。
  - 契约写新密码上限 128 字符，但代码按 `MaxPasswordLength*4` 字节判断上限，实测 129 个 ASCII 字符可修改成功：[security_validate.go:31](../../../nongyu-backend-plus/internal/identity/login/security_validate.go#L31)。
- **根因归属**：前端下限不一致 + 后端把参数校验错误错误映射成会话类 401，两处共同导致。
- **修复方向**：前端改为 ≥8 并对齐上限/禁止换行制表符；后端参数校验用 400 `validation_failed`（而不是 `CodeUnauthorized`/401）；客户端对业务校验错误不应触发清会话。

### P1-2：绑定邮箱前端只校验 `@`；非法邮箱同样触发「401 → 清登录态」

- **前端事实**：发送验证码、确认绑定都只判断 `trimmedEmail.contains("@")`：[SettingsSubpages.kt:1264](../../app/src/main/java/com/nongyu/appplus/settings/ui/SettingsSubpages.kt#L1264)、[SettingsSubpages.kt:1313](../../app/src/main/java/com/nongyu/appplus/settings/ui/SettingsSubpages.kt#L1313)。
- **后端事实**：`ValidateEmailAddress` 校验长度、单个 `@`、域名含点、连续点、空白字符，但错误码同样使用 `identity.CodeUnauthorized`：[security_validate.go:48](../../../nongyu-backend-plus/internal/identity/login/security_validate.go#L48)。
- **实测**：`{"email":"abc@def"}` 请求 `POST /identity/email/bind/code`，返回 **401 `unauthorized`**。
- **客户端后果**：同 P1-1，拦截器会清除本地会话。
- **修复方向**：前端使用与后端/项目统一规则匹配的邮箱格式校验；后端参数校验返回 400；客户端不再用「401 unauthorized」笼统清会话，至少应区分参数校验错误。

### P1-3：「冻结 / 解冻账号」解冻入口未接，冻结后无法在 App 内自助解冻

- **UI 事实**：弹窗标题是「冻结 / 解冻账号」，但只有「冻结」调用接口；「解冻说明」只弹 Toast：「解冻需在未登录状态凭学号与密码发起」：[UnifiedSettingsView.kt:285](../../app/src/main/java/com/nongyu/appplus/settings/ui/UnifiedSettingsView.kt#L285)。`IdentityApi.unfreezeAccount()` 已声明但没有生产调用点：[IdentityApi.kt:179](../../app/src/main/java/com/nongyu/appplus/net/api/IdentityApi.kt#L179)。
- **实测**：后端完整闭环可用——冻结 200 → 原令牌 401 → 用学号+密码调用 `/identity/unfreeze` 200 → 密码登录恢复。说明问题在客户端没有接入口，不是后端不可用。
- **影响**：用户点了冻结后，App 没有解锁路径；如果账号原本没有农屿密码，连后端也无法解冻（契约已注明）。设置页的「冻结/解冻」文案与实际能力不符。
- **修复方向**：新增独立的「解冻账号」未登录入口/表单（或冻结前检测并明确告知无密码不可解冻）；不要只在弹窗里放 Toast。

### P2-1：隐私设置前后端状态不同步（设置语义相关，入口在个人页）

这几个入口不在当前「设置」八分区里，但属于账号公开设置，且共用同一套 identity 接口，一并记录。

1. **开启「允许通过搜索找到我」会清掉服务端匿名模式，但客户端本地不改匿名开关**。
   - 后端 `SetSearchable(true)` 会把 `anonymous_mode` 置 false（`internal/identity/store/pg_identity.go`）。
   - 实测：`anonymous=true` 时调用 `PUT /identity/me/searchable {"searchable":true}`，返回 200 后 `GET /identity/me/nongyu` 为 `searchable=true, anonymousMode=false`。
   - 客户端只更新 `searchable` 状态：[ProfileMeNongyuBackFace.kt:792](../../app/src/main/java/com/nongyu/appplus/profile/ui/ProfileMeNongyuBackFace.kt#L792)，不刷新 `anonymousMode`，界面会继续显示「完全匿名：已开启」。
2. **公开字段没有从服务端回读，换设备首次保存可能清空原有公开字段**。
   - 客户端初始值只从本地 prefs 取：[ProfileMeNongyuBackFace.kt:744](../../app/src/main/java/com/nongyu/appplus/profile/ui/ProfileMeNongyuBackFace.kt#L744)。
   - 后端 `GET /identity/me/nongyu` 响应只有 userId/nickname/coverUrl/badge/avatarUrl/publicTags/searchable/anonymousMode，没有 `publicFields`：[view.go:55](../../../nongyu-backend-plus/internal/identity/user/view.go#L55)。
   - 结果是新设备本地选择为空，直接点「保存公开设置」会把服务端已有字段覆盖为空。
- **修复方向**：在 `/identity/me/nongyu` 或单独设置接口下公开发字段当前值；客户端保存/回显统一以服务端返回为准，匿名与可搜索互斥时同步更新两个本地状态。

### P2-2：「立刻刷新二课」没有先失效缓存，缓存命中时不会真正刷新

- 设置项文案为「获取最新的二课」。
- 实现只调用 `cacheRepo.load(...)`：[SecondClassIngestRepository.kt:63](../../app/src/main/java/com/nongyu/appplus/secondclass/data/SecondClassIngestRepository.kt#L63)，内部第一步是 `GET /school/secondclass/cache/actList`：[SecondClassCacheRepository.kt:74](../../app/src/main/java/com/nongyu/appplus/secondclass/data/SecondClassCacheRepository.kt#L74)，没有先调 `DELETE .../cache/actList`。
- 后端 `DELETE /school/secondclass/cache/:dataType` 存在且支持失效（60 秒节流）：[cachehandler.go:30](../../../nongyu-backend-plus/internal/school/secondclass/cachehandler.go#L30)。
- 对照：课表刷新在 `CourseRepository.kt:363` 会先 `api.invalidate(CacheDataType.COURSE)`。
- **影响**：只要 actList 缓存还在，点击「立刻刷新二课」只会返回「二课缓存已是最新」，不会触发上游重取，按钮名不副实。
- **修复方向**：刷新前调用 `invalidate(ACT_LIST, params)`，并处理 429 `refresh_too_soon`；或在后端支持强制刷新参数。

### P3-1：WebVPN 畸形票提交返回 500 而不是 400

- 设置项「登录 / 刷新 WebVPN」在登录成功后会调用 `POST /school/webvpn-session`。
- `SubmitWebVPNTicket` 对形态不合法的票返回普通 `fmt.Errorf`：[webvpn.go:111](../../../nongyu-backend-plus/internal/school/jiaowu/webvpn.go#L111)，`writeWebVPNError` 没有对应分支，落到默认 500 `internal_error`：[webvpnhandler.go:132](../../../nongyu-backend-plus/internal/school/jiaowu/webvpnhandler.go#L132)。
- 实测：提交 `{"ticket":"x"}` 返回 **500 `{"code":"internal_error","message":"内部错误"}`**；客户端目前会先本地校验票形态，所以触发概率低，但接口错误语义不符。
- **修复方向**：为票形态非法返回 400 `bad_request`（或受控错误码）。

### P3-2（非接口，顺带发现）

- 版本更新弹窗的「点击反馈」仍是占位 Toast「反馈功能即将接入」：[AppUpdateDialogHost.kt:287](../../app/src/main/java/com/nongyu/appplus/shell/dialogs/AppUpdateDialogHost.kt#L287)，而设置页里已有可用的 `FeedbackDialog`，属于入口未接通。

## 6. 未执行项与原因

| 项 | 原因 |
| --- | --- |
| `DELETE /identity/me` 成功路径 | 会永久停用账号，测试账号不可恢复 |
| `POST /identity/email/bind` 成功路径 | 需要能接收验证码的邮箱；没有改动测试账号绑定关系 |
| `POST /school/webvpn-session` 合法票、`GET /school/jiaowu/cache/:dataType/fetch` 有票路径 | 需要真实 WebVPN 网关票 |
| `POST /school/secondclass-session` 合法 token | 会覆盖测试账号现有的 PU token，且 token 无法从接口读回 |
| 「立刻刷新二课」真实上游抓取 + 内容流回灌 | 会写生产缓存/内容流，影响不止测试账号；已做接口与代码路径核对 |
| `DELETE/GET/POST /school/jiaowu/cache/course|exam` 的完整失效→重取 | 涉及出站教务与测试账号课表缓存；已完成只读与错误路径 |
| 安装包/补丁完整下载安装 | 只验证到 Range 下载与 206 响应头，未在真机安装 |
| 真机 UI 点击回归 | 本轮是接口联调，未连模拟器/真机；UI 结论来自调用点与拦截器代码 |

## 7. 本轮验证通过的要点

- 登录设备 DTO 与后端 5 字段数字时间戳一致，列表解析正常；不存在此前 `createdAt` 字符串导致的解析失败。
- `/posts/attachments` 已接受 PNG 与 `text/plain`（`.txt`），反馈的截图/日志上传链路正常。
- 反馈帖创建为 `feedback` 板块；列表、删除、删除后 404 均正常。
- `/releases/android/latest`、增量 patch、整包/补丁 Range 下载均正常。
- 关于页四个只读接口均正常；空集合返回 200 + `[]`。
- 冻结/解冻闭环、单会话登出、全部会话登出、设备踢下线等后端能力本身均正常（问题在客户端是否调用或如何展示）。
- 相关后端包单测通过：identity/flow、identity/user、content/post、extras/about、extras/release。

## 8. 已发布 Issues（2026-12-20）

### App（NongyuSystem/nongyu-app-plus）

- [#139](https://github.com/NongyuSystem/nongyu-app-plus/issues/139) 退出当前登录未调用服务端注销接口，服务端会话与学校凭据仍有效 — P0
- [#138](https://github.com/NongyuSystem/nongyu-app-plus/issues/138) 修改密码/绑定邮箱的客户端校验与后端不一致（密码下限 6 vs 8、邮箱只校验 @） — P1
- [#140](https://github.com/NongyuSystem/nongyu-app-plus/issues/140) 冻结账号后缺少解冻入口，「解冻说明」仅显示 Toast — P1
- [#141](https://github.com/NongyuSystem/nongyu-app-plus/issues/141) 「立刻刷新二课」未失效缓存，缓存命中时不会真正刷新 — P2
- [#142](https://github.com/NongyuSystem/nongyu-app-plus/issues/142) 公开资料配置与后端状态不同步：匿名/可搜索联动、公开字段无回读 — P2
- [#143](https://github.com/NongyuSystem/nongyu-app-plus/issues/143) 版本更新弹窗「点击反馈」仍为占位 Toast，未接入已有反馈弹窗 — P3

### Backend（NongyuSystem/nongyu-backend-plus）

- [#88](https://github.com/NongyuSystem/nongyu-backend-plus/issues/88) 账号自助接口参数校验错误返回 401 unauthorized，客户端会误判会话失效 — P1
- [#89](https://github.com/NongyuSystem/nongyu-backend-plus/issues/89) POST /school/webvpn-session 拒绝畸形票时返回 500 internal_error — P3

