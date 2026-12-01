package com.nongyu.appplus.profile.model

/**
 * 校区与天气模型（`profile/model`，纯 JVM，禁止 import android.* / androidx.compose.*）。
 *
 * 与后端 `classroom.Campus` 协议枚举保持一致，补充 `OFF_CAMPUS`（校外）。
 */

/** 农大三校区 + 校外。 */
enum class CampusId(val wireCode: String, val label: String) {
    YAAN("yaan", "雅安校区"),
    CHENGDU("chengdu", "成都温江"),
    DUJIANGYAN("dujiangyan", "都江堰"),
    OFF_CAMPUS("off_campus", "校外"),
    ;

    companion object {
        fun fromWire(raw: String?): CampusId {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.wireCode == clean } ?: YAAN
        }
    }
}

/** 个人主页田野背景支持的天气形态。 */
enum class WeatherKind(val wireCode: String, val label: String) {
    SUNNY("sunny", "晴"),
    CLOUDY("cloudy", "多云"),
    RAIN("rain", "雨"),
    THUNDER("thunder", "雷雨"),
    FOG("fog", "雾"),
    SNOW("snow", "雪"),
    ;

    companion object {
        fun fromWire(raw: String?): WeatherKind {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.wireCode == clean } ?: SUNNY
        }
    }
}

/** 当前校区与天气快照（后续由第 8/9 步后端 `/weather` 与 GPS 判定填充）。 */
data class ProfileWeatherSnapshot(
    val campus: CampusId = CampusId.YAAN,
    val weather: WeatherKind = WeatherKind.SUNNY,
    val temperatureCelsius: Int? = null,
    val description: String = weather.label,
    val isFallback: Boolean = true,
)
