package com.nongyu.appplus.profile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.profile.logic.BabyPotatoSpec
import com.nongyu.appplus.profile.logic.ProfileRootLogic
import com.nongyu.appplus.profile.logic.RootFruitId
import com.nongyu.appplus.profile.logic.RootNodeLayout
import com.nongyu.appplus.profile.logic.SecondaryBranchSpec
import com.nongyu.appplus.profile.logic.StemSoilJunction

/**
 * 个人主页上滑地下丰茂 S 形根系 + 右侧 5 颗土豆按钮区（第 10 步丰茂有机版）。
 */
@Composable
fun ProfileRootSystem(
    orbSize: Dp,
    revealProgress: Float,
    isNight: Boolean,
    uiScale: Float,
    onFruitClick: (RootFruitId) -> Unit,
    onOutsideClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** 显示哪些功能土豆；admin 包多一颗「管理端」。 */
    visibleFruits: List<RootFruitId> = RootFruitId.entries.filter { it != RootFruitId.ADMIN },
) {
    if (revealProgress <= 0.005f) return
    val density = LocalDensity.current.density
    val orbSizePx = with(LocalDensity.current) { orbSize.toPx() }
    val textMeasurer = rememberTextMeasurer()
    val stemColor = NongyuTheme.colors.brand.colorBrand.copy(alpha = 0.88f)
    val iconPainters = mapOf(
        RootFruitId.SCHOOL_SITE to painterResource(R.drawable.ic_root_school_site),
        RootFruitId.ABOUT to painterResource(R.drawable.ic_root_about),
        RootFruitId.SETTINGS to painterResource(R.drawable.ic_toolbar_settings),
        RootFruitId.ME to painterResource(R.drawable.ic_nav_person),
        RootFruitId.INBOX to painterResource(R.drawable.ic_root_inbox),
        RootFruitId.ADMIN to painterResource(
            com.nongyu.appplus.shell.state.AdminEntryPoint.entryIconRes ?: R.drawable.ic_toolbar_settings
        ),
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(revealProgress, density, orbSizePx, visibleFruits) {
                detectTapGestures { offset ->
                    val hit = ProfileRootLogic.hitTestNode(
                        tapX = offset.x,
                        tapY = offset.y,
                        width = size.width.toFloat(),
                        height = size.height.toFloat(),
                        orbSizePx = orbSizePx,
                        revealProgress = revealProgress,
                        density = density,
                        visible = visibleFruits,
                    )
                    if (hit != null) {
                        onFruitClick(hit)
                    } else {
                        onOutsideClick?.invoke()
                    }
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val p = revealProgress.coerceIn(0f, 1f)

        val junction = ProfileRootLogic.stemSoilJunction(w, h, orbSizePx, p)
        val usableDepth = ProfileRootLogic.expandedUsableDepth(h, density)
        val soilTop = junction.y

        // 1. 丰润土层氛围（固定完整画幅，随地面线整体上下平移如一张长图）
        drawUndergroundAtmosphere(w, h, soilTop, 1f, isNight, density)

        val rootShadow = Color.Black.copy(alpha = if (isNight) 0.28f else 0.18f)
        val rootColor = if (isNight) Color(0xFF9C7A54) else Color(0xFFB38653)
        val rootHighlight = if (isNight) Color(0xFFB6956E) else Color(0xFFCFA777)
        val rootHairColor = if (isNight) Color(0xFF7D6040) else Color(0xFF916A40)

        // 2. 先计算 3 条 C1 平滑 S 形主须根干与 40 颗分层土豆位置
        val trunks = ProfileRootLogic.rootTrunks(w, h, orbSizePx, p, density)
        val trunkPaths = trunks.mapIndexed { idx, anchors ->
            buildSmoothTrunkPath(anchors, junction, isPrimaryCollar = idx == 0)
        }
        val trunkMeasures = trunkPaths.map { PathMeasure().apply { setPath(it, false) } }
        val babyTargets = ProfileRootLogic.babyPotatoes.map { baby ->
            val m = trunkMeasures.getOrNull(baby.trunkIndex)
            val attach = if (m != null) m.getPosition(m.length * baby.trunkFraction) else Offset.Unspecified
            val r = baby.radiusDp * density
            val targetX = (w * baby.centerXFraction).coerceIn(r + 6f * density, w - r - 6f * density)
            val targetY = junction.y + usableDepth * baby.depthFraction
            Triple(baby, Offset(targetX, targetY), Pair(r, attach))
        }

        // 2a. 先绘制底土层土豆的弯曲匍匐茎 + 底土层土豆本体
        babyTargets.forEach { (baby, target, meta) ->
            if (!baby.isForeground && meta.second != Offset.Unspecified) {
                drawBabyStolon(attach = meta.second, target = target, rootColor = rootColor.copy(alpha = 0.42f), widthDp = 1.2f, density = density)
            }
        }
        babyTargets.forEachIndexed { idx, (baby, target, meta) ->
            if (!baby.isForeground) {
                drawBabyPotatoBody(
                    target = target,
                    radiusPx = meta.first,
                    tiltDeg = baby.tiltDeg,
                    variant = idx % 3,
                    isNight = isNight,
                    density = density,
                    isBackLayer = true,
                )
            }
        }

        // 2b. 先画所有根系的底阴影层（连续无分段接缝、分叉处绝不出现“麻花”暗边）
        trunkPaths.forEachIndexed { tIdx, path ->
            val baseW = when (tIdx) {
                0 -> 5.2f
                1 -> 4.4f
                else -> 3.2f
            }
            drawPath(
                path = path,
                color = rootShadow,
                style = Stroke(width = (baseW + 1.4f) * density, cap = StrokeCap.Round),
            )
        }

        // 2c. 10 条波浪状次级分叉须根 + 三级细须根
        ProfileRootLogic.secondaryBranches.forEachIndexed { idx, branch ->
            val m = trunkMeasures.getOrNull(branch.trunkIndex) ?: return@forEachIndexed
            val attach = m.getPosition(m.length * branch.trunkFraction)
            drawSecondaryBranch(
                attach = attach,
                branch = branch,
                index = idx,
                w = w,
                h = h,
                rootShadow = rootShadow,
                rootColor = rootColor,
                hairColor = rootHairColor,
                density = density,
            )
        }

        // 2d. 3 条 C1 平滑 S 形主须根干填充层（无分段黑环、0 号首段绿→棕自然渐变）
        trunkMeasures.forEachIndexed { tIdx, m ->
            drawTrunkStroke(
                measure = m,
                fullPath = trunkPaths[tIdx],
                trunkIndex = tIdx,
                stemColor = stemColor,
                rootColor = rootColor,
                rootHighlight = rootHighlight,
                hairColor = rootHairColor,
                density = density,
            )
        }

        // 2e. 弯曲匍匐茎连向表层土豆与功能土豆按钮
        babyTargets.forEach { (baby, target, meta) ->
            if (baby.isForeground && meta.second != Offset.Unspecified) {
                drawBabyStolon(attach = meta.second, target = target, rootColor = rootColor.copy(alpha = 0.70f), widthDp = 1.55f, density = density)
            }
        }

        val nodes = ProfileRootLogic.layoutNodes(w, h, orbSizePx, p, density, visibleFruits)
        nodes.forEachIndexed { idx, node ->
            val m = trunkMeasures.getOrNull(node.trunkIndex)
            val attach = if (m != null) m.getPosition(m.length * node.trunkFraction) else Offset.Unspecified
            drawConnectedSideRoot(
                attach = attach,
                node = node,
                index = idx,
                revealProgress = 1f,
                rootShadow = rootShadow,
                rootColor = rootColor,
                hairColor = rootHairColor,
                density = density,
            )
        }

        // 2e. 表土层 40 颗前景硕大土豆
        babyTargets.forEachIndexed { idx, (baby, target, meta) ->
            if (baby.isForeground) {
                drawBabyPotatoBody(
                    target = target,
                    radiusPx = meta.first,
                    tiltDeg = baby.tiltDeg,
                    variant = idx % 3,
                    isNight = isNight,
                    density = density,
                    isBackLayer = false,
                )
            }
        }

        // 3. 最后绘制 5 颗白色外轮廓功能土豆按钮 + 内部矢量图标与极小标题
        nodes.forEach { node ->
            drawPotatoAndFunctionCard(
                node = node,
                painter = iconPainters[node.id],
                appear = 1f,
                isNight = isNight,
                uiScale = uiScale,
                density = density,
                textMeasurer = textMeasurer,
            )
        }

        // 4. 左上角下拉返回轻提示
        if (p > 0.72f) {
            val hintAlpha = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.58f
            val hintLayout = textMeasurer.measure(
                text = "↓ 下拉回到名片",
                style = TextStyle(
                    color = if (isNight) Color(0xFFC8D6E6) else Color(0xFFFFEED9),
                    fontSize = (10.5f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            drawText(
                textLayoutResult = hintLayout,
                topLeft = Offset(18f * density, soilTop + 12f * density),
                alpha = hintAlpha,
            )
        }
    }
}

private fun DrawScope.drawUndergroundAtmosphere(
    w: Float,
    h: Float,
    soilTop: Float,
    revealProgress: Float,
    isNight: Boolean,
    density: Float,
) {
    val depth = (h - soilTop).coerceAtLeast(1f)
    val band1 = if (isNight) Color(0x24100A06) else Color(0x223E2412)
    val band2 = if (isNight) Color(0x3A0A0603) else Color(0x322A170B)
    val band3 = if (isNight) Color(0x2018120B) else Color(0x1C4E311B)

    val strata1 = Path().apply {
        moveTo(0f, soilTop + depth * 0.26f)
        cubicTo(w * 0.30f, soilTop + depth * 0.21f, w * 0.66f, soilTop + depth * 0.31f, w, soilTop + depth * 0.24f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(path = strata1, color = band1.copy(alpha = band1.alpha * revealProgress))

    val strata2 = Path().apply {
        moveTo(0f, soilTop + depth * 0.58f)
        cubicTo(w * 0.35f, soilTop + depth * 0.64f, w * 0.72f, soilTop + depth * 0.54f, w, soilTop + depth * 0.60f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(path = strata2, color = band2.copy(alpha = band2.alpha * revealProgress))

    val strata3 = Path().apply {
        moveTo(0f, soilTop + depth * 0.82f)
        cubicTo(w * 0.28f, soilTop + depth * 0.77f, w * 0.70f, soilTop + depth * 0.87f, w, soilTop + depth * 0.81f)
        lineTo(w, h)
        lineTo(0f, h)
        close()
    }
    drawPath(path = strata3, color = band3.copy(alpha = band3.alpha * revealProgress))

    // 根际暖土柔光（让薯窝在深土中呈现温暖层次感）
    val nestGlowCenter = Offset(w * 0.48f, soilTop + depth * 0.44f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                (if (isNight) Color(0xFF9C7A54) else Color(0xFFD6A45B)).copy(alpha = 0.10f * revealProgress),
                Color.Transparent,
            ),
            center = nestGlowCenter,
            radius = w * 0.72f,
        ),
        radius = w * 0.72f,
        center = nestGlowCenter,
    )

    // 草皮边缘投影（增强地上草皮与地下土壤的空间纵深）
    val grassShadowH = 18f * density
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Black.copy(alpha = 0.18f * revealProgress), Color.Transparent),
            startY = soilTop,
            endY = soilTop + grassShadowH,
        ),
        topLeft = Offset(0f, soilTop),
        size = Size(w, grassShadowH),
    )

    // 丰润土壤细砾与小土块
    val pebbleLight = if (isNight) Color(0x20D6B896) else Color(0x22FFE7C7)
    val pebbleDark = if (isNight) Color(0x2A090502) else Color(0x24281509)
    val pebbles = listOf(
        Triple(0.08f, 0.14f, 3.2f), Triple(0.22f, 0.20f, 2.2f), Triple(0.88f, 0.16f, 2.6f),
        Triple(0.06f, 0.38f, 3.6f), Triple(0.42f, 0.32f, 2.4f), Triple(0.91f, 0.36f, 3.0f),
        Triple(0.11f, 0.56f, 2.8f), Triple(0.45f, 0.58f, 2.2f), Triple(0.86f, 0.55f, 3.4f),
        Triple(0.08f, 0.74f, 3.5f), Triple(0.40f, 0.78f, 2.6f), Triple(0.89f, 0.76f, 2.8f),
        Triple(0.16f, 0.90f, 2.8f), Triple(0.48f, 0.91f, 3.2f), Triple(0.84f, 0.89f, 2.4f),
    )
    pebbles.forEachIndexed { idx, (fx, fy, rDp) ->
        val c = if (idx % 2 == 0) pebbleLight else pebbleDark
        drawOval(
            color = c.copy(alpha = c.alpha * revealProgress),
            topLeft = Offset(w * fx, soilTop + depth * fy),
            size = Size(rDp * 2.4f * density, rDp * 1.4f * density),
        )
    }
}

private fun DrawScope.drawConnectedSideRoot(
    attach: Offset,
    node: RootNodeLayout,
    index: Int,
    revealProgress: Float,
    rootShadow: Color,
    rootColor: Color,
    hairColor: Color,
    density: Float,
) {
    if (attach == Offset.Unspecified) return
    val startAt = 0.12f + index * 0.08f
    val branchP = ((revealProgress - startAt) / (1f - startAt)).coerceIn(0f, 1f)
    if (branchP <= 0.02f) return

    val targetX = node.noduleX
    val outerTailX = if (node.isLeftSide) node.cardLeftX + 12f * density else node.cardRightX - 12f * density
    val dirSign = if (node.isLeftSide) -1f else 1f
    val dx = targetX - attach.x
    val dy = node.noduleY - attach.y
    val wave = (if (index % 2 == 0) 16f else 22f) * density

    // 柔和波浪形匍匐茎：顺重力自然下垂后绕入土豆中心
    val fullPath = Path().apply {
        moveTo(attach.x, attach.y)
        cubicTo(
            attach.x + dx * 0.22f,
            attach.y + dy * 0.55f + wave,
            attach.x + dx * 0.68f,
            node.noduleY - wave * 0.65f,
            targetX,
            node.noduleY,
        )
    }
    val measure = PathMeasure().apply { setPath(fullPath, false) }
    val len = measure.length * branchP
    if (len <= 1f) return
    val seg = Path()
    measure.getSegment(0f, len, seg, true)

    drawPath(path = seg, color = rootShadow, style = Stroke(width = 4.6f * density, cap = StrokeCap.Round))
    drawPath(path = seg, color = rootColor.copy(alpha = 0.92f), style = Stroke(width = 3.2f * density, cap = StrokeCap.Round))

    // 匍匐茎中段生出弯曲小根须 + 块茎背面/尾端长出自然下垂根须
    if (branchP > 0.55f) {
        val hairAlpha = 0.64f * ((branchP - 0.55f) / 0.45f).coerceIn(0f, 1f)
        listOf(0.32f to 22f, 0.65f to 26f).forEachIndexed { hIdx, (f, dyDrop) ->
            val pt = measure.getPosition(measure.length * f)
            if (pt != Offset.Unspecified) {
                val shift = (if (hIdx % 2 == 0) 10f else -8f) * dirSign * density
                val tiny = Path().apply {
                    moveTo(pt.x, pt.y)
                    cubicTo(pt.x + shift * 0.4f, pt.y + dyDrop * 0.5f * density, pt.x + shift * 1.2f, pt.y + dyDrop * 0.8f * density, pt.x + shift, pt.y + dyDrop * density)
                }
                drawPath(path = tiny, color = hairColor.copy(alpha = hairAlpha), style = Stroke(width = 1.4f * density, cap = StrokeCap.Round))
            }
        }
        val tailStart = Offset(outerTailX, node.noduleY + 6f * density)
        val tail = Path().apply {
            moveTo(tailStart.x, tailStart.y)
            cubicTo(tailStart.x + 12f * dirSign * density, tailStart.y + 12f * density, tailStart.x + 6f * dirSign * density, tailStart.y + 24f * density, tailStart.x + 16f * dirSign * density, tailStart.y + 34f * density)
        }
        drawPath(path = tail, color = hairColor.copy(alpha = hairAlpha * 0.85f), style = Stroke(width = 1.5f * density, cap = StrokeCap.Round))
    }
}

/**
 * Catmull-Rom -> 三次贝塞尔转换，保证每个锚点处严格 C1 切线连续（绝无折角）。
 */
private fun buildSmoothTrunkPath(
    anchors: List<Pair<Float, Float>>,
    junction: StemSoilJunction,
    isPrimaryCollar: Boolean,
): Path {
    if (anchors.size < 2) return Path()
    return Path().apply {
        moveTo(anchors[0].first, anchors[0].second)
        for (i in 0 until anchors.size - 1) {
            val p0 = anchors[(i - 1).coerceAtLeast(0)]
            val p1 = anchors[i]
            val p2 = anchors[i + 1]
            val p3 = anchors[(i + 2).coerceAtMost(anchors.lastIndex)]

            val c1x: Float
            val c1y: Float
            if (i == 0 && isPrimaryCollar) {
                val segLen = kotlin.math.hypot(p2.first - p1.first, p2.second - p1.second)
                c1x = p1.first + junction.tangentX * segLen * 0.42f
                c1y = p1.second + junction.tangentY * segLen * 0.42f
            } else {
                c1x = p1.first + (p2.first - p0.first) / 6f
                c1y = p1.second + (p2.second - p0.second) / 6f
            }
            val c2x = p2.first - (p3.first - p1.first) / 6f
            val c2y = p2.second - (p3.second - p1.second) / 6f
            cubicTo(c1x, c1y, c2x, c2y, p2.first, p2.second)
        }
    }
}

private fun DrawScope.drawTrunkStroke(
    measure: PathMeasure,
    fullPath: Path,
    trunkIndex: Int,
    stemColor: Color,
    rootColor: Color,
    rootHighlight: Color,
    hairColor: Color,
    density: Float,
) {
    val totalLen = measure.length
    if (totalLen <= 1f) return
    val baseW = when (trunkIndex) {
        0 -> 5.2f
        1 -> 4.4f
        else -> 3.2f
    }
    val steps = 8
    for (s in 0 until steps) {
        val startD = totalLen * (s / steps.toFloat())
        val endD = totalLen * ((s + 1) / steps.toFloat())
        if (endD <= startD) continue
        val seg = Path()
        measure.getSegment(startD, endD, seg, true)
        val widthDp = (baseW - s * (baseW - 1.2f) / steps).coerceAtLeast(1.1f)
        val cap = if (s == 0 || s == steps - 1) StrokeCap.Round else StrokeCap.Butt
        if (trunkIndex == 0 && s == 0) {
            val startPt = measure.getPosition(startD)
            val endPt = measure.getPosition(endD)
            val midColor = lerp(stemColor, rootColor.copy(alpha = 0.96f), 0.55f)
            val brush = Brush.linearGradient(
                colors = listOf(stemColor, midColor, rootColor.copy(alpha = 0.96f)),
                start = startPt,
                end = endPt,
            )
            drawPath(path = seg, brush = brush, style = Stroke(width = widthDp * density, cap = StrokeCap.Round))
        } else {
            drawPath(path = seg, color = rootColor.copy(alpha = 0.96f), style = Stroke(width = widthDp * density, cap = cap))
        }
        drawPath(
            path = seg,
            color = rootHighlight.copy(alpha = if (trunkIndex == 0 && s == 0) 0.14f else 0.22f),
            style = Stroke(width = (widthDp * 0.28f) * density, cap = cap),
        )
    }

    // 沿主根干下部与末端长出细柔波浪根须
    listOf(0.55f to -24f, 0.72f to 22f, 0.86f to -18f, 0.97f to 14f).forEachIndexed { idx, (frac, dxDp) ->
        val pt = measure.getPosition(totalLen * frac)
        if (pt != Offset.Unspecified) {
            val sign = if (trunkIndex % 2 == 0) 1f else -1f
            val endX = pt.x + dxDp * sign * density
            val endY = pt.y + (32f + idx * 4f) * density
            val wave = (if (idx % 2 == 0) 8f else -8f) * density
            val hp = Path().apply {
                moveTo(pt.x, pt.y)
                cubicTo(pt.x + wave, pt.y + 14f * density, endX - wave, endY - 12f * density, endX, endY)
            }
            drawPath(path = hp, color = hairColor.copy(alpha = 0.72f), style = Stroke(width = 1.35f * density, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawSecondaryBranch(
    attach: Offset,
    branch: SecondaryBranchSpec,
    index: Int,
    w: Float,
    h: Float,
    rootShadow: Color,
    rootColor: Color,
    hairColor: Color,
    density: Float,
) {
    if (attach == Offset.Unspecified) return
    val endX = w * branch.endXFraction
    val endY = attach.y + h * branch.endYOffsetFraction
    val dx = endX - attach.x
    val dy = endY - attach.y
    val dirSign = if (dx >= 0f) 1f else -1f
    val dist = kotlin.math.max(1f, kotlin.math.hypot(dx, dy))
    val perpX = -dy / dist
    val perpY = dx / dist
    val amp = branch.waveAmplitudeDp * 1.45f * density * (if (index % 2 == 0) 1f else -1f)
    val midX = attach.x + dx * 0.52f + perpX * amp * 0.35f
    val midY = attach.y + dy * 0.52f + perpY * amp * 0.35f

    val fullPath = Path().apply {
        moveTo(attach.x, attach.y)
        cubicTo(
            attach.x + dx * 0.18f + perpX * amp * 0.95f,
            attach.y + dy * 0.22f + perpY * amp * 0.95f,
            midX - dx * 0.14f - perpX * amp * 0.75f,
            midY - dy * 0.12f - perpY * amp * 0.75f,
            midX,
            midY,
        )
        cubicTo(
            midX + dx * 0.16f + perpX * amp * 0.85f,
            midY + dy * 0.14f + perpY * amp * 0.85f,
            endX - dx * 0.16f - perpX * amp * 0.55f,
            endY - dy * 0.14f - perpY * amp * 0.55f,
            endX,
            endY,
        )
    }
    val measure = PathMeasure().apply { setPath(fullPath, false) }
    val len = measure.length
    if (len <= 1f) return

    drawPath(path = fullPath, color = rootShadow, style = Stroke(width = (branch.strokeDp + 1.1f) * density, cap = StrokeCap.Round))
    listOf(0f to 0.55f to branch.strokeDp, 0.55f to 1f to (branch.strokeDp * 0.60f)).forEachIndexed { segIdx, (range, strokeW) ->
        val sD = len * range.first
        val eD = len * range.second
        if (eD > sD) {
            val seg = Path()
            measure.getSegment(sD, eD, seg, true)
            drawPath(
                path = seg,
                color = rootColor.copy(alpha = 0.90f),
                style = Stroke(width = strokeW * density, cap = if (segIdx == 0) StrokeCap.Butt else StrokeCap.Round),
            )
        }
    }

    listOf(0.35f to -16f, 0.65f to 14f, 0.92f to -12f).forEachIndexed { subIdx, (f, dxOff) ->
        val pt = measure.getPosition(len * f)
        if (pt != Offset.Unspecified) {
            val sx = dxOff * dirSign * density
            val sy = (26f + subIdx * 4f) * density
            val sub = Path().apply {
                moveTo(pt.x, pt.y)
                cubicTo(pt.x + sx * 0.25f, pt.y + sy * 0.5f, pt.x + sx * 0.85f, pt.y + sy * 0.7f, pt.x + sx, pt.y + sy)
            }
            drawPath(path = sub, color = hairColor.copy(alpha = 0.68f), style = Stroke(width = 1.35f * density, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.drawBabyStolon(
    attach: Offset,
    target: Offset,
    rootColor: Color,
    widthDp: Float = 1.55f,
    density: Float,
) {
    val dx = target.x - attach.x
    val dy = target.y - attach.y
    val path = Path().apply {
        moveTo(attach.x, attach.y)
        cubicTo(
            attach.x + dx * 0.26f,
            attach.y + dy * 0.72f,
            attach.x + dx * 0.72f,
            target.y - 8f * density,
            target.x,
            target.y,
        )
    }
    drawPath(path = path, color = rootColor, style = Stroke(width = widthDp * density, cap = StrokeCap.Round))
}

private fun DrawScope.drawBabyPotatoBody(
    target: Offset,
    radiusPx: Float,
    tiltDeg: Float,
    variant: Int,
    isNight: Boolean,
    density: Float,
    isBackLayer: Boolean = false,
) {
    val shade = if (isBackLayer) 0.84f else 1f
    val topTone = when (variant) {
        0 -> if (isNight) Color(0xFFC2955B) else Color(0xFFDDA960)
        1 -> if (isNight) Color(0xFFB3864E) else Color(0xFFCF9A52)
        else -> if (isNight) Color(0xFFC99D62) else Color(0xFFE2B066)
    }.let { Color(it.red * shade, it.green * shade, it.blue * shade, it.alpha) }
    val botTone = when (variant) {
        0 -> if (isNight) Color(0xFF9C723E) else Color(0xFFB9853F)
        1 -> if (isNight) Color(0xFF8D6435) else Color(0xFFAC7938)
        else -> if (isNight) Color(0xFFA47A45) else Color(0xFFC18E46)
    }.let { Color(it.red * shade, it.green * shade, it.blue * shade, it.alpha) }
    rotate(degrees = tiltDeg, pivot = target) {
        val rx = radiusPx * 1.18f
        val ry = radiusPx * 0.76f
        val potato = buildOrganicPotatoPath(target, rx, ry, variant)
        val shadow = buildOrganicPotatoPath(Offset(target.x, target.y + 3f * density), rx, ry, variant)
        drawPath(path = shadow, color = Color.Black.copy(alpha = 0.20f))
        drawPath(
            path = potato,
            brush = Brush.verticalGradient(colors = listOf(topTone, botTone), startY = target.y - ry, endY = target.y + ry),
            alpha = 0.96f,
        )
        drawPath(
            path = potato,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFECC2).copy(alpha = if (isBackLayer) 0.14f else 0.24f), Color.Transparent),
                center = Offset(target.x - rx * 0.26f, target.y - ry * 0.34f),
                radius = rx * 1.15f,
            ),
        )
        drawPath(
            path = potato,
            color = Color(0xFFFFF2D4).copy(alpha = 0.24f),
            style = Stroke(width = 0.9f * density),
        )
        drawPotatoSkinTexture(
            center = target,
            rx = rx,
            ry = ry,
            variant = variant,
            isNight = isNight,
            density = density,
            alpha = if (isBackLayer) 0.34f else 0.48f,
        )
        drawPotatoEyes(
            center = target,
            rx = rx,
            ry = ry,
            variant = variant,
            isButton = false,
            isNight = isNight,
            density = density,
            alpha = if (isBackLayer) 0.36f else 0.46f,
        )
    }
}

private fun DrawScope.drawPotatoSkinTexture(
    center: Offset,
    rx: Float,
    ry: Float,
    variant: Int,
    isNight: Boolean,
    density: Float,
    alpha: Float,
) {
    val speckColor = (if (isNight) Color(0xFF4A3114) else Color(0xFF6B4419)).copy(alpha = alpha * 0.58f)
    val creaseColor = (if (isNight) Color(0xFF5A3D1B) else Color(0xFF7B5020)).copy(alpha = alpha * 0.35f)
    val warmHighlight = Color(0xFFFFF0CF).copy(alpha = alpha * 0.22f)

    // 1. 顶部柔光斑，增强块茎圆润立体感
    drawOval(
        color = warmHighlight,
        topLeft = Offset(center.x - rx * 0.48f, center.y - ry * 0.62f),
        size = Size(rx * 0.84f, ry * 0.42f),
    )

    // 2. 表皮皮孔斑点（lenticels）
    val specks = when (variant) {
        0 -> listOf(
            Triple(-0.52f, 0.12f, 1.1f), Triple(-0.18f, -0.38f, 0.9f), Triple(0.16f, -0.16f, 1.2f),
            Triple(0.50f, 0.24f, 0.85f), Triple(-0.08f, 0.42f, 1.0f), Triple(0.32f, -0.42f, 0.8f),
        )
        1 -> listOf(
            Triple(-0.46f, -0.26f, 1.0f), Triple(0.06f, -0.34f, 0.85f), Triple(0.46f, -0.10f, 1.15f),
            Triple(-0.22f, 0.36f, 0.95f), Triple(0.24f, 0.32f, 0.9f), Triple(0.56f, 0.18f, 0.8f),
        )
        else -> listOf(
            Triple(-0.56f, 0.04f, 0.95f), Triple(-0.14f, -0.28f, 1.1f), Triple(0.28f, -0.30f, 0.9f),
            Triple(0.48f, 0.16f, 1.05f), Triple(-0.32f, 0.38f, 0.85f), Triple(0.08f, 0.44f, 0.9f),
        )
    }
    specks.forEach { (fx, fy, scale) ->
        drawCircle(
            color = speckColor,
            radius = 1.05f * scale * density,
            center = Offset(center.x + rx * fx, center.y + ry * fy),
        )
    }

    // 3. 1 条极细有机表皮微弧纹
    val crease = Path().apply {
        val sx = center.x - rx * 0.36f
        val sy = center.y + ry * 0.46f
        moveTo(sx, sy)
        quadraticTo(center.x, center.y + ry * 0.62f, center.x + rx * 0.34f, center.y + ry * 0.40f)
    }
    drawPath(path = crease, color = creaseColor, style = Stroke(width = 0.85f * density, cap = StrokeCap.Round))
}

private fun DrawScope.drawPotatoEyes(
    center: Offset,
    rx: Float,
    ry: Float,
    variant: Int,
    isButton: Boolean,
    isNight: Boolean,
    density: Float,
    alpha: Float,
) {
    val eyeColor = (if (isNight) Color(0xFF4F3416) else Color(0xFF70481B)).copy(alpha = alpha)
    val eyeHighlight = Color(0xFFFFF0CF).copy(alpha = alpha * 0.45f)
    val spots = if (isButton) {
        // 按钮土豆的芽眼点缀在左右外侧肩部，避开中间图标与极小文字
        listOf(
            Triple(-0.62f, -0.28f, 1.1f),
            Triple(0.64f, 0.24f, 1.0f),
            Triple(-0.54f, 0.34f, 0.9f),
        )
    } else {
        when (variant) {
            0 -> listOf(Triple(-0.36f, -0.22f, 1.0f), Triple(0.28f, 0.24f, 0.9f), Triple(0.42f, -0.18f, 0.8f))
            1 -> listOf(Triple(-0.28f, 0.22f, 1.0f), Triple(0.32f, -0.24f, 0.9f))
            else -> listOf(Triple(-0.42f, -0.14f, 0.9f), Triple(0.18f, 0.28f, 1.0f), Triple(0.44f, 0.08f, 0.8f))
        }
    }
    spots.forEach { (fx, fy, scale) ->
        val ex = center.x + rx * fx
        val ey = center.y + ry * fy
        val w = 3.2f * scale * density
        val h = 1.6f * scale * density
        val arc = Path().apply {
            moveTo(ex - w, ey)
            quadraticTo(ex, ey + h, ex + w, ey - h * 0.25f)
        }
        drawPath(path = arc, color = eyeColor, style = Stroke(width = 1.15f * density, cap = StrokeCap.Round))
        drawCircle(color = eyeHighlight, radius = 0.85f * density, center = Offset(ex - w * 0.2f, ey - h * 0.55f))
    }
}

private fun buildOrganicPotatoPath(center: Offset, rx: Float, ry: Float, variant: Int = 0): Path {
    val cx = center.x
    val cy = center.y
    val topBulge = when (variant) {
        1 -> 1.08f
        2 -> 0.92f
        else -> 1.00f
    }
    val botBulge = when (variant) {
        1 -> 0.94f
        2 -> 1.06f
        else -> 1.00f
    }
    return Path().apply {
        moveTo(cx - rx * 0.96f, cy - ry * 0.06f)
        cubicTo(cx - rx * 0.92f, cy - ry * 0.96f * topBulge, cx - rx * 0.18f, cy - ry * 1.06f, cx + rx * 0.18f, cy - ry * 0.94f)
        cubicTo(cx + rx * 0.68f, cy - ry * 0.84f, cx + rx * 1.04f, cy - ry * 0.64f * topBulge, cx + rx * 0.98f, cy + ry * 0.08f)
        cubicTo(cx + rx * 0.94f, cy + ry * 0.86f * botBulge, cx + rx * 0.34f, cy + ry * 1.04f, cx - rx * 0.14f, cy + ry * 0.92f)
        cubicTo(cx - rx * 0.62f, cy + ry * 0.82f, cx - rx * 1.00f, cy + ry * 0.68f * botBulge, cx - rx * 0.96f, cy - ry * 0.06f)
        close()
    }
}

private fun DrawScope.drawPotatoAndFunctionCard(
    node: RootNodeLayout,
    painter: Painter?,
    appear: Float,
    isNight: Boolean,
    uiScale: Float,
    density: Float,
    textMeasurer: TextMeasurer,
) {
    val slideX = (1f - appear) * 14f * density
    val cx = node.noduleX + slideX
    val cy = node.cardCenterY
    val rx = ((node.cardRightX - node.cardLeftX) * 0.5f) * appear
    val ry = node.cardHalfHeightPx * appear
    if (rx <= 2f || ry <= 2f) return

    val center = Offset(cx, cy)
    val potatoPath = buildOrganicPotatoPath(center, rx, ry, node.shapeVariant)
    val shadowPath = buildOrganicPotatoPath(Offset(cx, cy + 4.5f * density), rx, ry, node.shapeVariant)
    val lipPath = buildOrganicPotatoPath(Offset(cx, cy + 2.5f * density), rx, ry, node.shapeVariant)

    rotate(degrees = node.tiltDeg, pivot = center) {
        // 1. 底部投影与立体厚度边
        drawPath(path = shadowPath, color = Color.Black.copy(alpha = (if (isNight) 0.34f else 0.22f) * appear))
        drawPath(path = lipPath, color = (if (isNight) Color(0xFF6B4C27) else Color(0xFF8C5F29)).copy(alpha = appear))

        // 2. 温润低突兀暖土金主体（融入土系色调而非刺眼荧光）
        val topColor = if (isNight) Color(0xFFB88C54) else Color(0xFFD6A45B)
        val baseColor = if (isNight) Color(0xFF9F7540) else Color(0xFFBD8A43)
        drawPath(
            path = potatoPath,
            brush = Brush.verticalGradient(colors = listOf(topColor, baseColor), startY = cy - ry, endY = cy + ry),
            alpha = appear,
        )

        // 3. 按钮土豆外侧柔和白光晕 + 白色外轮廓 + 艺术芽眼点缀
        drawPath(
            path = potatoPath,
            color = Color.White.copy(alpha = 0.20f * appear),
            style = Stroke(width = 5.2f * density),
        )
        drawPath(
            path = potatoPath,
            color = Color.White.copy(alpha = (if (isNight) 0.84f else 0.94f) * appear),
            style = Stroke(width = 2.4f * density),
        )
        drawPotatoEyes(
            center = center,
            rx = rx,
            ry = ry,
            variant = node.shapeVariant,
            isButton = true,
            isNight = isNight,
            density = density,
            alpha = 0.38f * appear,
        )
    }

    // 4. 按钮内部：居中 XML 矢量图 + 极小标题（宽度不超过图标宽度的一半），无外部解释文字
    if (appear > 0.28f) {
        val contentAlpha = ((appear - 0.28f) / 0.72f).coerceIn(0f, 1f)
        val iconTint = if (isNight) Color(0xFF1F140A) else Color(0xFF281809)
        val iconSizePx = 35f * uiScale * density
        val maxLabelWidthPx = iconSizePx * 0.49f

        val displayLabel = if (node.id == RootFruitId.ADMIN) {
            com.nongyu.appplus.shell.state.AdminEntryPoint.entryLabel
        } else {
            node.id.label
        }
        var labelSp = 5.6f * uiScale
        var titleLayout = textMeasurer.measure(
            text = displayLabel,
            style = TextStyle(
                color = iconTint,
                fontSize = labelSp.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        while (titleLayout.size.width > maxLabelWidthPx && labelSp > 2.8f) {
            labelSp *= (maxLabelWidthPx / titleLayout.size.width).coerceAtMost(0.92f)
            titleLayout = textMeasurer.measure(
                text = displayLabel,
                style = TextStyle(
                    color = iconTint,
                    fontSize = labelSp.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        val gapPx = 2f * density
        val totalContentHeight = iconSizePx + gapPx + titleLayout.size.height
        val iconTop = cy - totalContentHeight / 2f
        if (painter != null) {
            translate(left = cx - iconSizePx / 2f, top = iconTop) {
                with(painter) {
                    draw(size = Size(iconSizePx, iconSizePx), alpha = contentAlpha, colorFilter = ColorFilter.tint(iconTint))
                }
            }
        }
        drawText(
            textLayoutResult = titleLayout,
            topLeft = Offset(cx - titleLayout.size.width / 2f, iconTop + iconSizePx + gapPx),
            alpha = contentAlpha,
        )
    }
}
