package com.nongyu.appplus.profile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.profile.data.AvatarImageLoader
import com.nongyu.appplus.profile.data.DemoProfileHolder
import com.nongyu.appplus.profile.logic.StemGrowth
import com.nongyu.appplus.profile.model.ProfileSnapshot
import kotlin.math.roundToInt

/** 茎的线宽（dp）。维护者「线条加粗」：8dp。 */
private const val STEM_WIDTH_DP = 8f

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
    /** 点击某颗果实或其左侧文字胶囊时回调对应字段。 */
    onFieldClick: ((com.nongyu.appplus.profile.model.ProfileFieldItem) -> Unit)? = null,
    /** 点击个人信息果实/胶囊之外空白处时回调（用于收起底部详情栏）。 */
    onOutsideClick: (() -> Unit)? = null,
    /** 可选外部生长进度覆盖（用于与太阳开场动画第 3 阶段同步）；为 null 时内部自驱动。 */
    growthOverride: Float? = null,
    /** 夜间模式下将无胶囊的主标题适配为月光白。 */
    isNight: Boolean = false,
    durationMillis: Int = 1400,
) {
    val context = LocalContext.current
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
    var avatarImageBitmap by remember(effectiveProfile?.avatarUrl) {
        mutableStateOf<ImageBitmap?>(null)
    }
    LaunchedEffect(effectiveProfile?.avatarUrl) {
        val bmp = AvatarImageLoader.load(context, effectiveProfile?.avatarUrl)
        avatarImageBitmap = bmp?.asImageBitmap()
    }
    val hitBoxes = remember { mutableStateListOf<StemGrowth.FruitHitBox>() }

    LaunchedEffect(growthOverride == null) {
        if (growthOverride == null) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            )
        }
    }

    val nicknameTitleStyle = TextStyle(
        fontSize = (24f * uiScale).sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (0.8f * uiScale).sp,
        color = if (isNight) Color(0xFFF3F6F4) else colors.surface.colorText,
    )
    val realNameSubStyle = TextStyle(
        fontSize = (14f * uiScale).sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (1.2f * uiScale).sp,
        color = if (isNight) Color(0xFFA3E3C2) else colors.brand.colorBrand.copy(alpha = 0.86f),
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

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (onFieldClick != null) {
                    Modifier.pointerInput(effectiveProfile, onFieldClick) {
                        detectTapGestures { tapOffset ->
                            val hit = StemGrowth.hitTestFruitOrPill(
                                tapX = tapOffset.x,
                                tapY = tapOffset.y,
                                hitBoxes = hitBoxes,
                            )
                            if (hit != null) {
                                val item = com.nongyu.appplus.profile.logic.ProfileFields.toFieldItem(
                                    fruitField = hit,
                                    profile = effectiveProfile,
                                )
                                onFieldClick(item)
                            } else {
                                onOutsideClick?.invoke()
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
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

        val growth = StemGrowth.clampProgress(growthOverride ?: progress.value)
        if (growth <= 0f) return@Canvas
        val sweepNow = total * growth

        val arcTopLeft = Offset(cx - r, cy - r)
        val arcSize = Size(r * 2f, r * 2f)
        val stemWidthPx = STEM_WIDTH_DP.dp.toPx()
        val sweepSigned = if (ccw) -sweepNow else sweepNow
        val soilY = com.nongyu.appplus.profile.logic.FieldBackdropLogic.soilHorizonY(h, orbPx)

        // 只在土壤地平线以上绘制绿茎，避免地底露出绿截头破坏 S 形根茎衔接
        clipRect(left = 0f, top = 0f, right = w, bottom = soilY) {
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
        }

        // 果实 + 绑定信息卡片/标题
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
        val currentHitBoxes = ArrayList<StemGrowth.FruitHitBox>(StemGrowth.FRUIT_COUNT)

        for (i in 0 until StemGrowth.FRUIT_COUNT) {
            val isAvatarFruit = (i == 0)
            val thisFruitRadiusPx = StemGrowth.fruitRadiusDpFor(i).dp.toPx() * uiScale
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
            val currentR = (thisFruitRadiusPx * popScale).coerceAtLeast(1f)
            val fruitCenter = Offset(fruitX, fruitY)

            if (isAvatarFruit) {
                // 第 1 颗果实：优先渲染后端从 MinIO 传过来的真实头像图片（带纯白相框边 + 柔和阴影）
                val presetIndex = StemGrowth.presetAvatarIndexOf(effectiveProfile)
                drawPresetCartoonAvatarFruit(
                    center = fruitCenter,
                    radius = currentR,
                    avatarBitmap = avatarImageBitmap,
                    presetIndex = presetIndex,
                    alpha = linearScale,
                )
            } else {
                // 第 2~4 颗果实：琥珀金立体副果
                drawCircle(
                    color = Color(0x227A5A1A),
                    radius = currentR * 1.16f,
                    center = Offset(fruitX, fruitY + currentR * 0.18f),
                    alpha = linearScale,
                )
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
                    center = fruitCenter,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.52f * linearScale),
                    radius = currentR * 0.24f,
                    center = Offset(fruitX - currentR * 0.32f, fruitY - currentR * 0.32f),
                )
            }

            // 4) 绑定信息：第 1 颗为双行身份（一行昵称大字 + 二行真实姓名小字），第 2~4 颗为轻质胶囊卡片
            if (i < StemGrowth.FRUIT_FIELDS.size) {
                val field = StemGrowth.FRUIT_FIELDS[i]
                val text = StemGrowth.valueOf(field, effectiveProfile)
                val label = StemGrowth.labelOf(field)
                val anchorRight = fruitX - thisFruitRadiusPx - gapPx
                val maxAvailableW = (anchorRight - leftSafePx).coerceAtLeast(80f)
                // 随线性进度轻微向右到位（从偏左 12dp 滑向果实侧）
                val slideX = -(1f - linearScale) * slideOffsetPx

                if (label == null) {
                    // 双栏/双行排版：第一行显示用户 nickname（大），第二行显示真实姓名（小）
                    val nickname = StemGrowth.nicknameOf(effectiveProfile)
                    val nickLayout = textMeasurer.measure(
                        text = nickname,
                        style = nicknameTitleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxAvailableW.roundToInt()),
                    )
                    val nameLayout = textMeasurer.measure(
                        text = text,
                        style = realNameSubStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = maxAvailableW.roundToInt()),
                    )

                    val rowGap = 4.dp.toPx() * uiScale
                    val subTagPadH = 8.dp.toPx() * uiScale
                    val subTagPadV = 2.5.dp.toPx() * uiScale
                    val dotRadius = 2.8.dp.toPx() * uiScale
                    val dotGap = 5.dp.toPx() * uiScale
                    val subTagW = subTagPadH * 2f + dotRadius * 2f + dotGap + nameLayout.size.width
                    val subTagH = nameLayout.size.height + subTagPadV * 2f
                    val totalBlockH = nickLayout.size.height + rowGap + subTagH
                    val blockTop = fruitY - totalBlockH / 2f

                    // 第一行：大号粗体用户昵称（右对齐贴近青玉头像主果）
                    val nickX = (anchorRight - nickLayout.size.width + slideX).coerceAtLeast(leftSafePx)
                    drawText(
                        textLayoutResult = nickLayout,
                        topLeft = Offset(nickX, blockTop),
                        alpha = linearScale,
                    )

                    // 第二行：柔和薄荷淡底小标签（前置嫩绿圆点 + 小号真实姓名），层次分明且精致
                    val subTagLeft = (anchorRight - subTagW + slideX).coerceAtLeast(leftSafePx)
                    val subTagTop = blockTop + nickLayout.size.height + rowGap
                    drawRoundRect(
                        color = colors.brand.colorBrandMuted.copy(alpha = 0.72f * linearScale),
                        topLeft = Offset(subTagLeft, subTagTop),
                        size = Size(subTagW, subTagH),
                        cornerRadius = CornerRadius(subTagH / 2f, subTagH / 2f),
                    )
                    drawCircle(
                        color = colors.brand.colorBrandFresh.copy(alpha = 0.95f * linearScale),
                        radius = dotRadius,
                        center = Offset(
                            x = subTagLeft + subTagPadH + dotRadius,
                            y = subTagTop + subTagH / 2f,
                        ),
                    )
                    drawText(
                        textLayoutResult = nameLayout,
                        topLeft = Offset(
                            x = subTagLeft + subTagPadH + dotRadius * 2f + dotGap,
                            y = subTagTop + subTagPadV,
                        ),
                        alpha = linearScale,
                    )
                    currentHitBoxes.add(
                        StemGrowth.FruitHitBox(
                            field = field,
                            fruitCenterX = fruitX,
                            fruitCenterY = fruitY,
                            fruitRadiusPx = currentR,
                            pillLeft = minOf(nickX, subTagLeft),
                            pillTop = blockTop,
                            pillRight = anchorRight,
                            pillBottom = subTagTop + subTagH,
                        ),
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
                    currentHitBoxes.add(
                        StemGrowth.FruitHitBox(
                            field = field,
                            fruitCenterX = fruitX,
                            fruitCenterY = fruitY,
                            fruitRadiusPx = currentR,
                            pillLeft = pillLeft,
                            pillTop = pillTop,
                            pillRight = pillLeft + pillW,
                            pillBottom = pillTop + pillH,
                        ),
                    )
                }
            }
        }
        hitBoxes.clear()
        hitBoxes.addAll(currentHitBoxes)
    }
}

