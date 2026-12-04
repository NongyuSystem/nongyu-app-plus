package com.nongyu.appplus.school.model

/**
 * 校内网站条目（school 能力域，第 1 步）。
 *
 * 数据来源：后端 `GET /school/sites`，原始形状是 `List<Map<String,String>>`，
 * 每个站点含「网站名 / 网站 url / cookie 罐 / 解释」四个概念字段。
 * 本模型是解析后的领域对象，[cookieJar] 暂原样保留，供第 2 步接 WebVPN/后端代取使用。
 */
data class SchoolSite(
    val name: String,
    val url: String,
    val cookieJar: String,
    val description: String,
)

/**
 * 站点分组（第 1 步 UI 按组展示）。
 *
 * 第 1 步先用语义分组占位；第 2 步后端清单到位后可改为按后端字段分组。
 */
data class SchoolSiteGroup(
    val title: String,
    val sites: List<SchoolSite>,
)
