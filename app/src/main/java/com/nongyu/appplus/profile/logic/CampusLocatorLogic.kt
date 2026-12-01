package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.CampusId
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 校区 GPS 坐标判定纯函数（票 #111 第 8 步）。
 *
 * 不依赖 `android.*` 与 `androidx.compose.*`，可在纯 JVM 单测中直接校验距离阈值与边界。
 */
object CampusLocatorLogic {

    data class CampusAnchor(
        val campus: CampusId,
        val lat: Double,
        val lon: Double,
    )

    /** 四川农业大学三校区核心坐标（WGS-84）。 */
    val anchors: List<CampusAnchor> = listOf(
        // 雅安校区（新康路 46 号）
        CampusAnchor(CampusId.YAAN, lat = 29.9810, lon = 102.9990),
        // 成都校区（温江区惠民路 211 号）
        CampusAnchor(CampusId.CHENGDU, lat = 30.7060, lon = 103.8580),
        // 都江堰校区（建设路 288 号）
        CampusAnchor(CampusId.DUJIANGYAN, lat = 31.0030, lon = 103.6140),
    )

    /** 判定在校半径（km）：覆盖校区及周边生活区，且远小于成都-都江堰约 39km 间距。 */
    const val DEFAULT_RADIUS_KM = 15.0

    private const val EARTH_RADIUS_KM = 6371.0

    /** 计算两点球面距离（Haversine，单位 km）。 */
    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_KM * c
    }

    /**
     * 根据经纬度识别所在校区；无定位或超出 [radiusKm] 返回 [CampusId.OFF_CAMPUS]。
     */
    fun resolveCampus(
        lat: Double?,
        lon: Double?,
        radiusKm: Double = DEFAULT_RADIUS_KM,
    ): CampusId {
        if (lat == null || lon == null) return CampusId.OFF_CAMPUS
        if (!lat.isFinite() || !lon.isFinite()) return CampusId.OFF_CAMPUS
        val nearest = anchors.minByOrNull { haversineKm(lat, lon, it.lat, it.lon) }
            ?: return CampusId.OFF_CAMPUS
        val dist = haversineKm(lat, lon, nearest.lat, nearest.lon)
        return if (dist <= radiusKm) nearest.campus else CampusId.OFF_CAMPUS
    }

    /**
     * 后端 `/weather?campus=` 仅接受三校区 wireCode；校外时回落查询主校区雅安天气，
     * 同时界面保留 [CampusId.OFF_CAMPUS] 标识。
     */
    fun weatherQueryCampus(detected: CampusId): CampusId =
        if (detected == CampusId.OFF_CAMPUS) CampusId.YAAN else detected
}