/**
 * 绘制第 1 颗「内置预选扁平卡通简约萌宠圆形头像主果」。
 *
 * 内置 4 张治愈扁平卡通预选头像（[presetIndex] `0..3`）：
 * - `0`：薄荷绿底 · 暖阳小柴犬
 * - `1`：暖杏奶油底 · 歪头小橘猫
 * - `2`：嫩竹浅绿底 · 呆萌小熊猫
 * - `3`：晨光浅黄底 · 软萌小白兔
 *
 * 采用真实圆形相框裁切（`clipPath`）+ `2.5dp` 纯白相框边 + 细淡绿外廓，告别生硬 3D 图标球。
 */
private fun DrawScope.drawPresetCartoonAvatarFruit(
    center: Offset,
    radius: Float,
    avatarBitmap: ImageBitmap?,
    presetIndex: Int,
    alpha: Float,
) {
    // 1) 相框底部柔和投影
    drawCircle(
        color = Color(0x221F4E3B),
        radius = radius * 1.12f,
        center = Offset(center.x, center.y + radius * 0.14f),
        alpha = alpha,
    )

    // 2) 圆形裁切相框：优先绘制后端 MinIO 传来的 PNG 位图；尚未加载完成时走矢量兜底
    val clipCircle = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - radius,
                top = center.y - radius,
                right = center.x + radius,
                bottom = center.y + radius,
            ),
        )
    }

    clipPath(clipCircle) {
        if (avatarBitmap != null) {
            val diameter = (radius * 2f).roundToInt().coerceAtLeast(2)
            drawImage(
                image = avatarBitmap,
                dstOffset = IntOffset(
                    x = (center.x - radius).roundToInt(),
                    y = (center.y - radius).roundToInt(),
                ),
                dstSize = IntSize(diameter, diameter),
                alpha = alpha,
            )
        } else {
            when (presetIndex % 4) {
                0 -> drawFlatShibaAvatar(center, radius, alpha)
                1 -> drawFlatGingerCatAvatar(center, radius, alpha)
                2 -> drawFlatPandaAvatar(center, radius, alpha)
                else -> drawFlatBunnyAvatar(center, radius, alpha)
            }
        }
    }

    // 3) 纯白相框内边 + 极细嫩绿外环（真实头像相框质感）
    val whiteBorderW = (radius * 0.085f).coerceAtLeast(2.2f)
    drawCircle(
        color = Color.White.copy(alpha = 0.96f * alpha),
        radius = radius - whiteBorderW * 0.4f,
        center = center,
        style = Stroke(width = whiteBorderW),
    )
    drawCircle(
        color = Color(0xFF7AC74F).copy(alpha = 0.55f * alpha),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.03f).coerceAtLeast(1f)),
    )
}

