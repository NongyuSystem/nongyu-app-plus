package com.nongyu.appplus.profile.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nongyu.appplus.profile.logic.FieldBackdropLogic
import com.nongyu.appplus.profile.model.WeatherKind
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 个人主页默认「田野与天空」动态背景（第 7 步，#111）。
 *
 * 动画与视觉结构：
 * 1. **开场三阶段（由 [introProgress] 0→1 驱动）**：
 *    - 阶段 1：右上角先出现太阳；
 *    - 阶段 2：太阳散射出 10 道小角度扇形光芒并缓缓旋转；
 *    - 阶段 3：光芒逐渐减弱，同时田野天空背景渐显（并与 `ProfileStem` 绿茎同步生长）。
 * 2. **白天 / 夜间模式平滑切换（由 [isNight] 驱动）**：
 *    - 白天：蓝天白云 + 左高右低柔和远山 + 底部沃土草地 + 右上暖阳；
 *    - 夜间：静谧星空 + 银黄弯月 + 月夜远山沃土。
 * 3. **皮肤扩展口**：若 [customBackdrop] 非空则优先铺满皮肤自定义背景图。
 */
@Composable
fun ProfileFieldBackdrop(
    orbSize: Dp,
    weather: WeatherKind = WeatherKind.SUNNY,
    isNight: Boolean = false,
    introProgress: Float = 1f,
    worldShiftY: Float = 0f,
    uiScale: Float = 1f,
    customBackdrop: ImageBitmap? = null,
    modifier: Modifier = Modifier,
) {
    val dayPalette = remember(weather) { FieldBackdropLogic.paletteFor(weather, isNight = false) }
    val nightPalette = remember(weather) { FieldBackdropLogic.paletteFor(weather, isNight = true) }
    val nightBlend by animateFloatAsState(
        targetValue = if (isNight) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "nightBlend",
    )

    val transition = rememberInfiniteTransition(label = "fieldBackdrop")
    val slowCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cloudDrift",
    )
    val fastCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "weatherParticles",
    )
    val swayCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "grassSway",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val backdropAlpha = FieldBackdropLogic.backdropRevealAlpha(introProgress)

        if (customBackdrop != null) {
            if (backdropAlpha > 0.01f) {
                drawImage(
                    image = customBackdrop,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    alpha = backdropAlpha,
                )
            }
            return@Canvas
        }

        val orbPx = orbSize.toPx()
        val soilY = (FieldBackdropLogic.soilHorizonY(h, orbPx) + worldShiftY).coerceAtLeast(0f)

        val skyTop = lerp(Color(dayPalette.skyTopArgb), Color(nightPalette.skyTopArgb), nightBlend)
        val skyMid = lerp(Color(dayPalette.skyMidArgb), Color(nightPalette.skyMidArgb), nightBlend)
        val skyBottom = lerp(Color(dayPalette.skyBottomArgb), Color(nightPalette.skyBottomArgb), nightBlend)
        val farHill = lerp(Color(dayPalette.farHillArgb), Color(nightPalette.farHillArgb), nightBlend)
        val nearHill = lerp(Color(dayPalette.nearHillArgb), Color(nightPalette.nearHillArgb), nightBlend)
        val grassTop = lerp(Color(dayPalette.grassTopArgb), Color(nightPalette.grassTopArgb), nightBlend)
        val grassEdge = lerp(Color(dayPalette.grassEdgeArgb), Color(nightPalette.grassEdgeArgb), nightBlend)
        val soilTop = lerp(Color(dayPalette.soilTopArgb), Color(nightPalette.soilTopArgb), nightBlend)
        val soilDeep = lerp(Color(dayPalette.soilDeepArgb), Color(nightPalette.soilDeepArgb), nightBlend)
        val cloudColor = lerp(Color(dayPalette.cloudArgb), Color(nightPalette.cloudArgb), nightBlend)
        val cloudShadow = lerp(Color(dayPalette.cloudShadowArgb), Color(nightPalette.cloudShadowArgb), nightBlend)
        val sunAlpha = dayPalette.sunAlpha + (nightPalette.sunAlpha - dayPalette.sunAlpha) * nightBlend
        val fogAlpha = dayPalette.fogAlpha + (nightPalette.fogAlpha - dayPalette.fogAlpha) * nightBlend

        // 1) 天空三段柔和渐变（随阶段 3 渐显）
        if (backdropAlpha > 0.01f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to skyTop.copy(alpha = backdropAlpha),
                        0.46f to skyMid.copy(alpha = backdropAlpha),
                        0.82f to skyBottom.copy(alpha = backdropAlpha),
                        1.00f to skyBottom.copy(alpha = backdropAlpha),
                    ),
                    startY = 0f,
                    endY = soilY,
                ),
                size = Size(w, soilY + 40f),
            )

            // 夜间模式闪烁星辰
            if (nightBlend > 0.05f) {
                drawNightStars(
                    width = w,
                    skyHeight = soilY * 0.65f,
                    alpha = nightBlend * backdropAlpha,
                    twinkle01 = swayCycle,
                    uiScale = uiScale,
                )
            }
        }

        // 2) 右上角太阳 / 月亮本体 + 开场散射旋转小角度扇形光芒
        val (sunX, baseSunY) = FieldBackdropLogic.sunCenter(w, h)
        val sunY = baseSunY + worldShiftY
        val sunCenter = Offset(sunX, sunY)
        val sunAppear = FieldBackdropLogic.sunAppearScale(introProgress)
        val sunScale = sunAppear * (1f + 0.04f * sin(swayCycle * PI).toFloat())
        val baseSunR = 26f * uiScale * density

        if (sunAppear > 0.01f) {
            // 阶段 2→3：四散的小角度扇形光芒 + 旋转（太阳出现后立即展开并旋转，随后减弱）
            val raysAlpha = FieldBackdropLogic.sunRaysAlpha(introProgress)
            if (raysAlpha > 0.01f) {
                val spread = FieldBackdropLogic.sunRaysSpread(introProgress)
                val rotDeg = FieldBackdropLogic.sunRaysRotationDeg(introProgress)
                drawSunFanRays(
                    center = sunCenter,
                    innerRadius = baseSunR * 0.95f,
                    outerRadius = baseSunR * (1.4f + 5.2f * spread),
                    rotationDeg = rotDeg,
                    rayColor = if (nightBlend > 0.5f) Color(0xFFFFF2B8) else Color(0xFFFFC93C),
                    alpha = raysAlpha,
                )
            }

            // 天体常驻呼吸光晕（确保雨天等模式下作为昼夜切换按钮也依然清晰可辨）
            val celestVisibility = sunAlpha.coerceAtLeast(0.45f)
            val curR = baseSunR * sunScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (nightBlend > 0.5f) Color(0xFFFFF6CC) else Color(0xFFFFF3BA))
                            .copy(alpha = 0.52f * celestVisibility * sunAppear),
                        (if (nightBlend > 0.5f) Color(0xFF9EC5FF) else Color(0xFFFFE27A))
                            .copy(alpha = 0.16f * celestVisibility * sunAppear),
                        Color.Transparent,
                    ),
                    center = sunCenter,
                    radius = curR * 2.4f,
                ),
                radius = curR * 2.4f,
                center = sunCenter,
            )

            // 白天：暖金太阳圆；夜间：渐变为弯月（两圆差集效果）
            val sunDiskColor = lerp(Color(0xFFFFDF6B), Color(0xFFFFF1B0), nightBlend)
            val diskRadius = curR * 0.78f
            if (nightBlend <= 0.05f) {
                drawCircle(
                    color = sunDiskColor.copy(alpha = 0.96f * sunAppear),
                    radius = diskRadius,
                    center = sunCenter,
                )
                drawCircle(
                    color = Color(0xFFFFF7CC).copy(alpha = 0.75f * (1f - nightBlend) * sunAppear),
                    radius = curR * 0.45f,
                    center = Offset(sunX - curR * 0.14f, sunY - curR * 0.14f),
                )
            } else {
                // 使用 PathOperation.Difference 真正挖出弯月牙，避免遮挡层在光晕上留下黑圆
                val fullDisk = Path().apply {
                    addOval(Rect(center = sunCenter, radius = diskRadius))
                }
                val shiftOut = (1f - nightBlend) * diskRadius * 1.6f
                val cutoutCenter = Offset(
                    sunX + curR * 0.34f + shiftOut,
                    sunY - curR * 0.24f - shiftOut * 0.6f,
                )
                val cutoutDisk = Path().apply {
                    addOval(Rect(center = cutoutCenter, radius = curR * 0.66f))
                }
                val crescent = Path.combine(PathOperation.Difference, fullDisk, cutoutDisk)
                drawPath(
                    path = crescent,
                    color = sunDiskColor.copy(alpha = 0.96f * sunAppear),
                )
            }
        }

        // 阶段 3 才开始随光芒减弱显示云朵、远山、土壤与天气粒子
        if (backdropAlpha <= 0.01f) return@Canvas

        // 3) 雷雨天柔和云间闪光
        if (dayPalette.hasThunder) {
            val flash = FieldBackdropLogic.lightningFlashAlpha(fastCycle) * backdropAlpha
            if (flash > 0.005f) {
                drawRect(
                    color = Color(0xFFEAF4FF).copy(alpha = flash),
                    size = Size(w, soilY),
                )
            }
        }

        // 4) 缓慢飘动的扁平卡通白云
        val cloudConfigs = listOf(
            CloudSpec(0.14f, 0.145f, 1.00f, 1.0f),
            CloudSpec(0.56f, 0.095f, 0.78f, 0.7f),
            CloudSpec(0.84f, 0.215f, 0.64f, 1.25f),
            CloudSpec(0.32f, 0.265f, 0.56f, 0.85f),
            CloudSpec(0.70f, 0.165f, 0.92f, 0.6f),
            CloudSpec(0.05f, 0.235f, 0.74f, 1.1f),
            CloudSpec(0.44f, 0.125f, 0.86f, 0.9f),
        )
        val marginPx = 120f * uiScale * density
        for (idx in 0 until dayPalette.cloudCount.coerceAtMost(cloudConfigs.size)) {
            val spec = cloudConfigs[idx]
            val cx = FieldBackdropLogic.cloudCenterX(
                baseFraction = spec.baseX,
                speedMultiplier = spec.speed,
                cycle01 = slowCycle,
                screenWidthPx = w,
                marginPx = marginPx,
            )
            drawCartoonCloud(
                center = Offset(cx, h * spec.yFraction + worldShiftY),
                scale = spec.scale * uiScale * density,
                fill = cloudColor.copy(alpha = 0.92f * backdropAlpha),
                shadow = cloudShadow.copy(alpha = 0.75f * backdropAlpha),
            )
        }

        // 5) 远山与近坡：极淡柔和丘陵轮廓
        val farHillPath = Path().apply {
            moveTo(0f, soilY + 20f)
            lineTo(0f, soilY - h * 0.105f)
            cubicTo(
                w * 0.26f, soilY - h * 0.165f,
                w * 0.54f, soilY - h * 0.065f,
                w, soilY - h * 0.135f,
            )
            lineTo(w, soilY + 20f)
            close()
        }
        drawPath(path = farHillPath, color = farHill.copy(alpha = 0.52f * backdropAlpha))

        val nearHillPath = Path().apply {
            moveTo(0f, soilY + 20f)
            lineTo(0f, soilY - h * 0.055f)
            cubicTo(
                w * 0.32f, soilY - h * 0.025f,
                w * 0.65f, soilY - h * 0.10f,
                w, soilY - h * 0.045f,
            )
            lineTo(w, soilY + 20f)
            close()
        }
        drawPath(path = nearHillPath, color = nearHill.copy(alpha = 0.65f * backdropAlpha))

        // 6) 晨雾 / 阴雨柔雾层
        if (fogAlpha > 0.01f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = fogAlpha * 0.85f * backdropAlpha),
                        Color.White.copy(alpha = fogAlpha * backdropAlpha),
                    ),
                    startY = h * 0.25f,
                    endY = soilY,
                ),
                size = Size(w, soilY),
            )
        }

        // 7) 天气粒子（雨丝 / 雪花）
        if (dayPalette.rainDensity > 0f) {
            drawRainParticles(
                width = w,
                skyBottomY = soilY,
                densityFactor = dayPalette.rainDensity,
                cycle01 = fastCycle,
                uiScale = uiScale,
                alpha = backdropAlpha,
            )
        }
        if (dayPalette.snowDensity > 0f) {
            drawSnowParticles(
                width = w,
                skyBottomY = soilY,
                cycle01 = fastCycle,
                uiScale = uiScale,
                alpha = backdropAlpha,
            )
        }

        // 8) 最底部农田沃土层 + 嫩绿草皮边缘 + 摇曳小草芽
        drawSoilAndGrassLayer(
            width = w,
            height = h,
            soilY = soilY,
            grassTop = grassTop,
            grassEdge = grassEdge,
            soilTop = soilTop,
            soilDeep = soilDeep,
            sway01 = swayCycle,
            uiScale = uiScale,
            alpha = backdropAlpha,
        )
    }
}

