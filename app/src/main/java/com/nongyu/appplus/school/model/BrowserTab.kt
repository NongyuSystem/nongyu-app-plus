package com.nongyu.appplus.school.model

/**
 * 浏览器窗口标签。
 *
 * [site] 为 null 表示「新建标签页」——没有绑定校内站点、[url] 为空，
 * 内容区显示站点快捷入口而不是白屏。点导航栏站点才把 [site]/[url] 填上。
 */
data class BrowserTab(
    val id: Long,
    val site: SchoolSite? = null,
    val url: String = "",
    val title: String = site?.name ?: "新建标签页",
) {
    val isNewTab: Boolean get() = site == null || url.isBlank()
}
