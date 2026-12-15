package com.nongyu.appplus.profile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.profile.logic.FieldBackdropLogic
import com.nongyu.appplus.profile.logic.ProfileRootLogic
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.school.ui.SchoolSiteSheet
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.PageNavigationRequest
import com.nongyu.appplus.shell.state.PROFILE_TAB
import com.nongyu.appplus.shell.state.SettingsPanelState
import kotlinx.coroutines.launch

/**
 * 个人主页完整组合（票 #111）。
 *
 * 负责持有本页的昼夜模式、开场太阳/茎生长动画、GPS 校区天气与皮肤背景解析，
 * 避免业务状态与组合代码堆积在 `MainShell` 中。
 */
@Composable
fun ProfileHome(
    selectedTab: Int,
    orbSize: Dp,
    uiScale: Float,
    profileSnapshot: ProfileSnapshot?,
    settingsState: SettingsPanelState,
    onUpdateSchedule: () -> Unit,
    onFieldClick: (ProfileFieldItem) -> Unit,
    onFieldOutsideClick: () -> Unit = {},
    pendingNavigation: PageNavigationRequest? = null,
    onConsumeNavigation: (Long) -> Unit = {},
    onSubpageChange: (String?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val weatherSnapshot = rememberProfileWeatherSnapshot(selectedTab)
    val customProfileBackdrop = rememberResolvedProfileBackdrop()
    val isNight = settingsState.profileNightMode
    var showAboutSheet by rememberSaveable { mutableStateOf(false) }
    var showInboxSheet by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showSchoolSiteSheet by rememberSaveable { mutableStateOf(false) }
    // 「我」页面（第 1 步：只画圆角矩形方框）
    var showMeSheet by rememberSaveable { mutableStateOf(false) }
    // 成绩详情子窗体（从「我」页成绩卡片进入）
    var showScoreSheet by rememberSaveable { mutableStateOf(false) }
    // 二课活动子窗体（从「我」页二课分卡片进入）
    var showSecondClassSheet by rememberSaveable { mutableStateOf(false) }
    // 成绩数据：由「我」页抓取后回传，与成绩子窗体共享同一份（不重复抓网络）
    var sharedScores by remember {
        mutableStateOf<com.nongyu.appplus.profile.model.ScoreSummary?>(null)
    }
    // 加权排名：全部成绩加权（RANK_ALL）与有效必修（RANK）
    var sharedRankAll by remember {
        mutableStateOf<com.nongyu.appplus.profile.model.ScoreRank?>(null)
    }
    var sharedRankRequired by remember {
        mutableStateOf<com.nongyu.appplus.profile.model.ScoreRank?>(null)
    }
    // 0 = 全部成绩加权，1 = 有效必修
    var selectedRankTab by rememberSaveable { mutableStateOf(0) }
    // 管理端：是否出现「管理端」土豆，取决于装配接缝是否被 admin 包安装，
    // 而不是读 flavor 开关——这样「有没有代码」与「显不显示」是同一个真源。
    var showAdminScreen by rememberSaveable { mutableStateOf(false) }
    // 管理台内部当前页（由 admin 源集上报；main 不认识取值，只原样携带）
    var adminReportedPage by remember {
        mutableStateOf<com.nongyu.appplus.shell.model.Page.ProfileSub?>(null)
    }
    val hasAdmin: Boolean = com.nongyu.appplus.shell.state.AdminEntryPoint.installed
    val visibleFruits = remember(hasAdmin) {
        com.nongyu.appplus.profile.logic.RootFruitId.entries.filter {
            hasAdmin || it != com.nongyu.appplus.profile.logic.RootFruitId.ADMIN
        }
    }
    // 深链指定的站点 id（null = 不指定，进页面不自动选站）
    var requestedSchoolSiteId by remember { mutableStateOf<Long?>(null) }
    var aboutSubpage by rememberSaveable { mutableStateOf(AppPageId.PROFILE_ABOUT_INTRO) }
    var settingsSubpage by rememberSaveable { mutableStateOf(AppPageId.PROFILE_SETTING_TIMETABLE) }
    var requestedAboutPage by remember { mutableStateOf<String?>(null) }
    var requestedSettingSection by remember { mutableStateOf<String?>(null) }
    val profileIntroProgress = remember { Animatable(0f) }
    val rootRevealProgress = remember { Animatable(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(pendingNavigation?.id) {
        val nav = pendingNavigation ?: return@LaunchedEffect
        val target = nav.targetPage
        // 先统一关闭所有子页，再打开目标页——保证任意来源返回都能正确切换。
        showAboutSheet = false
        showInboxSheet = false
        showSettingsSheet = false
        showSchoolSiteSheet = false
        showMeSheet = false
        showScoreSheet = false
        showSecondClassSheet = false
        showAdminScreen = false
        when {
            target == AppPageId.PROFILE -> {
                rootRevealProgress.snapTo(0f)
            }
            target == AppPageId.PROFILE_ROOTS -> {
                rootRevealProgress.snapTo(1f)
            }
            target == AppPageId.PROFILE_INBOX -> {
                showInboxSheet = true
            }
            target == AppPageId.PROFILE_ME -> {
                showMeSheet = true
            }
            target == AppPageId.PROFILE_SCORE -> {
                // 成绩是「我」的二级子窗体：保留底层「我」页，避免切换动画期间露出个人主页
                showMeSheet = true
                showScoreSheet = true
            }
            target == AppPageId.PROFILE_SECOND_CLASS -> {
                showMeSheet = true
                showSecondClassSheet = true
            }
            target == AppPageId.PROFILE_SCHOOL_SITE ||
                target.startsWith("${AppPageId.PROFILE_SCHOOL_SITE}:") -> {
                rootRevealProgress.snapTo(1f)
                showSchoolSiteSheet = true
                // 深链可能指定具体站点（profile:school_site:site:7）：透传给浏览器页选中它
                val targetPage = com.nongyu.appplus.shell.model.PageCodec.parseBase(target)
                val sitePage = targetPage as? com.nongyu.appplus.shell.model.Page.ProfileSub.SchoolSiteChild.Site
                requestedSchoolSiteId = sitePage?.siteId
            }
            target == AppPageId.PROFILE_ABOUT || target.startsWith("${AppPageId.PROFILE_ABOUT}:") -> {
                requestedAboutPage = target
                showAboutSheet = true
            }
            target == AppPageId.PROFILE_SETTING || target.startsWith("${AppPageId.PROFILE_SETTING}:") -> {
                if (nav.sourcePage == AppPageId.PROFILE_ME) {
                    showMeSheet = true
                }
                requestedSettingSection = target.removePrefix("${AppPageId.PROFILE_SETTING}:")
                    .takeIf { it != AppPageId.PROFILE_SETTING && it.isNotBlank() }
                showSettingsSheet = true
            }
        }
        onConsumeNavigation(nav.id)
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == PROFILE_TAB) {
            rootRevealProgress.snapTo(0f)
            profileIntroProgress.snapTo(0f)
            profileIntroProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2400, easing = LinearEasing),
            )
        }
    }

    val introP = profileIntroProgress.value
    val rootP = rootRevealProgress.value
    // 结构化推导当前个人页子页（不再拼字符串），浏览器页优先级最高：它是全屏子窗体
    val activeSubpage: com.nongyu.appplus.shell.model.Page.ProfileSub? = when {
        showSecondClassSheet -> com.nongyu.appplus.shell.model.Page.ProfileSub.SecondClass
        showScoreSheet -> com.nongyu.appplus.shell.model.Page.ProfileSub.Score
        showSchoolSiteSheet -> com.nongyu.appplus.shell.model.Page.ProfileSub.SchoolSite
        showSettingsSheet -> com.nongyu.appplus.shell.model.PageCodec.parse(settingsSubpage)
            as? com.nongyu.appplus.shell.model.Page.ProfileSub
        showAboutSheet -> com.nongyu.appplus.shell.model.PageCodec.parse(aboutSubpage)
            as? com.nongyu.appplus.shell.model.Page.ProfileSub
        showInboxSheet -> com.nongyu.appplus.shell.model.Page.ProfileSub.Inbox
        showMeSheet -> com.nongyu.appplus.shell.model.Page.ProfileSub.Me
        rootP > 0.35f -> com.nongyu.appplus.shell.model.Page.ProfileSub.Roots
        else -> null
    }
    LaunchedEffect(activeSubpage) {
        onSubpageChange(activeSubpage?.path)
    }
    val orbSizePx = with(density) { orbSize.toPx() }
    val worldShiftY = if (containerHeightPx > 0f) {
        ProfileRootLogic.worldShiftY(containerHeightPx, orbSizePx, rootP)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height.toFloat() }
            .pointerInput(orbSizePx) {
                val velocityTracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = {
                        onFieldOutsideClick()
                        velocityTracker.resetTracking()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val dragRange = ProfileRootLogic.worldShiftDistance(size.height.toFloat(), orbSizePx)
                        val next = (rootRevealProgress.value - dragAmount / dragRange).coerceIn(0f, 1f)
                        scope.launch { rootRevealProgress.snapTo(next) }
                    },
                    onDragEnd = {
                        val velocityY = velocityTracker.calculateVelocity().y
                        val target = if (ProfileRootLogic.shouldSnapRevealed(rootRevealProgress.value, velocityY)) 1f else 0f
                        scope.launch {
                            rootRevealProgress.animateTo(
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = 260,
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        val target = if (ProfileRootLogic.shouldSnapRevealed(rootRevealProgress.value)) 1f else 0f
                        scope.launch {
                            rootRevealProgress.animateTo(
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = 260,
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                        }
                    },
                )
            },
    ) {
        val hasFullscreenSubpage = showSecondClassSheet || showScoreSheet || showSchoolSiteSheet ||
            showSettingsSheet || showAboutSheet || showInboxSheet || showMeSheet ||
            showAdminScreen || settingsState.open
        ProfileFieldBackdrop(
            orbSize = orbSize,
            weather = weatherSnapshot.weather,
            isNight = isNight,
            introProgress = introP,
            worldShiftY = worldShiftY,
            customBackdrop = customProfileBackdrop,
            animate = (selectedTab == PROFILE_TAB) && !hasFullscreenSubpage,
            uiScale = uiScale,
        )
        ProfileStem(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = worldShiftY
                },
            orbSize = orbSize,
            uiScale = uiScale,
            profile = profileSnapshot,
            growthOverride = FieldBackdropLogic.stemGrowthAt(introP),
            isNight = isNight,
            onFieldClick = onFieldClick,
            onOutsideClick = onFieldOutsideClick,
        )
        ProfileRootSystem(
            orbSize = orbSize,
            revealProgress = rootP,
            isNight = isNight,
            uiScale = uiScale,
            visibleFruits = visibleFruits,
            onOutsideClick = onFieldOutsideClick,
            onFruitClick = { fruit ->
                // 统一走导航：navigateTo 会记录来源进返回栈，并由分发逻辑关闭其它子页。
                val target = when (fruit) {
                    com.nongyu.appplus.profile.logic.RootFruitId.SCHOOL_SITE -> AppPageId.PROFILE_SCHOOL_SITE
                    com.nongyu.appplus.profile.logic.RootFruitId.ABOUT -> AppPageId.PROFILE_ABOUT_INTRO
                    com.nongyu.appplus.profile.logic.RootFruitId.INBOX -> AppPageId.PROFILE_INBOX
                    com.nongyu.appplus.profile.logic.RootFruitId.SETTINGS -> AppPageId.PROFILE_SETTING_TIMETABLE
                    com.nongyu.appplus.profile.logic.RootFruitId.ME -> AppPageId.PROFILE_ME
                    // 管理台走 AdminEntryPoint 独立链路，暂不纳入本返回栈
                    com.nongyu.appplus.profile.logic.RootFruitId.ADMIN -> {
                        showAdminScreen = true
                        null
                    }
                    else -> null
                }
                if (target != null) {
                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(target)
                } else {
                    showTextToast(context, fruit.label, uiScale = uiScale)
                }
            },
        )
        val topOverlayAlpha = (1f - rootP * 2.5f).coerceIn(0f, 1f)
        if (topOverlayAlpha > 0.01f) {
            ProfileWeatherBadge(
                snapshot = weatherSnapshot,
                isNight = isNight,
                uiScale = uiScale,
                modifier = Modifier.alpha(topOverlayAlpha),
            )
            ProfileSunToggleHotspot(
                isNight = isNight,
                onToggle = { settingsState.profileNightMode = !settingsState.profileNightMode },
                uiScale = uiScale,
                modifier = Modifier.alpha(topOverlayAlpha),
            )
        }
        ProfileAboutSheet(
            visible = showAboutSheet,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
            requestedSectionPage = requestedAboutPage,
            onSubpageChange = { aboutSubpage = it },
        )
        ProfileInboxSheet(
            visible = showInboxSheet,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
        )
        SchoolSiteSheet(
            visible = showSchoolSiteSheet,            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
            settingsState = settingsState,
            requestedSiteId = requestedSchoolSiteId,
            onRequestedSiteConsumed = { requestedSchoolSiteId = null },
            onOpenFullSettings = {
                // 走导航：记录来源（学校网站），返回时可回到浏览器页
                com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                    AppPageId.PROFILE_SETTING_BROWSER,
                )
            },
        )
        // 「我」页面（第 1 步：只有圆角矩形方框）
        ProfileMeSheet(
            visible = showMeSheet,
            isNight = isNight,
            uiScale = uiScale,
            displayName = profileSnapshot?.nickname?.takeIf { it.isNotBlank() } ?: "未设置昵称",
            profileSnapshot = profileSnapshot,
            scores = sharedScores,
            onScoresLoaded = { sharedScores = it },
            rankAll = sharedRankAll,
            onRankAllLoaded = { sharedRankAll = it },
            rankRequired = sharedRankRequired,
            onRankRequiredLoaded = { sharedRankRequired = it },
            selectedRankTab = selectedRankTab,
            onSelectRankTab = { selectedRankTab = it },
            onOpenScore = {
                // 走导航：记录来源（我），返回时回到「我」页
                com.nongyu.appplus.shell.state.PageNavigator.navigateTo(AppPageId.PROFILE_SCORE)
            },
            onOpenSecondClass = {
                com.nongyu.appplus.shell.state.PageNavigator.navigateTo(AppPageId.PROFILE_SECOND_CLASS)
            },
            onOpenPersonalSettings = {
                com.nongyu.appplus.shell.state.PageNavigator.navigateTo(AppPageId.PROFILE_SETTING_USER)
            },
            onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
        )
        ProfileScoreSheet(
            visible = showScoreSheet,
            isNight = isNight,
            uiScale = uiScale,
            scores = sharedScores,
            rankAll = sharedRankAll,
            rankRequired = sharedRankRequired,
            selectedRankTab = selectedRankTab,
            onSelectRankTab = { selectedRankTab = it },
            onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
        )
        ProfileSecondClassSheet(
            visible = showSecondClassSheet,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
        )
        // 管理台：由 admin 补丁包通过 AdminEntryPoint 注入；
        // 普通包里没有装配，这里渲染为空，dex 中也不存在任何 admin 代码。
        //
        // 页面状态上报（C）：admin 切模块/子页时把路径报过来，这里转成 Page 写进
        // CurrentPageHolder，`NongyuPage` 日志因此能看到管理台当前在哪一屏。
        // main 不认识那些路径取值，只原样拼接（见 Page.ProfileSub.AdminPage 注释）。
        val adminPages = com.nongyu.appplus.shell.state.AdminEntryPoint
        LaunchedEffect(adminPages.installed) {
            if (!adminPages.installed) return@LaunchedEffect
            adminPages.installPageReporter { subPath ->
                adminReportedPage = if (subPath.isBlank()) {
                    com.nongyu.appplus.shell.model.Page.ProfileSub.AdminRoot
                } else {
                    com.nongyu.appplus.shell.model.Page.ProfileSub.AdminPage(subPath)
                }
            }
        }
        LaunchedEffect(showAdminScreen, adminReportedPage) {
            when {
                !showAdminScreen -> adminReportedPage = null
                adminReportedPage == null ->
                    com.nongyu.appplus.shell.state.CurrentPageHolder.updateAdminPage(
                        com.nongyu.appplus.shell.model.Page.ProfileSub.AdminRoot,
                    )
                else ->
                    com.nongyu.appplus.shell.state.CurrentPageHolder.updateAdminPage(
                        adminReportedPage,
                    )
            }
        }
        com.nongyu.appplus.shell.state.AdminEntryPoint.render(
            visible = showAdminScreen,
            onDismiss = { showAdminScreen = false },
        )
        ProfileSettingsSheet(
            visible = showSettingsSheet,
            isNight = isNight,
            uiScale = uiScale,
            settingsState = settingsState,
            profileSnapshot = profileSnapshot,
            onUpdateSchedule = onUpdateSchedule,
            onDismiss = { com.nongyu.appplus.shell.state.PageNavigator.goBack() },
            requestedSectionName = requestedSettingSection,
            onSubpageChange = { settingsSubpage = it },
        )
    }
}
