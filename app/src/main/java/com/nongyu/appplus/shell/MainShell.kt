package com.nongyu.appplus.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.LocalAvatarBitmapLoader
import com.nongyu.appplus.design.LocalUserDetailOpener
import com.nongyu.appplus.design.NongyuAppPlusTheme
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.uiScaleFor
import com.nongyu.appplus.explore.ui.ExploreHome
import com.nongyu.appplus.explore.ui.ExploreUserDetailSheet
import com.nongyu.appplus.guide.ui.GuideController
import com.nongyu.appplus.guide.ui.GuideHost
import com.nongyu.appplus.island.ui.AllSearchOverlay
import com.nongyu.appplus.island.ui.IslandScreen
import com.nongyu.appplus.profile.data.AvatarImageLoader
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.ui.ProfileHome
import com.nongyu.appplus.school.ui.LearningPlatformScreen
import com.nongyu.appplus.settings.logic.NightModeLogic
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.settings.ui.SETTINGS_GEAR_DEGREES
import com.nongyu.appplus.shell.bar.ShellBottomBar
import com.nongyu.appplus.shell.content.AcademicHost
import com.nongyu.appplus.shell.content.SecondClassHost
import com.nongyu.appplus.shell.content.ShellContentArea
import com.nongyu.appplus.shell.dialogs.CourseDialogHost
import com.nongyu.appplus.shell.geometry.BarMetrics
import com.nongyu.appplus.shell.geometry.LocalUiScale
import com.nongyu.appplus.shell.geometry.rememberResolvedNavIcons
import com.nongyu.appplus.shell.geometry.scaledDp
import com.nongyu.appplus.shell.intent.CardAction
import com.nongyu.appplus.shell.intent.ClickIntent
import com.nongyu.appplus.shell.intent.cardActionOf
import com.nongyu.appplus.shell.intent.currentOpenCard
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.OrbMode
import com.nongyu.appplus.shell.model.blocksBackPress
import com.nongyu.appplus.shell.model.deriveBarMode
import com.nongyu.appplus.shell.orb.OrbNebula
import com.nongyu.appplus.shell.orb.rememberOrbShellState
import com.nongyu.appplus.shell.overlay.PlaceholderHint
import com.nongyu.appplus.shell.overlay.RulerScrim
import com.nongyu.appplus.shell.overlay.SettingsOverlay
import com.nongyu.appplus.shell.overlay.TimetableRulerOverlay
import com.nongyu.appplus.shell.overlay.rememberRulerState
import com.nongyu.appplus.shell.state.AttachUsageHabitUpload
import com.nongyu.appplus.shell.state.AutoDismissPlaceholderHint
import com.nongyu.appplus.shell.state.ContextualBarHolder
import com.nongyu.appplus.shell.state.CurrentPageHolder
import com.nongyu.appplus.shell.state.PROFILE_TAB
import com.nongyu.appplus.shell.state.PageNavigator
import com.nongyu.appplus.shell.state.ShellNavigationState
import com.nongyu.appplus.shell.state.TIMETABLE_TAB
import com.nongyu.appplus.shell.state.rememberBarMorphState
import com.nongyu.appplus.shell.state.rememberCourseDetailState
import com.nongyu.appplus.shell.state.rememberDialogToggles
import com.nongyu.appplus.shell.state.rememberProfileSnapshot
import com.nongyu.appplus.shell.state.rememberScheduleFormState
import com.nongyu.appplus.shell.state.rememberSettingsPanelState
import com.nongyu.appplus.shell.state.rememberTimetableIconFill
import com.nongyu.appplus.shell.state.rememberUpdateTimetableState
import com.nongyu.appplus.timetable.data.CourseUserStore
import com.nongyu.appplus.timetable.logic.ScheduleDraft
import com.nongyu.appplus.timetable.model.CourseEntry

/**
 * 主框架与导航壳 —— **只留骨架**。
 *
 * 职责只剩三件：**状态声明、副作用、浮层声明顺序**。
 * - 路由状态与深链分发见 [ShellNavigationState]
 * - 二课 / 学务独立页宿主见 [SecondClassHost] / [AcademicHost]
 * - 规则在 `shell/model`（形态推导）与 `shell/geometry`（高度吸附）
 *
 * ⚠️ 改这个文件时只动参数，**不要调整浮层的先后**：
 * 详见 `docs/specs/界面层.md` §8.1（卡片外退出层在底栏之前）与 §8.3（dim / scrim）。
 */
