package com.nongyu.appplus.explore.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.data.ExploreMapLoader
import com.nongyu.appplus.explore.data.ExploreRepository
import com.nongyu.appplus.explore.data.LoadedCampusMap
import com.nongyu.appplus.explore.logic.ExploreMapLogic
import com.nongyu.appplus.explore.logic.ExploreWaterfallLogic
import com.nongyu.appplus.explore.logic.WaterfallPlacement
import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory
import com.nongyu.appplus.explore.model.ExploreFeedSnapshot
import com.nongyu.appplus.explore.model.ExploreQueryState
import com.nongyu.appplus.explore.model.ExploreSortMode
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.data.CampusLocationProvider
import com.nongyu.appplus.profile.logic.CampusLocatorLogic
import com.nongyu.appplus.profile.model.CampusId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.hypot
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
    pendingNavigation: com.nongyu.appplus.shell.model.PageNavigationRequest? = null,
    onConsumeNavigation: (Long) -> Unit = {},
    onSubpageChange: (String?) -> Unit = {},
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
    val userDetailOpener = com.nongyu.appplus.design.LocalUserDetailOpener.current

    var snapshot by remember { mutableStateOf(ExploreFeedSnapshot(isLoading = true)) }
    var loadedCampusMap by remember { mutableStateOf<LoadedCampusMap?>(null) }
    var campusMapBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var campusLabel by remember { mutableStateOf(CampusId.YAAN.label) }
    var userAvatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var userInitial by remember { mutableStateOf("我") }

    var queryState by remember { mutableStateOf(ExploreQueryState()) }
    var searchInputText by remember { mutableStateOf("") }
    var showFilterPopover by remember { mutableStateOf(false) }
    var showComposerSheet by remember { mutableStateOf(false) }
    var showMeSheet by remember { mutableStateOf(false) }
    var showMeFriendsSheet by remember { mutableStateOf(false) }
    var showMeNewFriendsDialog by remember { mutableStateOf(false) }
    var showMeQrDialog by remember { mutableStateOf(false) }
    var showMeScanSheet by remember { mutableStateOf(false) }
    var showMeCreateGroupDialog by remember { mutableStateOf(false) }
    var showMeMessagesSheet by remember { mutableStateOf(false) }
    var receivedStatsKind by remember { mutableStateOf<ReceivedStatsKind?>(null) }

    LaunchedEffect(
        showComposerSheet,
        showMeSheet,
        showMeFriendsSheet,
        showMeNewFriendsDialog,
        showMeQrDialog,
        showMeScanSheet,
        showMeCreateGroupDialog,
        showMeMessagesSheet,
        receivedStatsKind,
    ) {
        onSubpageChange(
            when {
                showComposerSheet -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_COMPOSE
                showMeSheet && showMeFriendsSheet && showMeScanSheet ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_SCAN
                showMeSheet && showMeFriendsSheet && showMeQrDialog ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_QR
                showMeSheet && showMeFriendsSheet && showMeCreateGroupDialog ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CREATE_GROUP
                showMeSheet && showMeFriendsSheet && showMeNewFriendsDialog ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_NEW_FRIENDS
                showMeSheet && showMeFriendsSheet -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_FRIENDS
                showMeSheet && showMeMessagesSheet -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_MESSAGES
                showMeSheet && receivedStatsKind == ReceivedStatsKind.LIKES ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_LIKES
                showMeSheet && receivedStatsKind == ReceivedStatsKind.FAVORITES ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_FAVORITES
                showMeSheet && receivedStatsKind == ReceivedStatsKind.VIEWS ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_VIEWS
                showMeSheet -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME
                else -> null
            },
        )
    }

    LaunchedEffect(pendingNavigation?.id) {
        val nav = pendingNavigation ?: return@LaunchedEffect
        receivedStatsKind = null
        when (nav.targetPage) {
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE -> {
                showComposerSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeFriendsSheet = false
                showMeMessagesSheet = false
                showMeSheet = false
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_COMPOSE -> {
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeFriendsSheet = false
                showMeMessagesSheet = false
                showMeSheet = false
                showComposerSheet = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME -> {
                showComposerSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeFriendsSheet = false
                showMeMessagesSheet = false
                showMeSheet = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_FRIENDS -> {
                showComposerSheet = false
                showMeMessagesSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeSheet = true
                showMeFriendsSheet = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_NEW_FRIENDS -> {
                showComposerSheet = false
                showMeMessagesSheet = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeSheet = true
                showMeFriendsSheet = true
                showMeNewFriendsDialog = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_QR -> {
                showComposerSheet = false
                showMeMessagesSheet = false
                showMeNewFriendsDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeSheet = true
                showMeFriendsSheet = true
                showMeQrDialog = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_SCAN -> {
                showComposerSheet = false
                showMeMessagesSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeCreateGroupDialog = false
                showMeSheet = true
                showMeFriendsSheet = true
                showMeScanSheet = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CREATE_GROUP -> {
                showComposerSheet = false
                showMeMessagesSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeSheet = true
                showMeFriendsSheet = true
                showMeCreateGroupDialog = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_MESSAGES -> {
                showComposerSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeFriendsSheet = false
                showMeSheet = true
                showMeMessagesSheet = true
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_LIKES,
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_FAVORITES,
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_VIEWS -> {
                showComposerSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeFriendsSheet = false
                showMeMessagesSheet = false
                showMeSheet = true
                receivedStatsKind = when (nav.targetPage) {
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_LIKES -> ReceivedStatsKind.LIKES
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_FAVORITES -> ReceivedStatsKind.FAVORITES
                    else -> ReceivedStatsKind.VIEWS
                }
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_USER -> {
                val targetUid = nav.targetPage.substringAfter("?id=", "").toLongOrNull() ?: 570L
                userDetailOpener?.invoke(targetUid, null)
            }
        }
        onConsumeNavigation(nav.id)
    }

    var phase by remember { mutableStateOf(ExplorePhase.MAP_FADE_IN) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val mapAlpha = remember { Animatable(0f) }
    val mapScale = remember { Animatable(0.94f) }
    val dotReveal = remember { Animatable(0f) }
    val radarWave1 = remember { Animatable(0f) }
    val radarWave2 = remember { Animatable(0f) }
    val radarWave3 = remember { Animatable(0f) }
    val feedScrollState = rememberScrollState()

    // 搜索防抖：停顿 280ms 后更新查询条件拉取 GET /feed
    LaunchedEffect(searchInputText) {
        delay(280)
        if (queryState.searchQuery != searchInputText) {
            queryState = queryState.copy(searchQuery = searchInputText)
        }
    }

    // 0. 后台拉取 GET /feed 首屏（进入时与筛选/搜索变更时刷新，不打断雷达）
    LaunchedEffect(reloadNonce, queryState) {
        snapshot = snapshot.copy(isLoading = true, isLoadingMore = false, errorMessage = null)
        snapshot = ExploreRepository.load(context, queryState)
        feedScrollState.scrollTo(0)
    }

    // 0c. 滑动到底部自动按 next 游标续拉下一页（用 snapshotFlow 避免 isLoadingMore 变更取消自身协程）
    val loadThresholdPx = with(density) { 240.dp.toPx() }.roundToInt()
    LaunchedEffect(reloadNonce, queryState) {
        snapshotFlow {
            Triple(
                feedScrollState.value,
                feedScrollState.maxValue,
                phase == ExplorePhase.CARDS_MORPH,
            )
        }.collect { (scrollVal, maxVal, morphed) ->
            val next = snapshot.nextCursor
            if (morphed &&
                snapshot.hasMore &&
                !snapshot.isLoading &&
                !snapshot.isLoadingMore &&
                next != null &&
                maxVal > 0 &&
                scrollVal >= maxVal - loadThresholdPx
            ) {
                snapshot = snapshot.copy(isLoadingMore = true)
                val page = ExploreRepository.load(context, queryState, cursor = next)
                if (page.errorMessage == null) {
                    val existingIds = snapshot.items.asSequence().map { it.id }.toHashSet()
                    val appended = page.items.filterNot { existingIds.contains(it.id) }
                    snapshot = snapshot.copy(
                        items = snapshot.items + appended,
                        nextCursor = page.nextCursor,
                        hasMore = page.hasMore && appended.isNotEmpty(),
                        isLoadingMore = false,
                    )
                } else {
                    snapshot = snapshot.copy(isLoadingMore = false)
                }
            }
        }
    }

    // 0b. 异步加载对应校区的 publish 底图 + 用户头像/校区标签
    LaunchedEffect(reloadNonce) {
        withContext(Dispatchers.IO) {
            val detected = CampusLocationProvider.detectCampus(context)
            campusLabel = CampusLocatorLogic.weatherQueryCampus(detected).label
            NetHolder.api(context).meNongyu()
            val cachedProfile = NetHolder.profileStore(context).read()
            val display = cachedProfile?.nickname?.trim().orEmpty()
                .ifEmpty { cachedProfile?.name?.trim().orEmpty() }
            if (display.isNotEmpty()) {
                userInitial = display.take(1)
            }
            val avatarUrl = cachedProfile?.avatarUrl?.trim().orEmpty()
            if (avatarUrl.isNotEmpty() && userAvatarBitmap == null) {
                com.nongyu.appplus.profile.data.AvatarImageLoader.load(context, avatarUrl)
                    ?.asImageBitmap()
                    ?.let { bmp -> userAvatarBitmap = bmp }
            }
        }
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

    val filteredItems = snapshot.items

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
        val topOffsetPx = with(density) { 12.dp.toPx() }
        var headerHeightPx by remember { mutableIntStateOf(with(density) { 124.dp.toPx() }.roundToInt()) }
        val middleTopPx = headerHeightPx.toFloat()
        val middleTopDp = with(density) { headerHeightPx.toDp() }
        val middleBottomDp = 92.dp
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

        val maxContentHeightDp: Dp = remember(placements, maxHeight, middleTopDp) {
            val maxBottomPx = placements.maxOfOrNull { it.yPx + it.heightPx } ?: 0f
            val minViewportDp = (maxHeight - middleTopDp - middleBottomDp).coerceAtLeast(160.dp)
            val hDp = with(density) { maxBottomPx.toDp() } + 52.dp
            if (hDp > minViewportDp) hDp else minViewportDp
        }

        if (showDotsOrCards) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isCardMorphed) {
                            Modifier
                                .padding(top = middleTopDp, bottom = middleBottomDp)
                                .clipToBounds()
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                .drawWithContent {
                                    drawContent()
                                    val h = size.height
                                    if (h > 0f) {
                                        val topFade = 24.dp.toPx().coerceAtMost(h * 0.25f)
                                        val bottomFade = 28.dp.toPx().coerceAtMost(h * 0.25f)
                                        val topStop = (topFade / h).coerceIn(0.01f, 0.45f)
                                        val bottomStop = (1f - bottomFade / h).coerceIn(0.55f, 0.99f)
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0f to Color.Transparent,
                                                topStop to Color.Black,
                                                bottomStop to Color.Black,
                                                1f to Color.Transparent,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                }
                        } else {
                            Modifier
                        },
                    )
                    .verticalScroll(feedScrollState),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxContentHeightDp),
                ) {
                    if (placements.isNotEmpty()) {
                        placements.forEachIndexed { idx, place ->
                            val mapPt = cardMapPoints.getOrNull(idx % cardMapPoints.size.coerceAtLeast(1))
                                ?: (place.centerXPx to (place.centerYPx + middleTopPx))
                            val targetScreenCenterY = place.centerYPx + middleTopPx
                            val dotCenterX = mapPt.first + (place.centerXPx - mapPt.first) * zoomProgress
                            val dotCenterYScreen = mapPt.second + (targetScreenCenterY - mapPt.second) * zoomProgress
                            val dotCenterY = if (isCardMorphed) dotCenterYScreen - middleTopPx else dotCenterYScreen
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
                        if (isCardMorphed && (snapshot.isLoadingMore || !snapshot.hasMore)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp),
                            ) {
                                Text(
                                    text = if (snapshot.isLoadingMore) "正在加载更多..." else "已经到底啦",
                                    color = subColor.copy(alpha = 0.72f),
                                    fontSize = (11.5f * uiScale).sp,
                                )
                            }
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

        // 顶部两行导航（第一行：标题+校区 | 缩小设置+用户头像；第二行：搜索输入栏+筛选小框按钮）
        val headerAlpha by animateFloatAsState(
            targetValue = if (isCardMorphed) 1f else 0f,
            animationSpec = tween(380),
            label = "exploreHeaderAlpha",
        )
        if (headerAlpha > 0.01f) {
            val inputBg = if (isNight) Color(0xFF212B25) else Color(0xFFEAF0EC)
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(headerAlpha)
                        .onSizeChanged { size ->
                            if (size.height > 0 && size.height != headerHeightPx) {
                                headerHeightPx = size.height
                            }
                        }
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // 第一行：探索校园 + 校区胶囊 | 缩小设置图标 + 用户头像「我」
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "探索校园",
                                color = titleColor,
                                fontSize = (20f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.12f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = campusLabel,
                                    color = accent,
                                    fontSize = (11f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // 缩小后的「设置」图标按钮（放在头像左侧）
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, CircleShape)
                                    .clickable { showTextToast(context, "探索与活动设置页（下一步接入）") },
                                contentAlignment = Alignment.Center,
                            ) {
                                SettingsGlyph(tint = subColor, modifier = Modifier.size(14.dp))
                            }

                            // 头像「我」入口（放在最右侧，复用通用 UserAvatar 组件）
                            com.nongyu.appplus.design.UserAvatar(
                                avatarUrl = null,
                                userId = null,
                                clickAble = true,
                                size = 34.dp,
                                borderColor = accent,
                                borderWidth = 1.5.dp,
                                containerColor = accent,
                                contentColor = Color.White,
                                preloadedBitmap = userAvatarBitmap,
                                onClick = {
                                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                        com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME,
                                    )
                                },
                            )
                        }
                    }

                    // 第二行：常驻搜索输入栏 + 融合筛选按钮
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(inputBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SearchGlyph(tint = subColor, modifier = Modifier.size(15.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (searchInputText.isEmpty()) {
                                    Text(
                                        text = "搜索帖子、通知、二课活动...",
                                        color = subColor.copy(alpha = 0.72f),
                                        fontSize = (12.5f * uiScale).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = searchInputText,
                                    onValueChange = { searchInputText = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(accent),
                                    textStyle = TextStyle(
                                        color = titleColor,
                                        fontSize = (12.5f * uiScale).sp,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (searchInputText.isNotEmpty()) {
                                CloseGlyph(
                                    tint = subColor,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .clickable { searchInputText = "" },
                                )
                            }
                        }

                        val activeFilters = queryState.activeFilterCount
                        val filterActive = activeFilters > 0 || showFilterPopover
                        Row(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (filterActive) accent else cardBg)
                                .border(
                                    1.dp,
                                    if (filterActive) accent else cardBorder,
                                    RoundedCornerShape(14.dp),
                                )
                                .clickable { showFilterPopover = !showFilterPopover }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            FilterGlyph(
                                tint = if (filterActive) Color.White else titleColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (activeFilters > 0) "筛选 $activeFilters" else "筛选",
                                color = if (filterActive) Color.White else titleColor,
                                fontSize = (12.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // 筛选小型弹窗（不影响主布局，点击外层或任意处自动消失）
                if (showFilterPopover) {
                    Popup(
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(
                            x = with(density) { (-16).dp.roundToPx() },
                            y = headerHeightPx,
                        ),
                        onDismissRequest = { showFilterPopover = false },
                        properties = PopupProperties(focusable = true),
                    ) {
                        ExploreFilterPopover(
                            queryState = queryState,
                            uiScale = uiScale,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            onSelectCategory = { cat -> queryState = queryState.copy(category = cat) },
                            onSelectSort = { sort -> queryState = queryState.copy(sort = sort) },
                            onTogglePinned = { queryState = queryState.copy(onlyPinned = !queryState.onlyPinned) },
                            onReset = {
                                queryState = ExploreQueryState(searchQuery = searchInputText)
                            },
                            onDone = { showFilterPopover = false },
                        )
                    }
                }

                // 右下角圆形悬浮发帖按钮（无文字）
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 104.dp)
                        .size(52.dp)
                        .alpha(headerAlpha)
                        .clip(CircleShape)
                        .background(accent)
                        .clickable {
                            com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                com.nongyu.appplus.shell.model.AppPageId.EXPLORE_COMPOSE,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    PlusGlyph(tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }

        if (showMeSheet) {
            ExploreMeSheet(
                uiScale = uiScale,
                isNight = isNight,
                campusLabel = campusLabel,
                initialAvatar = userAvatarBitmap,
                showFriendsSheet = showMeFriendsSheet,
                onOpenFriends = {
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_FRIENDS,
                    )
                },
                onCloseFriends = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                showNewFriendsDialog = showMeNewFriendsDialog,
                onOpenNewFriends = {
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_NEW_FRIENDS,
                    )
                },
                onCloseNewFriends = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                showQrDialog = showMeQrDialog,
                onOpenQr = {
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_QR,
                    )
                },
                onCloseQr = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                showScanSheet = showMeScanSheet,
                onOpenScan = {
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_SCAN,
                    )
                },
                onCloseScan = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                showCreateGroupDialog = showMeCreateGroupDialog,
                onOpenCreateGroup = {
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CREATE_GROUP,
                    )
                },
                onCloseCreateGroup = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                showMessagesSheet = showMeMessagesSheet,
                onOpenMessages = {
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_MESSAGES,
                    )
                },
                onCloseMessages = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                receivedStatsKind = receivedStatsKind,
                onOpenReceivedStats = { kind ->
                    val target = when (kind) {
                        ReceivedStatsKind.LIKES -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_LIKES
                        ReceivedStatsKind.FAVORITES -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_FAVORITES
                        ReceivedStatsKind.VIEWS -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_VIEWS
                    }
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(target)
                },
                onCloseReceivedStats = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
            )
        }

        if (showMeScanSheet) {
            ExploreMeScanSheet(
                uiScale = uiScale,
                isNight = isNight,
                onCompleted = { reloadNonce++ },
                onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
            )
        }

        if (showComposerSheet) {
            ExpandingComposerOverlay(
                containerWidthPx = containerWidthPx,
                containerHeightPx = containerHeightPx,
                accent = accent,
                targetBg = if (isNight) Color(0xFF101914) else Color(0xFFF4F7F5),
                uiScale = uiScale,
                isNight = isNight,
                onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
                onPublished = {
                    reloadNonce++
                    com.nongyu.appplus.shell.state.PageNavigator.goBack()
                },
            )
        }
    }
}

@Composable
private fun ExpandingComposerOverlay(
    containerWidthPx: Float,
    containerHeightPx: Float,
    accent: Color,
    targetBg: Color,
    uiScale: Float,
    isNight: Boolean,
    onDismiss: () -> Unit,
    onPublished: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val expand = remember { Animatable(0f) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        expand.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }

    val closeWithShrink: (afterShrink: () -> Unit) -> Unit = { afterShrink ->
        if (!isClosing) {
            isClosing = true
            scope.launch {
                expand.animateTo(0f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
                afterShrink()
            }
        }
    }

    val p = expand.value
    val fullW = containerWidthPx.coerceAtLeast(1f)
    val fullH = containerHeightPx.coerceAtLeast(1f)
    val startR = with(density) { 26.dp.toPx() }
    val centerX = fullW - with(density) { 18.dp.toPx() } - startR
    val centerY = fullH - with(density) { 104.dp.toPx() } - startR
    val endR = hypot(centerX.toDouble(), centerY.toDouble()).toFloat() + 16f
    val curR = startR + (endR - startR) * p

    val curBg = lerp(accent, targetBg, ((p - 0.10f) / 0.50f).coerceIn(0f, 1f))
    val contentAlpha = ((p - 0.28f) / 0.72f).coerceIn(0f, 1f)
    val revealShape = GenericShape { _, _ ->
        addOval(
            Rect(
                left = centerX - curR,
                top = centerY - curR,
                right = centerX + curR,
                bottom = centerY + curR,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (p < 0.995f) Modifier.clip(revealShape) else Modifier)
            .background(curBg),
    ) {
        if (contentAlpha > 0.02f) {
            Box(modifier = Modifier.alpha(contentAlpha)) {
                ExplorePostComposerSheet(
                    uiScale = uiScale,
                    isNight = isNight,
                    onDismiss = { closeWithShrink(onDismiss) },
                    onPublished = { closeWithShrink(onPublished) },
                    bottomPaddingDp = 96,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExploreFilterPopover(
    queryState: ExploreQueryState,
    uiScale: Float,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    onSelectCategory: (ExploreCategory) -> Unit,
    onSelectSort: (ExploreSortMode) -> Unit,
    onTogglePinned: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        shadowElevation = 12.dp,
        modifier = Modifier
            .width(292.dp)
            .border(1.dp, cardBorder, RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "内容来源",
                    color = subColor,
                    fontSize = (11f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ExploreCategory.entries.forEach { cat ->
                        val active = cat == queryState.category
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) accent else subColor.copy(alpha = 0.09f))
                                .clickable { onSelectCategory(cat) }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = cat.label,
                                color = if (active) Color.White else titleColor,
                                fontSize = (12f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "排序与置顶",
                    color = subColor,
                    fontSize = (11f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ExploreSortMode.entries.forEach { mode ->
                        val active = mode == queryState.sort
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent.copy(alpha = 0.14f) else subColor.copy(alpha = 0.08f))
                                .clickable { onSelectSort(mode) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) accent else titleColor,
                                fontSize = (11.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (queryState.onlyPinned) accent.copy(alpha = 0.14f)
                                else subColor.copy(alpha = 0.08f),
                            )
                            .clickable(onClick = onTogglePinned)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "仅看置顶",
                            color = if (queryState.onlyPinned) accent else titleColor,
                            fontSize = (11.5f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "重置",
                    color = subColor,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onReset)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .clickable(onClick = onDone)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "完成",
                        color = Color.White,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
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

private data class CategoryPalette(
    val badgeBg: Color,
    val badgeFg: Color,
    val coverGradient: List<Color>,
)

private fun categoryPalette(
    category: ExploreCategory,
    isNight: Boolean,
    accent: Color,
): CategoryPalette = when (category) {
    ExploreCategory.NOTICE -> CategoryPalette(
        badgeBg = Color(0xFFFFF3E5),
        badgeFg = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B),
        coverGradient = listOf(Color(0xFFE67E22), Color(0xFFF39C12)),
    )
    ExploreCategory.POST -> CategoryPalette(
        badgeBg = Color(0xFFEAF2FF),
        badgeFg = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB),
        coverGradient = listOf(Color(0xFF2563EB), Color(0xFF38BDF8)),
    )
    ExploreCategory.ACTIVITY -> CategoryPalette(
        badgeBg = Color(0xFFF3E8FF),
        badgeFg = if (isNight) Color(0xFFA78BFA) else Color(0xFF7C3AED),
        coverGradient = listOf(Color(0xFF7C3AED), Color(0xFFA855F7)),
    )
    ExploreCategory.SECOND_CLASS, ExploreCategory.ALL -> CategoryPalette(
        badgeBg = accent.copy(alpha = 0.14f),
        badgeFg = accent,
        coverGradient = listOf(accent, Color(0xFF34A87B)),
    )
}

@Composable
internal fun ExploreCardContent(
    item: ExploreCardItem,
    uiScale: Float,
    isNight: Boolean,
    cardBg: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
) {
    val palette = categoryPalette(item.category, isNight, accent)
    val badgeBg = palette.badgeBg
    val badgeFg = palette.badgeFg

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
                    .background(Brush.linearGradient(palette.coverGradient))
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

        // 审核状态徽标：仅 pending / rejected 显示；published 或空一律不显示
        val reviewLabel = when (item.reviewStatus) {
            "pending" -> "待审"
            "rejected" -> "驳回"
            else -> null
        }
        if (reviewLabel != null) {
            val reviewColor = if (item.reviewStatus == "rejected") {
                Color(0xFFC94A4A)
            } else {
                Color(0xFFE0A030)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(reviewColor.copy(alpha = if (isNight) 0.22f else 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = reviewLabel,
                        color = reviewColor,
                        fontSize = (10f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (item.reviewStatus == "rejected" && !item.moderationReason.isNullOrBlank()) {
                    Text(
                        text = item.moderationReason.orEmpty(),
                        color = subColor,
                        fontSize = (9.5f * uiScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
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

@Composable
private fun SearchGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.13f
        val r = size.minDimension * 0.30f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color = tint, radius = r, center = center, style = Stroke(width = sw))
        drawLine(
            color = tint,
            start = Offset(center.x + r * 0.72f, center.y + r * 0.72f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun CloseGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.14f
        val pad = size.minDimension * 0.22f
        drawLine(
            color = tint,
            start = Offset(pad, pad),
            end = Offset(size.width - pad, size.height - pad),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(size.width - pad, pad),
            end = Offset(pad, size.height - pad),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun PlusGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.15f
        val pad = size.minDimension * 0.18f
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawLine(color = tint, start = Offset(cx, pad), end = Offset(cx, size.height - pad), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(pad, cy), end = Offset(size.width - pad, cy), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
private fun FilterGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.13f
        val y1 = size.height * 0.28f
        val y2 = size.height * 0.72f
        drawLine(color = tint, start = Offset(size.width * 0.12f, y1), end = Offset(size.width * 0.88f, y1), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color = tint, start = Offset(size.width * 0.12f, y2), end = Offset(size.width * 0.88f, y2), strokeWidth = sw, cap = StrokeCap.Round)
        drawCircle(color = tint, radius = size.minDimension * 0.11f, center = Offset(size.width * 0.66f, y1))
        drawCircle(color = tint, radius = size.minDimension * 0.11f, center = Offset(size.width * 0.34f, y2))
    }
}

@Composable
private fun SettingsGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sw = size.minDimension * 0.13f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outer = size.minDimension * 0.42f
        val inner = size.minDimension * 0.24f
        drawCircle(color = tint, radius = inner, center = Offset(cx, cy), style = Stroke(width = sw))
        for (i in 0 until 6) {
            val rad = Math.toRadians(i * 60.0)
            val cosA = kotlin.math.cos(rad).toFloat()
            val sinA = kotlin.math.sin(rad).toFloat()
            drawLine(
                color = tint,
                start = Offset(cx + cosA * inner * 1.15f, cy + sinA * inner * 1.15f),
                end = Offset(cx + cosA * outer, cy + sinA * outer),
                strokeWidth = sw,
                cap = StrokeCap.Round,
            )
        }
    }
}
