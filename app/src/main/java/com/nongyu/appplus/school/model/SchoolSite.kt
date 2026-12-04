package com.nongyu.appplus.school.model

/**
 * 校内网站条目（school 能力域）。
 *
 * 数据来源：后端 `GET /school/sites` 的信封 `{"data":[SiteView...]}`，
 * 字段为 `id` / `name` / `url` / `description`（见后端 `internal/school/sites/contract.go`）。
 *
 * [id] 用于调用 cookie 端点 `GET /school/sites/{id}/cookies`；
 * 0 表示清单里没带 id（旧占位数据），此时无法取 cookie，按无 cookie 加载。
 */
data class SchoolSite(
    val id: Long,
    val name: String,
    val url: String,
    val description: String,
) {
    /** 是否具备取 cookie 的能力。 */
    val hasCookieSource: Boolean get() = id > 0
}

/** 站点分组（UI 按组展示用）。 */
data class SchoolSiteGroup(
    val title: String,
    val sites: List<SchoolSite>,
)

/**
 * 从后端取回的 cookie（[SchoolSiteBrowser] 灌进 WebView 用）。
 *
 * [available] 为 false 表示该站点没配请求链路，属正常态：按无 cookie 加载。
 */
data class SiteCookies(
    val siteId: Long,
    val mode: String,
    val available: Boolean,
    val cookies: List<Cookie>,
) {
    data class Cookie(val name: String, val value: String)
}
