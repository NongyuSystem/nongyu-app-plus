package com.nongyu.appplus.secondclass.model

import kotlinx.serialization.Serializable

/**
 * i川农（PU）登录响应 DTO（契约：2026-12-08 实网 + DEX 静态双向印证）。
 *
 * ## 外层是 `code` + `message` + `content`，**不是** `data`
 * APK 有两套 Retrofit：
 * - Rx 侧 `BaseResponse`：`int code` + `data`
 * - 登录（`retrofit2.Call`）：`String code` + `content`
 *
 * 所以**不能套用 Rx 侧的解包规则**。`code` 是字符串，成功值为 `"0"`——
 * 用整数比较会一直失败。
 *
 * 实测响应样例（`getSchoolList`，同一层包装）：
 * ```json
 * {"code":"0","message":"成功","content":[...]}
 * ```
 *
 * 登录成功时 `token` 直接在 `content.token`（2026-12-09 实网响应字段结构核对）。
 */
@Serializable
data class PuLoginResponse(
    /** 字符串码；成功为 `"0"`。 */
    val code: String? = null,
    val message: String? = null,
    val content: PuLoginContent? = null,
)

/** 登录成功的 `content`。 */
@Serializable
data class PuLoginContent(
    /** PU 平台 `x-access-token` 的值。**不要打印、不要持久化。** */
    val token: String? = null,
)