/**
 * 右上角太阳/月亮透明点击热区：叠放在 `ProfileStem` 上层，精确对齐到太阳中心，
 * 不阻挡下方藤蔓、头像与信息胶囊的任何点击。
 */
@Composable
fun ProfileSunToggleHotspot(
    isNight: Boolean,
    onToggle: () -> Unit,
    uiScale: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val (sx, sy) = FieldBackdropLogic.sunCenter(wPx, hPx)
        val hitSizeDp = (68f * uiScale).dp
        val halfHitPx = with(density) { (hitSizeDp / 2).toPx() }
        val offsetX = with(density) { (sx - halfHitPx).toDp() }
        val offsetY = with(density) { (sy - halfHitPx).toDp() }

        Box(
            modifier = Modifier
                .offset(x = offsetX, y = offsetY)
                .size(hitSizeDp)
                .clip(CircleShape)
                .semantics {
                    contentDescription = if (isNight) "切换为白天模式" else "切换为夜间模式"
                }
                .clickable(
                    role = Role.Button,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) { onToggle() },
        )
    }
}

/**
 * 绘制开场阶段 2 的「四散小角度扇形光芒 + 旋转」。
 */
private fun DrawScope.drawSunFanRays(
    center: Offset,
    innerRadius: Float,
    outerRadius: Float,
    rotationDeg: Float,
    rayColor: Color,
    alpha: Float,
) {
    val rayCount = 10
    val stepDeg = 360f / rayCount
    val halfFanDeg = 6.5f // 每束光芒为 13° 小角度扇形
    val brush = Brush.radialGradient(
        colors = listOf(
            rayColor.copy(alpha = 0.82f * alpha),
            rayColor.copy(alpha = 0.42f * alpha),
            Color.Transparent,
        ),
        center = center,
        radius = outerRadius,
    )

    rotate(degrees = rotationDeg, pivot = center) {
        for (i in 0 until rayCount) {
            val midAngle = i * stepDeg
            val a1 = (midAngle - halfFanDeg) * (PI / 180.0)
            val a2 = (midAngle + halfFanDeg) * (PI / 180.0)
            val path = Path().apply {
                moveTo(
                    center.x + (innerRadius * kotlin.math.cos(a1)).toFloat(),
                    center.y + (innerRadius * kotlin.math.sin(a1)).toFloat(),
                )
                lineTo(
                    center.x + (outerRadius * kotlin.math.cos(a1)).toFloat(),
                    center.y + (outerRadius * kotlin.math.sin(a1)).toFloat(),
                )
                lineTo(
                    center.x + (outerRadius * kotlin.math.cos(a2)).toFloat(),
                    center.y + (outerRadius * kotlin.math.sin(a2)).toFloat(),
                )
                lineTo(
                    center.x + (innerRadius * kotlin.math.cos(a2)).toFloat(),
                    center.y + (innerRadius * kotlin.math.sin(a2)).toFloat(),
                )
                close()
            }
            drawPath(path = path, brush = brush)
        }
    }
}

