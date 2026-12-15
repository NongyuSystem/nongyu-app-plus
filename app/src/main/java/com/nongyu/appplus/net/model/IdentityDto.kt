package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * identity 域的 DTO（规格 §3.4）。
 *
 * ## 四条硬规则（每条都来自 `#46` 的读码结论）
 * 1. **全部字段可空 + `= null` 默认值**。
 * 2. **客户端不区分「缺字段」与「显式 null」**，二者一律等价为 `null`。
 *    （Go 的 `omitempty` / 显式 null / 零值 `""` `0` 在 Kotlin 侧统一成可空类型。）
 * 3. **字段名照抄后端 camelCase**，**不加 `@SerialName`**。
 * 4. `Json` 配置固定 `ignoreUnknownKeys = true` + `explicitNulls = false`。
 */

/** `GET /healthz` —— 公开。注意它**有 JSON body**（`{"status":"ok"}`），不是真空响应。 */
@Serializable
data class HealthzDto(
    val status: String? = null,
)

/**
 * `GET /status` —— 运维依赖探针（现行契约 §2.3）。
 *
 * 与 [HealthzDto] 不同：`/healthz` 只报进程可达、不探下游；`/status` **如实上报**
 * Postgres / Redis / 缓存熔断器 / 当前存储实现。状态码恒 200，真实情况放 body 里。
 *
 * 全部字段可空：后端 `StatusProbe` 未配置的探针会返回 `"unknown"`，不会缺字段崩客户端。
 * 这是**唯二免 NY1 签名**的路径之一（另一个是 `/healthz`），见 `AppSignInterceptor`。
 */
@Serializable
data class StatusDto(
    val process: String? = null,
    val postgres: String? = null,
    val redis: String? = null,
    val breaker: String? = null,
    val storage: String? = null,
)

/** `POST /identity/mailcode/send` —— 公开。 */
@Serializable
data class MailCodeAckDto(
    val sent: Boolean? = null,
)

/**
 * `POST /identity/logout` —— 返回 `{"ok":true}`。
 *
 * ⚠️ **不要与 [SchoolLogoutAckDto] 合并**：identity 的键是 `ok`，school 的是 `status`。
 */
@Serializable
data class LogoutAckDto(
    val ok: Boolean? = null,
)

/**
 * `POST /identity/login/admin` 的成功响应。
 *
 * ⚠️ **`expiresAt` 在本 DTO 是 Unix 秒 int64**。`/school/login` 的同名字段是
 * RFC3339 **字符串** —— 同名不同型，必须两个 DTO，绝不能合并。
 */
@Serializable
data class LoginDto(
    val token: String? = null,
    val expiresAt: Long? = null,
    val isNew: Boolean? = null,
    /** 专业/班级/年级暂缺（教务源没抓到）时为真；登录本身成功。 */
    val profileIncomplete: Boolean? = null,
    val user: UserDto? = null,
)

/** `LoginDto.user`。字段来自后端 `loginResp.User`。 */
@Serializable
data class UserDto(
    val id: Long? = null,
    val studentNo: String? = null,
    val name: String? = null,
    val nickname: String? = null,
    val college: String? = null,
    val major: String? = null,
    val className: String? = null,
    val grade: String? = null,
    val avatarUrl: String? = null,
)

/**
 * `POST /identity/login` 的请求体（现行契约 `docs/后端接口与NY1签名对接契约.md` §3.1）。
 *
 * ## 四种登录方式
 * `method` 取 `school` / `password` / `mailcode` / `idcard`。
 * **只有 `school` 能注册新账号**；其余三种账号不存在时后端回 400 `need_school_auth`，
 * 引导先走 `school`。
 *
 * ## 一期的主力字段：`goAdminTgt`
 * `school` 方式客户端只做一次统一登录、交一张 `goAdminTgt`（55 字符的统一身份认证
 * 全局登录态 cookie）即可，后端全权完成后续换票与 13 组档案取数。
 * `xsgzToken` 不传也行 —— 后端会自己用 tgt 换。
 *
 * 字段全部可空 + 默认 `null`：调用方只填本次方式需要的字段即可。
 * 不要给任何字段写非空类型，否则四种方式无法共用同一个 DTO。
 */
@Serializable
data class LoginRequestDto(
    val method: String? = null,
    val deviceId: String? = null,
    /** 统一身份认证的全局登录态 cookie；school 方式必填。 */
    val goAdminTgt: String? = null,
    /** 学工系统 access token；可选，后端会自己用 tgt 换。 */
    val xsgzToken: String? = null,
    val schoolMethod: String? = null,
    val studentNo: String? = null,
    val password: String? = null,
    val phone: String? = null,
    val code: String? = null,
    val wechatCode: String? = null,
    val email: String? = null,
    val ticket: String? = null,
    val cookie: String? = null,
    /** idcard 方式：身份证后四位。 */
    val idCardSuffix4: String? = null,
    /** idcard 方式：姓名首字母。 */
    val nameInitials: String? = null,
)

/**
 * `POST /identity/logout/all` 的响应：`{"ok":true,"revoked":n}`。
 *
 * 后端 `logoutAllHandler` 吊销该用户 **App 域**全部会话，`revoked` 是被吊销的会话数。
 * 与 `/identity/logout`（只吊销当前会话、`{"ok":true}`）不同，别复用 [LogoutAckDto]。
 */
@Serializable
data class LogoutAllAckDto(
    val ok: Boolean? = null,
    val revoked: Int? = null,
)

