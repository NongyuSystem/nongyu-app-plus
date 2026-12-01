package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.CampusId
import com.nongyu.appplus.profile.model.ProfileWeatherSnapshot
import com.nongyu.appplus.profile.model.WeatherKind

/**
 * 后端天气 DTO 字段到前端 [WeatherKind] 与展示文案的纯映射逻辑。
 *
 * 后端字段来自中国天气网实况（`weatherCode` 形如 `d01` / `n00`，`weather` 为中文现象）。
 */
object CampusWeatherLogic {

    /**
     * 将上游天气代码或中文现象映射为背景渲染枚举 [WeatherKind]。
     * 优先匹配更明确的雷暴/雪/雨/雾，再回落云/晴；未知值默认 [WeatherKind.SUNNY]。
     */
    fun mapWeatherKind(weatherCode: String?, weatherText: String?): WeatherKind {
        val text = weatherText?.trim().orEmpty()
        if (text.isNotEmpty()) {
            when {
                text.contains("雷") -> return WeatherKind.THUNDER
                text.contains("雪") || text.contains("冰雹") -> return WeatherKind.SNOW
                text.contains("雨") -> return WeatherKind.RAIN
                text.contains("雾") || text.contains("霾") || text.contains("沙") || text.contains("尘") ->
                    return WeatherKind.FOG
                text.contains("云") || text.contains("阴") -> return WeatherKind.CLOUDY
                text.contains("晴") -> return WeatherKind.SUNNY
            }
        }

        val num = extractCodeNumber(weatherCode)
        if (num != null) {
            return when (num) {
                0 -> WeatherKind.SUNNY
                1, 2 -> WeatherKind.CLOUDY
                4, 5 -> WeatherKind.THUNDER
                3, in 6..12, in 21..25, 301 -> WeatherKind.RAIN
                in 13..17, in 26..28, 302 -> WeatherKind.SNOW
                18, 20, 29, 30, 31, in 53..58 -> WeatherKind.FOG
                else -> WeatherKind.SUNNY
            }
        }
        return WeatherKind.SUNNY
    }

    /** 从 `d01` / `n00` 中提取昼夜标记；无法判断时返回 null。 */
    fun isNightCode(weatherCode: String?): Boolean? {
        val c = weatherCode?.trim()?.lowercase().orEmpty()
        return when {
            c.startsWith("n") -> true
            c.startsWith("d") -> false
            else -> null
        }
    }

    fun weatherLabel(kind: WeatherKind): String = when (kind) {
        WeatherKind.SUNNY -> "晴"
        WeatherKind.CLOUDY -> "多云"
        WeatherKind.RAIN -> "雨"
        WeatherKind.THUNDER -> "雷雨"
        WeatherKind.FOG -> "雾"
        WeatherKind.SNOW -> "雪"
    }

    fun formatBadge(snapshot: ProfileWeatherSnapshot): String {
        val campusText = snapshot.campus.label
        val weatherText = snapshot.description.takeIf { it.isNotBlank() } ?: weatherLabel(snapshot.weather)
        val tempText = snapshot.temperatureCelsius?.let { " ${it}°C" }.orEmpty()
        return "$campusText · $weatherText$tempText"
    }

    private fun extractCodeNumber(weatherCode: String?): Int? {
        val raw = weatherCode?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val digits = raw.dropWhile { !it.isDigit() }
        return digits.toIntOrNull()
    }
}