@Composable
fun MainShell() {
    val colors = NongyuTheme.colors
    val context = LocalContext.current
    val courseUserStore = remember { CourseUserStore(context) }
    val coroutineScope = rememberCoroutineScope()

    // ---- 各状态持有者（先读本地设置以决定启动初始 Tab）----
    val settingsState = rememberSettingsPanelState()
    val effectiveNight = NightModeLogic.isDark(settingsState.nightMode, isSystemInDarkTheme())
    var selectedTab by rememberSaveable { mutableIntStateOf(settingsState.snapshot.startupTab) }
    var mode by rememberSaveable { mutableStateOf(OrbMode.Idle) }
    var inputText by rememberSaveable { mutableStateOf("") }

    // 详见 docs/specs/界面层.md §8.5：课程详情与画像字段详情状态提升到 Shell（共用底栏 BarMode.Detail）
    var detailCourse by remember { mutableStateOf<CourseEntry?>(null) }
    var detailProfileField by remember { mutableStateOf<ProfileFieldItem?>(null) }

    val navState = remember { ShellNavigationState() }

    // 切换 Tab 时关闭另一页残留的详情卡
    LaunchedEffect(selectedTab) {
        if (selectedTab != TIMETABLE_TAB) detailCourse = null
        if (selectedTab != PROFILE_TAB) detailProfileField = null
    }

    val profileSnapshot = rememberProfileSnapshot(selectedTab)
    val scheduleForm = rememberScheduleFormState()
    val detailState = rememberCourseDetailState(courseUserStore, coroutineScope, detailCourse)
    val dialogToggles = rememberDialogToggles()
    var placeholderHint by remember { mutableStateOf<String?>(null) }
    val rulerState = rememberRulerState()
    val updateTimetable = rememberUpdateTimetableState()

    val iconFillProgress = rememberTimetableIconFill(selectedTab, TIMETABLE_TAB)
    AutoDismissPlaceholderHint(placeholderHint) { placeholderHint = null }
    AttachUsageHabitUpload(context)

    val resolvedShellPage = AppPageId.resolveMainShellPage(
        navState.toShellPageInput(
            selectedTab = selectedTab,
            orbMode = mode,
            settingsState = settingsState,
            rulerDragging = rulerState.dragging,
            dialogToggles = dialogToggles,
            scheduleForm = scheduleForm,
            courseDetailOpen = detailCourse != null,
            profileFieldDetailOpen = detailProfileField != null,
            profileFieldKey = detailProfileField?.key?.name,
        ),
    )
    LaunchedEffect(resolvedShellPage) {
        CurrentPageHolder.updateShellPage(resolvedShellPage)
    }

    LaunchedEffect(selectedTab) {
        val pageKey = when (selectedTab) {
            AppPageId.TAB_ALL -> AppPageId.ALL
            AppPageId.TAB_TIMETABLE -> AppPageId.TIMETABLE
            AppPageId.TAB_EXPLORE -> AppPageId.EXPLORE
            else -> AppPageId.PROFILE
        }
        GuideController.requestAuto("${pageKey}_intro")
    }

    val pendingNav = PageNavigator.pendingRequest.value
    LaunchedEffect(pendingNav?.id) {
        val nav = pendingNav ?: return@LaunchedEffect
        navState.applyNavigation(
            nav = nav,
            onSelectTab = { selectedTab = it },
            onOpenSettings = { section, pendingColorScheme ->
                settingsState.sectionKey = section
                settingsState.gearCenterPx = null
                if (pendingColorScheme) settingsState.pendingColorSchemeDialog = true
                settingsState.open = true
            },
            onCloseSettings = { settingsState.open = false },
            onConsumePending = { PageNavigator.consumePending(it) },
            onNavigateHost = { host, source ->
                PageNavigator.navigateTo(host, sourcePage = source, recordBackStack = false)
            },
            onForceGuide = { GuideController.requestForce(it) },
        )
    }

    // 详见 §8.5 C：图标线宽只读已解析结果，不要在此再 resolve()
    val (iconStrokes, iconImages) = rememberResolvedNavIcons()

    // 形态推导提前到 BoxWithConstraints 之前：内容区空白点击分层与球溶解都依赖它。
    val contextualBar = ContextualBarHolder.active.value
    val hasActiveDetail = detailCourse != null || detailProfileField != null
    val barMode = deriveBarMode(
        addingSchedule = scheduleForm.adding,
        scheduleDetailId = scheduleForm.detailId,
        hasDetailCourse = hasActiveDetail,
        orbMode = mode,
        hasContextualBar = contextualBar != null,
    )
    val orbState = rememberOrbShellState(
        mode = mode,
        barMode = barMode,
        keepOrbInContextual = contextualBar?.showOrb ?: true,
    )

    // 退出激活态或收起底栏详情卡：返回键优先
    BackHandler(enabled = mode != OrbMode.Idle) { mode = OrbMode.Idle }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(colors.surface.colorBackground),
    ) {
        val uiScale = uiScaleFor(maxWidth.value)
        CompositionLocalProvider(
            LocalUiScale provides uiScale,
            LocalAvatarBitmapLoader provides { ctx, url -> AvatarImageLoader.load(ctx, url) },
            LocalUserDetailOpener provides { uid, avatarUrl -> navState.activeUserDetail = uid to avatarUrl },
        ) {
            // 详情卡三档高度：简介 146 / 详情 380 / 详情+删除 424（留足底部安全边距）。
            val barMetrics = BarMetrics(
                brief = scaledDp(146.dp, uiScale),
                full = scaledDp(380.dp, uiScale),
                fullDelete = scaledDp(424.dp, uiScale),
                addSchedule = scaledDp(430.dp, uiScale),
                scheduleDetail = scaledDp(430.dp, uiScale),
            )
            val barMorph = rememberBarMorphState(
                barMode = barMode,
                detailKey = detailCourse?.id ?: detailProfileField?.key,
                navHeight = scaledDp(62.dp, uiScale),
                navCorner = scaledDp(20.dp, uiScale),
                cardCorner = scaledDp(26.dp, uiScale),
                barMetrics = barMetrics,
                maxCardHeight = maxHeight * 0.80f,
                contextualHeightOverride = contextualBar?.customHeightDp?.let { scaledDp(it.dp, uiScale) },
                onCollapseFinished = {
                    detailCourse = null
                    detailProfileField = null
                },
            )

            /** 「更新课表」的唯一实现（住在 shell/state/UpdateTimetableState，含限流与防连点）。 */
            fun updateOnce() {
                settingsState.updateSnapshot {
                    copy(lastTimetableSyncMillis = System.currentTimeMillis())
                }
                updateTimetable.run(
                    context = context,
                    scope = coroutineScope,
                    uiScale = uiScale,
                    quiet = settingsState.quietRefresh,
                )
            }

            fun collapseDetail() {
                barMorph.requestCollapse(hasActiveDetail = hasActiveDetail)
            }

            val barBlocksBack = barMode.blocksBackPress()

            /** 统一退出所有底栏变形态（课程详情 / 个人字段详情 / 日程详情 / 添加日程）。 */
            fun dismissMorphedBar() {
                detailCourse = null
                detailProfileField = null
                scheduleForm.cancelAdd()
                scheduleForm.closeDetail()
                barMorph.isCollapsing = false
            }

            BackHandler(enabled = barBlocksBack && mode == OrbMode.Idle) {
                if (hasActiveDetail) collapseDetail() else dismissMorphedBar()
            }

            /** 点击意图落地：判定在 `shell/intent/CardIntent.kt`（纯函数、可测），这里只写状态。 */
            fun applyIntent(intent: ClickIntent) {
                val openCard = currentOpenCard(
                    addingSchedule = scheduleForm.adding,
                    scheduleDetailId = scheduleForm.detailId,
                    hasDetailCourse = detailCourse != null,
                )
                when (val action = cardActionOf(intent, openCard)) {
                    CardAction.CancelAdd -> scheduleForm.cancelAdd()
                    CardAction.CloseScheduleDetail -> scheduleForm.closeDetail()
                    CardAction.CollapseDetail -> collapseDetail()
                    CardAction.ClearDetail -> dismissMorphedBar()
                    null -> when (intent) {
                        is ClickIntent.OpenDetail -> {
                            scheduleForm.cancelAdd()
                            scheduleForm.closeDetail()
                            detailCourse = intent.course
                            barMorph.isCollapsing = false
                        }
                        is ClickIntent.OpenAddSchedule ->
                            scheduleForm.openAdd(
                                ScheduleDraft(
                                    day = intent.day,
                                    week = intent.week,
                                    initialPeriod = intent.period,
                                ),
                            )
                        else -> Unit
                    }
                }
            }

            ShellContentArea(
                selectedTab = selectedTab,
                barMode = barMode,
                rulerState = rulerState,
                detailCourse = detailCourse,
                detailState = detailState,
                scheduleForm = scheduleForm,
                barMorph = barMorph,
                settingsState = settingsState,
                reloadSignal = updateTimetable.reloadKey,
                gearRotation = settingsState.progress.value * SETTINGS_GEAR_DEGREES,
                onDismissMorphedBar = ::dismissMorphedBar,
                onSettings = {
                    settingsState.sectionKey = SettingsSectionKey.Timetable
                    settingsState.open = true
                },
                onGearCenterChange = { settingsState.gearCenterPx = it },
                onUpdateSchedule = { updateOnce() },
                onOpenFromToolbar = { week, day ->
                    scheduleForm.openAdd(ScheduleDraft(day = day, week = week, initialPeriod = 1))
                },
                onToggleScheduleDetail = { id ->
                    detailCourse = null
                    detailProfileField = null
                    scheduleForm.cancelAdd()
                    scheduleForm.toggleDetail(id)
                },
                onPeriodColumnBounds = { top, h -> rulerState.onPeriodColumnBounds(top, h) },
                onIntent = ::applyIntent,
                onExitInputMode = { mode = OrbMode.Idle },
                allTab = {
                    // 首次切到「全部」才挂载 Filament 浮岛，之后切走仅冻结渲染不销毁引擎，彻底消除切回黑屏闪烁
                    var allTabMounted by remember { mutableStateOf(selectedTab == 0) }
                    if (selectedTab == 0 && !allTabMounted) allTabMounted = true
                    if (allTabMounted) {
                        IslandScreen(
                            visible = selectedTab == 0,
                            uiScale = uiScale,
                            isTabRoot = true,
                            onDismiss = {},
                            onNavigateTo = { pageId -> PageNavigator.navigateTo(pageId) },
                            onOpenSearch = { navState.allSearchOpen = true },
                            hideSearchBar = navState.allSearchOpen,
                        )
                    }
                },
                explore = {
                    ExploreHome(
                        uiScale = uiScale,
                        isNight = effectiveNight,
                        pendingNavigation = navState.pendingExploreNavigation,
                        onConsumeNavigation = { navId ->
                            navState.pendingExploreNavigation = null
                            PageNavigator.consumePending(navId)
                        },
                        onSubpageChange = { navState.exploreSubpage = it },
                        onOpenSettings = {
                            settingsState.sectionKey = SettingsSectionKey.Activity
                            settingsState.gearCenterPx = null
                            settingsState.open = true
                        },
                    )
                },
                profile = {
                    ProfileHome(
                        selectedTab = selectedTab,
                        orbSize = scaledDp(78.dp, uiScale),
                        uiScale = uiScale,
                        profileSnapshot = profileSnapshot,
                        settingsState = settingsState,
                        onUpdateSchedule = { updateOnce() },
                        pendingNavigation = navState.pendingProfileNavigation,
                        onConsumeNavigation = { navId ->
                            navState.pendingProfileNavigation = null
                            PageNavigator.consumePending(navId)
                        },
                        onSubpageChange = { navState.profileSubpage = it },
                        onFieldClick = { clickedField ->
                            if (detailProfileField?.key == clickedField.key && !barMorph.isCollapsing) {
                                collapseDetail()
                            } else {
                                detailCourse = null
                                detailProfileField = clickedField
                                barMorph.isCollapsing = false
                            }
                        },
                        onFieldOutsideClick = {
                            if (barBlocksBack) dismissMorphedBar()
                        },
                    )
                },
                secondClass = {
                    SecondClassHost(
                        page = navState.secondClassPage,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                    )
                },
                learningPlatform = {
                    LearningPlatformScreen(
                        visible = navState.learningPlatformOpen,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                    )
                },
                island = {
                    IslandScreen(
                        visible = navState.islandOpen,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onNavigateTo = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                },
                academic = {
                    AcademicHost(
                        page = navState.academicPage,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                    )
                },
            )

            // 页面专属设置面板：位于页面内容之上、底栏与星云球之下（挡板只压暗背后页面，不挡导航栏）。
            SettingsOverlay(
                settingsState = settingsState,
                uiScale = uiScale,
                onUpdateSchedule = { updateOnce() },
                profileSnapshot = profileSnapshot,
            )

            // 全部搜索子页（画在底部导航栏与星云球之前 → 导航栏始终在顶层不被遮挡）
            AllSearchOverlay(
                visible = navState.allSearchOpen,
                uiScale = uiScale,
                onDismiss = { navState.allSearchOpen = false },
                onSelectPage = { pageId ->
                    navState.allSearchOpen = false
                    PageNavigator.navigateTo(
                        targetPage = pageId,
                        sourcePage = AppPageId.ALL_SEARCH,
                    )
                },
            )

            // 详见 §8.1 A：dim 必须画在底栏之前
            if (orbState.inputScrimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(orbState.inputScrimAlpha)
                        .background(Color(0xFF0A140F)),
                )
            }

            val hideBottomBar = navState.shouldHideBottomBar(selectedTab)
            if (!hideBottomBar) {
                ShellBottomBar(
                    barMode = barMode,
                    barMorph = barMorph,
                    detailCourse = detailCourse,
                    detailProfileField = detailProfileField,
                    profileSnapshot = profileSnapshot,
                    contextualBar = contextualBar,
                    detailState = detailState,
                    scheduleForm = scheduleForm,
                    orbState = orbState,
                    inputText = inputText,
                    uiScale = uiScale,
                    selectedTab = selectedTab,
                    iconFillProgress = iconFillProgress,
                    itemColor = colors.navBar.colorItem,
                    indicatorColor = colors.navBar.colorIndicator,
                    iconSize = scaledDp(30.dp, uiScale),
                    labelSize = (8f * uiScale).sp,
                    iconStrokes = iconStrokes,
                    iconImages = iconImages,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    onInputChange = { inputText = it },
                    onTabSelected = {
                        selectedTab = it
                        navState.onTabSelected(settingsState)
                    },
                    onCollapse = ::collapseDetail,
                    onDismissImmediately = ::dismissMorphedBar,
                    onCancelCollapse = { barMorph.isCollapsing = false },
                    onWeekEdit = { dialogToggles.weekEdit = true },
                    onLocationEdit = { dialogToggles.locationEdit = true },
                    onLocationNav = { dialogToggles.locationNav = true },
                )
            }

            placeholderHint?.let { hint ->
                PlaceholderHint(
                    hint = hint,
                    uiScale = uiScale,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            if (!hideBottomBar) {
                // 星云球宿主：层级 dim -> 雷达波 -> 球体 由 OrbHost 内部保证，不能调换。
                OrbNebula(
                    state = orbState,
                    orbSize = scaledDp(78.dp, uiScale),
                    mode = mode,
                    barMode = barMode,
                    uiScale = uiScale,
                    keepOrbInContextual = contextualBar?.showOrb ?: true,
                    onModeChange = { mode = it },
                )
            }

            // 拖时间条时的遮罩：必须在星云球之后（维护者要求遮板遮住星云球）。
            RulerScrim(visible = rulerState.dragging)

            // 时间条（页面级 overlay）：在遮罩之后 → 浮在遮罩之上不被压暗；设置面板或独立根页面展开时随页面一并退让。
            if (settingsState.progress.value < 0.05f && !navState.rootOverlayOpen) {
                TimetableRulerOverlay(
                    selectedTab = selectedTab,
                    rulerState = rulerState,
                    uiScale = uiScale,
                    onDragStateChange = { rulerState.dragging = it },
                    onPickPeriod = { day, period, week ->
                        scheduleForm.openAdd(
                            ScheduleDraft(day = day, week = week, initialPeriod = period),
                        )
                    },
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }

            // 地点 / 周次 / 导航 三个子窗体。
            CourseDialogHost(
                course = detailCourse,
                detailState = detailState,
                uiScale = uiScale,
                showLocationEdit = dialogToggles.locationEdit,
                showWeekEdit = dialogToggles.weekEdit,
                showLocationNav = dialogToggles.locationNav,
                onDismissLocationEdit = { dialogToggles.locationEdit = false },
                onDismissWeekEdit = { dialogToggles.weekEdit = false },
                onDismissLocationNav = { dialogToggles.locationNav = false },
            )

            navState.activeUserDetail?.let { (uid, avatarUrl) ->
                ExploreUserDetailSheet(
                    userId = uid,
                    initialAvatarUrl = avatarUrl,
                    uiScale = uiScale,
                    isNight = effectiveNight,
                    onDismiss = { navState.activeUserDetail = null },
                    onOpenPost = { postId ->
                        navState.activeUserDetail = null
                        // 用户主页不是可停留的返回目标（无用户 id 无法复原），返回统一回到探索页
                        PageNavigator.navigateTo(
                            targetPage = AppPageId.explorePostDetail(postId),
                            sourcePage = AppPageId.EXPLORE,
                        )
                    },
                )
            }

            // 指导覆盖层：始终在最顶层（盖住底栏与星云球，才能高亮它们）
            GuideHost()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MainShellPreview() {
    NongyuAppPlusTheme { MainShell() }
}
