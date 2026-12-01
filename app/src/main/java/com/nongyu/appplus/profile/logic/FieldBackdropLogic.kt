package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.WeatherKind
import kotlin.math.PI
import kotlin.math.sin

/**
 * 个人主页「田野天空多天气背景」的纯逻辑与几何计算（`profile/logic`，纯 JVM 可测）。
 *
 * 全部色彩以 ARGB `Long` 表示，避免在 `logic/` 层引入 `androidx.compose.ui.graphics.Color`。
 */
object FieldBackdropLogic {

    /** 某种天气下背景各层（天空 / 远山 / 草地 / 土壤 / 粒子）的配色与强度。 */
    data class WeatherPalette(
        val skyTopArgb: Long,
        val skyMidArgb: Long,
        val skyBottomArgb: Long,
        val farHillArgb: Long,
        val nearHillArgb: Long,
        val grassTopArgb: Long,
        val grassEdgeArgb: Long,
        val soilTopArgb: Long,
        val soilDeepArgb: Long,
        val cloudArgb: Long,
        val cloudShadowArgb: Long,
        val sunAlpha: Float,
        val cloudCount: Int,
        val rainDensity: Float,
        val snowDensity: Float,
        val fogAlpha: Float,
        val hasThunder: Boolean,
    )

    /** 根据 [weather] 返回对应田野天空色板（高明度柔和水粉风，保证前景文字/胶囊清晰可读）。 */
    fun paletteFor(weather: WeatherKind): WeatherPalette = when (weather) {
        WeatherKind.SUNNY -> WeatherPalette(
            skyTopArgb = 0xFFCBEAFC,
            skyMidArgb = 0xFFE6F5FD,
            skyBottomArgb = 0xFFF7FBF4,
            farHillArgb = 0xFFC5E5CF,
            nearHillArgb = 0xFF9AD3A8,
            grassTopArgb = 0xFF79C26D,
            grassEdgeArgb = 0xFF5CA854,
            soilTopArgb = 0xFF8C6244,
            soilDeepArgb = 0xFF5D3E29,
            cloudArgb = 0xFFFFFFFF,
            cloudShadowArgb = 0xFFE4F2FA,
            sunAlpha = 1f,
            cloudCount = 4,
            rainDensity = 0f,
            snowDensity = 0f,
            fogAlpha = 0f,
            hasThunder = false,
        )

        WeatherKind.CLOUDY -> WeatherPalette(
            skyTopArgb = 0xFFCFDCE8,
            skyMidArgb = 0xFFE5EDF3,
            skyBottomArgb = 0xFFF4F7F5,
            farHillArgb = 0xFFC0D4CB,
            nearHillArgb = 0xFF98BEAA,
            grassTopArgb = 0xFF75B072,
            grassEdgeArgb = 0xFF5B9659,
            soilTopArgb = 0xFF845F46,
            soilDeepArgb = 0xFF593D2A,
            cloudArgb = 0xFFF9FBFD,
            cloudShadowArgb = 0xFFD9E3EC,
            sunAlpha = 0.25f,
            cloudCount = 6,
            rainDensity = 0f,
            snowDensity = 0f,
            fogAlpha = 0.08f,
            hasThunder = false,
        )

        WeatherKind.RAIN -> WeatherPalette(
            skyTopArgb = 0xFFAEC3D6,
            skyMidArgb = 0xFFCCD9E6,
            skyBottomArgb = 0xFFE6EEF0,
            farHillArgb = 0xFFA3BDBA,
            nearHillArgb = 0xFF7FA898,
            grassTopArgb = 0xFF5E9A68,
            grassEdgeArgb = 0xFF477E52,
            soilTopArgb = 0xFF6B4A34,
            soilDeepArgb = 0xFF472F20,
            cloudArgb = 0xFFE6EEF5,
            cloudShadowArgb = 0xFFB8C8D8,
            sunAlpha = 0f,
            cloudCount = 6,
            rainDensity = 1f,
            snowDensity = 0f,
            fogAlpha = 0.14f,
            hasThunder = false,
        )

        WeatherKind.THUNDER -> WeatherPalette(
            skyTopArgb = 0xFF8BA0B8,
            skyMidArgb = 0xFFB0C1D3,
            skyBottomArgb = 0xFFD6E0E5,
            farHillArgb = 0xFF8FA8A7,
            nearHillArgb = 0xFF6A8F83,
            grassTopArgb = 0xFF4E8559,
            grassEdgeArgb = 0xFF3B6A46,
            soilTopArgb = 0xFF5E3F2B,
            soilDeepArgb = 0xFF3E281B,
            cloudArgb = 0xFFD5E0EA,
            cloudShadowArgb = 0xFF99ACBF,
            sunAlpha = 0f,
            cloudCount = 7,
            rainDensity = 1.4f,
            snowDensity = 0f,
            fogAlpha = 0.16f,
            hasThunder = true,
        )

        WeatherKind.FOG -> WeatherPalette(
            skyTopArgb = 0xFFD6E0E6,
            skyMidArgb = 0xFFEAEFF2,
            skyBottomArgb = 0xFFF5F7F6,
            farHillArgb = 0xFFCBD8D3,
            nearHillArgb = 0xFFB0C9BE,
            grassTopArgb = 0xFF81B380,
            grassEdgeArgb = 0xFF679868,
            soilTopArgb = 0xFF86634A,
            soilDeepArgb = 0xFF5D4230,
            cloudArgb = 0xFFF6F8FA,
            cloudShadowArgb = 0xFFE1E8EE,
            sunAlpha = 0.18f,
            cloudCount = 5,
            rainDensity = 0f,
            snowDensity = 0f,
            fogAlpha = 0.42f,
            hasThunder = false,
        )

        WeatherKind.SNOW -> WeatherPalette(
            skyTopArgb = 0xFFCFE2F2,
            skyMidArgb = 0xFFEAF3FA,
            skyBottomArgb = 0xFFF9FBFD,
            farHillArgb = 0xFFD2E4E4,
            nearHillArgb = 0xFFB9D4CC,
            grassTopArgb = 0xFF9EC7A8,
            grassEdgeArgb = 0xFF80AC8D,
            soilTopArgb = 0xFF83644E,
            soilDeepArgb = 0xFF5B4333,
            cloudArgb = 0xFFFFFFFF,
            cloudShadowArgb = 0xFFE5EFF7,
            sunAlpha = 0.30f,
            cloudCount = 5,
            rainDensity = 0f,
            snowDensity = 1f,
            fogAlpha = 0.12f,
            hasThunder = false,
        )
    }

