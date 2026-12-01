package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 校区天气（后端 `internal/extras/weather/`，2026-12-01 commit `c58eeba` 新增）。
 *
 * ## 平铺对象，不是信封
 * `GET /weather?campus=` 直接返回 `Weather` 结构体，没有 `data` / `code` 外层。
 *
 * ## 字段全部可空、camelCase 照抄（规格 §3.4）
 * 后端 `Weather` 的 JSON tag 已是 camelCase，这里不加 `@SerialName`。
 * 上游中国天气网是非官方接口，字段可能缺失，后端解析器对缺字段做零值容错，
 * 客户端一律用可空类型承接。
 *
 * ## 温度是字符串
 * 后端 `temperature` 原样透出上游值（如 `"11.2"`），**不是数字**。
 * 需要数值时由调用方自己 `toFloatOrNull()`，DTO 层不擅自转型。
 *
 * ## 不做 WeatherKind 映射
 * `weather`（中文现象如「多云」）与 `weatherCode`（上游代码如 `d01`）
 * 与 `profile/model/WeatherKind` 的英文 wireCode 不是一套编码。
 * 本 DTO 只忠实透传，映射留给 profile 层。
 */
@Serializable
data class WeatherDto(
    /** 校区标识：`yaan` / `chengdu` / `dujiangyan`。 */
    val campus: String? = null,
    /** 校区展示名（如「雅安校区」）。 */
    val campusLabel: String? = null,
    /** 城市名（如「雅安」；上游缺字段时用城市 ID 兜底）。 */
    val city: String? = null,
    /** 摄氏温度，**字符串原样**（如 `"11.2"`）。 */
    val temperature: String? = null,
    /** 天气现象中文（如「多云」）。 */
    val weather: String? = null,
    /** 上游天气代码（如 `d01`）。 */
    val weatherCode: String? = null,
    /** 风向（如「东北风」）。 */
    val windDir: String? = null,
    /** 风力（如「1级」）。 */
    val windSpeed: String? = null,
    /** 相对湿度（如 `"100%"`）。 */
    val humidity: String? = null,
    /** 空气质量指数（字符串）。 */
    val aqi: String? = null,
    /** 上游观测时刻（如 `"09:50"`）。 */
    val observedAt: String? = null,
    /** 上游日期（如 `"12月01日(星期二)"`）。 */
    val date: String? = null,
    /** 后端拉取时刻，RFC3339 字符串（Go `time.Time` 默认 JSON 格式）。 */
    val fetchedAt: String? = null,
) {
    /** 温度能否解析成数值。上游偶尔给空串，调用方据此走兜底展示。 */
    fun temperatureOrNull(): Float? = temperature?.trim()?.toFloatOrNull()
}
