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
    /**
     * 是否是「新建标签页」空态。
     *
     * 判据是 **url 为空**：只要用户在 URL 栏填了地址（哪怕不是从站点清单点进来的、
     * [site] 仍为 null），它就是真实页面，应当渲染 WebView。
     */
    val isNewTab: Boolean get() = url.isBlank()
}