/** 预选头像 0：薄荷绿底 · 暖阳小柴犬（扁平卡通简约风）。 */
private fun DrawScope.drawFlatShibaAvatar(c: Offset, r: Float, alpha: Float) {
    // 背景：柔和薄荷青
    drawCircle(color = Color(0xFFDDF3E8).copy(alpha = alpha), radius = r * 1.05f, center = c)
    // 背景右上小暖阳圆斑
    drawCircle(
        color = Color(0xFFFFF0B8).copy(alpha = 0.85f * alpha),
        radius = r * 0.24f,
        center = Offset(c.x + r * 0.48f, c.y - r * 0.46f),
    )

    val furOrange = Color(0xFFF29B38).copy(alpha = alpha)
    val furCream = Color(0xFFFFF8EC).copy(alpha = alpha)
    val earInner = Color(0xFFF7C59F).copy(alpha = alpha)
    val darkInk = Color(0xFF3A2A22).copy(alpha = alpha)
    val blushPink = Color(0xFFF79489).copy(alpha = 0.78f * alpha)

    // 左右三角立耳
    for (dir in intArrayOf(-1, 1)) {
        val ear = Path().apply {
            moveTo(c.x + dir * r * 0.22f, c.y - r * 0.28f)
            lineTo(c.x + dir * r * 0.56f, c.y - r * 0.72f)
            lineTo(c.x + dir * r * 0.64f, c.y - r * 0.12f)
            close()
        }
        drawPath(ear, furOrange)
        val inner = Path().apply {
            moveTo(c.x + dir * r * 0.30f, c.y - r * 0.28f)
            lineTo(c.x + dir * r * 0.52f, c.y - r * 0.58f)
            lineTo(c.x + dir * r * 0.56f, c.y - r * 0.18f)
            close()
        }
        drawPath(inner, earInner)
    }

    // 身体/脖颈半圆
    drawCircle(
        color = furOrange,
        radius = r * 0.62f,
        center = Offset(c.x, c.y + r * 0.85f),
    )
    drawCircle(
        color = furCream,
        radius = r * 0.40f,
        center = Offset(c.x, c.y + r * 0.90f),
    )

    // 圆润柴犬脸庞
    drawRoundRect(
        color = furOrange,
        topLeft = Offset(c.x - r * 0.62f, c.y - r * 0.44f),
        size = Size(r * 1.24f, r * 1.06f),
        cornerRadius = CornerRadius(r * 0.54f, r * 0.54f),
    )

    // 奶油白下半脸颊（双圆叠合）
    drawCircle(
        color = furCream,
        radius = r * 0.34f,
        center = Offset(c.x - r * 0.22f, c.y + r * 0.22f),
    )
    drawCircle(
        color = furCream,
        radius = r * 0.34f,
        center = Offset(c.x + r * 0.22f, c.y + r * 0.22f),
    )
    drawCircle(
        color = furCream,
        radius = r * 0.32f,
        center = Offset(c.x, c.y + r * 0.26f),
    )

    // 标志性奶油白豆豆眉
    drawOval(
        color = furCream,
        topLeft = Offset(c.x - r * 0.32f, c.y - r * 0.24f),
        size = Size(r * 0.16f, r * 0.09f),
    )
    drawOval(
        color = furCream,
        topLeft = Offset(c.x + r * 0.16f, c.y - r * 0.24f),
        size = Size(r * 0.16f, r * 0.09f),
    )

    // 腮红
    drawCircle(color = blushPink, radius = r * 0.11f, center = Offset(c.x - r * 0.38f, c.y + r * 0.12f))
    drawCircle(color = blushPink, radius = r * 0.11f, center = Offset(c.x + r * 0.38f, c.y + r * 0.12f))

    // 灵动黑豆眼 + 小白高光
    for (dir in intArrayOf(-1, 1)) {
        val eyeCenter = Offset(c.x + dir * r * 0.24f, c.y - r * 0.05f)
        drawCircle(color = darkInk, radius = r * 0.085f, center = eyeCenter)
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r * 0.03f,
            center = Offset(eyeCenter.x - r * 0.025f, eyeCenter.y - r * 0.025f),
        )
    }

    // 鼻头与微笑弧线
    drawOval(
        color = darkInk,
        topLeft = Offset(c.x - r * 0.08f, c.y + r * 0.05f),
        size = Size(r * 0.16f, r * 0.11f),
    )
    val strokeW = (r * 0.05f).coerceAtLeast(1.8f)
    drawArc(
        color = darkInk,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.18f, c.y + r * 0.12f),
        size = Size(r * 0.18f, r * 0.14f),
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    drawArc(
        color = darkInk,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(c.x, c.y + r * 0.12f),
        size = Size(r * 0.18f, r * 0.14f),
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
}

