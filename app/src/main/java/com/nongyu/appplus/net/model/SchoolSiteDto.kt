package com.nongyu.appplus.net.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 校内网站清单 DTO（后端 `internal/school/sites/`，2026-12-04 新增域）。
 *
 * ## 形状（读后端 `contract.go` 核实）
 * `GET /school/sites` → `{"data":[SiteView...]}`，`SiteView` 的 JSON tag 是
 * `id`(int64) / `name` / `url` / `description`(omitempty)。
 * **只认 data**，不做 items/sites/裸数组兼容。
 *
 * ## 为什么不再用 `List<Map<String,String>>`
 * 早期占位实现用字符串 map 宽容解析，但后端 `id` 是 **int64**：
 * kotlinx 的 `MapSerializer(String, String)` 遇到数字会解析失败，
 * 整条站点被丢弃。契约已定稿，改为真实 DTO。
 */
@Serializable
data class SchoolSiteEnvelopeDto(
    val data: List<SchoolSiteDto>? = null,
)

/** 清单里的一站（对应后端 `SiteView`）。 */
@Serializable
data class SchoolSiteDto(
    val id: Long = 0,
    val name: String? = null,
    val url: String? = null,
    val description: String? = null,
)

/**
 * 站点 cookie 响应（对应后端 `CookieResponse`）。
 *
 * ## `available=false` / `cookies` 为空都是**正常态**
 * 后端 `service.Cookies` 在「没配请求链路」「未配置出站能力」时返回空 cookies
 * 且不带错误。客户端应当**按无 cookie 方式加载网页**，而不是当失败。
 *
 * ## `mode`
 * `direct` / `vpn`，由后端按 `X-Nongyu-Campus-Network` 头判定。
 */
@Serializable
data class SiteCookieResponseDto(
    val siteId: Long = 0,
    val mode: String? = null,
    val available: Boolean = false,
    val cookies: List<IssuedCookieDto>? = null,
)

/** 下发的一枚 cookie（对应后端 `IssuedCookie`）。 */
@Serializable
data class IssuedCookieDto(
    val name: String? = null,
    val value: String? = null,
)

/** 后端错误信封（与 NetJson.parseErrorEnvelope 一致的最小形状）。 */
@Serializable
data class SiteErrorEnvelopeDto(
    @SerialName("code") val code: String? = null,
    @SerialName("message") val message: String? = null,
)