/**
 * `/identity/me` 一族（`GET /identity/me`、`PATCH /identity/me/profile`、`GET /identity/users/:studentNo`）。
 *
 * ⚠️ 两个陷阱（都来自 `#46` 读码）：
 * 1. **`studentNo` 在 `/identity/me` 上可能不存在**（`omitempty` + 构造处不填）。
 *    `explicitNulls = false` 只影响序列化、**不影响反序列化**，所以这里靠的是「字段可空」——
 *    不要写成非空类型。
 * 2. **`idCardSuffix4` 是死字段**：声明了但三个 handler 无一填充。保留（后端可能补），
 *    但**不要在任何逻辑里依赖它**。
 */
/**
 * `GET /identity/me` 与 `GET /identity/me/school` 的响应（学校档案视图）。
 */
@Serializable
data class ProfileDto(
    val studentNo: String? = null,
    val name: String? = null,
    val college: String? = null,
    val major: String? = null,
    val className: String? = null,
    val grade: String? = null,
    val gender: String? = null,
    val nation: String? = null,
    val politicalStatus: String? = null,
    val educationLevel: String? = null,
    val enrollmentStatus: String? = null,
)

/**
 * `GET /identity/me/nongyu` 与 `PATCH /identity/me/profile` 的响应（2026-12-11 拆分后）：
 * 仅含社区公开身份字段，不含姓名/学院/学号/QQ 等学校档案隐私。
 */
@Serializable
data class NongyuMeDto(
    val userId: Long = 0L,
    val nickname: String = "",
    val coverUrl: String = "",
    val badge: String = "",
    val avatarUrl: String = "",
    val publicTags: List<String> = emptyList(),
    val searchable: Boolean = false,
    val anonymousMode: Boolean = false,
)

@Serializable
data class AnonymousModeRequest(
    val anonymous: Boolean,
)

@Serializable
data class AnonymousModeResponse(
    val anonymous: Boolean = false,
    val searchable: Boolean = false,
)

/**
 * `PATCH /identity/me/profile` 请求体：
 * `null` 表示保持原值；传 `""` / `emptyList()` 表示主动清空。
 */
@Serializable
data class PatchNongyuProfileRequest(
    val nickname: String? = null,
    val coverUrl: String? = null,
    val badge: String? = null,
    val qq: String? = null,
    val avatarUrl: String? = null,
    val publicTags: List<String>? = null,
)

/**
 * 所有非 2xx 的错误信封。
 *
 * 两种形状并存（`#46`）：
 * - `{"code":"...","message":"..."}`（school 域、部分 handler）
 * - `{"code":"..."}`（identity 域、中间件，**连 message 都没有**）
 *
 * 所以两个字段都必须可空。
 */
@Serializable
data class ApiErrorDto(
    val code: String? = null,
    val message: String? = null,
)

/**
 * 一台登录设备（后端 `internal/identity/flow/account.go` 的 `DeviceView`）。
 *
 * ## 只有 5 个字段，且时间都是 **Unix 秒（JSON 数字）**
 * ```go
 * SessionID string `json:"sessionId"`
 * DeviceID  string `json:"deviceId"`   // 可能为空串（老客户端没上报）
 * CreatedAt int64  `json:"createdAt"`
 * ExpiresAt int64  `json:"expiresAt"`
 * Current   bool   `json:"current"`
 * ```
 *
 * ## 曾把 `createdAt` 写成 `String?` 导致设备列表「不可用」
 * 后端发的是数字，DTO 声明成字符串时 kotlinx 会抛解析异常；
 * 异常被 UI 的 `runCatching` 吞掉后返回 null，于是界面显示「网络异常」——
 * 而其它接口都正常，因为只有这一个 DTO 解析失败。
 * 由 `DeviceListContractTest` 钉住。
 */
@Serializable
data class DeviceSessionDto(
    val sessionId: String = "",
    /** 客户端登录时上报的设备标识；老版本客户端可能为空串。 */
    val deviceId: String = "",
    /** 建会话时间，**Unix 秒**。 */
    val createdAt: Long = 0,
    /** 过期时间，**Unix 秒**。 */
    val expiresAt: Long = 0,
    /** 是否为当前这条会话。 */
    val current: Boolean = false,
)

/**
 * `GET /identity/devices` 的响应。
 *
 * 后端只发一种是 ``{"items":[...]}``（`gin.H{"items": items}`），
 * 所以这里只认 `items`——不再多形状兜底。
 */
@Serializable
data class DeviceListDto(
    val items: List<DeviceSessionDto> = emptyList(),
)

@Serializable
data class SendBindEmailCodeRequest(
    val email: String,
)

@Serializable
data class BindEmailRequest(
    val email: String,
    val code: String,
)

@Serializable
data class ChangePasswordRequest(
    val oldPassword: String? = null,
    val newPassword: String,
)

@Serializable
data class UnfreezeAccountRequest(
    val studentNo: String,
    val password: String,
)

@Serializable
data class SearchableDto(
    val searchable: Boolean = true,
)

@Serializable
data class PublicFieldsDto(
    val fields: List<String> = emptyList(),
)

@Serializable
data class RevokeDevicesAckDto(
    val ok: Boolean? = null,
    val status: String? = null,
    val revoked: Int? = null,
)

@Serializable
data class SimpleStatusAckDto(
    val ok: Boolean? = null,
    val status: String? = null,
    val message: String? = null,
    val revoked: Int? = null,
    val email: String? = null,
    val firstSet: Boolean? = null,
    val revokedOtherSessions: Int? = null,
    val signedOut: Boolean? = null,
)
