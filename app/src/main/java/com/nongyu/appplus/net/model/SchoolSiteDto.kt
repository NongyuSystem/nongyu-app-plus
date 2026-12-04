package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 校内网站清单信封 DTO（school 第 1 步）。
 *
 * ## 形状（写死）
 * 后端返回信封 `{"data":[ ... ]}`，里面是 `List<Map<String,String>>`，
 * 每个站点是一个 map，概念字段为「网站名 / 网站 url / cookie 罐 / 解释」。
 * **只认 data**，不做 items/sites/裸数组兼容（维护者 2026-12-04 定）。
 */
@Serializable
data class SchoolSiteEnvelopeDto(
    val data: List<Map<String, String>>? = null,
)