private fun DrawScope.drawNightStars(
    width: Float,
    skyHeight: Float,
    alpha: Float,
    twinkle01: Float,
    uiScale: Float,
) {
    val unit = uiScale * density
    val stars = listOf(
        Triple(0.12f, 0.12f, 2.2f),
        Triple(0.26f, 0.08f, 1.6f),
        Triple(0.38f, 0.20f, 2.0f),
        Triple(0.54f, 0.11f, 1.8f),
        Triple(0.66f, 0.22f, 2.3f),
        Triple(0.18f, 0.30f, 1.5f),
        Triple(0.45f, 0.34f, 1.8f),
        Triple(0.73f, 0.08f, 1.5f),
        Triple(0.08f, 0.44f, 1.7f),
        Triple(0.60f, 0.40f, 1.5f),
    )
    stars.forEachIndexed { idx, (fx, fy, rDp) ->
        val phase = sin((twinkle01 * PI + idx * 0.9)).toFloat()
        val starAlpha = (0.45f + 0.45f * kotlin.math.abs(phase)) * alpha
        drawCircle(
            color = Color(0xFFFFF8D6).copy(alpha = starAlpha),
            radius = rDp * unit,
            center = Offset(width * fx, skyHeight * fy),
        )
    }
}

private data class CloudSpec(
    val baseX: Float,
    val yFraction: Float,
    val scale: Float,
    val speed: Float,
)

