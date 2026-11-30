package com.nongyu.appplus.shell

import com.nongyu.appplus.timetable.data.CourseRepository
import com.nongyu.appplus.design.uiScaleFor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import com.nongyu.appplus.design.ModalScrim
import com.nongyu.appplus.timetable.ui.TimetableRuler
import com.nongyu.appplus.timetable.ui.rememberWaterTilt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import com.nongyu.appplus.settings.logic.SettingsBuilders
import com.nongyu.appplus.settings.logic.TimetableSettings
import com.nongyu.appplus.settings.ui.SettingsPanel
import com.nongyu.appplus.settings.ui.SETTINGS_GEAR_DEGREES
import com.nongyu.appplus.settings.ui.settingsTween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.skin.LocalSkinResolution
import com.nongyu.appplus.skin.LocalSkinSource
import com.nongyu.appplus.icon.NavIconStrokes
import com.nongyu.appplus.design.NongyuAppPlusTheme
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.shell.bar.DetailCardContent
import com.nongyu.appplus.shell.bar.AddScheduleCardContent
import com.nongyu.appplus.shell.bar.ScheduleDetailCardContent
import com.nongyu.appplus.shell.bar.InputBarContent
import com.nongyu.appplus.shell.bar.MorphingBottomBar
import com.nongyu.appplus.shell.bar.NavRowContent
import com.nongyu.appplus.shell.orb.OrbHost
import com.nongyu.appplus.shell.geometry.BarMetrics
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.geometry.barTargetHeight
import com.nongyu.appplus.shell.dialogs.CourseLocationEditDialog
import com.nongyu.appplus.shell.dialogs.CourseLocationNavDialog
import com.nongyu.appplus.shell.dialogs.CourseWeekEditDialog
import com.nongyu.appplus.shell.dialogs.currentLocationOf
import com.nongyu.appplus.shell.geometry.DetailSnap
import com.nongyu.appplus.shell.intent.ClickIntent
import com.nongyu.appplus.shell.intent.OpenCard
import com.nongyu.appplus.shell.intent.currentOpenCard
import com.nongyu.appplus.shell.intent.resolveBlankSlotClick
import com.nongyu.appplus.shell.intent.resolveCourseClick
import com.nongyu.appplus.shell.geometry.snapDetailStage
import com.nongyu.appplus.shell.model.DetailStage
import com.nongyu.appplus.shell.model.DismissTarget
import com.nongyu.appplus.shell.model.OrbMode
import com.nongyu.appplus.shell.model.deriveBarMode
import com.nongyu.appplus.shell.model.dismissTargetOf
import com.nongyu.appplus.timetable.logic.TimetableGeometry
import com.nongyu.appplus.timetable.data.CourseUserStore
import com.nongyu.appplus.timetable.data.weekOfTerm
import com.nongyu.appplus.timetable.ui.classDaysOf
import com.nongyu.appplus.timetable.ui.weeksLabelOf
import com.nongyu.appplus.timetable.ui.LocationEditDialog
import com.nongyu.appplus.timetable.ui.WeekEditDialog
import com.nongyu.appplus.timetable.ui.LocationNavDialog
import com.nongyu.appplus.timetable.ui.TimetableScreen
import com.nongyu.appplus.profile.ui.ProfileStem
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.net.NetHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.nongyu.appplus.shell.overlay.RulerState
import com.nongyu.appplus.shell.overlay.rememberRulerState
import com.nongyu.appplus.shell.state.BarMorphState
import com.nongyu.appplus.shell.state.CourseDetailState
import com.nongyu.appplus.shell.state.ScheduleFormState
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.shell.state.rememberBarMorphState
import com.nongyu.appplus.shell.state.rememberCourseDetailState
import com.nongyu.appplus.shell.state.rememberScheduleFormState
import com.nongyu.appplus.shell.state.rememberSettingsPanelState

/**
 * 主框架与导航壳。
 *
 * 只做「读状态 → 传参 → 调回调」的**组合**，不实现任何具体功能：
 * 路由、底栏五形态、命中层级顺序、星云球状态、时间条置顶，都在这里接线；
 * 规则与内容分别在 `shell/ShellState.kt`、`shell/BarHeight.kt`、`shell/CardIntent.kt`、
 * `shell/bar/`、`shell/orb/`、`shell/dialogs/` 与 `timetable/logic/`。
 *
 * 改动前必读 `docs/specs/界面层.md` §4（边界）与 §8（事故档案）。
 */
