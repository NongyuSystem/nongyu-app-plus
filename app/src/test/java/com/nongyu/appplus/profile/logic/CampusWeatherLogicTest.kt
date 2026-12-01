package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.CampusId
import com.nongyu.appplus.profile.model.ProfileWeatherSnapshot
import com.nongyu.appplus.profile.model.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusWeatherLogicTest {

    @Test
    fun `resolveCampus detects yaan chengdu dujiangyan and off campus`() {
        assertEquals(CampusId.YAAN, CampusLocatorLogic.resolveCampus(29.9815, 102.9995))
        assertEquals(CampusId.CHENGDU, CampusLocatorLogic.resolveCampus(30.7062, 103.8585))
        assertEquals(CampusId.DUJIANGYAN, CampusLocatorLogic.resolveCampus(31.0032, 103.6145))
        // 成都市区天府广场（距温江约 17km+，超过 15km 视为校外）
        assertEquals(CampusId.OFF_CAMPUS, CampusLocatorLogic.resolveCampus(30.6574, 104.0658))
        // 无定位或异常坐标回落校外
        assertEquals(CampusId.OFF_CAMPUS, CampusLocatorLogic.resolveCampus(null, null))
        assertEquals(CampusId.OFF_CAMPUS, CampusLocatorLogic.resolveCampus(Double.NaN, 103.0))
    }

    @Test
    fun `weatherQueryCampus falls back to yaan for off campus`() {
        assertEquals(CampusId.YAAN, CampusLocatorLogic.weatherQueryCampus(CampusId.OFF_CAMPUS))
        assertEquals(CampusId.CHENGDU, CampusLocatorLogic.weatherQueryCampus(CampusId.CHENGDU))
    }

    @Test
    fun `mapWeatherKind maps chinese text and upstream codes`() {
        assertEquals(WeatherKind.SUNNY, CampusWeatherLogic.mapWeatherKind("d00", "晴"))
        assertEquals(WeatherKind.CLOUDY, CampusWeatherLogic.mapWeatherKind("d01", "多云"))
        assertEquals(WeatherKind.RAIN, CampusWeatherLogic.mapWeatherKind("d07", "小雨"))
        assertEquals(WeatherKind.THUNDER, CampusWeatherLogic.mapWeatherKind("d04", "雷阵雨"))
        assertEquals(WeatherKind.FOG, CampusWeatherLogic.mapWeatherKind("d18", "雾"))
        assertEquals(WeatherKind.SNOW, CampusWeatherLogic.mapWeatherKind("d14", "小雪"))
        // 仅靠代码也能映射
        assertEquals(WeatherKind.CLOUDY, CampusWeatherLogic.mapWeatherKind("n02", null))
        assertEquals(WeatherKind.RAIN, CampusWeatherLogic.mapWeatherKind("d08", ""))
    }

    @Test
    fun `isNightCode parses d and n prefix`() {
        assertEquals(false, CampusWeatherLogic.isNightCode("d01"))
        assertEquals(true, CampusWeatherLogic.isNightCode("n00"))
        assertNull(CampusWeatherLogic.isNightCode(null))
    }

    @Test
    fun `formatBadge renders campus weather and temperature`() {
        val badge = CampusWeatherLogic.formatBadge(
            ProfileWeatherSnapshot(
                campus = CampusId.CHENGDU,
                weather = WeatherKind.CLOUDY,
                temperatureCelsius = 15,
                description = "多云",
                isFallback = false,
            ),
        )
        assertTrue(badge.contains("成都温江"))
        assertTrue(badge.contains("多云"))
        assertTrue(badge.contains("15°C"))
    }
}
