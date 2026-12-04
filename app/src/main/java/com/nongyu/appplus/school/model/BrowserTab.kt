package com.nongyu.appplus.school.model

/**
 * 浏览器窗口标签（school 浏览器式页面）。
 *
 * 每个标签对应一个打开的校内站点页面。[url] 是当前真实地址（WebView 导航时会更新），
 * 初始等于 [site.url]。多个标签可同时存在，顶部一行展示活跃窗口。
 */
data class BrowserTab(
    val id: Long,
    val site: SchoolSite,
    val url: String,
    val title: String = site.name,
)