/** 预选头像 1：暖杏奶油底 · 歪头小橘猫（扁平卡通简约风）。 */
private fun DrawScope.drawFlatGingerCatAvatar(c: Offset, r: Float, alpha: Float) {
    drawCircle(color = Color(0xFFFFF3D9).copy(alpha = alpha), radius = r * 1.05f, center = c)

    val catOrange = Color(0xFFF5A642).copy(alpha = alpha)
    val stripeDark = Color(0xFFD97925).copy(alpha = alpha)
    val catCream = Color(0xFFFFFAF0).copy(alpha = alpha)
    val nosePink = Color(0xFFF27D7D).copy(alpha = alpha)
    val darkInk = Color(0xFF3A2A22).copy(alpha = alpha)

    // 猫耳
    for (dir in intArrayOf(-1, 1)) {
        val ear = Path().apply {
            moveTo(c.x + dir * r * 0.20f, c.y - r * 0.26f)
            lineTo(c.x + dir * r * 0.58f, c.y - r * 0.68f)
            lineTo(c.x + dir * r * 0.64f, c.y - r * 0.08f)
            close()
        }
        drawPath(ear, catOrange)
        val inner = Path().apply {
            moveTo(c.x + dir * r * 0.28f, c.y - r * 0.26f)
            lineTo(c.x + dir * r * 0.52f, c.y - r * 0.55f)
            lineTo(c.x + dir * r * 0.55f, c.y - r * 0.16f)
            close()
        }
        drawPath(inner, nosePink.copy(alpha = 0.55f * alpha))
    }

    // 身体与圆脸
    drawCircle(color = catOrange, radius = r * 0.58f, center = Offset(c.x, c.y + r * 0.85f))
    drawRoundRect(
        color = catOrange,
        topLeft = Offset(c.x - r * 0.60f, c.y - r * 0.42f),
        size = Size(r * 1.20f, r * 1.02f),
        cornerRadius = CornerRadius(r * 0.52f, r * 0.52f),
    )

    // 额头三道可爱虎斑纹
    val stripeW = (r * 0.065f).coerceAtLeast(2f)
    for (i in -1..1) {
        val sx = c.x + i * r * 0.13f
        drawLine(
            color = stripeDark,
            start = Offset(sx, c.y - r * 0.40f),
            end = Offset(sx, c.y - r * 0.22f),
            strokeWidth = stripeW,
            cap = StrokeCap.Round,
        )
    }

    // 奶油白嘴套
    drawOval(
        color = catCream,
        topLeft = Offset(c.x - r * 0.28f, c.y + r * 0.04f),
        size = Size(r * 0.56f, r * 0.36f),
    )

    // 腮红与眼睛
    drawCircle(color = nosePink.copy(alpha = 0.65f * alpha), radius = r * 0.10f, center = Offset(c.x - r * 0.38f, c.y + r * 0.12f))
    drawCircle(color = nosePink.copy(alpha = 0.65f * alpha), radius = r * 0.10f, center = Offset(c.x + r * 0.38f, c.y + r * 0.12f))

    for (dir in intArrayOf(-1, 1)) {
        val eyeCenter = Offset(c.x + dir * r * 0.24f, c.y - r * 0.04f)
        drawCircle(color = darkInk, radius = r * 0.09f, center = eyeCenter)
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r * 0.032f,
            center = Offset(eyeCenter.x - r * 0.025f, eyeCenter.y - r * 0.025f),
        )
    }

    // 粉色小鼻头与猫胡须
    drawCircle(color = nosePink, radius = r * 0.065f, center = Offset(c.x, c.y + r * 0.10f))
    val whiskerW = (r * 0.04f).coerceAtLeast(1.5f)
    drawArc(
        color = darkInk,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.16f, c.y + r * 0.13f),
        size = Size(r * 0.16f, r * 0.12f),
        style = Stroke(width = whiskerW, cap = StrokeCap.Round),
    )
    drawArc(
        color = darkInk,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(c.x, c.y + r * 0.13f),
        size = Size(r * 0.16f, r * 0.12f),
        style = Stroke(width = whiskerW, cap = StrokeCap.Round),
    )
}

