package com.nongyu.appplus.shell

import com.nongyu.appplus.explore.ui.ExploreHome
import com.nongyu.appplus.explore.ui.ExploreUserDetailSheet
import com.nongyu.appplus.shell.state.TIMETABLE_TAB
import com.nongyu.appplus.shell.state.AutoDismissPlaceholderHint
import com.nongyu.appplus.shell.state.rememberTimetableIconFill
import com.nongyu.appplus.shell.geometry.LocalUiScale
import androidx.compose.runtime.CompositionLocalProvider
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.LocalAvatarBitmapLoader
import com.nongyu.appplus.design.LocalUserDetailOpener
import com.nongyu.appplus.design.NongyuAppPlusTheme
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.uiScaleFor
import com.nongyu.appplus.profile.data.AvatarImageLoader
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.ui.ProfileHome
import com.nongyu.appplus.secondclass.ui.SecondClassActivityDetailSheet
import com.nongyu.appplus.secondclass.ui.SecondClassActivityListSheet
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.settings.ui.SETTINGS_GEAR_DEGREES
import com.nongyu.appplus.shell.bar.ShellBottomBar
import com.nongyu.appplus.shell.content.ShellContentArea
import com.nongyu.appplus.shell.dialogs.CourseDialogHost
import com.nongyu.appplus.shell.geometry.BarMetrics
import com.nongyu.appplus.shell.geometry.rememberResolvedNavIcons
import com.nongyu.appplus.shell.geometry.scaledDp
import com.nongyu.appplus.shell.intent.ClickIntent
import com.nongyu.appplus.shell.intent.cardActionOf
import com.nongyu.appplus.shell.intent.CardAction
import com.nongyu.appplus.shell.intent.currentOpenCard
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.model.OrbMode
import com.nongyu.appplus.shell.model.Page
import com.nongyu.appplus.shell.model.PageCodec
import com.nongyu.appplus.shell.model.PageNavigationParser
import com.nongyu.appplus.shell.model.PageNavigationRequest
import com.nongyu.appplus.shell.model.ParsedPageTarget
import com.nongyu.appplus.shell.model.deriveBarMode
import com.nongyu.appplus.shell.orb.OrbNebula
import com.nongyu.appplus.shell.orb.rememberOrbShellState
import com.nongyu.appplus.shell.overlay.PlaceholderHint
import com.nongyu.appplus.shell.overlay.RulerScrim
import com.nongyu.appplus.shell.overlay.SettingsOverlay
import com.nongyu.appplus.shell.overlay.TimetableRulerOverlay
import com.nongyu.appplus.shell.overlay.rememberRulerState
import com.nongyu.appplus.shell.state.CurrentPageHolder
import com.nongyu.appplus.shell.state.PageNavigator
import com.nongyu.appplus.shell.state.rememberBarMorphState
import com.nongyu.appplus.shell.state.rememberCourseDetailState
import com.nongyu.appplus.shell.state.rememberDialogToggles
import com.nongyu.appplus.shell.state.rememberScheduleFormState
import com.nongyu.appplus.shell.state.rememberSettingsPanelState
import com.nongyu.appplus.shell.state.rememberUpdateTimetableState
import com.nongyu.appplus.shell.state.rememberProfileSnapshot
import com.nongyu.appplus.timetable.data.CourseUserStore
import com.nongyu.appplus.timetable.model.CourseEntry