    /**
     * 计算底部「土壤地平线」的 Y 坐标（px）。
     * 恰好对齐到星云球中心的偏上方，让绿色植物茎正好「破土而出」。
     */
    fun soilHorizonY(screenHeightPx: Float, orbSizePx: Float): Float {
        if (screenHeightPx <= 0f) return 0f
        val orbCenterY = screenHeightPx - orbSizePx * 0.22f - orbSizePx / 2f
        return (orbCenterY - orbSizePx * 0.12f).coerceIn(screenHeightPx * 0.78f, screenHeightPx * 0.92f)
    }

    /**
     * 云朵在周期动画 [cycle01] (`0..1`) 下的水平中心 X（px），支持无缝循环越界回绕。
     */
    fun cloudCenterX(
        baseFraction: Float,
        speedMultiplier: Float,
        cycle01: Float,
        screenWidthPx: Float,
        marginPx: Float = 160f,
    ): Float {
        if (screenWidthPx <= 0f) return 0f
        val span = screenWidthPx + marginPx * 2f
        val raw = (baseFraction + cycle01 * speedMultiplier) % 1f
        val wrapped = if (raw < 0f) raw + 1f else raw
        return -marginPx + wrapped * span
    }

    /**
     * 雷雨闪电的周期性脉冲透明度（`0f..0.38f`），只在每轮周期的极短瞬间闪一次，柔和不刺眼。
     */
    fun lightningFlashAlpha(cycle01: Float): Float {
        val t = ((cycle01 % 1f) + 1f) % 1f
        return when {
            t in 0.18f..0.21f -> {
                val u = (t - 0.18f) / 0.03f
                sin(u * PI).toFloat() * 0.36f
            }
            t in 0.225f..0.245f -> {
                val u = (t - 0.225f) / 0.02f
                sin(u * PI).toFloat() * 0.22f
            }
            else -> 0f
        }
    }