/** 预选头像 2：嫩竹浅绿底 · 呆萌小熊猫（扁平卡通简约风，570 % 4 == 2 默认命中款）。 */
private fun DrawScope.drawFlatPandaAvatar(c: Offset, r: Float, alpha: Float) {
    // 背景：柔和嫩竹薄荷绿
    drawCircle(color = Color(0xFFD6F2E0).copy(alpha = alpha), radius = r * 1.05f, center = c)
    // 背景光斑装饰
    drawCircle(
        color = Color(0xFFEAFBF0).copy(alpha = 0.85f * alpha),
        radius = r * 0.28f,
        center = Offset(c.x - r * 0.42f, c.y - r * 0.42f),
    )

    val charcoal = Color(0xFF2F3632).copy(alpha = alpha)
    val creamWhite = Color(0xFFFFFDF9).copy(alpha = alpha)
    val blushPink = Color(0xFFF6968F).copy(alpha = 0.82f * alpha)
    val leafGreen = Color(0xFF6CC24A).copy(alpha = alpha)

    // 圆耳朵
    drawCircle(color = charcoal, radius = r * 0.24f, center = Offset(c.x - r * 0.44f, c.y - r * 0.42f))
    drawCircle(color = charcoal, radius = r * 0.24f, center = Offset(c.x + r * 0.44f, c.y - r * 0.42f))

    // 肩部黑披肩
    drawCircle(color = charcoal, radius = r * 0.62f, center = Offset(c.x, c.y + r * 0.86f))

    // 圆滚滚白脸
    drawRoundRect(
        color = creamWhite,
        topLeft = Offset(c.x - r * 0.60f, c.y - r * 0.44f),
        size = Size(r * 1.20f, r * 1.04f),
        cornerRadius = CornerRadius(r * 0.52f, r * 0.52f),
    )

    // 头顶一片可爱的农屿小嫩芽
    val sproutStemW = (r * 0.05f).coerceAtLeast(1.8f)
    drawLine(
        color = Color(0xFF2E8B57).copy(alpha = alpha),
        start = Offset(c.x, c.y - r * 0.43f),
        end = Offset(c.x, c.y - r * 0.60f),
        strokeWidth = sproutStemW,
        cap = StrokeCap.Round,
    )
    drawOval(
        color = leafGreen,
        topLeft = Offset(c.x - r * 0.20f, c.y - r * 0.68f),
        size = Size(r * 0.20f, r * 0.12f),
    )
    drawOval(
        color = Color(0xFF47A467).copy(alpha = alpha),
        topLeft = Offset(c.x, c.y - r * 0.66f),
        size = Size(r * 0.19f, r * 0.11f),
    )

    // 熊猫标志性椭圆黑眼圈 + 亮晶晶白瞳高光
    for (dir in intArrayOf(-1, 1)) {
        drawOval(
            color = charcoal,
            topLeft = Offset(c.x + dir * r * 0.25f - r * 0.16f, c.y - r * 0.14f),
            size = Size(r * 0.32f, r * 0.25f),
        )
        val eyeCenter = Offset(c.x + dir * r * 0.23f, c.y - r * 0.03f)
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r * 0.048f,
            center = Offset(eyeCenter.x - r * 0.02f, eyeCenter.y - r * 0.03f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.75f * alpha),
            radius = r * 0.022f,
            center = Offset(eyeCenter.x + r * 0.03f, eyeCenter.y + r * 0.03f),
        )
    }

    // 粉扑扑腮红
    drawCircle(color = blushPink, radius = r * 0.11f, center = Offset(c.x - r * 0.38f, c.y + r * 0.16f))
    drawCircle(color = blushPink, radius = r * 0.11f, center = Offset(c.x + r * 0.38f, c.y + r * 0.16f))

    // 小巧黑鼻头与微笑嘴
    drawOval(
        color = charcoal,
        topLeft = Offset(c.x - r * 0.08f, c.y + r * 0.07f),
        size = Size(r * 0.16f, r * 0.10f),
    )
    val mouthW = (r * 0.048f).coerceAtLeast(1.6f)
    drawArc(
        color = charcoal,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.16f, c.y + r * 0.14f),
        size = Size(r * 0.16f, r * 0.12f),
        style = Stroke(width = mouthW, cap = StrokeCap.Round),
    )
    drawArc(
        color = charcoal,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(c.x, c.y + r * 0.14f),
        size = Size(r * 0.16f, r * 0.12f),
        style = Stroke(width = mouthW, cap = StrokeCap.Round),
    )
}

