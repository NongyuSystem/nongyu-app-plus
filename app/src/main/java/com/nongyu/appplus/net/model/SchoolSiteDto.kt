package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 校内网站清单信封 DTO（school 第 1 步）。
 *
 * ## 形状
 * 后端返回的是**信封**，里面包着 `List<Map<String,String>>`，每个站点是一个 map，
 * 概念字段为「网站名 / 网站 url / cookie 罐 / 解释」。
 *
 * ## 为什么三个列表字段都留着
 * 信封的具体 key 名（`data` / `items` / `sites`）尚未最终定稿，
 * 这里三个都声明，解析时取第一个非空的。后端定稿后只保留一个即可，
 * 不影响 `school/logic` 与 UI。
 */
@Serializable
data class SchoolSiteEnvelopeDto(
    val data: List<Map<String, String>>? = null,
    val items: List<Map<String, String>>? = null,
    val sites: List<Map<String, String>>? = null,
)
