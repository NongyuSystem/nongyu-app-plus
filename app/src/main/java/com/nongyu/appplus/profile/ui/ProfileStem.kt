package com.nongyu.appplus.profile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.profile.data.DemoProfileHolder
import com.nongyu.appplus.profile.logic.StemGrowth
import com.nongyu.appplus.profile.model.ProfileSnapshot
import kotlin.math.roundToInt

/** 茎的线宽（dp）。维护者「线条加粗」：8dp。 */
private const val STEM_WIDTH_DP = 8f

/** 果实半径（dp）。与 [StemGrowth.FRUIT_RADIUS_DP] 一致。 */
private const val FRUIT_RADIUS_DP_UI = StemGrowth.FRUIT_RADIUS_DP

/** 胶囊/文字与果实之间的水平间隙（dp）。 */
private const val TEXT_GAP_DP = 14f

/** 左侧安全边距（dp），防止超长专业名贴死屏幕左边缘。 */
private const val LEFT_SAFE_MARGIN_DP = 20f

/**
 * 第 1~4 步：开页「茎」+ 4 颗绑定用户信息的果实（视觉打磨版）。
 *
 * 视觉（维护者 2026-11-27~30 修订）：
 * - 茎：真圆弧，起点=底部星云球心，最右点距右边缘 10px，终点贴左、距顶 1/5；
 *   底端品牌绿 → 向上过渡到嫩黄绿的柔和渐变 + 极淡柔光底层，带植物呼吸感；
 * - 4 颗暖黄果实沿茎按 y 等差排列、向圆心内偏 14dp，带暖光径向渐变 + 高光 + 柔和阴影，
 *   茎长过位置时带轻微弹性（EaseOutBack）弹出；
 * - **信息层级**：
 *   - 第 1 颗（姓名）：大字主标题（28sp Bold），醒目聚焦；
 *   - 第 2~4 颗（班级 / 学号 / 专业）：轻质白底细描边胶囊，上方小号淡色标签 + 主体文字，
 *     随对应果实同步浮现并带轻微向右滑入。
 */
