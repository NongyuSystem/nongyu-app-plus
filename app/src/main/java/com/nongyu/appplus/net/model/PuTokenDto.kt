package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * i川农（PU）token 托管 DTO（后端 `internal/school/secondclass/`，客户端侧契约）。
 *
 * ## 与 WebVPN 票完全一致的安全边界
 * - **token 只进不出**：`POST` 提交给后端加密保管；`GET` 只回 `present`/`expiresAt`，
 *   **永不回显 token 值**；
 * - 身份来自认证中间件，**请求体绝不接受 userID**；
 * - 客户端与日志都不打印 token。
 *
 * 后端端点（待维护者安排实现）：
 * - `POST   /school/secondclass-session`  提交 token
 * - `GET    /school/secondclass-session`  查询是否已保管
 * - `DELETE /school/secondclass-session`  清除
 */
@Serializable
data class PuTokenSubmitRequest(
    /** `x-access-token` 的值。**不要打印、不要持久化、不要进埋点。** */
    val token: String? = null,
)

/** `POST /school/secondclass-session` 成功响应。 */
@Serializable
data class PuTokenSubmitDto(
    val present: Boolean? = null,
    /** RFC3339；无有效期时后端可省略。 */
    val expiresAt: String? = null,
)

/** `GET /school/secondclass-session` 响应：只回是否保管，永不回 token 值。 */
@Serializable
data class PuTokenStatusDto(
    val present: Boolean? = null,
    val expiresAt: String? = null,
)

/** `DELETE /school/secondclass-session` 响应：`{"cleared":true}`。 */
@Serializable
data class PuTokenClearDto(
    val cleared: Boolean? = null,
)
