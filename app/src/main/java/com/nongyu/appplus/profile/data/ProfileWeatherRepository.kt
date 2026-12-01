package com.nongyu.appplus.profile.data

import com.nongyu.appplus.net.api.WeatherApi
import com.nongyu.appplus.net.model.WeatherDto
import com.nongyu.appplus.profile.logic.CampusLocatorLogic
import com.nongyu.appplus.profile.logic.CampusWeatherLogic
import com.nongyu.appplus.profile.model.CampusId
import com.nongyu.appplus.profile.model.ProfileWeatherSnapshot
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

/**
 * 校区天气仓储（票 #111 第 8 步）。
 *
 * 调用 `WeatherApi.current(campus)` 读取后端缓存的实况天气，并将上游字段映射为
 * [ProfileWeatherSnapshot]；校外或未定位时向后端请求主校区雅安天气，同时保留
 * `detectedCampus` 供界面展示。
 */
class ProfileWeatherRepository(private val api: WeatherApi) {

    sealed interface Result {
        data class Success(val snapshot: ProfileWeatherSnapshot) : Result
        data class Failure(val message: String) : Result
    }

    suspend fun load(detectedCampus: CampusId): Result = try {
        val queryCampus = CampusLocatorLogic.weatherQueryCampus(detectedCampus)
        val response = api.current(queryCampus.wireCode)
        if (!response.isSuccessful) {
            Result.Failure("天气加载失败（${response.code()}）")
        } else {
            val dto = response.body()
                ?: return Result.Failure("天气响应为空")
            Result.Success(dto.toSnapshot(detectedCampus))
        }
    } catch (t: Exception) {
        if (t is CancellationException) throw t
        Result.Failure("天气加载失败：${t.message ?: "未知错误"}")
    }
}

private fun WeatherDto.toSnapshot(detectedCampus: CampusId): ProfileWeatherSnapshot {
    val kind = CampusWeatherLogic.mapWeatherKind(weatherCode, weather)
    return ProfileWeatherSnapshot(
        campus = detectedCampus,
        weather = kind,
        temperatureCelsius = temperatureOrNull()?.roundToInt(),
        description = weather?.trim()?.takeIf { it.isNotEmpty() } ?: kind.label,
        isFallback = false,
    )
}
