package com.nongyu.appplus.shell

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
import com.nongyu.appplus.design.NongyuAppPlusTheme
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.uiScaleFor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import com.nongyu.appplus.profile.logic.FieldBackdropLogic
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.ui.ProfileFieldBackdrop
import com.nongyu.appplus.profile.ui.ProfileStem
import com.nongyu.appplus.profile.ui.ProfileSunToggleHotspot
import com.nongyu.appplus.profile.ui.ProfileWeatherBadge
import com.nongyu.appplus.profile.ui.rememberProfileWeatherSnapshot
import com.nongyu.appplus.profile.ui.rememberResolvedProfileBackdrop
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
import com.nongyu.appplus.shell.model.OrbMode
import com.nongyu.appplus.shell.model.deriveBarMode
import com.nongyu.appplus.shell.orb.OrbNebula
import com.nongyu.appplus.shell.orb.rememberOrbShellState
import com.nongyu.appplus.shell.overlay.PlaceholderHint
import com.nongyu.appplus.shell.overlay.RulerScrim
import com.nongyu.appplus.shell.overlay.SettingsOverlay
import com.nongyu.appplus.shell.overlay.TimetableRulerOverlay
import com.nongyu.appplus.shell.overlay.rememberRulerState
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

    // ---- 页面路由 ----
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableStateOf(OrbMode.Idle) }
    var inputText by rememberSaveable { mutableStateOf("") }

    // 详见 docs/specs/界面层.md §8.5：课程详情与画像字段详情状态提升到 Shell（共用底栏 BarMode.Detail）
    var detailCourse by remember { mutableStateOf<CourseEntry?>(null) }
    var detailProfileField by remember { mutableStateOf<ProfileFieldItem?>(null) }

    // 切换 Tab 时关闭另一页残留的详情卡
    LaunchedEffect(selectedTab) {
        if (selectedTab != TIMETABLE_TAB) detailCourse = null
        if (selectedTab != com.nongyu.appplus.shell.state.PROFILE_TAB) detailProfileField = null
    }

    // ---- 画像快照与个人页昼夜/天气/开场动画 ----
    val profileSnapshot = rememberProfileSnapshot(selectedTab)
    val weatherSnapshot = rememberProfileWeatherSnapshot(selectedTab)
    val customProfileBackdrop = rememberResolvedProfileBackdrop()
    var profileNightMode by rememberSaveable { mutableStateOf(false) }
    val profileIntroProgress = remember { Animatable(0f) }
    LaunchedEffect(selectedTab) {
        if (selectedTab == com.nongyu.appplus.shell.state.PROFILE_TAB) {
            profileIntroProgress.snapTo(0f)
            profileIntroProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2400, easing = LinearEasing),
            )
        }
    }

    // ---- 各状态持有者 ----
    val scheduleForm = rememberScheduleFormState()
    val detailState = rememberCourseDetailState(courseUserStore, coroutineScope, detailCourse)
    val dialogToggles = rememberDialogToggles()
    var placeholderHint by remember { mutableStateOf<String?>(null) }
    val settingsState = rememberSettingsPanelState()
    val rulerState = rememberRulerState()
    val updateTimetable = rememberUpdateTimetableState()

    // 票 #60 需求 4.1：切到课表 Tab 时图标从底部往上变绿（详见 shell/state/ShellEffects.kt）
    val iconFillProgress = rememberTimetableIconFill(selectedTab, TIMETABLE_TAB)

    // 占位轻提示 2.2s 后自动消失
    AutoDismissPlaceholderHint(placeholderHint) { placeholderHint = null }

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
        CompositionLocalProvider(LocalUiScale provides uiScale) {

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
        fun updateOnce() = updateTimetable.run(
            context = context,
            scope = coroutineScope,
            uiScale = uiScale,
            quiet = settingsState.quietRefresh,
        )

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
            onSettings = { settingsState.open = true },
            onGearCenterChange = { settingsState.gearCenterPx = it },
            onUpdateSchedule = { updateOnce() },
            onOpenFromToolbar = { week, day -> scheduleForm.openFromToolbar(week, day) },
            onToggleScheduleDetail = { id -> scheduleForm.toggleDetail(id) },
            onPeriodColumnBounds = { top, h -> rulerState.onPeriodColumnBounds(top, h) },
            onIntent = ::applyIntent,
            onExitInputMode = { mode = OrbMode.Idle },
            profile = {
                val orbSize = scaledDp(78.dp, uiScale)
                val introP = profileIntroProgress.value
                Box(modifier = Modifier.fillMaxSize()) {
                    ProfileFieldBackdrop(
                        orbSize = orbSize,
                        weather = weatherSnapshot.weather,
                        isNight = profileNightMode,
                        introProgress = introP,
                        customBackdrop = customProfileBackdrop,
                        uiScale = uiScale,
                    )
                    ProfileStem(
                        modifier = Modifier.fillMaxSize(),
                        orbSize = orbSize,
                        uiScale = uiScale,
                        profile = profileSnapshot,
                        growthOverride = FieldBackdropLogic.stemGrowthAt(introP),
                        isNight = profileNightMode,
                        onFieldClick = { clickedField ->
                            if (detailProfileField?.key == clickedField.key && !barMorph.isCollapsing) {
                                collapseDetail()
                            } else {
                                detailCourse = null
                                detailProfileField = clickedField
                                barMorph.isCollapsing = false
                            }
                        },
                    )
                    ProfileWeatherBadge(
                        snapshot = weatherSnapshot,
                        isNight = profileNightMode,
                        uiScale = uiScale,
                    )
                    ProfileSunToggleHotspot(
                        isNight = profileNightMode,
                        onToggle = { profileNightMode = !profileNightMode },
                        uiScale = uiScale,
                    )
                }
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
            onTabSelected = { selectedTab = it },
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

        placeholderHint?.let { hint ->
            PlaceholderHint(
                hint = hint,
                uiScale = uiScale,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // 星云球宿主：层级 dim -> 雷达波 -> 球体 由 OrbHost 内部保证，不能调换。
        OrbNebula(
            state = orbState,
            orbSize = scaledDp(78.dp, uiScale),
            mode = mode,
            barMode = barMode,
            onModeChange = { mode = it },
        )

        // 拖时间条时的遮罩：必须在星云球之后（维护者要求遮板遮住星云球）。
        RulerScrim(visible = rulerState.dragging)

        // 设置面板层级最高：必须在 OrbHost / ModalScrim 之后（维护者 2026-11-17 要求）。
        SettingsOverlay(
            settingsState = settingsState,
            uiScale = uiScale,
            onUpdateSchedule = { updateOnce() },
        )

        // 时间条（页面级 overlay）：在遮罩之后 → 浮在遮罩之上不被压暗。
        TimetableRulerOverlay(
            selectedTab = selectedTab,
            rulerState = rulerState,
            uiScale = uiScale,
            onDragStateChange = { rulerState.dragging = it },
            onPickPeriod = { day, period, week -> scheduleForm.openAt(day, period, week) },
            modifier = Modifier.align(Alignment.TopStart),
        )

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
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MainShellPreview() {
    NongyuAppPlusTheme { MainShell() }
}