    // ---------- 第 7 步修订：右上角太阳/月亮（昼夜切换按钮）+ 三阶段开场动画 ----------

    /** 右上角太阳/月亮中心坐标比例（屏宽 84%、屏高 11%，处于绿茎圆弧右上外侧留白区）。 */
    const val SUN_CENTER_X_FRACTION: Float = 0.84f
    const val SUN_CENTER_Y_FRACTION: Float = 0.11f

    /** 根据 [weather] 与 [isNight] 返回白天或夜间田野天空色板。 */
    fun paletteFor(weather: WeatherKind, isNight: Boolean): WeatherPalette {
        if (!isNight) return paletteFor(weather)
        return when (weather) {
            WeatherKind.SUNNY -> WeatherPalette(
                skyTopArgb = 0xFF101D36,
                skyMidArgb = 0xFF1A2D4F,
                skyBottomArgb = 0xFF243B5E,
                farHillArgb = 0xFF1E3A47,
                nearHillArgb = 0xFF1A3A3A,
                grassTopArgb = 0xFF2B6049,
                grassEdgeArgb = 0xFF1F4B38,
                soilTopArgb = 0xFF473324,
                soilDeepArgb = 0xFF2D1F16,
                cloudArgb = 0xFF4A6288,
                cloudShadowArgb = 0xFF334768,
                sunAlpha = 1f,
                cloudCount = 3,
                rainDensity = 0f,
                snowDensity = 0f,
                fogAlpha = 0f,
                hasThunder = false,
            )

            WeatherKind.CLOUDY -> WeatherPalette(
                skyTopArgb = 0xFF162338,
                skyMidArgb = 0xFF213149,
                skyBottomArgb = 0xFF2D3F59,
                farHillArgb = 0xFF243944,
                nearHillArgb = 0xFF1F3839,
                grassTopArgb = 0xFF295644,
                grassEdgeArgb = 0xFF1E4435,
                soilTopArgb = 0xFF423023,
                soilDeepArgb = 0xFF2B1E16,
                cloudArgb = 0xFF536682,
                cloudShadowArgb = 0xFF3B4B64,
                sunAlpha = 0.35f,
                cloudCount = 5,
                rainDensity = 0f,
                snowDensity = 0f,
                fogAlpha = 0.08f,
                hasThunder = false,
            )

            WeatherKind.RAIN, WeatherKind.THUNDER -> WeatherPalette(
                skyTopArgb = 0xFF101929,
                skyMidArgb = 0xFF1A2639,
                skyBottomArgb = 0xFF243247,
                farHillArgb = 0xFF1C2D36,
                nearHillArgb = 0xFF192E2E,
                grassTopArgb = 0xFF234B3B,
                grassEdgeArgb = 0xFF193A2E,
                soilTopArgb = 0xFF3A291E,
                soilDeepArgb = 0xFF241812,
                cloudArgb = 0xFF3E4E66,
                cloudShadowArgb = 0xFF2A364A,
                sunAlpha = 0f,
                cloudCount = 6,
                rainDensity = if (weather == WeatherKind.THUNDER) 1.4f else 1f,
                snowDensity = 0f,
                fogAlpha = 0.14f,
                hasThunder = weather == WeatherKind.THUNDER,
            )

            WeatherKind.FOG -> WeatherPalette(
                skyTopArgb = 0xFF1D293B,
                skyMidArgb = 0xFF293749,
                skyBottomArgb = 0xFF384759,
                farHillArgb = 0xFF2C3E45,
                nearHillArgb = 0xFF263D3B,
                grassTopArgb = 0xFF2F5B48,
                grassEdgeArgb = 0xFF234839,
                soilTopArgb = 0xFF453326,
                soilDeepArgb = 0xFF2D2018,
                cloudArgb = 0xFF56667A,
                cloudShadowArgb = 0xFF404E60,
                sunAlpha = 0.22f,
                cloudCount = 4,
                rainDensity = 0f,
                snowDensity = 0f,
                fogAlpha = 0.35f,
                hasThunder = false,
            )

            WeatherKind.SNOW -> WeatherPalette(
                skyTopArgb = 0xFF16253E,
                skyMidArgb = 0xFF223656,
                skyBottomArgb = 0xFF30496E,
                farHillArgb = 0xFF284254,
                nearHillArgb = 0xFF25454A,
                grassTopArgb = 0xFF3A6D5C,
                grassEdgeArgb = 0xFF2C5749,
                soilTopArgb = 0xFF47362A,
                soilDeepArgb = 0xFF2E221A,
                cloudArgb = 0xFF6B80A1,
                cloudShadowArgb = 0xFF4E6280,
                sunAlpha = 0.35f,
                cloudCount = 4,
                rainDensity = 0f,
                snowDensity = 1f,
                fogAlpha = 0.12f,
                hasThunder = false,
            )
        }
    }

