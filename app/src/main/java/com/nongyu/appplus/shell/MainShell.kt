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
import com.nongyu.appplus.shell.model.OrbMode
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
        ),
    )
    LaunchedEffect(resolvedShellPage) {
        CurrentPageHolder.updateShellPage(resolvedShellPage)
    }

    val pendingNav = PageNavigator.pendingRequest.value
    LaunchedEffect(pendingNav?.id) {
        val nav = pendingNav ?: return@LaunchedEffect
        when (val parsed = PageNavigationParser.parse(nav.targetPage)) {
            is ParsedPageTarget.Tab -> {
                selectedTab = parsed.tabIndex
                settingsState.open = false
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
                pendingProfileNavigation = null
                pendingExploreNavigation = null
                PageNavigator.consumePending(nav.id)
            }
            is ParsedPageTarget.ExplorePage -> {
                selectedTab = AppPageId.TAB_EXPLORE
                settingsState.open = false
                pendingProfileNavigation = null
                pendingExploreNavigation = nav
            }
            is ParsedPageTarget.ProfilePage -> {
                selectedTab = com.nongyu.appplus.shell.state.PROFILE_TAB
                settingsState.open = false
                pendingExploreNavigation = null
                pendingProfileNavigation = nav
            }
            else -> PageNavigator.consumePending(nav.id)
        }
    }

    // 详见 §8.5 C：图标线宽只读已解析结果，不要在此再 resolve()
    val (iconStrokes, iconImages) = rememberResolvedNavIcons()

    // 形态推导提前到 BoxWithConstraints 之前：内容区空白点击分层与球溶解都依赖它。
    val hasActiveDetail = detailCourse != null || detailProfileField != null
    val barMode = deriveBarMode(
        addingSchedule = scheduleForm.adding,
        scheduleDetailId = scheduleForm.detailId,
        hasDetailCourse = hasActiveDetail,
        orbMode = mode,
    )
    val orbState = rememberOrbShellState(mode, barMode)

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
            addSchedule = scaledDp(392.dp, uiScale),
            scheduleDetail = scaledDp(210.dp, uiScale),
        )
        val barMorph = rememberBarMorphState(
            barMode = barMode,
            detailKey = detailCourse?.id ?: detailProfileField?.key,
            navHeight = scaledDp(62.dp, uiScale),
            navCorner = scaledDp(20.dp, uiScale),
            cardCorner = scaledDp(26.dp, uiScale),
            barMetrics = barMetrics,
            maxCardHeight = maxHeight * 0.72f,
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

        BackHandler(enabled = hasActiveDetail && mode == OrbMode.Idle) {
            collapseDetail()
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
                CardAction.ClearDetail -> {
                    detailCourse = null
                    barMorph.isCollapsing = false
                }
                null -> when (intent) {
                    is ClickIntent.OpenDetail -> {
                        detailCourse = intent.course
                        barMorph.isCollapsing = false
                    }
                    is ClickIntent.OpenAddSchedule ->
                        scheduleForm.openAt(intent.day, intent.period, intent.week)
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
            onCollapseDetail = ::collapseDetail,
            onSettings = {
                settingsState.sectionKey = SettingsSectionKey.Timetable
                settingsState.open = true
            },
            onGearCenterChange = { settingsState.gearCenterPx = it },
            onUpdateSchedule = { updateOnce() },
            onOpenFromToolbar = { week, day -> scheduleForm.openFromToolbar(week, day) },
            onToggleScheduleDetail = { id -> scheduleForm.toggleDetail(id) },
            onPeriodColumnBounds = { top, h -> rulerState.onPeriodColumnBounds(top, h) },
            onIntent = ::applyIntent,
            onExitInputMode = { mode = OrbMode.Idle },
            explore = {
                ExploreHome(
                    uiScale = uiScale,
                    isNight = settingsState.profileNightMode,
                    pendingNavigation = pendingExploreNavigation,
                    onConsumeNavigation = { navId ->
                        pendingExploreNavigation = null
                        PageNavigator.consumePending(navId)
                    },
                    onSubpageChange = { exploreSubpage = it },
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
                        if (detailProfileField != null) {
                            detailProfileField = null
                            barMorph.isCollapsing = false
                        }
                    },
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

        // 详见 §8.1 A：dim 必须画在底栏之前
        if (orbState.inputScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(orbState.inputScrimAlpha)
                    .background(Color(0xFF0A140F)),
            )
        }

        val hideBottomBar = selectedTab == AppPageId.TAB_EXPLORE &&
            exploreSubpage == AppPageId.EXPLORE_ME_SCAN
        if (!hideBottomBar) {
            ShellBottomBar(
                barMode = barMode,
            barMorph = barMorph,
            detailCourse = detailCourse,
            detailProfileField = detailProfileField,
            profileSnapshot = profileSnapshot,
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
            },
            onCollapse = ::collapseDetail,
            // 详情卡「立即退出」：不走收拢动画，只清数据（与原版 onDismiss 一致）
            onDismissImmediately = {
                detailCourse = null
                detailProfileField = null
            },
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
                onModeChange = { mode = it },
            )
        }

        // 拖时间条时的遮罩：必须在星云球之后（维护者要求遮板遮住星云球）。
        RulerScrim(visible = rulerState.dragging)

        // 时间条（页面级 overlay）：在遮罩之后 → 浮在遮罩之上不被压暗；设置面板展开时随页面一并退让。
        if (settingsState.progress.value < 0.05f) {
            TimetableRulerOverlay(
                selectedTab = selectedTab,
                rulerState = rulerState,
                uiScale = uiScale,
                onDragStateChange = { rulerState.dragging = it },
                onPickPeriod = { day, period, week -> scheduleForm.openAt(day, period, week) },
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
            )
        }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MainShellPreview() {
    NongyuAppPlusTheme { MainShell() }
}
