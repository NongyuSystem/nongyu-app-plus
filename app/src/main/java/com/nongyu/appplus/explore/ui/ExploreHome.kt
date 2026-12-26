package com.nongyu.appplus.explore.ui

import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import com.nongyu.appplus.R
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
import com.nongyu.appplus.design.CardExpandCoordinator
import com.nongyu.appplus.design.CardExpandOrigin
import com.nongyu.appplus.design.rememberCardExpandBounds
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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreHome(
    uiScale: Float,
    isNight: Boolean = false,
    pendingNavigation: com.nongyu.appplus.shell.model.PageNavigationRequest? = null,
    onConsumeNavigation: (Long) -> Unit = {},
    onSubpageChange: (String?) -> Unit = {},
    onOpenSettings: () -> Unit = {},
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
    var meChatTarget by remember { mutableStateOf<ChatLaunchTarget?>(null) }
    var receivedStatsKind by remember { mutableStateOf<ReceivedStatsKind?>(null) }
    var myActivityMode by remember { mutableStateOf<MyActivityMode?>(null) }
    /** 正在查看的帖子 id；null 表示未打开帖子详情。 */
    var postDetailId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(
        showComposerSheet,
        showMeSheet,
        showMeFriendsSheet,
        showMeNewFriendsDialog,
        showMeQrDialog,
        showMeScanSheet,
        showMeCreateGroupDialog,
        showMeMessagesSheet,
        meChatTarget,
        receivedStatsKind,
        myActivityMode,
        postDetailId,
    ) {
        onSubpageChange(
            when {
                postDetailId != null ->
                    com.nongyu.appplus.shell.model.AppPageId.explorePostDetail(postDetailId!!)
                showComposerSheet -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_COMPOSE
                showMeSheet && meChatTarget != null ->
                    com.nongyu.appplus.shell.model.AppPageId.exploreMeChat(meChatTarget?.conversationId)
                showMeScanSheet ->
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
                showMeSheet && myActivityMode == MyActivityMode.MY_LIKES ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_LIKES
                showMeSheet && myActivityMode == MyActivityMode.MY_FAVORITES ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_FAVORITES
                showMeSheet && myActivityMode == MyActivityMode.MY_COMMENTS ->
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_COMMENTS
                showMeSheet -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME
                else -> null
            },
        )
    }

    LaunchedEffect(pendingNavigation?.id) {
        val nav = pendingNavigation ?: return@LaunchedEffect
        receivedStatsKind = null
        myActivityMode = null
        if (nav.targetPage != com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CHAT &&
            !nav.targetPage.startsWith("${com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CHAT}:")
        ) {
            meChatTarget = null
        }
        postDetailId = null
        if (nav.targetPage.startsWith(com.nongyu.appplus.shell.model.AppPageId.EXPLORE_POST)) {
            val targetPostId = nav.targetPage.substringAfterLast(':').toLongOrNull()
            if (targetPostId != null && targetPostId > 0L) {
                showComposerSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeFriendsSheet = false
                showMeMessagesSheet = false
                showMeSheet = false
                postDetailId = targetPostId
            }
            onConsumeNavigation(nav.id)
            return@LaunchedEffect
        }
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
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CHAT -> {
                showComposerSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeSheet = true
                if (meChatTarget == null) {
                    meChatTarget = ChatLaunchTarget()
                }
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
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_LIKES,
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_FAVORITES,
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_COMMENTS -> {
                showComposerSheet = false
                showMeNewFriendsDialog = false
                showMeQrDialog = false
                showMeScanSheet = false
                showMeCreateGroupDialog = false
                showMeFriendsSheet = false
                showMeMessagesSheet = false
                showMeSheet = true
                myActivityMode = when (nav.targetPage) {
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_LIKES -> MyActivityMode.MY_LIKES
                    com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_FAVORITES -> MyActivityMode.MY_FAVORITES
                    else -> MyActivityMode.MY_COMMENTS
                }
            }
            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_USER -> {
                val targetUid = nav.targetPage.substringAfter("?id=", "").toLongOrNull() ?: 570L
                userDetailOpener?.invoke(targetUid, null)
            }
            else -> {
                if (nav.targetPage.startsWith("${com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CHAT}:")) {
                    val cid = nav.targetPage
                        .removePrefix("${com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_CHAT}:")
                        .toLongOrNull()
                    showComposerSheet = false
                    showMeNewFriendsDialog = false
                    showMeQrDialog = false
                    showMeScanSheet = false
                    showMeCreateGroupDialog = false
                    showMeSheet = true
                    if (meChatTarget == null || (cid != null && meChatTarget?.conversationId != cid)) {
                        meChatTarget = ChatLaunchTarget(conversationId = cid)
                    }
                }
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
    var isPullRefreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullToRefreshState()
    val pullRefreshScope = rememberCoroutineScope()

    // 下拉刷新：先刷新二课（取配方/抓取/回灌内容流），回灌完成后再重新请求 GET /feed 首屏。
    fun refreshExploreByPull() {
        if (isPullRefreshing) return
        isPullRefreshing = true
        pullRefreshScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val tokenHeld = com.nongyu.appplus.secondclass.data.SecondClassSessionRepository(context)
                        .isHeld()
                    val cacheRepo = com.nongyu.appplus.secondclass.data.SecondClassCacheRepository.from(context)
                    com.nongyu.appplus.secondclass.data.SecondClassIngestRepository(
                        NetHolder.feed(context),
                    ).refreshSecondClass(cacheRepo, tokenHeld)
                }
                snapshot = ExploreRepository.load(context, queryState)
                feedScrollState.scrollTo(0)
            } finally {
                isPullRefreshing = false
            }
        }
    }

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

    // 0a. 首屏响应带 refresh（配方 + 回灌票据）时，后台按配方抓二课活动并回灌内容流。
    // 回灌是增强功能：失败不影响列表展示；同一张票据只提交一次（票据一次性）。
    var lastIngestToken by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(snapshot.refreshHint) {
        val hint = snapshot.refreshHint ?: return@LaunchedEffect
        val token = hint.ingestToken?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (token == lastIngestToken) return@LaunchedEffect
        lastIngestToken = token
        withContext(Dispatchers.IO) {
            com.nongyu.appplus.secondclass.data.SecondClassIngestRepository(
                NetHolder.feed(context),
            ).ingestFromRefresh(hint)
        }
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
            val feedScrollContent: @Composable () -> Unit = {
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
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isCardMorphed && queryState.category == ExploreCategory.SECOND_CLASS) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            accent.copy(alpha = if (isNight) 0.22f else 0.12f),
                                            accent.copy(alpha = if (isNight) 0.10f else 0.05f),
                                        ),
                                    ),
                                )
                                .border(
                                    width = 1.dp,
                                    color = accent.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable {
                                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                        com.nongyu.appplus.shell.model.AppPageId.SECOND_CLASS,
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "进入第二课堂主页",
                                    color = titleColor,
                                    fontSize = (14f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "查看累计学时、我的活动、学分申请与办事大厅",
                                    color = subColor,
                                    fontSize = (11.5f * uiScale).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accent)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "进入 ›",
                                    color = Color.White,
                                    fontSize = (12f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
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
                                onClick = { bounds ->
                                    // 用户画像开启时上报点击信号（旁路，不阻塞跳转）
                                    val feedId = place.item.feedId
                                    if (feedId > 0L) {
                                        pullRefreshScope.launch {
                                            ExploreRepository.recordClick(context, feedId)
                                        }
                                    }
                                    // 二课卡片：带上上游活动 id 跳活动详情页
                                    // （ExploreCardItem.sourceId 就是 FeedItemDto.sourceId = actId）
                                    if (place.item.category == ExploreCategory.SECOND_CLASS &&
                                        place.item.sourceId > 0L
                                    ) {
                                        if (feedId > 0L) {
                                            pullRefreshScope.launch {
                                                ExploreRepository.recordEngage(context, feedId)
                                            }
                                        }
                                        if (bounds != null) {
                                            val palette = categoryPalette(place.item.category, isNight, accent)
                                            CardExpandCoordinator.capture(
                                                CardExpandOrigin(
                                                    boundsInRoot = bounds,
                                                    cornerDp = 16.dp,
                                                    startCoverColors = palette.coverGradient,
                                                ),
                                            )
                                        }
                                        com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                            com.nongyu.appplus.shell.model.AppPageId
                                                .secondClassActivityDetail(place.item.sourceId.toString()),
                                        )
                                    } else if (place.item.category == ExploreCategory.POST &&
                                        place.item.postId > 0L
                                    ) {
                                        // 帖子卡片：带帖子 id 打开帖子详情页
                                        if (bounds != null) {
                                            val palette = categoryPalette(place.item.category, isNight, accent)
                                            CardExpandCoordinator.capture(
                                                CardExpandOrigin(
                                                    boundsInRoot = bounds,
                                                    cornerDp = 16.dp,
                                                    startCoverColors = palette.coverGradient,
                                                ),
                                            )
                                        }
                                        com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                            com.nongyu.appplus.shell.model.AppPageId
                                                .explorePostDetail(place.item.postId),
                                        )
                                    } else {
                                        showTextToast(context, "该内容暂不支持查看")
                                    }
                                },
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
            }
            if (isCardMorphed) {
                PullToRefreshBox(
                    isRefreshing = isPullRefreshing,
                    onRefresh = { refreshExploreByPull() },
                    state = pullRefreshState,
                    modifier = Modifier.fillMaxSize(),
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullRefreshState,
                            isRefreshing = isPullRefreshing,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = middleTopDp + 6.dp),
                            containerColor = cardBg,
                            color = accent,
                        )
                    },
                ) {
                    feedScrollContent()
                }
            } else {
                feedScrollContent()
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
                    // 第一行：左侧两行（「探索校园」加大 + 校区）与课表同高 | 右侧放大设置图标(34dp) + 更大头像(42dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "探索校园",
                                color = titleColor,
                                fontSize = (22f * uiScale).sp,
                                lineHeight = (25f * uiScale).sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Spacer(Modifier.height((2f * uiScale).dp))
                            Text(
                                text = campusLabel,
                                color = accent,
                                fontSize = (9.5f * uiScale).sp,
                                lineHeight = (12f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // 放大至与课表/设置专属页左上齿轮一致（34dp 容器 + 16dp XML 矢量图标）
                            Box(
                                modifier = Modifier
                                    .size((34f * uiScale).dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, CircleShape)
                                    .clickable { onOpenSettings() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_toolbar_settings),
                                    contentDescription = "设置",
                                    tint = colors.brand.colorBrand,
                                    modifier = Modifier.size((16f * uiScale).dp),
                                )
                            }

                            // 扫码入口按钮（设置右侧）
                            Box(
                                modifier = Modifier
                                    .size((34f * uiScale).dp)
                                    .clip(CircleShape)
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, CircleShape)
                                    .clickable {
                                        com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME_SCAN,
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_me_scan),
                                    contentDescription = "扫一扫",
                                    tint = colors.brand.colorBrand,
                                    modifier = Modifier.size((16f * uiScale).dp),
                                )
                            }

                            // 头像「我」入口（比设置图标更大：42dp）
                            com.nongyu.appplus.design.UserAvatar(
                                avatarUrl = null,
                                userId = null,
                                clickAble = true,
                                size = (42f * uiScale).dp,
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

                // 右下角黑白高对比悬浮发帖按钮（静止随机秒后随机爆发动画）
                ExploreComposerFab(
                    alpha = headerAlpha,
                    onClick = {
                        com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                            com.nongyu.appplus.shell.model.AppPageId.EXPLORE_COMPOSE,
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 118.dp),
                )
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
                chatTarget = meChatTarget,
                onOpenChat = { target ->
                    meChatTarget = target
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.exploreMeChat(target.conversationId),
                    )
                },
                onChatConversationResolved = { cid ->
                    meChatTarget = meChatTarget?.copy(conversationId = cid)
                },
                onCloseChat = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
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
                onOpenMyActivity = { mode ->
                    val target = when (mode) {
                        MyActivityMode.MY_LIKES -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_LIKES
                        MyActivityMode.MY_FAVORITES -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_FAVORITES
                        MyActivityMode.MY_COMMENTS -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_COMMENTS
                    }
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(target)
                },
                onOpenPost = { postId ->
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.explorePostDetail(postId),
                    )
                },
                onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
            )
        }

        myActivityMode?.let { mode ->
            ExploreMeMyActivitySheet(
                mode = mode,
                uiScale = uiScale,
                isNight = isNight,
                onSelectMode = { next ->
                    val target = when (next) {
                        MyActivityMode.MY_LIKES -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_LIKES
                        MyActivityMode.MY_FAVORITES -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_FAVORITES
                        MyActivityMode.MY_COMMENTS -> com.nongyu.appplus.shell.model.AppPageId.EXPLORE_MY_COMMENTS
                    }
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(target)
                },
                onOpenPost = { postId ->
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                        com.nongyu.appplus.shell.model.AppPageId.explorePostDetail(postId),
                    )
                },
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

        // 帖子详情：全屏覆盖在探索页之上（有自己的页面码 explore:post:<id>）
        postDetailId?.let { id ->
            ExplorePostDetailSheet(
                postId = id,
                uiScale = uiScale,
                isNight = isNight,
                onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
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
    val startR = with(density) { 31.dp.toPx() }
    val centerX = fullW - with(density) { 18.dp.toPx() } - startR
    val centerY = fullH - with(density) { 118.dp.toPx() } - startR
    val endR = hypot(centerX.toDouble(), centerY.toDouble()).toFloat() + 16f
    val curR = startR + (endR - startR) * p

    val startInk = Color(0xFF111315)
    val curBg = lerp(startInk, targetBg, ((p - 0.08f) / 0.42f).coerceIn(0f, 1f))
    val contentAlpha = ((p - 0.25f) / 0.75f).coerceIn(0f, 1f)
    val contentScale = 0.94f + 0.06f * contentAlpha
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
        // 扩张边缘的黑白高对比细光环（随展开渐隐）
        if (p in 0.01f..0.95f) {
            val ringAlpha = (1f - p).coerceIn(0f, 1f) * 0.75f
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = ringAlpha),
                    radius = curR - 2.dp.toPx(),
                    center = Offset(centerX, centerY),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }
        }
        if (contentAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .alpha(contentAlpha)
                    .graphicsLayer {
                        scaleX = contentScale
                        scaleY = contentScale
                    },
            ) {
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
    onClick: (Rect?) -> Unit,
) {
    var cardBounds by remember { mutableStateOf<Rect?>(null) }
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
            .rememberCardExpandBounds { cardBounds = it }
            .clip(RoundedCornerShape(corner))
            .background(if (morphed) cardBg else accent)
            .then(
                if (morphed) Modifier.border(1.dp, cardBorder, RoundedCornerShape(corner))
                else Modifier,
            )
            // 卡片变形完成后才可点：变形中点到的是地图上的点，不该触发跳转
            .then(if (morphed) Modifier.clickable { onClick(cardBounds) } else Modifier),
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
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val hasStatCounts = item.likeCount != null || item.replyCount != null || item.favoriteCount != null
            if (hasStatCounts) {
                val statTint = subColor.copy(alpha = 0.78f)
                val statItems = buildList {
                    item.likeCount?.let { add(R.drawable.ic_me_heart to it) }
                    item.replyCount?.let { add(R.drawable.ic_me_message to it) }
                    item.favoriteCount?.let { add(R.drawable.ic_me_star to it) }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    statItems.forEachIndexed { idx, (iconRes, count) ->
                        if (idx > 0) {
                            Text(
                                text = "·",
                                color = statTint,
                                fontSize = (10f * uiScale).sp,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = statTint,
                                modifier = Modifier.size((11.5f * uiScale).dp),
                            )
                            Text(
                                text = count.toString(),
                                color = statTint,
                                fontSize = (10f * uiScale).sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = item.metaLeft,
                    color = subColor.copy(alpha = 0.78f),
                    fontSize = (10f * uiScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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

private enum class FabBurstKind {
    INVERT_BLINK,
    ICON_MORPH,
    TURBID_FLOW,
}

@Composable
private fun ExploreComposerFab(
    alpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val invertAnim = remember { Animatable(0f) }
    val morphAnim = remember { Animatable(0f) }
    val flowPhaseAnim = remember { Animatable(0f) }
    val flowAlphaAnim = remember { Animatable(0f) }
    val popScaleAnim = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        while (true) {
            // 静止随机秒数（2.4s ~ 5.6s）
            delay(kotlin.random.Random.nextLong(2400L, 5600L))
            when (FabBurstKind.entries.random()) {
                FabBurstKind.INVERT_BLINK -> {
                    popScaleAnim.animateTo(1.08f, tween(110))
                    repeat(3) {
                        invertAnim.animateTo(1f, tween(95))
                        invertAnim.animateTo(0f, tween(95))
                    }
                    popScaleAnim.animateTo(1f, tween(140))
                }
                FabBurstKind.ICON_MORPH -> {
                    // 在 + 与小飞机两个常态之间丝滑切换并保持目标形态
                    val target = if (morphAnim.value < 0.5f) 1f else 0f
                    morphAnim.animateTo(target, tween(520, easing = FastOutSlowInEasing))
                }
                FabBurstKind.TURBID_FLOW -> {
                    flowPhaseAnim.snapTo(0f)
                    flowAlphaAnim.animateTo(1f, tween(260))
                    flowPhaseAnim.animateTo(1f, tween(1300, easing = LinearEasing))
                    flowAlphaAnim.animateTo(0f, tween(320))
                }
            }
        }
    }

    val inv = invertAnim.value.coerceIn(0f, 1f)
    val bgColor = androidx.compose.ui.graphics.lerp(Color(0xFF111315), Color.White, inv)
    val fgColor = androidx.compose.ui.graphics.lerp(Color.White, Color(0xFF111315), inv)
    val borderColor = androidx.compose.ui.graphics.lerp(
        Color.White.copy(alpha = 0.85f),
        Color(0xFF111315).copy(alpha = 0.85f),
        inv,
    )

    Box(
        modifier = modifier
            .size(62.dp)
            .alpha(alpha)
            .graphicsLayer {
                scaleX = popScaleAnim.value
                scaleY = popScaleAnim.value
            }
            .drawBehind {
                val r = size.minDimension / 2f
                drawIntoCanvas { canvas ->
                    val shadowPaint = Paint().asFrameworkPaint().apply {
                        isAntiAlias = true
                        color = Color.Black.copy(alpha = 0.28f).toArgb()
                        maskFilter = BlurMaskFilter(10.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    }
                    canvas.nativeCanvas.drawCircle(center.x, center.y + 3.dp.toPx(), r, shadowPaint)
                }
            }
            .clip(CircleShape)
            .background(bgColor)
            .border(1.5.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // 浑浊黑白流动层
        val flowAlpha = flowAlphaAnim.value
        if (flowAlpha > 0.01f) {
            val phase = flowPhaseAnim.value * 6.283185f
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val wave1 = Path().apply {
                    moveTo(0f, h)
                    val steps = 16
                    for (i in 0..steps) {
                        val x = w * i / steps
                        val nx = i.toFloat() / steps * 4.5f
                        val y = h * (0.52f + 0.16f * kotlin.math.sin(nx + phase) +
                            0.08f * kotlin.math.cos(nx * 1.9f - phase * 1.3f))
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(wave1, color = Color.White.copy(alpha = 0.24f * flowAlpha))

                val wave2 = Path().apply {
                    moveTo(0f, 0f)
                    val steps = 16
                    for (i in 0..steps) {
                        val x = w * i / steps
                        val nx = i.toFloat() / steps * 3.8f
                        val y = h * (0.42f + 0.15f * kotlin.math.cos(nx - phase * 1.4f))
                        lineTo(x, y)
                    }
                    lineTo(w, 0f)
                    close()
                }
                drawPath(wave2, color = Color(0xFF2B3036).copy(alpha = 0.55f * flowAlpha))
            }
        }

        // + <-> 小飞机 丝滑变形图标
        val m = morphAnim.value.coerceIn(0f, 1f)
        Canvas(modifier = Modifier.size(28.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension * 0.36f
            val sw = 2.4.dp.toPx()

            fun pt(x: Float, y: Float) = Offset(cx + x * r, cy + y * r)
            fun lerpPt(ax: Float, ay: Float, bx: Float, by: Float): Offset =
                Offset(
                    cx + (ax + (bx - ax) * m) * r,
                    cy + (ay + (by - ay) * m) * r,
                )

            // 线段 1：横臂 (-1,0)->(1,0) 丝滑变为 小飞机上翼 (-0.95,-0.10)->(1.0,-0.85)
            drawLine(
                color = fgColor,
                start = lerpPt(-1f, 0f, -0.95f, -0.10f),
                end = lerpPt(1f, 0f, 1.0f, -0.85f),
                strokeWidth = sw,
                cap = StrokeCap.Round,
            )
            // 线段 2：竖臂 (0,-1)->(0,1) 丝滑变为 小飞机下翼 (1.0,-0.85)->(0.18,0.95)
            drawLine(
                color = fgColor,
                start = lerpPt(0f, -1f, 1.0f, -0.85f),
                end = lerpPt(0f, 1f, 0.18f, 0.95f),
                strokeWidth = sw,
                cap = StrokeCap.Round,
            )
            // 小飞机机身折痕与尾翼在 m > 0.15 时渐显闭合
            if (m > 0.15f) {
                val extraAlpha = ((m - 0.15f) / 0.85f).coerceIn(0f, 1f)
                val nose = pt(1.0f, -0.85f)
                val leftWing = pt(-0.95f, -0.10f)
                val rightWing = pt(0.18f, 0.95f)
                val fold = pt(-0.14f, 0.18f)
                drawLine(
                    color = fgColor.copy(alpha = extraAlpha),
                    start = leftWing,
                    end = fold,
                    strokeWidth = sw * 0.88f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = fgColor.copy(alpha = extraAlpha),
                    start = fold,
                    end = rightWing,
                    strokeWidth = sw * 0.88f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = fgColor.copy(alpha = extraAlpha * 0.9f),
                    start = fold,
                    end = nose,
                    strokeWidth = sw * 0.78f,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