@Composable
fun ProfileStem(
    modifier: Modifier = Modifier,
    /** 星云球直径（已乘 uiScale），用于定位起点。 */
    orbSize: Dp,
    uiScale: Float = 1f,
    /** 真实画像快照（来自 ProfileStore / `/identity/me`）；为空时才回落 debug demo。 */
    profile: ProfileSnapshot? = null,
    durationMillis: Int = 1400,
) {
    val colors = NongyuTheme.colors
    val progress = remember { Animatable(0f) }
    val textMeasurer = rememberTextMeasurer()
    // 优先使用真实画像快照；仅当真实快照完全为空且 debug demo 开启时回落 demo。
    val effectiveProfile: ProfileSnapshot? = remember(profile) {
        com.nongyu.appplus.profile.logic.ProfileFields.demoFallback(
            real = profile,
            demo = DemoProfileHolder.demo,
            enabled = DemoProfileHolder.enabled,
        )
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
        )
    }

    val nameStyle = TextStyle(
        fontSize = (28f * uiScale).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (1.5f * uiScale).sp,
        color = colors.surface.colorText,
    )
    val labelStyle = TextStyle(
        fontSize = (11f * uiScale).sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (0.8f * uiScale).sp,
        color = colors.brand.colorBrand.copy(alpha = 0.78f),
    )
    val valueStyle = TextStyle(
        fontSize = (18f * uiScale).sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.surface.colorText,
    )
    val longValueStyle = TextStyle(
        fontSize = (16f * uiScale).sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.surface.colorText,
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // 起点 = 星云球中心（与 OrbHost 同一公式）
        val orbPx = orbSize.toPx()
        val startX = w / 2f
        val startY = h - orbPx * 0.22f - orbPx / 2f

        // 终点：贴左屏幕边缘、距顶部 1/5
        val endX = StemGrowth.END_LEFT_INSET_PX
        val endY = h * StemGrowth.END_TOP_FRACTION

        val rightY = StemGrowth.solveRightPointY(startX, startY, endX, endY, w)
        val circle = StemGrowth.circle3(startX, startY, w - StemGrowth.RIGHT_GAP_PX, rightY, endX, endY)
            ?: return@Canvas
        val (cx, cy, r) = circle

        val startDeg = StemGrowth.angleOf(cx, cy, startX, startY)
        val rightDeg = StemGrowth.angleOf(cx, cy, w - StemGrowth.RIGHT_GAP_PX, rightY)
        val endDeg = StemGrowth.angleOf(cx, cy, endX, endY)
        val sweepCcw = StemGrowth.sweepBetween(startDeg, endDeg, -1)
        val sweepCw = StemGrowth.sweepBetween(startDeg, endDeg, +1)
        // 必须选经过最右点的那条弧（起点 → 最右点 → 终点），不能盲目取短弧
        val ccwToRight = StemGrowth.sweepBetween(startDeg, rightDeg, -1)
        val ccw = ccwToRight <= sweepCcw
        val total = if (ccw) sweepCcw else sweepCw

        val growth = StemGrowth.clampProgress(progress.value)
        if (growth <= 0f) return@Canvas
        val sweepNow = total * growth

        val arcTopLeft = Offset(cx - r, cy - r)
        val arcSize = Size(r * 2f, r * 2f)
        val stemWidthPx = STEM_WIDTH_DP.dp.toPx()
        val sweepSigned = if (ccw) -sweepNow else sweepNow

        // 茎底层极淡柔光（增加空间层次，不抢主体）
        drawArc(
            color = colors.brand.colorBrandFresh.copy(alpha = 0.16f),
            startAngle = startDeg,
            sweepAngle = sweepSigned,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stemWidthPx * 2.1f, cap = StrokeCap.Round),
        )

        // 茎主体：底部从星云球品牌绿过渡到中上段嫩黄绿，柔和自然
        val stemBrush = Brush.linearGradient(
            colors = listOf(
                colors.brand.colorBrand.copy(alpha = 0.85f),
                colors.brand.colorBrandFresh,
                Color(0xFFAAD86B),
            ),
            start = Offset(startX, startY),
            end = Offset(0f, endY),
        )
        drawArc(
            brush = stemBrush,
            startAngle = startDeg,
            sweepAngle = sweepSigned,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stemWidthPx, cap = StrokeCap.Round),
        )

        // 果实 + 绑定信息卡片/标题
        val fruitRadiusPx = FRUIT_RADIUS_DP_UI.dp.toPx() * uiScale
        val insetPx = StemGrowth.FRUIT_INWARD_INSET_DP.dp.toPx()
        val gapPx = TEXT_GAP_DP.dp.toPx() * uiScale
        val leftSafePx = LEFT_SAFE_MARGIN_DP.dp.toPx()
        val pillPadH = 14.dp.toPx() * uiScale
        val pillPadV = 8.dp.toPx() * uiScale
        val pillRadius = 16.dp.toPx() * uiScale
        val labelGap = 2.dp.toPx() * uiScale
        val slideOffsetPx = 12.dp.toPx() * uiScale
        val topY = endY
        val bottomY = startY

        for (i in 0 until StemGrowth.FRUIT_COUNT) {
            val fy = StemGrowth.fruitY(topY, bottomY, i)
            val fx = StemGrowth.xOnCircleAt(cx, cy, r, fy, preferRight = true, screenWidth = w)
                ?: continue
            val fAngle = StemGrowth.angleOf(cx, cy, fx, fy)
            val fProgress = StemGrowth.progressOfAngle(startDeg, total, ccw, fAngle)
            val linearScale = StemGrowth.fruitScaleAt(growth, fProgress)
            if (linearScale <= 0f) continue

            val popScale = StemGrowth.fruitPopScale(linearScale)

            // 沿半径朝圆心内偏，避开右边缘裁切
            val toCenterX = cx - fx
            val toCenterY = cy - fy
            val len = kotlin.math.hypot(toCenterX, toCenterY).takeIf { it > 0f }
            val fruitX = fx + (if (len != null) toCenterX / len * insetPx else 0f)
            val fruitY = fy + (if (len != null) toCenterY / len * insetPx else 0f)
            val currentR = (fruitRadiusPx * popScale).coerceAtLeast(1f)

            // 1) 果实柔和底影
            drawCircle(
                color = Color(0x227A5A1A),
                radius = currentR * 1.16f,
                center = Offset(fruitX, fruitY + currentR * 0.18f),
                alpha = linearScale,
            )

            // 2) 果实本体：暖光径向渐变（左上受光、右下暖琥珀），告别纯平黄圆
            val highlightCenter = Offset(fruitX - currentR * 0.30f, fruitY - currentR * 0.30f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF3C4),
                        colors.aiOrb.colorNebulaYellow,
                        Color(0xFFD69F3E),
                    ),
                    center = highlightCenter,
                    radius = currentR * 1.55f,
                ),
                radius = currentR,
                center = Offset(fruitX, fruitY),
            )

            // 3) 果实左上角小高光点（温润立体感）
            drawCircle(
                color = Color.White.copy(alpha = 0.52f * linearScale),
                radius = currentR * 0.24f,
                center = Offset(fruitX - currentR * 0.32f, fruitY - currentR * 0.32f),
            )

            // 4) 绑定信息：姓名做大标题，班级/学号/专业做轻质胶囊卡片
            if (i < StemGrowth.FRUIT_FIELDS.size) {
                val field = StemGrowth.FRUIT_FIELDS[i]
                val text = StemGrowth.valueOf(field, effectiveProfile)
                val label = StemGrowth.labelOf(field)
                val anchorRight = fruitX - fruitRadiusPx - gapPx
                val maxAvailableW = (anchorRight - leftSafePx).coerceAtLeast(80f)
                // 随线性进度轻微向右到位（从偏左 12dp 滑向果实侧）
                val slideX = -(1f - linearScale) * slideOffsetPx

                if (label == null) {
                    // 姓名：无胶囊，大字粗体直接做整页视觉重心，下方配一条极短的嫩绿装饰细线
                    val nameLayout = textMeasurer.measure(
                        text = text,
                        style = nameStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxAvailableW.roundToInt()),
                    )
                    val textX = (anchorRight - nameLayout.size.width + slideX).coerceAtLeast(leftSafePx)
                    val textY = fruitY - nameLayout.size.height / 2f
                    drawText(
                        textLayoutResult = nameLayout,
                        topLeft = Offset(textX, textY),
                        alpha = linearScale,
                    )
                    // 姓名下方轻盈的短装饰条
                    val accentW = (nameLayout.size.width * 0.42f).coerceIn(24.dp.toPx(), 48.dp.toPx())
                    val accentH = 3.dp.toPx() * uiScale
                    drawRoundRect(
                        color = colors.brand.colorBrandFresh.copy(alpha = 0.65f * linearScale),
                        topLeft = Offset(
                            x = textX + nameLayout.size.width - accentW,
                            y = textY + nameLayout.size.height + 4.dp.toPx() * uiScale,
                        ),
                        size = Size(accentW, accentH),
                        cornerRadius = CornerRadius(accentH / 2f, accentH / 2f),
                    )
                } else {
                    // 班级 / 学号 / 专业：轻白底 + 细淡绿描边胶囊，上方小标签 + 下方主值
                    val innerMaxW = (maxAvailableW - pillPadH * 2f).coerceAtLeast(60f).roundToInt()
                    val labelLayout = textMeasurer.measure(
                        text = label,
                        style = labelStyle,
                        maxLines = 1,
                    )
                    var valLayout = textMeasurer.measure(
                        text = text,
                        style = valueStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = innerMaxW),
                    )
                    // 超长字段（如 10 字专业名）若溢出则自动降一档字号，确保完整展示不截断
                    if (valLayout.hasVisualOverflow) {
                        valLayout = textMeasurer.measure(
                            text = text,
                            style = longValueStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            constraints = Constraints(maxWidth = innerMaxW),
                        )
                    }

                    val contentW = maxOf(labelLayout.size.width, valLayout.size.width).toFloat()
                    val contentH = labelLayout.size.height + labelGap + valLayout.size.height
                    val pillW = contentW + pillPadH * 2f
                    val pillH = contentH + pillPadV * 2f
                    val pillLeft = (anchorRight - pillW + slideX).coerceAtLeast(leftSafePx)
                    val pillTop = fruitY - pillH / 2f

                    // 胶囊极淡阴影
                    drawRoundRect(
                        color = colors.brand.colorBrand.copy(alpha = 0.06f * linearScale),
                        topLeft = Offset(pillLeft, pillTop + 2.dp.toPx()),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(pillRadius, pillRadius),
                    )
                    // 胶囊白底
                    drawRoundRect(
                        color = colors.surface.colorCard.copy(alpha = 0.94f * linearScale),
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(pillRadius, pillRadius),
                    )
                    // 胶囊细描边
                    drawRoundRect(
                        color = colors.surface.colorOutline.copy(alpha = 0.85f * linearScale),
                        topLeft = Offset(pillLeft, pillTop),
                        size = Size(pillW, pillH),
                        cornerRadius = CornerRadius(pillRadius, pillRadius),
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // 标签与主值右对齐（贴近右侧果实，视觉连贯）
                    val contentRight = pillLeft + pillW - pillPadH
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(
                            x = contentRight - labelLayout.size.width,
                            y = pillTop + pillPadV,
                        ),
                        alpha = linearScale,
                    )
                    drawText(
                        textLayoutResult = valLayout,
                        topLeft = Offset(
                            x = contentRight - valLayout.size.width,
                            y = pillTop + pillPadV + labelLayout.size.height + labelGap,
                        ),
                        alpha = linearScale,
                    )
                }
            }
        }
    }
}