/**
 * 主框架与导航壳 —— **只留骨架**。
 *
 * 职责只剩三件：**状态声明、副作用、声明顺序**。
 * 规则在 `shell/model`（形态推导）与 `shell/geometry`（高度吸附），
 * 状态持有者在 `shell/state`，浮层在 `shell/overlay`，内容在 `shell/content` 与 `shell/bar`。
 *
 * 改这个文件时只动参数，**不要调整浮层的先后**：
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
    // 夜间三态 + 系统深色 → 是否夜间（各子页沿用 isNight 布尔，语义与之前一致）
    val effectiveNight = com.nongyu.appplus.settings.logic.NightModeLogic.isDark(
        settingsState.nightMode,
        androidx.compose.foundation.isSystemInDarkTheme(),
    )
    var selectedTab by rememberSaveable { mutableIntStateOf(settingsState.snapshot.startupTab) }
    var mode by rememberSaveable { mutableStateOf(OrbMode.Idle) }
    var inputText by rememberSaveable { mutableStateOf("") }

    // 详见 docs/specs/界面层.md §8.5：课程详情与画像字段详情状态提升到 Shell（共用底栏 BarMode.Detail）
    var detailCourse by remember { mutableStateOf<CourseEntry?>(null) }
    var detailProfileField by remember { mutableStateOf<ProfileFieldItem?>(null) }
    var activeUserDetail by remember { mutableStateOf<Pair<Long, String?>?>(null) }
    var profileSubpage by remember { mutableStateOf<String?>(null) }
    var pendingProfileNavigation by remember { mutableStateOf<PageNavigationRequest?>(null) }
    var exploreSubpage by remember { mutableStateOf<String?>(null) }
    var pendingExploreNavigation by remember { mutableStateOf<PageNavigationRequest?>(null) }
    // 二课活动根页面（独立于 Tab 的全屏页面）：null = 未打开；
    // Page.SecondClass（列表）、Page.SecondClassSub.Overview（总览）或 Page.SecondClassSub.Detail(actId)（详情）。
    var secondClassPage by remember { mutableStateOf<Page?>(null) }
    // 课程学习平台根页面（独立于 Tab 的全屏页面，当前仅深链进入）。
    var learningPlatformOpen by remember { mutableStateOf(false) }
    // 农屿迷你生态星球根页面（独立于 Tab 的全屏页面）。
    var islandOpen by remember { mutableStateOf(false) }
    // 全部搜索子页（点击「全部」浮岛页顶部搜索栏或深链 nongyu://page/all:search 进入）。
    var allSearchOpen by remember { mutableStateOf(false) }
    // 学务工作台根页面及其子页（独立于 Tab 的全屏页面）。
    var academicPage by remember { mutableStateOf<Page?>(null) }

    // 切换 Tab 时关闭另一页残留的详情卡
    LaunchedEffect(selectedTab) {
        if (selectedTab != TIMETABLE_TAB) detailCourse = null
        if (selectedTab != com.nongyu.appplus.shell.state.PROFILE_TAB) detailProfileField = null
    }

    // ---- 个人画像快照 ----
    val profileSnapshot = rememberProfileSnapshot(selectedTab)

    // ---- 各状态持有者 ----
    val scheduleForm = rememberScheduleFormState()
    val detailState = rememberCourseDetailState(courseUserStore, coroutineScope, detailCourse)
    val dialogToggles = rememberDialogToggles()
    var placeholderHint by remember { mutableStateOf<String?>(null) }
    val rulerState = rememberRulerState()
    val updateTimetable = rememberUpdateTimetableState()

    // 票 #60 需求 4.1：切到课表 Tab 时图标从底部往上变绿（详见 shell/state/ShellEffects.kt）
    val iconFillProgress = rememberTimetableIconFill(selectedTab, TIMETABLE_TAB)

    // 占位轻提示 2.2s 后自动消失
    AutoDismissPlaceholderHint(placeholderHint) { placeholderHint = null }

    val resolvedShellPage = AppPageId.resolveMainShellPage(
        AppPageId.ShellPageInput(
            selectedTab = selectedTab,
            orbMode = mode,
            settingsOpen = settingsState.open,
            settingsSectionName = settingsState.sectionKey.name,
            rulerDragging = rulerState.dragging,
            locationEditOpen = dialogToggles.locationEdit,
            weekEditOpen = dialogToggles.weekEdit,
            locationNavOpen = dialogToggles.locationNav,
            addingSchedule = scheduleForm.adding != null,
            scheduleDetailOpen = scheduleForm.detailId != null,
            courseDetailOpen = detailCourse != null,
            profileFieldDetailOpen = detailProfileField != null,
            profileFieldKey = detailProfileField?.key?.name,
            profileSubpage = profileSubpage?.let { PageCodec.parse(it) },
            exploreSubpage = exploreSubpage?.let { PageCodec.parse(it) },
            secondClassSubpage = secondClassPage,
            learningPlatformOpen = learningPlatformOpen,
            islandOpen = islandOpen,
            allSearchOpen = allSearchOpen,
            academicSubpage = academicPage,
        ),
    )
    LaunchedEffect(resolvedShellPage) {
        CurrentPageHolder.updateShellPage(resolvedShellPage)
    }

    // 首次使用检查：进入某个一级页时按约定 key（`<页面>_intro`）问后端有没有指导。
    // 有没有、长什么样、要不要再弹，全由后端配置 + 本地已读版本决定；这里不含任何指导内容。
    LaunchedEffect(Unit) {
        com.nongyu.appplus.shell.data.UsageHabitStore.attach(context)
        while (true) {
            kotlinx.coroutines.delay(com.nongyu.appplus.shell.data.UsageHabitStore.UPLOAD_INTERVAL_MS)
            com.nongyu.appplus.shell.data.UsageHabitStore.uploadPendingIfDue()
        }
    }
    LaunchedEffect(selectedTab) {
        val pageKey = when (selectedTab) {
            AppPageId.TAB_ALL -> AppPageId.ALL
            AppPageId.TAB_TIMETABLE -> AppPageId.TIMETABLE
            AppPageId.TAB_EXPLORE -> AppPageId.EXPLORE
            else -> AppPageId.PROFILE
        }
        com.nongyu.appplus.guide.ui.GuideController.requestAuto("${pageKey}_intro")
    }

    val pendingNav = PageNavigator.pendingRequest.value
    LaunchedEffect(pendingNav?.id) {
        val nav = pendingNav ?: return@LaunchedEffect
        when (val parsed = PageNavigationParser.parse(nav.targetPage)) {
            is ParsedPageTarget.Tab -> {
                selectedTab = parsed.tabIndex
                settingsState.open = false
                secondClassPage = null
                learningPlatformOpen = false
                islandOpen = false
                allSearchOpen = false
                academicPage = null
                pendingProfileNavigation = null
                if (parsed.tabIndex == AppPageId.TAB_EXPLORE) {
                    pendingExploreNavigation = nav
                } else {
                    pendingExploreNavigation = null
                    PageNavigator.consumePending(nav.id)
                }
            }
            is ParsedPageTarget.TimetableSettings -> {
                selectedTab = TIMETABLE_TAB
                settingsState.sectionKey = SettingsSectionKey.Timetable
                settingsState.gearCenterPx = null
                settingsState.open = true
                secondClassPage = null
                learningPlatformOpen = false
                islandOpen = false
                academicPage = null
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                PageNavigator.consumePending(nav.id)
            }
            ParsedPageTarget.TimetableColorScheme -> {
                selectedTab = TIMETABLE_TAB
                settingsState.sectionKey = SettingsSectionKey.Timetable
                settingsState.gearCenterPx = null
                settingsState.pendingColorSchemeDialog = true
                settingsState.open = true
                secondClassPage = null
                learningPlatformOpen = false
                islandOpen = false
                academicPage = null
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                PageNavigator.consumePending(nav.id)
            }
            ParsedPageTarget.ExploreSettings -> {
                selectedTab = AppPageId.TAB_EXPLORE
                settingsState.sectionKey = SettingsSectionKey.Activity
                settingsState.gearCenterPx = null
                settingsState.open = true
                secondClassPage = null
                learningPlatformOpen = false
                islandOpen = false
                academicPage = null
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                PageNavigator.consumePending(nav.id)
            }
            is ParsedPageTarget.ExplorePage -> {
                selectedTab = AppPageId.TAB_EXPLORE
                settingsState.open = false
                secondClassPage = null
                learningPlatformOpen = false
                islandOpen = false
                academicPage = null
                pendingProfileNavigation = null
                pendingExploreNavigation = nav
            }
            is ParsedPageTarget.ProfilePage -> {
                selectedTab = com.nongyu.appplus.shell.state.PROFILE_TAB
                settingsState.open = false
                secondClassPage = null
                learningPlatformOpen = false
                islandOpen = false
                academicPage = null
                pendingExploreNavigation = null
                pendingProfileNavigation = nav
            }
            is ParsedPageTarget.SecondClassPage -> {
                // 二课活动是独立根页面：不切 Tab、不经过个人页，直接打开列表、总览或详情
                settingsState.open = false
                learningPlatformOpen = false
                islandOpen = false
                academicPage = null
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                secondClassPage = PageCodec.parse(nav.targetPage)
                PageNavigator.consumePending(nav.id)
            }
            ParsedPageTarget.LearningPlatformPage -> {
                // 课程学习平台是独立根页面（当前仅深链进入）
                settingsState.open = false
                secondClassPage = null
                islandOpen = false
                academicPage = null
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                learningPlatformOpen = true
                PageNavigator.consumePending(nav.id)
            }
            ParsedPageTarget.AllSearchPage -> {
                selectedTab = AppPageId.TAB_ALL
                settingsState.open = false
                secondClassPage = null
                learningPlatformOpen = false
                academicPage = null
                islandOpen = false
                allSearchOpen = true
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                PageNavigator.consumePending(nav.id)
            }
            ParsedPageTarget.IslandPage -> {
                // 农屿迷你生态星球即「全部」Tab（Tab 0），统一单真源避免重复创建 Filament 引擎
                selectedTab = AppPageId.TAB_ALL
                settingsState.open = false
                secondClassPage = null
                learningPlatformOpen = false
                academicPage = null
                islandOpen = false
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                PageNavigator.consumePending(nav.id)
            }
            is ParsedPageTarget.AcademicPage -> {
                // 学务工作台是独立根页面
                settingsState.open = false
                secondClassPage = null
                learningPlatformOpen = false
                islandOpen = false
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                academicPage = PageCodec.parse(nav.targetPage)
                PageNavigator.consumePending(nav.id)
            }
            is ParsedPageTarget.Guide -> {
                // 深链：先（可选）跳到宿主页，再强制播放该指导
                PageNavigator.consumePending(nav.id)
                parsed.hostPage?.let { host ->
                    PageNavigator.navigateTo(host, sourcePage = nav.sourcePage, recordBackStack = false)
                }
                com.nongyu.appplus.guide.ui.GuideController.requestForce(parsed.guideKey)
            }
            else -> PageNavigator.consumePending(nav.id)
        }
    }

    // 详见 §8.5 C：图标线宽只读已解析结果，不要在此再 resolve()
    val (iconStrokes, iconImages) = rememberResolvedNavIcons()

    // 形态推导提前到 BoxWithConstraints 之前：内容区空白点击分层与球溶解都依赖它。
    val contextualBar = com.nongyu.appplus.shell.state.ContextualBarHolder.active.value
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
        val density = LocalDensity.current
        // 浮层（设置面板 / 时间条 / 底栏）直接读它换算 dp，不必层层传 s()
        CompositionLocalProvider(
        LocalUiScale provides uiScale,
        LocalAvatarBitmapLoader provides { ctx, url -> AvatarImageLoader.load(ctx, url) },
        LocalUserDetailOpener provides { uid, avatarUrl -> activeUserDetail = uid to avatarUrl },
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

        val isBarMorphed = barMode != BarMode.Normal && barMode != BarMode.Input

        /** 统一退出所有底栏变形态（课程详情 / 个人字段详情 / 日程详情 / 添加日程）。 */
        fun dismissMorphedBar() {
            detailCourse = null
            detailProfileField = null
            scheduleForm.cancelAdd()
            scheduleForm.closeDetail()
            barMorph.isCollapsing = false
        }

        BackHandler(enabled = isBarMorphed && mode == OrbMode.Idle) {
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
                // 点课程盒子退详情：走收拢动画（高度跑完再切内容）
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
                            com.nongyu.appplus.timetable.logic.ScheduleDraft(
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
                scheduleForm.openAdd(
                    com.nongyu.appplus.timetable.logic.ScheduleDraft(
                        day = day,
                        week = week,
                        initialPeriod = 1,
                    ),
                )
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
                    com.nongyu.appplus.island.ui.IslandScreen(
                        visible = selectedTab == 0,
                        uiScale = uiScale,
                        isTabRoot = true,
                        onDismiss = {},
                        onNavigateTo = { pageId ->
                            PageNavigator.navigateTo(pageId)
                        },
                        onOpenSearch = {
                            allSearchOpen = true
                        },
                        hideSearchBar = allSearchOpen,
                    )
                }
            },
            explore = {
                ExploreHome(
                    uiScale = uiScale,
                    isNight = effectiveNight,
                    pendingNavigation = pendingExploreNavigation,
                    onConsumeNavigation = { navId ->
                        pendingExploreNavigation = null
                        PageNavigator.consumePending(navId)
                    },
                    onSubpageChange = { exploreSubpage = it },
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
                    pendingNavigation = pendingProfileNavigation,
                    onConsumeNavigation = { navId ->
                        pendingProfileNavigation = null
                        PageNavigator.consumePending(navId)
                    },
                    onSubpageChange = { profileSubpage = it },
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
                        if (isBarMorphed) dismissMorphedBar()
                    },
                )
            },
            secondClass = {
                when (val sc = secondClassPage) {
                    is Page.SecondClassSub.Overview -> com.nongyu.appplus.secondclass.ui.SecondClassOverviewScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = {
                            PageNavigator.goBack()
                        },
                        onOpenDetail = { actId ->
                            PageNavigator.navigateTo(
                                AppPageId.secondClassActivityDetail(actId),
                            )
                        },
                    )
                    is Page.SecondClassSub.MyActivities -> SecondClassActivityListSheet(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = {
                            PageNavigator.goBack()
                        },
                        onOpenDetail = { actId ->
                            PageNavigator.navigateTo(
                                AppPageId.secondClassActivityDetail(actId),
                            )
                        },
                    )
                    is Page.SecondClassSub.Credits -> com.nongyu.appplus.secondclass.ui.SecondClassCreditsScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                    )
                    is Page.SecondClassSub.Collect -> com.nongyu.appplus.secondclass.ui.SecondClassCollectScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenDetail = { actId ->
                            PageNavigator.navigateTo(
                                AppPageId.secondClassActivityDetail(actId),
                            )
                        },
                    )
                    is Page.SecondClassSub.Honesty -> com.nongyu.appplus.secondclass.ui.SecondClassHonestyScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                    )
                    is Page.SecondClassSub.Actions -> com.nongyu.appplus.secondclass.ui.SecondClassActionsScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                    )
                    is Page.SecondClassSub.Detail -> SecondClassActivityDetailSheet(
                        actId = sc.actId.orEmpty(),
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = {
                            // 详情页返回：走全局返回栈（回列表或回来源页）
                            PageNavigator.goBack()
                        },
                    )
                    is Page.SecondClass -> com.nongyu.appplus.secondclass.ui.SecondClassHomeScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = {
                            PageNavigator.goBack()
                        },
                        onOpenPage = { pageId ->
                            PageNavigator.navigateTo(pageId)
                        },
                        onOpenDetail = { actId ->
                            PageNavigator.navigateTo(
                                AppPageId.secondClassActivityDetail(actId),
                            )
                        },
                    )
                    else -> Unit
                }
            },
            learningPlatform = {
                com.nongyu.appplus.school.ui.LearningPlatformScreen(
                    visible = learningPlatformOpen,
                    isNight = effectiveNight,
                    uiScale = uiScale,
                    onDismiss = {
                        PageNavigator.goBack()
                    },
                )
            },
            island = {
                com.nongyu.appplus.island.ui.IslandScreen(
                    visible = islandOpen,
                    uiScale = uiScale,
                    onDismiss = {
                        PageNavigator.goBack()
                    },
                    onNavigateTo = { pageId ->
                        PageNavigator.navigateTo(pageId)
                    },
                )
            },
            academic = {
                when (academicPage) {
                    is Page.Academic -> com.nongyu.appplus.academic.ui.AcademicHomeScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                    is Page.AcademicSub.Courses -> com.nongyu.appplus.academic.ui.AcademicCourseListScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                    )
                    is Page.AcademicSub.CourseSelection -> com.nongyu.appplus.academic.ui.AcademicCourseSelectionScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                    is Page.AcademicSub.Evaluation -> com.nongyu.appplus.academic.ui.AcademicEvaluationScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                    is Page.AcademicSub.EvaluationForm -> {
                        val evalFormPage = academicPage as Page.AcademicSub.EvaluationForm
                        com.nongyu.appplus.academic.ui.AcademicEvaluationFormScreen(
                            bh = evalFormPage.bh,
                            visible = true,
                            isNight = effectiveNight,
                            uiScale = uiScale,
                            onDismiss = { PageNavigator.goBack() },
                        )
                    }
                    is Page.AcademicSub.ReturnCheckin -> com.nongyu.appplus.school.ui.ReturnCheckinListScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                    is Page.AcademicSub.ReturnCheckinDetail -> {
                        val checkinDetailPage = academicPage as Page.AcademicSub.ReturnCheckinDetail
                        com.nongyu.appplus.school.ui.ReturnCheckinDetailScreen(
                            uuid = checkinDetailPage.uuid,
                            visible = true,
                            isNight = effectiveNight,
                            uiScale = uiScale,
                            onDismiss = { PageNavigator.goBack() },
                        )
                    }
                    is Page.AcademicSub.FileQuery -> com.nongyu.appplus.school.ui.FileQueryListScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                    is Page.AcademicSub.FileQueryDetail -> {
                        val fileDetailPage = academicPage as Page.AcademicSub.FileQueryDetail
                        com.nongyu.appplus.school.ui.FileQueryDetailScreen(
                            uuid = fileDetailPage.uuid,
                            visible = true,
                            isNight = effectiveNight,
                            uiScale = uiScale,
                            onDismiss = { PageNavigator.goBack() },
                            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                        )
                    }
                    is Page.AcademicSub.Leave -> com.nongyu.appplus.school.ui.LeaveListScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                    is Page.AcademicSub.LeaveApply -> com.nongyu.appplus.school.ui.LeaveApplyScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                    )
                    is Page.AcademicSub.LeaveDetail -> {
                        val leaveDetailPage = academicPage as Page.AcademicSub.LeaveDetail
                        com.nongyu.appplus.school.ui.LeaveDetailScreen(
                            uuid = leaveDetailPage.uuid,
                            visible = true,
                            isNight = effectiveNight,
                            uiScale = uiScale,
                            onDismiss = { PageNavigator.goBack() },
                        )
                    }
                    is Page.AcademicSub.DayBoarder -> com.nongyu.appplus.school.ui.DayBoarderListScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                        onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
                    )
                    is Page.AcademicSub.DayBoarderApply -> com.nongyu.appplus.school.ui.DayBoarderApplyScreen(
                        visible = true,
                        isNight = effectiveNight,
                        uiScale = uiScale,
                        onDismiss = { PageNavigator.goBack() },
                    )
                    is Page.AcademicSub.DayBoarderDetail -> {
                        val dbDetailPage = academicPage as Page.AcademicSub.DayBoarderDetail
                        com.nongyu.appplus.school.ui.DayBoarderDetailScreen(
                            uuid = dbDetailPage.uuid,
                            visible = true,
                            isNight = effectiveNight,
                            uiScale = uiScale,
                            onDismiss = { PageNavigator.goBack() },
                        )
                    }
                    else -> Unit
                }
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
        com.nongyu.appplus.island.ui.AllSearchOverlay(
            visible = allSearchOpen,
            uiScale = uiScale,
            onDismiss = { allSearchOpen = false },
            onSelectPage = { pageId ->
                allSearchOpen = false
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

        val hideBottomBar = islandOpen ||
            (selectedTab == AppPageId.TAB_EXPLORE &&
                exploreSubpage == AppPageId.EXPLORE_ME_SCAN)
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
                settingsState.open = false
                // 用户点底栏切 Tab：退出二课根页面（二级页面不随 Tab 停留）
                secondClassPage = null
            },
            onCollapse = ::collapseDetail,
            // 详情卡「立即退出」：不走收拢动画，只清数据（与原版 onDismiss 一致）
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
        val rootOverlayOpen = secondClassPage != null ||
            learningPlatformOpen ||
            islandOpen ||
            allSearchOpen ||
            academicPage != null
        if (settingsState.progress.value < 0.05f && !rootOverlayOpen) {
            TimetableRulerOverlay(
                selectedTab = selectedTab,
                rulerState = rulerState,
                uiScale = uiScale,
                onDragStateChange = { rulerState.dragging = it },
                onPickPeriod = { day, period, week ->
                    scheduleForm.openAdd(
                        com.nongyu.appplus.timetable.logic.ScheduleDraft(
                            day = day,
                            week = week,
                            initialPeriod = period,
                        ),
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

        activeUserDetail?.let { (uid, avatarUrl) ->
            ExploreUserDetailSheet(
                userId = uid,
                initialAvatarUrl = avatarUrl,
                uiScale = uiScale,
                isNight = colors.surface.colorCard.red < 0.5f,
                onDismiss = { activeUserDetail = null },
                onOpenPost = { postId ->
                    activeUserDetail = null
                    // 用户主页不是可停留的返回目标（无用户 id 无法复原），返回统一回到探索页
                    PageNavigator.navigateTo(
                        targetPage = AppPageId.explorePostDetail(postId),
                        sourcePage = AppPageId.EXPLORE,
                    )
                },
            )
        }

        // 指导覆盖层：始终在最顶层（盖住底栏与星云球，才能高亮它们）
        com.nongyu.appplus.guide.ui.GuideHost()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MainShellPreview() {
    NongyuAppPlusTheme { MainShell() }
}