private val TABS = listOf("全部", "课表", "探索", "个人")

// 考勤默认态的判定已下沉到 timetable/logic/PeriodEnded.kt（可单测），
// 此处直接用，不再保留 UI 层副本。

@Composable
fun MainShell() {
    val colors = NongyuTheme.colors
    val context = LocalContext.current
    val courseUserStore = remember { com.nongyu.appplus.timetable.data.CourseUserStore(context) }
    val coroutineScope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableStateOf(OrbMode.Idle) }
    var inputText by rememberSaveable { mutableStateOf("") }

    // 详见 docs/specs/界面层.md §8.5 状态与副作用 / 为何课程详情状态必须提升到 Shell
    var detailCourse by remember { mutableStateOf<CourseEntry?>(null) }

    // 画像缓存快照：先读本地 ProfileStore，切到「个人」Tab 时若仍缺关键字段（姓名/昵称/班级/专业），
    // 再经唯一 /me 出口（NongyuGateWay.me()，成功自动合并落盘）拉取一次并重读缓存。
    var profileSnapshot by remember { mutableStateOf<ProfileSnapshot?>(null) }
    val profileStore = remember { NetHolder.profileStore(context.applicationContext) }
    LaunchedEffect(selectedTab) {
        val cached = withContext(Dispatchers.IO) { profileStore.read() }
        profileSnapshot = cached
        if (selectedTab == 3 && com.nongyu.appplus.profile.logic.ProfileLogic.shouldRefreshMe(cached)) {
            withContext(Dispatchers.IO) { NetHolder.api(context.applicationContext).me() }
            profileSnapshot = withContext(Dispatchers.IO) { profileStore.read() }
        }
    }

    // 日程表单 + 明细卡：已搬到 ScheduleFormState（行为未改）。
    val scheduleForm = rememberScheduleFormState()

    // ---- 详情卡的可修改数据 ----
    // 已搬到 CourseDetailState（行为未改）。壳里只读字段、调方法。
    val detailState = rememberCourseDetailState(courseUserStore, coroutineScope, detailCourse)

    // 三个子窗体的开关
    var showLocationEdit by remember { mutableStateOf(false) }
    var showLocationNav by remember { mutableStateOf(false) }
    var showWeekEdit by remember { mutableStateOf(false) }
    // 占位按钮的轻提示（不接任何真实逻辑）
    var placeholderHint by remember { mutableStateOf<String?>(null) }
    // 更新课表：进行中标记（防连点）+ 重载触发键（成功后让课表页重读缓存）
    var updatingTimetable by remember { mutableStateOf(false) }
    var timetableReloadKey by remember { mutableIntStateOf(0) }
    // ---- 设置面板：已搬到 SettingsPanelState（行为未改）----
    val settingsState = rememberSettingsPanelState()

    // 票 #60 需求 4.1：切到课表 Tab 时，课表图标从底部往上变绿（800ms）。
    // 切走直接归零，不做离场动画（需求 5）。
    val iconFill = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            iconFill.snapTo(0f)
            iconFill.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 800,
                    easing = androidx.compose.animation.core.LinearOutSlowInEasing,
                ),
            )
        } else {
            iconFill.snapTo(0f)
        }
    }

    // 票 #60：节次行的真实屏幕范围（由 TimetableGrid 实测上报），
    // 时间条按它定位 —— 不再手算那些容易漏项的 padding 公式。
    //
    // ⚠️ 坐标系必须和时间条所在的 Box 一致。
    //
    // TimetableGrid 用 localToRoot 取到的是**整窗根坐标**（含状态栏一行）；
    // 而本函数的根 Box 在 NongyuApp 里已被 windowInsetsPadding(systemBars) 往里收过，
    // 时间条又是在这个 Box 里用 .padding(top = rulerTop) 定位的。
    // 两者原点相差一个状态栏高度 —— 2026-11-23 加全局 systemBars 避让后，
    // 时间尺就整体偏下了那么多。
    //
    // 所以记下本根 Box 自身的整窗偏移，收到上报时减掉，
    // 让 periodTopPx 变成「相对本 Box」的坐标，与时间条同一基准。
    // 时间条定位/拖动/计时都已搬进 RulerState（行为未改）。
    val rulerState = rememberRulerState()

    // 占位按钮的轻提示（设置 / 更新课表）：不接任何真实逻辑，只显示一句话。
    LaunchedEffect(placeholderHint) {
        // 提示出现 2.2s 后自动消失；用独立 effect 盯 placeholderHint，
        // 不放在组装点里，避免被后续重组打断。
        if (placeholderHint != null) {
            delay(2200)
            placeholderHint = null
        }
    }

    // 详见 docs/specs/界面层.md §8.5 C 图标线宽只读已解析结果，不要在此再 resolve()
    val skin = LocalSkinSource.current
    val resolution = LocalSkinResolution.current
    val iconStrokes = remember(skin, resolution) {
        NavIconStrokes.resolve(
            payload = resolution.resourcePayload(),
            builtIn = skin.builtIn.resources,
        )
    }
    // ADR-0009：图标位图覆盖（已是绝对路径，由 FileSkinSource 在启动路径拼好）。
    // 缺项 = 该项走几何绘制，逐图标回落。
    val iconImages = remember(resolution) { resolution.resourcePayload().iconImages }

    val active = mode != OrbMode.Idle

    // 退出激活态：返回键优先，其次再次点按。
    BackHandler(enabled = active) { mode = OrbMode.Idle }

    // 三形态判定提前到 BoxWithConstraints 之前：内容区「空白点击」分层需要它，
    // 星云球溶解/汇聚也依赖它。优先级规则住在 shell/ShellState.kt（deriveBarMode，有单测）。
    val barMode = deriveBarMode(
        addingSchedule = scheduleForm.adding,
        scheduleDetailId = scheduleForm.detailId,
        hasDetailCourse = detailCourse != null,
        orbMode = mode,
    )

    // 星云球动画团（雷达波 / 溶解 / 各淡入淡出）：收进 OrbShellState（行为未改）。
    // inputScale 原为未被读取的死代码，随本次抽离一并删除（对渲染无可观察影响）。
    val orbState = rememberOrbShellState(mode, barMode)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface.colorBackground),
    ) {
        // 详见 docs/specs/界面层.md §8.6 A uiScale 基准 411dp、上限 1.25
        val uiScale = uiScaleFor(maxWidth.value)

        // 「更新课表」的唯一实现：工具条按钮与设置面板里的同名条目都调它，
        // 避免两处各写一遍导致行为漂移（一个是 60s 限流，一个漏了就是 bug）。
        fun updateTimetableOnce() {
            if (!updatingTimetable) {
                updatingTimetable = true
                coroutineScope.launch {
                    val repo = CourseRepository(context)
                    repo.refreshFromJiaowu()
                        .onSuccess { count ->
                            if (!settingsState.quietRefresh) {
                                showTextToast(context, "课表已更新：$count 个时段", uiScale = uiScale)
                            }
                            timetableReloadKey++
                        }
                        .onFailure { e ->
                            val msg = when (e) {
                                is CourseRepository.TooFrequentException ->
                                    e.message ?: "更新过于频繁，请稍后再试"
                                else -> e.message ?: "更新课表失败"
                            }
                            showTextToast(context, msg, uiScale = uiScale, long = true)
                        }
                    updatingTimetable = false
                }
            }
        }
        fun s(dp: Dp): Dp = (dp.value * uiScale).dp

        val navHeight = s(62.dp)
        val navPadding = s(18.dp)
        val navCorner = s(20.dp)
        // 详见 docs/specs/界面层.md §8.6 B 球体也必须参与缩放
        val orbSize = s(78.dp)
        val iconSize = s(30.dp)
        val labelSize = (8f * uiScale).sp
        val density = LocalDensity.current

        // 详情卡三档高度：简介 128 / 详情 340 / 详情+删除 384（多出删除按钮一行 44dp）。
        val barMetrics = BarMetrics(
            brief = s(128.dp),
            full = s(340.dp),
            fullDelete = s(384.dp),
            addSchedule = s(392.dp),
            scheduleDetail = s(210.dp),
        )
        // 底部导航栏原地变形状态（高度动画、三档吸附、退出收拢、圆角与常态占位上报）：已抽离到 BarMorphState
        val barMorph = rememberBarMorphState(
            barMode = barMode,
            detailKey = detailCourse?.id,
            navHeight = navHeight,
            navCorner = navCorner,
            cardCorner = s(26.dp),
            barMetrics = barMetrics,
            onCollapseFinished = { detailCourse = null },
        )

        fun collapseDetail() {
            barMorph.requestCollapse(hasActiveDetail = detailCourse != null)
        }

        // 四个页面：目前只有「课表」与「个人」有实体内容。
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 量出本 Box 在整窗里的纵向偏移（= 全局 systemBars 避让吃掉的顶部高度）。
                .onGloballyPositioned { coords ->
                    rulerState.onRootOffset(
                        coords.localToRoot(androidx.compose.ui.geometry.Offset.Zero).y,
                    )
                },
        ) {
            // 详见 docs/specs/界面层.md §8.1 B 卡片外退出层：全屏 + 声明在底栏之前
            val dismissAction: (() -> Unit)? = when (dismissTargetOf(barMode)) {
                DismissTarget.Detail -> ({ collapseDetail() })
                DismissTarget.ScheduleDetail -> ({ scheduleForm.closeDetail() })
                DismissTarget.AddSchedule -> ({ scheduleForm.cancelAdd() })
                DismissTarget.None -> null
            }
            if (dismissAction != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                        ) { dismissAction() },
                )
            }

            if (selectedTab == 1) {
                // 点击规则住在 shell/CardIntent.kt（有单测）。两个入口语义**不同**：
                // - 点课程盒子：课程卡开着 → 直接切卡（不要求点两下）
                // - 点空白格：课程卡开着 → 直接清空（立即，不走收拢动画）
                val openCard = currentOpenCard(
                    addingSchedule = scheduleForm.adding,
                    scheduleDetailId = scheduleForm.detailId,
                    hasDetailCourse = detailCourse != null,
                )
                fun applyIntent(intent: ClickIntent) {
                    when (intent) {
                        ClickIntent.Dismiss -> when (openCard) {
                            OpenCard.AddSchedule -> scheduleForm.cancelAdd()
                            OpenCard.ScheduleDetail -> scheduleForm.closeDetail()
                            // 点课程盒子时退出走收拢动画（高度动画跑完再切内容）
                            OpenCard.DetailCourse -> collapseDetail()
                            OpenCard.None -> Unit
                        }
                        ClickIntent.DismissDetailImmediately -> {
                            detailCourse = null
                            barMorph.isCollapsing = false
                        }
                        is ClickIntent.OpenDetail -> {
                            detailCourse = intent.course
                            barMorph.isCollapsing = false
                        }
                        is ClickIntent.OpenAddSchedule -> {
                            scheduleForm.openAt(intent.day, intent.period, intent.week)
                        }
                    }
                }

                TimetableScreen(
                    navOccupiedPx = barMorph.navOccupiedHeightPx,
                    reloadSignal = timetableReloadKey,
                    deletedIds = detailState.deletedIds,
                    schedules = scheduleForm.addedSchedules,
                    onCourseClick = { course ->
                        applyIntent(resolveCourseClick(openCard, course))
                    },
                    onBlankSlotAdd = { day, period, week ->
                        applyIntent(resolveBlankSlotClick(openCard, day, period, week))
                    },
                    onSettings = { settingsState.open = true },
                    gearRotation = settingsState.progress.value * SETTINGS_GEAR_DEGREES,
                    gearTakenOver = settingsState.takenOver,
                    onGearCenterChange = { settingsState.gearCenterPx = it },
                    onUpdateSchedule = { updateTimetableOnce() },
                    onAddScheduleFromToolbar = { week, day ->
                        // 工具条入口：预填今天、第 1 节
                        scheduleForm.openFromToolbar(week, day)
                    },
                    // 日程卡只有开/关两态（维护者：「只有开关两态，拉下去就是关了这个卡片」）：
                    // 点卡或下拉横杠都是 toggle。
                    onScheduleClick = { sc ->
                        scheduleForm.toggleDetail(sc.id)
                    },
                    onRulerDragStateChange = { rulerState.dragging = it },
                    onPeriodColumnBounds = { top, h ->
                        // TimetableGrid 给的是整窗坐标；减掉本 Box 偏移换成相对坐标，
                        // 否则时间条会整体多下移一个状态栏高度。
                        rulerState.onPeriodColumnBounds(top, h)
                    },
                    onRulerFocusChange = { rulerState.focus = it },
                )
            }

            if (selectedTab == 3) {
                ProfileStem(
                    modifier = Modifier.fillMaxSize(),
                    orbSize = orbSize,
                    uiScale = uiScale,
                    profile = profileSnapshot,
                )
            }

            // 【输入态】维护者定义「除输入框外所有区域都是空白」。
            // 所以这层必须盖在课表**之上**，连课程盒子一起覆盖 —— 点哪都退出。
            // 输入框在底栏里、声明更靠后，它自己的 BasicTextField 会消费点击，不受影响。
            if (barMode == BarMode.Input) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x14000000))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                        ) {
                            mode = OrbMode.Idle
                        },
                )
            }
        }

        // 详见 docs/specs/界面层.md §8.1 A dim 必须画在底栏之前
        if (orbState.inputScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(orbState.inputScrimAlpha)
                    .background(Color(0xFF0A140F)),
            )
        }

        // 底部导航栏原地变形容器：外壳与动画已抽离到 MorphingBottomBar + BarMorphState
        MorphingBottomBar(
            barMode = barMode,
            morphState = barMorph,
            horizontalPadding = navPadding,
            verticalPadding = s(18.dp),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { showing ->
            when (showing) {
                BarMode.AddSchedule -> {
                    val slot = scheduleForm.adding
                    if (slot != null) {
                        AddScheduleCardContent(
                            day = slot.first,
                            startPeriod = slot.second,
                            week = slot.third,
                            uiScale = uiScale,
                            onSave = { entry -> scheduleForm.save(entry) },
                            onCancel = { scheduleForm.cancelAdd() },
                            onDrag = { deltaDp -> scheduleForm.onAddDrag(deltaDp) },
                            onDragEnd = { threshold -> scheduleForm.onAddDragEnd(threshold) },
                        )
                    }
                }
                BarMode.ScheduleDetail -> {
                    val sc = scheduleForm.addedSchedules.firstOrNull { it.id == scheduleForm.detailId }
                    if (sc != null) {
                        ScheduleDetailCardContent(
                            entry = sc,
                            uiScale = uiScale,
                            onUpdate = { updated -> scheduleForm.updateEntry(updated) },
                            onClose = { scheduleForm.closeDetail() },
                        )
                    }
                }
                BarMode.Detail -> {
                    val course = detailCourse
                    if (course != null) {
                        DetailCardContent(
                            course = course,
                            detailStage = barMorph.detailStage,
                            expandProgress = barMorph.expandProgress,
                            isCollapsing = barMorph.isCollapsing,
                            uiScale = uiScale,
                            location = detailState.locDay ?: detailState.locGeneral ?: course.room,
                            teacher = detailState.teacherOverride ?: course.teacher,
                            attendance = detailState.attendanceByDate,
                            attendanceStats = detailState.attendanceStats,
                            termStart = com.nongyu.appplus.timetable.data.MOCK_TERM_START,
                            note = detailState.noteText,
                            comments = detailState.comments,
                            hasMoreReviews = detailState.hasMoreReviews,
                            onCommentDetail = {
                                showTextToast(context, "查看评价详情：即将开放", uiScale = uiScale)
                            },
                            onCommentMore = {
                                showTextToast(context, "查看更多评价：即将开放", uiScale = uiScale)
                            },
                            onTeacherChange = { v -> detailState.onTeacherChange(v) },
                            onAttendanceToggle = { isoDate -> detailState.onAttendanceToggle(isoDate) },
                            onNoteChange = { text -> detailState.onNoteChange(text) },
                            onCommentAdd = { text -> detailState.onCommentAdd(text) },
                            onDelete = { detailState.onDelete() },
                            onCollapse = ::collapseDetail,
                            onDismiss = { detailCourse = null },
                            onWeekEdit = { showWeekEdit = true },
                            onLocationEdit = { showLocationEdit = true },
                            onLocationNav = { showLocationNav = true },
                            onDragStart = { barMorph.onDragStart() },
                            onDragDelta = { deltaDp -> barMorph.onDragDelta(deltaDp) },
                            onDragEnd = { barMorph.onDragEnd(allowDeleteStage = true) },
                        )
                    }
                }
                BarMode.Input -> {
                    InputBarContent(
                        inputText = inputText,
                        onInputChange = { inputText = it },
                        uiScale = uiScale,
                        s = ::s,
                    )
                }
                BarMode.Normal -> {
                    NavRowContent(
                        selectedTab = selectedTab,
                        onTabSelected = { selectedTab = it },
                        navAlpha = orbState.navAlpha,
                        iconFillProgress = iconFill.value,
                        itemColor = colors.navBar.colorItem,
                        indicatorColor = colors.navBar.colorIndicator,
                        iconSize = iconSize,
                        labelSize = labelSize,
                        iconStrokes = iconStrokes,
                        iconImages = iconImages,
                        s = ::s,
                    )
                }
            }
        }

        // 占位按钮的轻提示（设置 / 更新课表）：不接任何真实逻辑，只显示一句话。
        placeholderHint?.let { hint ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = s(120.dp))
                    .clip(RoundedCornerShape(s(10.dp)))
                    .background(Color(0xE60A140F))
                    .padding(horizontal = s(14.dp), vertical = s(8.dp)),
            ) {
                Text(
                    text = hint,
                    color = Color.White,
                    fontSize = (9f * uiScale).sp,
                    lineHeight = (12f * uiScale).sp,
                )
            }
        }

        // 星云球宿主（dim + 雷达波 + 球体 + 手势状态机）已搬到 shell/orb/OrbHost.kt。
        // 层级顺序 dim -> 雷达波 -> 球体 由 OrbHost 内部保证，不能调换。
        OrbHost(
            orbSize = orbSize,
            scale = orbState.orbScale * orbState.orbDissolveScale,
            alpha = orbState.orbAlpha * orbState.orbDissolveAlpha,
            dimAlpha = orbState.dimAlpha,
            pulse = orbState.pulseValue,
            pulseExpand = orbState.pulseExpand,
            mode = mode,
            onModeChange = { mode = it },
            onPulse = { expand -> orbState.onPulse(expand) },
            enabled = barMode == BarMode.Normal,
        )

        // ---- 票 #60：拖时间条时的遮罩 ----
        // 位置必须在**星云球之后**：维护者要求遮板也要遮住星云球。
        // 时间条仍然声明在它之后 → 时间条与时间文字浮在遮罩之上，不被压暗。
        ModalScrim(visible = rulerState.dragging)

        // ---- 全局设置面板（**层级最高**：盖住星云球、时间条与一切页面元素）----
        //
        // 位置必须在 OrbHost / ModalScrim **之后**：Compose 同层 Box 里后声明者在上，
        // 维护者 2026-11-17 要求「设置高于星云球」，所以这块是全文件最后一个浮层。
        //
        // 打开：齿轮旋转 + 面板贴右边缘滑入，左侧留 10% 空白；
        // 面板滑到包含齿轮后，齿轮克隆体随面板飞到标题行；
        // 点遮板或右上角 X 都走反向动画退回。
        if (settingsState.open || settingsState.progress.value > 0f) {
            SettingsPanel(
                content = SettingsBuilders.buildContent(
                    dayMode = settingsState.dayMode,
                    showWeekends = settingsState.showWeekends,
                    quietRefresh = settingsState.quietRefresh,
                ),
                uiScale = uiScale,
                gearSize = s(16.dp),
                gearCenterPx = settingsState.gearCenterPx,
                gearRotation = settingsState.progress.value * SETTINGS_GEAR_DEGREES,
                progress = settingsState.progress.value,
                onGearTakenOverChange = { settingsState.takenOver = it },
                onDismiss = { settingsState.open = false },
                onEntryClick = { key ->
                    when (key) {
                        TimetableSettings.Keys.UpdateSchedule -> {
                            // 复用工具条「更新课表」的同一套逻辑：先关面板再刷新
                            settingsState.open = false
                            updateTimetableOnce()
                        }

                        TimetableSettings.Keys.WebVpnLogin -> {
                            // 手动调度 WebVPN 登录弹窗：先收起设置面板（弹窗在根节点最顶层，
                            // 面板动画期间同时显示会打架），再投递 MANUAL 触发源。
                            // MANUAL 是显式操作，绕过「不同意」的抑制。
                            settingsState.open = false
                            com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
                                .request(
                                    com.nongyu.appplus.webvpn.model.WebVpnTrigger.MANUAL,
                                )
                        }

                        else -> Unit
                    }
                },
                onChoiceSelected = { key, index ->
                    if (key == TimetableSettings.Keys.DayWeekView) {
                        settingsState.dayMode = index == 1
                    }
                },
            )
        }

        // ---- 时间条（页面级 overlay）----
        if (selectedTab == 1) {
            // 详见 docs/specs/界面层.md §8.5 D 位置必须用 TimetableGrid 上报的实测值
            val rulerTop = with(density) { rulerState.periodTopPx.toDp() }
            val rulerHeight = with(density) { rulerState.periodHeightPx.toDp() }
            // 课表几何映射：滑动时间 / 松手节次 / 流水位置全部走它，
            // 于是与右侧课程行严格对齐（密度不均匀：45 分钟一节课 vs 150 分钟午休）。
            val geometry = remember(rulerHeight) {
                com.nongyu.appplus.timetable.logic.TimetableGeometry
                    .build(totalHeightDp = rulerHeight.value)
            }
            TimetableRuler(
                uiScale = uiScale,
                boxWidthRatio = 1f,
                waterFraction = geometry.fractionAtTime(rulerState.nowMinute),
                tiltDegrees = rememberWaterTilt(),
                onRelease = { fraction ->
                    val period = geometry.periodAtFraction(fraction)
                    val today = java.time.LocalDate.now()
                    scheduleForm.openAt(
                        today.dayOfWeek.value - 1,
                        period,
                        com.nongyu.appplus.timetable.data.weekOfTerm(today),
                    )
                },
                onDragStateChange = { rulerState.dragging = it },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = rulerTop)
                    .width(s(8.dp))
                    .height(if (rulerHeight.value > 0f) rulerHeight else 1.dp),
            )
        }

        // ---- 地点 / 周次 / 导航 三个子窗体 ----
        // 参数布线住在 shell/dialogs/CourseDialogs.kt，地点回落链只算一次。
        val dlgCourse = detailCourse
        val dlgClassDays = remember(dlgCourse?.id) {
            if (dlgCourse != null) classDaysOf(dlgCourse) else emptySet()
        }
        if (dlgCourse != null) {
            val dlgLocation = currentLocationOf(detailState.locDay, detailState.locGeneral, dlgCourse)
            if (showLocationEdit) {
                CourseLocationEditDialog(
                    course = dlgCourse,
                    currentLocation = dlgLocation,
                    uiScale = uiScale,
                    classDays = dlgClassDays,
                    onConfirm = { newLocation, days ->
                        detailState.onLocationConfirm(newLocation, days)
                    },
                    onDismiss = { showLocationEdit = false },
                )
            }
            if (showWeekEdit) {
                CourseWeekEditDialog(
                    course = dlgCourse,
                    uiScale = uiScale,
                    classDays = dlgClassDays,
                    initialExceptions = detailState.exceptionIsoDays.mapNotNull {
                        runCatching { java.time.LocalDate.parse(it) }.getOrNull()
                    }.toSet(),
                    onConfirm = { days -> detailState.onWeekConfirm(days) },
                    onDismiss = { showWeekEdit = false },
                )
            }
            if (showLocationNav) {
                CourseLocationNavDialog(
                    course = dlgCourse,
                    location = dlgLocation,
                    uiScale = uiScale,
                    onDismiss = { showLocationNav = false },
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