private fun DrawScope.drawCartoonCloud(
    center: Offset,
    scale: Float,
    fill: Color,
    shadow: Color,
) {
    val baseW = 54f * scale
    val baseH = 20f * scale
    drawOval(
        color = shadow,
        topLeft = Offset(center.x - baseW * 0.56f, center.y - baseH * 0.15f),
        size = Size(baseW * 1.12f, baseH * 0.92f),
    )
    drawOval(
        color = fill,
        topLeft = Offset(center.x - baseW * 0.54f, center.y - baseH * 0.35f),
        size = Size(baseW * 1.08f, baseH * 0.90f),
    )
    drawCircle(
        color = fill,
        radius = 16f * scale,
        center = Offset(center.x - 12f * scale, center.y - 4f * scale),
    )
    drawCircle(
        color = fill,
        radius = 20f * scale,
        center = Offset(center.x + 4f * scale, center.y - 9f * scale),
    )
    drawCircle(
        color = fill,
        radius = 13f * scale,
        center = Offset(center.x + 20f * scale, center.y - 2f * scale),
    )
}

private fun DrawScope.drawRainParticles(
    width: Float,
    skyBottomY: Float,
    densityFactor: Float,
    cycle01: Float,
    uiScale: Float,
    alpha: Float,
) {
    val count = (26 * densityFactor).roundToInt().coerceIn(10, 48)
    val dropColor = Color(0xFF6B8FAD).copy(alpha = 0.34f * alpha)
    val strokeW = 1.6f * uiScale * density
    for (i in 0 until count) {
        val seedX = ((i * 137 + 29) % 100) / 100f
        val seedY = ((i * 73 + 11) % 100) / 100f
        val speed = 1f + (i % 3) * 0.35f
        val yFrac = (seedY + cycle01 * speed) % 1f
        val startX = seedX * width
        val startY = yFrac * skyBottomY
        val len = (14f + (i % 4) * 5f) * uiScale * density
        drawLine(
            color = dropColor,
            start = Offset(startX, startY),
            end = Offset(startX - len * 0.22f, startY + len),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnowParticles(
    width: Float,
    skyBottomY: Float,
    cycle01: Float,
    uiScale: Float,
    alpha: Float,
) {
    val count = 24
    val flakeColor = Color.White.copy(alpha = 0.85f * alpha)
    for (i in 0 until count) {
        val seedX = ((i * 151 + 19) % 100) / 100f
        val seedY = ((i * 89 + 7) % 100) / 100f
        val yFrac = (seedY + cycle01 * (0.6f + (i % 3) * 0.2f)) % 1f
        val drift = sin(yFrac * 2f * PI + i).toFloat() * 14f * uiScale * density
        val r = (2.2f + (i % 3) * 1.1f) * uiScale * density
        drawCircle(
            color = flakeColor,
            radius = r,
            center = Offset(seedX * width + drift, yFrac * skyBottomY),
        )
    }
}

private fun DrawScope.drawSoilAndGrassLayer(
    width: Float,
    height: Float,
    soilY: Float,
    grassTop: Color,
    grassEdge: Color,
    soilTop: Color,
    soilDeep: Color,
    sway01: Float,
    uiScale: Float,
    alpha: Float,
) {
    val unit = uiScale * density

    // 1) 沃土底层
    val soilPath = Path().apply {
        moveTo(0f, height)
        lineTo(0f, soilY + 8f * unit)
        cubicTo(
            width * 0.25f, soilY - 6f * unit,
            width * 0.72f, soilY + 12f * unit,
            width, soilY - 2f * unit,
        )
        lineTo(width, height)
        close()
    }
    drawPath(
        path = soilPath,
        brush = Brush.verticalGradient(
            colors = listOf(soilTop.copy(alpha = alpha), soilDeep.copy(alpha = alpha)),
            startY = soilY,
            endY = height,
        ),
    )

    // 2) 土粒与圆润小卵石点缀
    val pebbleLight = Color(0xFFA87D5C).copy(alpha = 0.35f * alpha)
    val pebbleDark = Color(0xFF472F1E).copy(alpha = 0.30f * alpha)
    val pebbles = listOf(
        Triple(0.12f, 0.34f, 6.5f),
        Triple(0.24f, 0.62f, 4.5f),
        Triple(0.38f, 0.45f, 5.5f),
        Triple(0.64f, 0.52f, 6.0f),
        Triple(0.79f, 0.36f, 4.8f),
        Triple(0.90f, 0.60f, 7.0f),
    )
    val soilH = (height - soilY).coerceAtLeast(20f)
    for ((idx, p) in pebbles.withIndex()) {
        val px = width * p.first
        val py = soilY + soilH * p.second
        val pr = p.third * unit
        drawOval(
            color = if (idx % 2 == 0) pebbleLight else pebbleDark,
            topLeft = Offset(px - pr, py - pr * 0.65f),
            size = Size(pr * 2f, pr * 1.3f),
        )
    }

    // 3) 嫩绿草皮覆边
    val grassBandH = 14f * unit
    val grassPath = Path().apply {
        moveTo(0f, soilY + grassBandH)
        lineTo(0f, soilY)
        cubicTo(
            width * 0.25f, soilY - 12f * unit,
            width * 0.72f, soilY + 6f * unit,
            width, soilY - 8f * unit,
        )
        lineTo(width, soilY + grassBandH - 6f * unit)
        cubicTo(
            width * 0.72f, soilY + grassBandH + 8f * unit,
            width * 0.25f, soilY + grassBandH - 10f * unit,
            0f, soilY + grassBandH,
        )
        close()
    }
    drawPath(
        path = grassPath,
        brush = Brush.verticalGradient(
            colors = listOf(grassTop.copy(alpha = alpha), grassEdge.copy(alpha = alpha)),
            startY = soilY - 14f * unit,
            endY = soilY + grassBandH + 10f * unit,
        ),
    )

    // 4) 随微风轻摇的小草芽
    val swayOffset = (sway01 - 0.5f) * 6f * unit
    val bladeColor = grassTop.copy(alpha = alpha)
    val bladeStroke = 2.6f * unit
    val clusters = listOf(0.09f to -2f, 0.20f to -5f, 0.77f to -1f, 0.91f to -4f)
    for ((fx, yAdj) in clusters) {
        val bx = width * fx
        val by = soilY + yAdj * unit
        for (dir in intArrayOf(-1, 0, 1)) {
            val tipX = bx + dir * 6f * unit + swayOffset * (1f + dir * 0.2f)
            val tipY = by - (if (dir == 0) 15f else 11f) * unit
            val blade = Path().apply {
                moveTo(bx, by + 2f * unit)
                quadraticTo(
                    bx + dir * 2f * unit,
                    by - 6f * unit,
                    tipX,
                    tipY,
                )
            }
            drawPath(
                path = blade,
                color = bladeColor,
                style = Stroke(width = bladeStroke, cap = StrokeCap.Round),
            )
        }
    }
}
