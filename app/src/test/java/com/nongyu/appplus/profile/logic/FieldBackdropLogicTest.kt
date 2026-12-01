package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.CampusId
import com.nongyu.appplus.profile.model.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第 7 步：个人主页「田野天空多天气背景」纯逻辑单测（纯 JVM）。
 */
class FieldBackdropLogicTest {

    @Test
    fun `校区与天气协议枚举支持大小写容错与安全回落`() {
        assertEquals(CampusId.YAAN, CampusId.fromWire("yaan"))
        assertEquals(CampusId.CHENGDU, CampusId.fromWire(" Chengdu "))
        assertEquals(CampusId.DUJIANGYAN, CampusId.fromWire("DUJIANGYAN"))
        assertEquals(CampusId.OFF_CAMPUS, CampusId.fromWire("off_campus"))
        assertEquals(CampusId.YAAN, CampusId.fromWire("unknown"))

        assertEquals(WeatherKind.RAIN, WeatherKind.fromWire("rain"))
        assertEquals(WeatherKind.THUNDER, WeatherKind.fromWire(" THUNDER "))
        assertEquals(WeatherKind.SUNNY, WeatherKind.fromWire(null))
    }

    @Test
    fun `不同天气色板呈现互斥的大气与粒子特征`() {
        val sunny = FieldBackdropLogic.paletteFor(WeatherKind.SUNNY)
        assertTrue(sunny.sunAlpha > 0.8f)
        assertEquals(0f, sunny.rainDensity, 0.001f)
        assertFalse(sunny.hasThunder)

        val rain = FieldBackdropLogic.paletteFor(WeatherKind.RAIN)
        assertEquals(0f, rain.sunAlpha, 0.001f)
        assertTrue(rain.rainDensity > 0f)
        assertFalse(rain.hasThunder)

        val thunder = FieldBackdropLogic.paletteFor(WeatherKind.THUNDER)
        assertTrue(thunder.hasThunder)
        assertTrue(thunder.rainDensity > rain.rainDensity)

        val snow = FieldBackdropLogic.paletteFor(WeatherKind.SNOW)
        assertTrue(snow.snowDensity > 0f)
        assertEquals(0f, snow.rainDensity, 0.001f)

        val fog = FieldBackdropLogic.paletteFor(WeatherKind.FOG)
        assertTrue(fog.fogAlpha > 0.3f)
    }

    @Test
    fun `土壤地平线位于屏幕底部且恰好承接星云球与绿茎`() {
        val h = 1872f
        val orb = 190f
        val horizon = FieldBackdropLogic.soilHorizonY(h, orb)
        assertTrue("地平线应在底部区域 ($horizon)", horizon in (h * 0.78f)..(h * 0.92f))
    }

    @Test
    fun `云朵水平坐标随周期循环并在安全范围内平滑移动`() {
        val w = 1080f
        val margin = 160f
        val x0 = FieldBackdropLogic.cloudCenterX(0.2f, 1f, 0f, w, margin)
        val xMid = FieldBackdropLogic.cloudCenterX(0.2f, 1f, 0.5f, w, margin)
        val xEnd = FieldBackdropLogic.cloudCenterX(0.2f, 1f, 1f, w, margin)

        assertEquals(x0, xEnd, 0.01f)
        assertTrue(xMid in -margin..(w + margin))
    }

    @Test
    fun `雷雨闪电仅在极短周期窗口闪烁`() {
        assertEquals(0f, FieldBackdropLogic.lightningFlashAlpha(0.05f), 0.0001f)
        assertEquals(0f, FieldBackdropLogic.lightningFlashAlpha(0.75f), 0.0001f)
        val peak = FieldBackdropLogic.lightningFlashAlpha(0.195f)
        assertTrue("闪击瞬间透明度应柔和可见 ($peak)", peak in 0.1f..0.4f)
    }

    @Test
    fun `太阳开场动画时序：先出现太阳，再散射旋转光芒，最后光减弱同时背景与绿茎生长`() {
        // 阶段1：仅太阳出现，光芒/背景/茎尚未启动
        assertTrue(FieldBackdropLogic.sunAppearScale(0.10f) > 0.5f)
        assertEquals(0f, FieldBackdropLogic.sunRaysAlpha(0.10f), 0.001f)
        assertEquals(0f, FieldBackdropLogic.backdropRevealAlpha(0.10f), 0.001f)
        assertEquals(0f, FieldBackdropLogic.stemGrowthAt(0.10f), 0.001f)

        // 阶段2：光芒四散且旋转，背景尚未完全出现
        assertEquals(1f, FieldBackdropLogic.sunAppearScale(0.35f), 0.001f)
        assertEquals(1f, FieldBackdropLogic.sunRaysAlpha(0.35f), 0.001f)
        assertTrue(FieldBackdropLogic.sunRaysSpread(0.35f) > 0.4f)
        assertTrue(FieldBackdropLogic.sunRaysRotationDeg(0.35f) > 10f)
        assertEquals(0f, FieldBackdropLogic.stemGrowthAt(0.35f), 0.001f)

        // 阶段3：光芒减弱，同时背景渐显且绿茎开始生长
        val raysDecay = FieldBackdropLogic.sunRaysAlpha(0.60f)
        assertTrue("光芒应处于减弱中 ($raysDecay)", raysDecay in 0.1f..0.9f)
        assertTrue(FieldBackdropLogic.backdropRevealAlpha(0.60f) > 0.3f)
        assertTrue(FieldBackdropLogic.stemGrowthAt(0.60f) > 0.2f)

        // 终点：光芒收拢，背景与绿茎完全到位
        assertEquals(0f, FieldBackdropLogic.sunRaysAlpha(1f), 0.001f)
        assertEquals(1f, FieldBackdropLogic.backdropRevealAlpha(1f), 0.001f)
        assertEquals(1f, FieldBackdropLogic.stemGrowthAt(1f), 0.001f)
    }

    @Test
    fun `夜间模式色板与右上角太阳按钮命中判定`() {
        val day = FieldBackdropLogic.paletteFor(WeatherKind.SUNNY, isNight = false)
        val night = FieldBackdropLogic.paletteFor(WeatherKind.SUNNY, isNight = true)
        assertTrue("夜间天空应明显深于白天", night.skyTopArgb != day.skyTopArgb)

        val (sx, sy) = FieldBackdropLogic.sunCenter(1080f, 1872f)
        assertTrue("太阳应位于右上角 (sx=$sx, sy=$sy)", sx > 1080f * 0.75f && sy < 1872f * 0.2f)
        assertTrue(FieldBackdropLogic.isInsideSunButton(sx + 10f, sy - 10f, sx, sy, 60f))
        assertFalse(FieldBackdropLogic.isInsideSunButton(100f, 100f, sx, sy, 60f))
    }
}