/** 预选头像 3：晨光浅黄底 · 软萌小白兔（扁平卡通简约风）。 */
private fun DrawScope.drawFlatBunnyAvatar(c: Offset, r: Float, alpha: Float) {
    drawCircle(color = Color(0xFFFFF5CC).copy(alpha = alpha), radius = r * 1.05f, center = c)

    val bunnyWhite = Color(0xFFFFFFFF).copy(alpha = alpha)
    val earPink = Color(0xFFF9B4B8).copy(alpha = alpha)
    val darkInk = Color(0xFF42312B).copy(alpha = alpha)

    // 长兔耳
    for (dir in intArrayOf(-1, 1)) {
        drawRoundRect(
            color = bunnyWhite,
            topLeft = Offset(c.x + dir * r * 0.24f - r * 0.14f, c.y - r * 0.78f),
            size = Size(r * 0.28f, r * 0.56f),
            cornerRadius = CornerRadius(r * 0.14f, r * 0.14f),
        )
        drawRoundRect(
            color = earPink,
            topLeft = Offset(c.x + dir * r * 0.24f - r * 0.08f, c.y - r * 0.68f),
            size = Size(r * 0.16f, r * 0.40f),
            cornerRadius = CornerRadius(r * 0.08f, r * 0.08f),
        )
    }

    // 圆脸与身体
    drawCircle(color = bunnyWhite, radius = r * 0.55f, center = Offset(c.x, c.y + r * 0.85f))
    drawRoundRect(
        color = bunnyWhite,
        topLeft = Offset(c.x - r * 0.56f, c.y - r * 0.34f),
        size = Size(r * 1.12f, r * 0.94f),
        cornerRadius = CornerRadius(r * 0.48f, r * 0.48f),
    )

    // 腮红与豆豆眼
    drawCircle(color = earPink, radius = r * 0.11f, center = Offset(c.x - r * 0.34f, c.y + r * 0.16f))
    drawCircle(color = earPink, radius = r * 0.11f, center = Offset(c.x + r * 0.34f, c.y + r * 0.16f))

    for (dir in intArrayOf(-1, 1)) {
        val eyeCenter = Offset(c.x + dir * r * 0.22f, c.y + r * 0.02f)
        drawCircle(color = darkInk, radius = r * 0.075f, center = eyeCenter)
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r * 0.026f,
            center = Offset(eyeCenter.x - r * 0.02f, eyeCenter.y - r * 0.02f),
        )
    }

    drawCircle(color = Color(0xFFF27D8E).copy(alpha = alpha), radius = r * 0.055f, center = Offset(c.x, c.y + r * 0.13f))
}
