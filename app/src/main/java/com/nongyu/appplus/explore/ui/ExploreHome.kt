package com.nongyu.appplus.explore.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.explore.data.ExploreMapLoader
import com.nongyu.appplus.explore.data.ExploreRepository
import com.nongyu.appplus.explore.data.LoadedCampusMap
import com.nongyu.appplus.explore.logic.ExploreMapLogic
import com.nongyu.appplus.explore.logic.ExploreWaterfallLogic
import com.nongyu.appplus.explore.logic.WaterfallPlacement
import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory
import com.nongyu.appplus.explore.model.ExploreFeedSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class ExplorePhase {
    MAP_FADE_IN,
    RADAR_SCAN,
    DOTS_FOUND,
    MAP_ZOOM,
    CARDS_MORPH,
}

/**
 * 探索页（第 1 步基本框架）：
 * 1. 进入即异步加载真实数据源（不立即显示卡片）；
 * 2. 学校地图轮廓淡入 → 探索位发出雷达波 → 雷达点锚定瀑布流坐标 → 放大地图 → 点变等宽不等高流动式卡片。
 */
@Composable
fun ExploreHome(
    uiScale: Float,
    isNight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val colors = NongyuTheme.colors
    val accent = colors.brand.colorBrand
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline

    var snapshot by remember { mutableStateOf(ExploreFeedSnapshot(isLoading = true)) }
    var loadedCampusMap by remember { mutableStateOf<LoadedCampusMap?>(null) }
    var campusMapBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var selectedCategory by remember { mutableStateOf(ExploreCategory.ALL) }
    var phase by remember { mutableStateOf(ExplorePhase.MAP_FADE_IN) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val mapAlpha = remember { Animatable(0f) }
    val mapScale = remember { Animatable(0.94f) }
    val dotReveal = remember { Animatable(0f) }
    val radarWave1 = remember { Animatable(0f) }
    val radarWave2 = remember { Animatable(0f) }
    val radarWave3 = remember { Animatable(0f) }

    // 0. 进入探索页即启动后台异步拉取（此时不显示卡片）
    LaunchedEffect(reloadNonce) {
        snapshot = ExploreFeedSnapshot(isLoading = true)
        snapshot = ExploreRepository.load(context)
    }

    // 0b. 优先读取本地持久化底图，本地不存在时才向服务器 publish 请求并长期保存
    LaunchedEffect(reloadNonce) {
        if (loadedCampusMap == null) {
            ExploreMapLoader.loadOrFetch(context)?.let { loaded ->
                loadedCampusMap = loaded
                campusMapBitmap = loaded.bitmap.asImageBitmap()
            }
        }
    }

    // 1 → 2 → 3 → 4 → 5/6 编排动画
    LaunchedEffect(reloadNonce) {
        phase = ExplorePhase.MAP_FADE_IN
        mapAlpha.snapTo(0f)
        mapScale.snapTo(0.94f)
        dotReveal.snapTo(0f)
        radarWave1.snapTo(0f)
        radarWave2.snapTo(0f)
        radarWave3.snapTo(0f)

        // 1. 地图轮廓淡入
        launch { mapAlpha.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        launch { mapScale.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        delay(480)

        // 2. 从探索位置发出 3 道雷达波
        phase = ExplorePhase.RADAR_SCAN
        launch { radarWave1.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
        launch {
            delay(220)
            radarWave2.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
        launch {
            delay(440)
            radarWave3.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
        }
        delay(420)

        // 3. 雷达扫到点（只落在真实校区轮廓内部）
        phase = ExplorePhase.DOTS_FOUND
        launch { dotReveal.animateTo(1f, tween(420, easing = FastOutSlowInEasing)) }
        delay(620)

        // 4. 地图围绕中心放大（非卡片散点随地图放大外扩，卡片点顺滑向目标位置集中）
        phase = ExplorePhase.MAP_ZOOM
        launch { mapScale.animateTo(1.85f, tween(760, easing = FastOutSlowInEasing)) }
        launch { mapAlpha.animateTo(0.16f, tween(760, easing = FastOutSlowInEasing)) }
        delay(640)

        // 5 & 6. 点变形为内容卡片，进入流动式页面
        phase = ExplorePhase.CARDS_MORPH
    }

    val filteredItems = remember(snapshot.items, selectedCategory) {
        ExploreWaterfallLogic.filterByCategory(snapshot.items, selectedCategory)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (isNight) Color(0xFF101914) else Color(0xFFF4F7F5)),
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val containerHeightPx = with(density) { maxHeight.toPx() }
        val hPadPx = with(density) { 14.dp.toPx() }
        val colGapPx = with(density) { 12.dp.toPx() }
        val rowGapPx = with(density) { 12.dp.toPx() }
        val topOffsetPx = with(density) { 118.dp.toPx() }
        val colWidthDp = ((maxWidth - 28.dp - 12.dp) / 2f).coerceAtLeast(100.dp)

        var placements by remember { mutableStateOf<List<WaterfallPlacement>>(emptyList()) }

        // 离屏测量真实卡片高度（仅在异步数据返回后测量，不阻塞前置地图与雷达）
        if (filteredItems.isNotEmpty() && containerWidthPx > 0f) {
            SubcomposeLayout(modifier = Modifier.alpha(0f)) { constraints ->
                val colW = ((containerWidthPx - hPadPx * 2f - colGapPx) / 2f).roundToInt().coerceAtLeast(1)
                val itemConstraints = Constraints(
                    minWidth = colW,
                    maxWidth = colW,
                    minHeight = 0,
                    maxHeight = Constraints.Infinity,
                )
                val heights = filteredItems.mapIndexed { idx, item ->
                    val measurables = subcompose("probe_${item.id}_$idx") {
                        ExploreCardContent(
                            item = item,
                            uiScale = uiScale,
                            isNight = isNight,
                            cardBg = cardBg,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                        )
                    }
                    measurables.firstOrNull()?.measure(itemConstraints)?.height?.toFloat() ?: 120f
                }
                val computed = ExploreWaterfallLogic.layoutTwoColumns(
                    items = filteredItems,
                    cardHeightsPx = heights,
                    containerWidthPx = containerWidthPx,
                    horizontalPaddingPx = hPadPx,
                    columnGapPx = colGapPx,
                    rowGapPx = rowGapPx,
                    topOffsetPx = topOffsetPx,
                )
                if (placements != computed) {
                    placements = computed
                }
                layout(0, 0) {}
            }
        } else if (filteredItems.isEmpty() && placements.isNotEmpty()) {
            placements = emptyList()
        }

        // 1 & 4. 学校地图底图（按校区请求 publish/map_model-{campus}.jpeg）
        ExploreCampusMap(
            mapBitmap = campusMapBitmap,
            alpha = mapAlpha.value,
            scale = mapScale.value,
            isNight = isNight,
        )

        // 2. 从底部「探索」位置发出的雷达波
        if (phase != ExplorePhase.CARDS_MORPH) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width * 0.68f, size.height - 46.dp.toPx())
                val maxRadius = size.height * 0.95f
                listOf(radarWave1.value, radarWave2.value, radarWave3.value).forEach { p ->
                    if (p > 0.01f && p < 0.99f) {
                        val r = maxRadius * p
                        val waveAlpha = (1f - p) * 0.65f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Transparent, accent.copy(alpha = waveAlpha * 0.28f)),
                                center = origin,
                                radius = r,
                            ),
                            center = origin,
                            radius = r,
                        )
                        drawCircle(
                            color = accent.copy(alpha = waveAlpha),
                            center = origin,
                            radius = r,
                            style = Stroke(width = 2.2.dp.toPx()),
                        )
                    }
                }
            }
        }

        // 3 → 5 → 6. 流动式瀑布流内容层（点变形为等宽不等高卡片）
        val showDotsOrCards = phase.ordinal >= ExplorePhase.DOTS_FOUND.ordinal
        val isCardMorphed = phase == ExplorePhase.CARDS_MORPH
        val zoomProgress = ((mapScale.value - 1f) / (1.85f - 1f)).coerceIn(0f, 1f)
        val fitRect = remember(containerWidthPx, containerHeightPx, campusMapBitmap) {
            ExploreMapLogic.computeFitRect(
                containerWidth = containerWidthPx,
                containerHeight = containerHeightPx,
                imageWidth = campusMapBitmap?.width ?: 0,
                imageHeight = campusMapBitmap?.height ?: 0,
            )
        }
        val cardDotCount = if (placements.isNotEmpty()) placements.size.coerceAtMost(12) else 6
        val ambientDotCount = 10
        val allMapPoints = remember(fitRect, loadedCampusMap, cardDotCount) {
            val loaded = loadedCampusMap
            if (loaded != null) {
                ExploreMapLogic.pickUniformPointsInMask(
                    cols = loaded.maskCols,
                    rows = loaded.maskRows,
                    occupied = loaded.occupiedMask,
                    count = cardDotCount + ambientDotCount,
                    rect = fitRect,
                )
            } else {
                ExploreMapLogic.uniformMapPoints(cardDotCount + ambientDotCount, fitRect)
            }
        }
        val (cardMapPoints, ambientMapPoints) = remember(allMapPoints, cardDotCount) {
            val total = allMapPoints.size
            val cardIdxSet = LinkedHashSet<Int>(cardDotCount)
            if (total > 0 && cardDotCount > 0) {
                for (k in 0 until cardDotCount) {
                    val idx = ((k + 0.5f) * total / cardDotCount).toInt().coerceIn(0, total - 1)
                    var probe = idx
                    while (cardIdxSet.contains(probe)) {
                        probe = (probe + 1) % total
                    }
                    cardIdxSet.add(probe)
                }
            }
            val cards = cardIdxSet.map { allMapPoints[it] }
            val ambients = allMapPoints.filterIndexed { index, _ -> !cardIdxSet.contains(index) }
            cards to ambients
        }

        // 其他非卡片点：保持在校区轮廓上分散，随地图中心放大同步外扩并淡出
        if (showDotsOrCards && !isCardMorphed && ambientMapPoints.isNotEmpty()) {
            val ambientAlpha = dotReveal.value * (1f - zoomProgress) * 0.68f
            if (ambientAlpha > 0.02f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ox = size.width * 0.5f
                    val oy = size.height * 0.5f
                    val radius = 4.2.dp.toPx() * (0.4f + 0.6f * dotReveal.value)
                    ambientMapPoints.forEach { (ax, ay) ->
                        val (zx, zy) = ExploreMapLogic.zoomedScatterPoint(
                            pointX = ax,
                            pointY = ay,
                            originX = ox,
                            originY = oy,
                            scale = mapScale.value,
                        )
                        drawCircle(
                            color = accent.copy(alpha = ambientAlpha * 0.28f),
                            radius = radius * 1.9f,
                            center = Offset(zx, zy),
                        )
                        drawCircle(
                            color = accent.copy(alpha = ambientAlpha),
                            radius = radius,
                            center = Offset(zx, zy),
                        )
                    }
                }
            }
        }

        val maxContentHeightDp: Dp = remember(placements, maxHeight) {
            val maxBottomPx = placements.maxOfOrNull { it.yPx + it.heightPx } ?: 0f
            val hDp = with(density) { maxBottomPx.toDp() } + 124.dp
            if (hDp > maxHeight) hDp else maxHeight
        }

        if (showDotsOrCards) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxContentHeightDp),
                ) {
                    if (placements.isNotEmpty()) {
                        placements.forEachIndexed { idx, place ->
                            val mapPt = cardMapPoints.getOrNull(idx % cardMapPoints.size.coerceAtLeast(1))
                                ?: (place.centerXPx to place.centerYPx)
                            val dotCenterX = mapPt.first + (place.centerXPx - mapPt.first) * zoomProgress
                            val dotCenterY = mapPt.second + (place.centerYPx - mapPt.second) * zoomProgress
                            MorphingExploreCard(
                                placement = place,
                                dotCenterXPx = dotCenterX,
                                dotCenterYPx = dotCenterY,
                                morphed = isCardMorphed,
                                uiScale = uiScale,
                                isNight = isNight,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                titleColor = titleColor,
                                subColor = subColor,
                                accent = accent,
                            )
                        }
                    } else if (!snapshot.isLoading && isCardMorphed) {
                        // 真实空态 / 错误态（不造假数据）
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 28.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = snapshot.errorMessage ?: "暂无探索内容",
                                color = titleColor,
                                fontSize = (14f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "点击重试重新扫描校园动态",
                                color = accent,
                                fontSize = (12.5f * uiScale).sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.clickable { reloadNonce++ },
                            )
                        }
                    } else if (snapshot.isLoading) {
                        // 异步尚未加载完成：在地图图片上均匀显示雷达落点，放大时向中心聚拢
                        val ox = containerWidthPx * 0.5f
                        val oy = containerHeightPx * 0.45f
                        cardMapPoints.forEach { (ax, ay) ->
                            val dotSize = 12.dp
                            val cx = ax + (ox - ax) * zoomProgress * 0.45f
                            val cy = ay + (oy - ay) * zoomProgress * 0.45f
                            val xPx = (cx - with(density) { dotSize.toPx() } / 2f).roundToInt()
                            val yPx = (cy - with(density) { dotSize.toPx() } / 2f).roundToInt()
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(xPx, yPx) }
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                        }
                    }
                }
            }
        }

        // 顶部探索标题与分类筛选栏（卡片成型后显现）
        val headerAlpha by animateFloatAsState(
            targetValue = if (isCardMorphed) 1f else 0f,
            animationSpec = tween(380),
            label = "exploreHeaderAlpha",
        )
        if (headerAlpha > 0.01f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(headerAlpha)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                (if (isNight) Color(0xFF101914) else Color(0xFFF4F7F5)).copy(alpha = 0.96f),
                                (if (isNight) Color(0xFF101914) else Color(0xFFF4F7F5)).copy(alpha = 0f),
                            ),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "探索校园",
                        color = titleColor,
                        fontSize = (20f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "重扫",
                        color = accent,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .clickable { reloadNonce++ }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExploreCategory.entries.forEach { cat ->
                        val active = cat == selectedCategory
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) accent else cardBg)
                                .border(
                                    width = 1.dp,
                                    color = if (active) accent else cardBorder,
                                    shape = CircleShape,
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = cat.label,
                                color = if (active) Color.White else subColor,
                                fontSize = (12f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MorphingExploreCard(
    placement: WaterfallPlacement,
    dotCenterXPx: Float,
    dotCenterYPx: Float,
    morphed: Boolean,
    uiScale: Float,
    isNight: Boolean,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
) {
    val density = LocalDensity.current
    val morphProgress by animateFloatAsState(
        targetValue = if (morphed) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "cardMorph",
    )
    val dotRadiusPx = with(density) { 6.dp.toPx() }
    val curLeftPx = (dotCenterXPx - dotRadiusPx) + (placement.xPx - (dotCenterXPx - dotRadiusPx)) * morphProgress
    val curTopPx = (dotCenterYPx - dotRadiusPx) + (placement.yPx - (dotCenterYPx - dotRadiusPx)) * morphProgress
    val curWidthPx = (dotRadiusPx * 2f) + (placement.widthPx - dotRadiusPx * 2f) * morphProgress
    val curHeightPx = (dotRadiusPx * 2f) + (placement.heightPx - dotRadiusPx * 2f) * morphProgress

    val left = with(density) { curLeftPx.toDp() }
    val top = with(density) { curTopPx.toDp() }
    val width = with(density) { curWidthPx.toDp() }
    val height = with(density) { curHeightPx.toDp() }
    val corner = (6f + 10f * morphProgress).dp
    val contentAlpha by animateFloatAsState(
        targetValue = if (morphed) 1f else 0f,
        animationSpec = tween(durationMillis = 320, delayMillis = 160),
        label = "cardContentAlpha",
    )

    Box(
        modifier = Modifier
            .offset(x = left, y = top)
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(corner))
            .background(if (morphed) cardBg else accent)
            .then(
                if (morphed) Modifier.border(1.dp, cardBorder, RoundedCornerShape(corner))
                else Modifier,
            ),
    ) {
        if (contentAlpha > 0.02f) {
            Box(modifier = Modifier.alpha(contentAlpha)) {
                ExploreCardContent(
                    item = placement.item,
                    uiScale = uiScale,
                    isNight = isNight,
                    cardBg = cardBg,
                    titleColor = titleColor,
                    subColor = subColor,
                    accent = accent,
                )
            }
        }
    }
}

@Composable
private fun ExploreCardContent(
    item: ExploreCardItem,
    uiScale: Float,
    isNight: Boolean,
    cardBg: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
) {
    val badgeBg = when (item.category) {
        ExploreCategory.NOTICE -> Color(0xFFFFF3E5)
        ExploreCategory.POST -> Color(0xFFEAF2FF)
        ExploreCategory.SECOND_CLASS -> accent.copy(alpha = 0.14f)
        ExploreCategory.ALL -> accent.copy(alpha = 0.14f)
    }
    val badgeFg = when (item.category) {
        ExploreCategory.NOTICE -> Color(0xFFC76A0B)
        ExploreCategory.POST -> Color(0xFF2463EB)
        ExploreCategory.SECOND_CLASS -> accent
        ExploreCategory.ALL -> accent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardBg)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (item.hasCoverBand) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (item.category == ExploreCategory.NOTICE) 48.dp else 66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            if (item.category == ExploreCategory.NOTICE) {
                                listOf(Color(0xFFE67E22), Color(0xFFF39C12))
                            } else {
                                listOf(accent, Color(0xFF34A87B))
                            },
                        ),
                    )
                    .padding(8.dp),
                contentAlignment = Alignment.BottomStart,
            ) {
                Text(
                    text = item.badgeText,
                    color = Color.White,
                    fontSize = (10.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isNight) badgeFg.copy(alpha = 0.22f) else badgeBg)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = item.badgeText,
                color = badgeFg,
                fontSize = (10f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            text = item.title,
            color = titleColor,
            fontSize = (13.5f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            lineHeight = (18f * uiScale).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (item.body.isNotBlank()) {
            Text(
                text = item.body,
                color = subColor,
                fontSize = (11.5f * uiScale).sp,
                lineHeight = (16.5f * uiScale).sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = item.metaLeft,
                color = subColor.copy(alpha = 0.78f),
                fontSize = (10f * uiScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.metaRight.isNotBlank()) {
                Text(
                    text = item.metaRight,
                    color = subColor.copy(alpha = 0.78f),
                    fontSize = (10f * uiScale).sp,
                )
            }
        }
    }
}