    /** 太阳/月亮中心点像素坐标（右上角）。 */
    fun sunCenter(screenWidthPx: Float, screenHeightPx: Float): Pair<Float, Float> =
        (screenWidthPx * SUN_CENTER_X_FRACTION) to (screenHeightPx * SUN_CENTER_Y_FRACTION)

    /** 触摸点是否命中右上角太阳/月亮切换按钮（含舒适点击容差）。 */
    fun isInsideSunButton(
        tapX: Float,
        tapY: Float,
        sunCenterX: Float,
        sunCenterY: Float,
        hitRadiusPx: Float,
    ): Boolean {
        if (hitRadiusPx <= 0f) return false
        return kotlin.math.hypot(tapX - sunCenterX, tapY - sunCenterY) <= hitRadiusPx
    }

    /**
     * 开场阶段 1（`0.00..0.16`）：太阳出现缩放比例（`0f..1f`）。
     */
    fun sunAppearScale(introProgress: Float): Float {
        val p = introProgress.coerceIn(0f, 1f)
        return (p / 0.16f).coerceIn(0f, 1f)
    }

    /**
     * 开场阶段 2→3（`0.14..0.72`）：四散小角度扇形光芒的透明度。
     * - `0.14..0.34` 快速亮起至 `1f`；
     * - `0.34..0.46` 保持明亮旋转照射；
     * - `0.46..0.72` 逐渐减弱至 `0f`，交棒给背景与绿茎生长。
     */
    fun sunRaysAlpha(introProgress: Float): Float {
        val p = introProgress.coerceIn(0f, 1f)
        return when {
            p <= 0.14f -> 0f
            p < 0.34f -> ((p - 0.14f) / 0.20f).coerceIn(0f, 1f)
            p <= 0.46f -> 1f
            p < 0.72f -> (1f - (p - 0.46f) / 0.26f).coerceIn(0f, 1f)
            else -> 0f
        }
    }

    /**
     * 开场阶段 2（`0.14..0.58`）：扇形光芒向外铺展的长度倍率（`0f..1f`）。
     */
    fun sunRaysSpread(introProgress: Float): Float {
        val p = introProgress.coerceIn(0f, 1f)
        if (p <= 0.14f) return 0f
        return ((p - 0.14f) / 0.44f).coerceIn(0f, 1f)
    }

    /**
     * 开场阶段 2→3（`0.14..0.72`）：扇形光芒累积旋转角度（度，0° → 54°）。
     */
    fun sunRaysRotationDeg(introProgress: Float): Float {
        val p = introProgress.coerceIn(0f, 1f)
        if (p <= 0.14f) return 0f
        return ((p - 0.14f) / 0.58f).coerceIn(0f, 1f) * 54f
    }

    /**
     * 开场阶段 3（`0.44..0.78`）：光芒减弱的同时，田野天空与土壤背景渐显进度（`0f..1f`）。
     */
    fun backdropRevealAlpha(introProgress: Float): Float {
        val p = introProgress.coerceIn(0f, 1f)
        if (p <= 0.44f) return 0f
        return ((p - 0.44f) / 0.34f).coerceIn(0f, 1f)
    }

    /**
     * 开场阶段 3（`0.44..1.00`）：光芒减弱的同时，绿色植物茎从星云球破土生长的进度（`0f..1f`）。
     */
    fun stemGrowthAt(introProgress: Float): Float {
        val p = introProgress.coerceIn(0f, 1f)
        if (p <= 0.44f) return 0f
        return ((p - 0.44f) / 0.56f).coerceIn(0f, 1f)
    }
}
