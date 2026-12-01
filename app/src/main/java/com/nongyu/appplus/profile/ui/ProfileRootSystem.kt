package com.nongyu.appplus.profile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.profile.logic.ProfileRootLogic
import com.nongyu.appplus.profile.logic.RootFruitId
import com.nongyu.appplus.profile.logic.RootFruitLayout

/**
 * 个人主页上滑地下根系与三颗土豆果实（第 10 步）。
 *
 * 随 [revealProgress]（`0f..1f`）抬升地下土壤区域、沿着贝塞尔曲线生长三条根系，
 * 并在根系末端长出三颗可点击的暖棕土豆果实（刷新画像 / 校内信息 / 关于农屿）。
 */
@Composable
fun ProfileRootSystem(
    revealProgress: Float,
    isNight: Boolean,
    uiScale: Float,
    onFruitClick: (RootFruitId) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (revealProgress <= 0.02f) return
    val density = LocalDensity.current.density
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(revealProgress, density) {
                detectTapGestures { offset ->
                    val hit = ProfileRootLogic.hitTestFruit(
                        tapX = offset.x,
                        tapY = offset.y,
                        width = size.width.toFloat(),
                        height = size.height.toFloat(),
                        revealProgress = revealProgress,
                        density = density,
                    )
                    if (hit != null) {
                        onFruitClick(hit)
                    }
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val p = revealProgress.coerceIn(0f, 1f)
        val soilTop = ProfileRootLogic.soilTopY(h, p, density)

        // 1. 地下土壤拓展层（盖住底部上滑露出的区域，带轻微层次感）
        val soilTopColor = if (isNight) Color(0xFF281C13) else Color(0xFF5D3E25)
        val soilBottomColor = if (isNight) Color(0xFF170F0A) else Color(0xFF3A2515)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(soilTopColor, soilBottomColor),
                startY = soilTop,
                endY = h,
            ),
            topLeft = Offset(0f, soilTop),
            size = Size(w, h - soilTop),
            alpha = (p * 1.4f).coerceIn(0f, 0.96f),
        )

        // 地表草皮过渡边
        val grassColor = if (isNight) Color(0xFF264935) else Color(0xFF5EAA58)
        drawRect(
            color = grassColor.copy(alpha = 0.85f * p),
            topLeft = Offset(0f, soilTop - 6f * density),
            size = Size(w, 12f * density),
        )

        // 2. 三条主根系（从中央根茎向下分叉延伸）
        val fruits = ProfileRootLogic.layoutFruits(w, h, p, density)
        val rootColor = if (isNight) Color(0xFF9C7A54) else Color(0xFFB68C5A)
        fruits.forEach { fruit ->
            drawGrowingRootBranch(
                fruit = fruit,
                revealProgress = p,
                rootColor = rootColor,
                density = density,
            )
        }

        // 3. 三颗土豆果实 + 标签胶囊
        fruits.forEach { fruit ->
            val localP = ((p - fruit.appearThreshold) / (1f - fruit.appearThreshold)).coerceIn(0f, 1f)
            if (localP > 0.02f) {
                drawPotatoFruit(
                    fruit = fruit,
                    appear = localP,
                    isNight = isNight,
                    uiScale = uiScale,
                    density = density,
                    textMeasurer = textMeasurer,
                )
            }
        }
    }
}

private fun DrawScope.drawGrowingRootBranch(
    fruit: RootFruitLayout,
    revealProgress: Float,
    rootColor: Color,
    density: Float,
) {
    val fullPath = Path().apply {
        moveTo(fruit.branchStartX, fruit.branchStartY)
        val midY = (fruit.branchStartY + fruit.centerY) * 0.52f
        cubicTo(
            fruit.branchStartX,
            midY,
            fruit.centerX,
            midY,
            fruit.centerX,
            fruit.centerY,
        )
    }
    val measure = PathMeasure().apply { setPath(fullPath, false) }
    val segment = Path()
    val segLen = measure.length * revealProgress.coerceIn(0f, 1f)
    if (segLen > 1f) {
        measure.getSegment(0f, segLen, segment, true)
        drawPath(
            path = segment,
            color = rootColor.copy(alpha = 0.92f),
            style = Stroke(width = 4.5f * density, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawPotatoFruit(
    fruit: RootFruitLayout,
    appear: Float,
    isNight: Boolean,
    uiScale: Float,
    density: Float,
    textMeasurer: TextMeasurer,
) {
    val r = fruit.radiusPx * appear
    val center = Offset(fruit.centerX, fruit.centerY)

    // 柔和阴影
    drawOval(
        color = Color.Black.copy(alpha = 0.24f * appear),
        topLeft = Offset(center.x - r * 1.15f, center.y - r * 0.72f + 4f * density),
        size = Size(r * 2.3f, r * 1.65f),
    )

    // 土豆主体（微扁椭圆 + 暖土黄径向渐变）
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE7BD74), Color(0xFFC69148), Color(0xFF9C6B2E)),
            center = Offset(center.x - r * 0.25f, center.y - r * 0.25f),
            radius = r * 1.4f,
        ),
        topLeft = Offset(center.x - r * 1.15f, center.y - r * 0.82f),
        size = Size(r * 2.3f, r * 1.64f),
        alpha = appear,
    )

    // 芽点点缀
    drawCircle(
        color = Color(0xFF7B4F1E).copy(alpha = 0.55f * appear),
        radius = 2.2f * density * appear,
        center = Offset(center.x - r * 0.4f, center.y + r * 0.1f),
    )
    drawCircle(
        color = Color(0xFF7B4F1E).copy(alpha = 0.55f * appear),
        radius = 1.8f * density * appear,
        center = Offset(center.x + r * 0.35f, center.y - r * 0.18f),
    )

    // 标签胶囊（位于果实下方）
    if (appear > 0.45f) {
        val labelAlpha = ((appear - 0.45f) / 0.55f).coerceIn(0f, 1f)
        val layout = textMeasurer.measure(
            text = fruit.id.label,
            style = TextStyle(
                color = if (isNight) Color(0xFFF3F6F4) else Color(0xFF2B2014),
                fontSize = (11.5f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        val padH = 10f * density
        val padV = 4f * density
        val pillW = layout.size.width + padH * 2
        val pillH = layout.size.height + padV * 2
        val pillLeft = center.x - pillW / 2f
        val pillTop = center.y + r * 0.95f + 6f * density
        val pillBg = if (isNight) Color(0xCC22334D) else Color(0xEBFFF8EE)

        drawRoundRect(
            color = pillBg.copy(alpha = pillBg.alpha * labelAlpha),
            topLeft = Offset(pillLeft, pillTop),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(pillLeft + padH, pillTop + padV),
            alpha = labelAlpha,
        )
    }
}
