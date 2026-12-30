package com.nongyu.appplus.timetable.ui

import com.nongyu.appplus.design.uiScaleFor
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.nongyu.appplus.timetable.model.coursesInWeek
import com.nongyu.appplus.timetable.model.mergeAdjacent
import com.nongyu.appplus.timetable.logic.TimetableAxis
import com.nongyu.appplus.timetable.model.TOTAL_WEEKS
import com.nongyu.appplus.timetable.logic.TimetableGeometry
import com.nongyu.appplus.timetable.data.TermStartHolder
import com.nongyu.appplus.timetable.data.weekOfTerm
import com.nongyu.appplus.timetable.ui.holiday.TimetableTitleBlock
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.ScheduleEntry
import com.nongyu.appplus.timetable.model.schedulesInWeek
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * 课表页容器（票 #15 建、#18 补齐交互）。
 *
 * 职责：算 `uiScale`、让出底部导航栏占位、承载切周/切天/滑动/添加日程这些交互状态。
 *
 * ## 底部避让为什么用「让出高度」而不是「按顶边坐标换算」
 *
 * 底部导航栏是自绘的（`MainShell.kt`，非 Scaffold）。一开始的做法是让 Shell 上报
 * 底栏**顶边 y 坐标**，再由本页算可用高度。这条路线**连续踩了两次坑**：
 * 1. 用 `positionInRoot` 取到的是 padding 之内的内容区，比真实顶边低了内边距，
 *    少让出空间 → 最后一行被导航栏压住（维护者在真机上看到的正是这个）；
 * 2. 改用 `boundsInRoot` 后含了 padding，但换算时又叠加了状态栏高度，
 *    变成多让出 → 底部空出一大块。
 *
 * 根因是「顶边坐标 + padding + 内容偏移」三者在不同坐标系里叠加，很容易错一次。
 * 现在改为让 Shell 直接上报**底栏节点自身的高度**（[navOccupiedPx]），
 * 本页只需让出这个高度，**不做任何坐标换算**，从结构上消除这类错误。
 *
 * @param navOccupiedPx 底栏占位高度（像素）。`null` = 首帧尚未测量完，
 *   此时先按「无底栏」铺满，下一帧马上修正（不会闪出明显错误，因为通常在首帧内测完）。
 */
@Composable
fun TimetableScreen(
    navOccupiedPx: Float?,
    modifier: Modifier = Modifier,
    /** 已删除的课程 id 集合：贯穿切周链路过滤，避免切周后「复活」。 */
    deletedIds: Set<String> = emptySet(),
    /** 底栏是否处于变形态（详情卡/日程卡/添加日程）；为 true 时非卡片空白区点击直接退出变形态。 */
    isBarMorphed: Boolean = false,
    onDismissMorphedBar: () -> Unit = {},
    onCourseClick: (CourseEntry) -> Unit = {},
    /** 用户新增的日程（状态提升到 Shell，本页只渲染）。 */
    schedules: List<ScheduleEntry> = emptyList(),
    /** 点空白格：回调 (星期索引 0..6, 节次 1..10, 当前周)，由 Shell 弹添加日程表单。 */
    onBlankSlotAdd: (day: Int, period: Int, week: Int) -> Unit = { _, _, _ -> },
    /** 工具条：设置（占位）。 */
    onSettings: () -> Unit = {},
    /** 课表卡片色系配置（课程与日程共用）。 */
    colorConfig: com.nongyu.appplus.timetable.logic.TimetableColorConfig = com.nongyu.appplus.timetable.logic.CoursePalette.activeConfig,
    /** 时间条不均分布：true = 节次等高且午休压缩；false = 按真实分钟等比分布。 */
    nonUniformTimeAxis: Boolean = com.nongyu.appplus.timetable.logic.TimetableGeometry.nonUniformTimeAxis,
    /** 工具条：更新课表（占位）。 */
    onUpdateSchedule: () -> Unit = {},
    /** 工具条：添加日程（不带格子位置）。 */
    onAddScheduleFromToolbar: (week: Int, day: Int) -> Unit = { _, _ -> },
    /** 点日程卡 / 下拉横杠：开或关该日程的展开态。 */
    onScheduleClick: (ScheduleEntry) -> Unit = {},
    /** 时间条拖动状态上报（外层据此显示遮罩）。 */
    onRulerDragStateChange: (Boolean) -> Unit = {},
    /** 时间条手指位置比例上报（外层在置顶层画时间文字）。null = 松手。 */
    onRulerFocusChange: (Float?) -> Unit = {},
    /** 上报节次行真实屏幕范围（top, height），供时间条对齐。 */
    onPeriodColumnBounds: (topPx: Float, heightPx: Float) -> Unit = { _, _ -> },
    /** 上报课表全天纵向滚动偏移（px），供左侧时间尺同步滚动。 */
    onGridScrollOffsetChange: (Float) -> Unit = {},
    /** 点左上角周次表头：打开日历快速跳周/跳天。 */
    onWeekHeaderClick: () -> Unit = {},
    /**
     * 外部要求重读课表的触发键。变化时本页重新读缓存。
     *
     * 用于「更新课表」成功后让界面刷新 —— 数据已经在后端缓存里更新了，
     * 页面只需重新读一次，不用自己再解析一遍。
     */
    reloadSignal: Int = 0,
    /** 设置齿轮旋转角度（度），由 Shell 驱动；点开设置时旋转。 */
    gearRotation: Float = 0f,
    /** 设置齿轮是否已被设置面板的克隆体接管（true 时工具条不再画原图标）。 */
    gearTakenOver: Boolean = false,
    /** 上报设置齿轮中心在**屏幕**上的像素坐标，供设置面板做克隆跟随动画。 */
    onGearCenterChange: (Offset?) -> Unit = {},
    /** 外部持久化的日/周视图状态（与设置页同步）。 */
    externalDayMode: Boolean? = null,
    onExternalDayModeChange: ((Boolean) -> Unit)? = null,
    /** 设置「显示周末」：关闭后周视图只渲染周一..周五，日视图不切到周末。 */
    showWeekends: Boolean = true,
) {
    val colors = NongyuTheme.colors
    val density = LocalDensity.current
    // 本页 Box 在整窗里的纵向偏移（由下方 onGloballyPositioned 量出）。
    // 必须声明在 BoxWithConstraints **之外**：它的 modifier 里的 lambda 要用到它。
    var rootOffsetYPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface.colorBackground)
            .then(
                if (isBarMorphed) {
                    Modifier.clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissMorphedBar,
                    )
                } else {
                    Modifier
                },
            )
            // 量出本页 Box 在整窗里的纵向偏移。
            // TimetableGrid 上报整窗坐标，而本页流水换算要除以 constraints.maxHeight
            // （相对本页），两者必须同一基准，否则全局 systemBars 避让会让流水线偏一个状态栏高。
            .onGloballyPositioned { coords ->
                rootOffsetYPx = coords.localToRoot(
                    androidx.compose.ui.geometry.Offset.Zero,
                ).y
            },
    ) {
        val uiScale = uiScaleFor(maxWidth.value)
        // ⚠️ 2026-11-23：状态栏避让已上移到 `NongyuApp` 根节点统一处理
        // （`windowInsetsPadding(WindowInsets.systemBars)`）。
        // 此处再算一次会造成**双重避让**（顶部多出一条状态栏高度的空白），
        // 所以这里恒为 0.dp，仅保留变量名让下方公式不必改动。
        val statusBarPadding = 0.dp
        val breathPx = with(density) { (BOTTOM_BREATH * uiScale).toPx() }
        val gridHeight: Dp = if (navOccupiedPx != null && navOccupiedPx > 0f) {
            with(density) {
                (constraints.maxHeight.toFloat() - statusBarPadding.toPx() - navOccupiedPx - breathPx)
                    .coerceAtLeast(0f)
                    .toDp()
            }
        } else {
            (maxHeight - statusBarPadding).coerceAtLeast(0.dp)
        }

        // 周次上限：随考试日程最大周次决定（无 >16 周日程时留一考周 = 17）。
        // 放在 thisWeek 之前，让「今天属于第几周」与切周上限用同一个 maxWeek，
        // 否则今天落在第 17 周仍被 weekOfTerm 默认上限 16 钳住，表头正推后高亮错日。
        val hasPostTermSchedules = remember(schedules) {
            schedules.any { entry -> entry.weeksList.any { it > TOTAL_WEEKS } }
        }
        val maxWeek = remember(schedules, hasPostTermSchedules) {
            if (hasPostTermSchedules) {
                maxOf(TOTAL_WEEKS, schedules.flatMap { it.weeksList }.maxOrNull() ?: TOTAL_WEEKS)
            } else {
                TOTAL_WEEKS + 1
            }
        }

        // ---- 切周 / 切天 状态（#18）----
        val today = remember { LocalDate.now() }
        val termStart by TermStartHolder.termStart
        val thisWeek = remember(today, termStart, maxWeek) {
            weekOfTerm(today, termStart, maxWeek = maxWeek)
        }
        var currentWeek by remember { mutableStateOf(thisWeek) }
        // 开学日期变化后，把当前显示周同步到新的"本周"（首次不触发，避免覆盖用户手动切周）
        var lastTermStart by remember { mutableStateOf(termStart) }
        LaunchedEffect(termStart) {
            if (lastTermStart != termStart) {
                lastTermStart = termStart
                currentWeek = thisWeek
            }
        }
        // true = 按天模式（一天占满宽）
        var dayMode by remember { mutableStateOf(externalDayMode ?: false) }
        LaunchedEffect(externalDayMode) {
            if (externalDayMode != null && externalDayMode != dayMode) {
                dayMode = externalDayMode
            }
        }
        var currentDay by remember { mutableStateOf(today.dayOfWeek.value - 1) }
        LaunchedEffect(showWeekends) {
            if (!showWeekends && currentDay > 4) currentDay = 4
        }
        // 点左上角周次表头 → 打开日历快速跳转（周模式跳周、天模式跳天）
        var showJumpDialog by remember { mutableStateOf(false) }

        // ---- 票 #60：流水位置 + 水平仪倾斜 ----
        var nowMinute by remember { mutableStateOf(java.time.LocalTime.now()) }
        LaunchedEffect(Unit) {
            while (true) {
                nowMinute = java.time.LocalTime.now()
                kotlinx.coroutines.delay(30_000L)
            }
        }

        // 节次行的实测屏幕范围（由 TimetableGrid 通过 onPeriodColumnBounds 上报）。
        // 这里必须自己也留一份：流水位置要用它做坐标换算，光上报给 Shell 不够。
        var periodTopPx by remember { mutableFloatStateOf(0f) }
        var periodHeightPx by remember { mutableFloatStateOf(0f) }

        val topExtPx = with(density) {
            ((TimetableGeometry.PERIOD_START_MINUTE / 60f) * TimetableGeometry.EXTENSION_DP_PER_HOUR)
                .dp.roundToPx()
        }
        val gridScrollState = rememberScrollState(initial = topExtPx)
        LaunchedEffect(gridScrollState) {
            androidx.compose.runtime.snapshotFlow { gridScrollState.value.toFloat() }
                .collect { onGridScrollOffsetChange(it) }
        }

        val screenHeightPx = constraints.maxHeight.toFloat()

        val waterFraction = remember(nowMinute, periodTopPx, periodHeightPx, screenHeightPx, gridScrollState.value, nonUniformTimeAxis) {
            if (periodHeightPx <= 1f || screenHeightPx <= 1f) {
                0f
            } else {
                val periodHeightDp = with(density) { periodHeightPx.toDp() }.value
                val fullGeo = TimetableGeometry.buildFullDay(
                    periodBlockHeightDp = periodHeightDp,
                    nonUniform = nonUniformTimeAxis,
                )
                val waterYInFullDayPx = with(density) { fullGeo.yDpAtTime(nowMinute).dp.toPx() }
                val screenY = periodTopPx + (waterYInFullDayPx - gridScrollState.value.toFloat())
                (screenY / screenHeightPx).coerceIn(0f, 1f)
            }
        }
        val tiltDegrees = rememberWaterTilt()

        // 票 #60 需求 4：进入课表页的入场动画（单一进度，避免多段 LaunchedEffect 打架）
        //   0.00~0.20 流水上涌到当前时间
        //   0.15~0.95 课表卡片逐个渐显（窗口拉长，观感柔和）
        //   0.55~0.85 工具条/表头跟随
        //
        // 总时长 1800 → 2600ms：之前卡片总窗口只有约 990ms、单卡约 300ms，
        // 60fps 下仅十来帧，看起来就是「突然跳出来」（维护者实测）。
        // 拉长总时长 + 扩大卡片区间后，单卡渐显约 700ms，过渡才明显柔和。
        val entryProgress = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) {
            entryProgress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 2600,
                    easing = androidx.compose.animation.core.LinearOutSlowInEasing,
                ),
            )
        }
        val ep = entryProgress.value
        fun seg(start: Float, end: Float): Float =
            ((ep - start) / (end - start)).coerceIn(0f, 1f)

        // ---- 真实课表数据（票：真实数据填充）----
        //
        // 数据来源：后端 `course` 回传缓存（GET /school/jiaowu/cache/course）。
        // 维护者要求填真实数据：静默回退假数据会让人以为已接通，
        // 所以失败时保留空列表并记下原因。
        val appContext = LocalContext.current
        var allCourses by remember { mutableStateOf<List<CourseEntry>>(emptyList()) }
        var loadError by remember { mutableStateOf<String?>(null) }
        var loaded by remember { mutableStateOf(false) }
        var reloadKey by remember { mutableIntStateOf(0) }
        // 外部信号变化时也重读（更新课表成功后由 Shell 触发）
        LaunchedEffect(reloadSignal) {
            if (reloadSignal > 0) reloadKey++
        }
        LaunchedEffect(reloadKey) {
            val repo = com.nongyu.appplus.timetable.data.CourseRepository(appContext)

            // 这里**只读缓存**，不再做任何「读失败就灌样本」的兜底。
            //
            // 开发期曾有一段 DEBUG 兜底：读失败时把 assets 里的样本课表 POST 回后端。
            // 「更新课表」走后端下发的取数配方跑通后，那段已移除 —— 它会带来真实风险：
            // 登录态未就绪等**瞬时失败**也会触发上传，用一份固定的样本课表
            // 覆盖掉后端里的真实缓存。现在读失败就如实报错，让用户去点「更新课表」。

            repo.load()
                .onSuccess { outcome ->
                    allCourses = outcome.entries
                    loadError = null
                }
                .onFailure { e ->
                    allCourses = emptyList()
                    loadError = e.message ?: "课表加载失败"
                }
            loaded = true
        }

        val isExamSetupPromptWeek = currentWeek > TOTAL_WEEKS && !hasPostTermSchedules
        val weekCourses = remember(currentWeek, deletedIds, allCourses) {
            allCourses
                .filter { it.id !in deletedIds }
                .coursesInWeek(currentWeek)
                .mergeAdjacent()
        }
        val weekSchedules = remember(currentWeek, schedules) {
            schedules.schedulesInWeek(currentWeek)
        }

        // ---- 左右滑动切周/切天（阈值 60px）----
        var dragAccum by remember { mutableStateOf(0f) }
        val swipeThresholdPx = with(density) { 60.dp.toPx() }

        // 点左上角周次表头打开的跳转日历（复用 CourseCalendar）。
        // 周模式：选一天 → 跳到它所属的周；天模式：直接跳到那一天。
        if (showJumpDialog) {
            val currentDate = remember(currentWeek, currentDay) {
                termStart.plusWeeks((currentWeek - 1).toLong()).plusDays(currentDay.toLong())
            }
            JumpToDateDialog(
                dayMode = dayMode,
                currentDate = currentDate,
                uiScale = uiScale,
                classDays = remember(weekCourses) {
                    weekCourses.flatMap { classDaysOf(it) }.toSet()
                },
                onPick = { picked ->
                    // 周/日都先换算成「该日期属于第几周」，再决定是否也切天
                    val w = weekOfTerm(picked, maxWeek = maxWeek).coerceIn(1, maxWeek)
                    currentWeek = w
                    if (dayMode) {
                        currentDay = picked.dayOfWeek.value - 1
                    }
                    showJumpDialog = false
                },
                onDismiss = { showJumpDialog = false },
            )
        }

        // ---- 课表背景图（基础版：选图 + 遮罩透明度，铺在最底层）----
        val backgroundConfig by com.nongyu.appplus.timetable.data.TimetableBackgroundHolder.config
        val backgroundBitmap = remember(backgroundConfig.imagePath) {
            backgroundConfig.imagePath?.let { path ->
                runCatching {
                    android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap()
                }.getOrNull()
            }
        }
        if (backgroundBitmap != null) {
            Image(
                bitmap = backgroundBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = backgroundConfig.scrimAlpha)),
            )
        }

        // ---- 真实数据为空时的提示 ----
        //
        // 换掉 mock 之后，未登录 / 缓存未命中 / 解析后无可落格课程 都会让课表整片空白。
        // 不给提示的话用户看到的就是「课表坏了」。只在**加载完成且确实没有课程**时显示，
        // 加载中不闪提示（避免开局闪一下）。
        if (loaded && weekCourses.isEmpty() && weekSchedules.isEmpty() && !isExamSetupPromptWeek) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = (40f * uiScale).dp)
                    .graphicsLayer { alpha = seg(0.70f, 0.90f) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = loadError ?: "本周没有课程",
                    color = NongyuTheme.colors.surface.colorTextSecondary.copy(alpha = 0.85f),
                    fontSize = (10f * uiScale).sp,
                    lineHeight = (14f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // 票 #60：整屏宽流水，从当前时间水位一直铺到**屏幕底部**。
        //
        // 必须挂在 BoxWithConstraints 根层（比课表 Box 更高）：
        // 课表 Box 的高度是 gridHeight，已经扣掉了底部导航栏占位与呼吸位，
        // 把水放在它里面就永远到不了屏幕底边（维护者实测反馈）。
        // 用 fillMaxSize 铺满整屏，且声明在课表之前 → 天然在课表之下、不拦事件。
        WaterLine(
            // 入场：进度 0 时水面在屏幕底(=1)，逐渐上涌到真实位置
            surfacePercent = 1f - (1f - waterFraction) * seg(0.00f, 0.25f),
            tiltDegrees = tiltDegrees,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = statusBarPadding)
                .height(gridHeight),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(dayMode, maxWeek) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onDragEnd = {
                                when {
                                    dragAccum <= -swipeThresholdPx -> {
                                        // 左滑：下一周 / 下一天，夹在合法范围内
                                        if (dayMode) {
                                            val dayCount = if (showWeekends) 7 else 5
                                            currentDay = (currentDay + 1) % dayCount
                                        } else currentWeek = (currentWeek + 1).coerceAtMost(maxWeek)
                                    }
                                    dragAccum >= swipeThresholdPx -> {
                                        if (dayMode) {
                                            val dayCount = if (showWeekends) 7 else 5
                                            currentDay = (currentDay + dayCount - 1) % dayCount
                                        } else currentWeek = (currentWeek - 1).coerceAtLeast(1)
                                    }
                                }
                                dragAccum = 0f
                            },
                            onHorizontalDrag = { _, dx -> dragAccum += dx },
                        )
                    },
            ) {
                // 切周/切天过渡：**位移 + 旧页快速淡出**。
                //
                // 为什么新页不加 fadeIn：卡片自己已经由水位线控制 alpha，
                // 再包一层整块淡入会把"逐张揭幕"糊掉。
                // 为什么旧页必须有 fadeOut：上一版只保留 6% 位移、不淡出，
                // 新旧两页几乎重叠滑行，看起来就是"重影"（维护者实测）。
                // 现在旧页在 140ms 内快速淡出，视觉上只有新页在滑入。
                // 切周/切天：**不再包整个课表**。
                //
                // 维护者要求「左侧节次列（1..10 节）与左上角第N周保持不变，
                // 顶部表头原地换文字，只有右侧课程区左右滑动」。
                // 所以动画下沉进 TimetableGrid，只包课程列；这里直接传当前周/天。
                TimetableGrid(
                    uiScale = uiScale,
                    currentWeek = currentWeek,
                    totalWeeks = maxWeek,
                    courses = weekCourses,
                    // 按天模式只渲染那一天；-1 表示按周
                    onlyDay = if (dayMode) currentDay else null,
                    showWeekends = showWeekends,
                    scrollState = gridScrollState,
                    todayColumnIndex = if (currentWeek == thisWeek) today.dayOfWeek.value - 1 else -1,
                    nowMinuteOfDay = nowMinute.hour * 60 + nowMinute.minute,
                    colorConfig = colorConfig,
                    nonUniformTimeAxis = nonUniformTimeAxis,
                    isBarMorphed = isBarMorphed,
                    onDismissMorphedBar = onDismissMorphedBar,
                    pageKey = currentWeek to (if (dayMode) currentDay else -1),
                    schedules = weekSchedules,
                    onCourseClick = onCourseClick,
                    onBlankSlotClick = { d, period ->
                        // 点空白：记下 (星期, 节次)，由 Shell 弹添加日程子窗体
                        onBlankSlotAdd(d, period, currentWeek)
                    },
                    onScheduleClick = onScheduleClick,
                    // 入场：水位线从列底一路升到**列顶**（不能只升到当前时间）。
                    //
                    // 之前写成升到 waterFraction 就停，结果水位线以上的课永远透明，
                    // 屏幕上只剩当前时间以下的几节课（维护者实测）。
                    // 现在 1f → -0.2f：越过列顶再多扫 20%，保证所有卡片都被扫过。
                    // 视觉上流水仍只升到当前时间（由 WaterLine 自己控制），
                    // 卡片揭幕走完整列，两者各管各的。
                    cardAppear = 1f - 1.2f * seg(0.00f, 0.55f),
                    onPeriodColumnBounds = { top, h ->
                        // 两个消费方，坐标系不同，别混用：
                        // 1. 本页流水线：top 会除以 constraints.maxHeight，两者都相对本页 Box
                        // 2. Shell 时间条：也相对它自己的 Box，由 Shell 那边各减各的偏移
                        // TimetableGrid 给的是整窗坐标，这里减掉本页偏移换成本页相对坐标。
                        periodTopPx = (top - rootOffsetYPx).coerceAtLeast(0f)
                        periodHeightPx = h
                        onPeriodColumnBounds(top, h)
                    },
                    onWeekHeaderClick = { showJumpDialog = true },
                    modifier = Modifier.fillMaxSize(),
                )

                if (isExamSetupPromptWeek) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = (34f * uiScale).dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape((20f * uiScale).dp))
                                .background(NongyuTheme.colors.surface.colorCard.copy(alpha = 0.96f))
                                .border(
                                    width = 1.dp,
                                    color = NongyuTheme.colors.surface.colorOutline,
                                    shape = RoundedCornerShape((20f * uiScale).dp),
                                )
                                .padding(horizontal = (20f * uiScale).dp, vertical = (22f * uiScale).dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy((10f * uiScale).dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape((10f * uiScale).dp))
                                    .background(Color(0xFFFFEDE0))
                                    .padding(horizontal = (10f * uiScale).dp, vertical = (4f * uiScale).dp),
                            ) {
                                Text(
                                    text = "期末考试周",
                                    color = Color(0xFFB45309),
                                    fontSize = (11f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "暂未导入考试安排",
                                color = NongyuTheme.colors.surface.colorText,
                                fontSize = (16f * uiScale).sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "16 周之后为期末考试周，前往设置拉取教务考试安排后即可在课表查看",
                                color = NongyuTheme.colors.surface.colorTextSecondary,
                                fontSize = (12f * uiScale).sp,
                                lineHeight = (17f * uiScale).sp,
                                textAlign = TextAlign.Center,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape((12f * uiScale).dp))
                                    .background(NongyuTheme.colors.brand.colorBrand)
                                    .clickable(onClick = onSettings)
                                    .padding(vertical = (11f * uiScale).dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "到设置拉取我的考试",
                                    color = Color.White,
                                    fontSize = (13.5f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // ---- 票 #60：拖动时间条时的遮罩 ----
            //
            // 维护者要求与星云球遮罩一致：**不遮关键交互元素**。
            // 星云球遮罩不遮球和输入框（因为画在它们之前），这里同理：
            // 遮罩声明在时间条**之前** → 时间条与时间文字天然浮在遮罩之上，
            // 被压暗的只有课表内容。


            // ---- 顶部标题「课程表」+ 节假日倒计时（左）与工具条按钮（右）同一行底部对齐 ----
            // 共用 TimetableGrid.TOOLBAR_RESERVE_HEIGHT 预留高度（与下方网格左缘 8dp 对齐）。
            //
            // ⚠️ top 里不能再加 statusBarPadding：外层课表 Box 已经 `.padding(top = statusBarPadding)`。
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(
                        start = s(uiScale, 9.dp),
                        end = s(uiScale, 12.dp),
                        top = s(uiScale, 10.dp),
                    )
                    .graphicsLayer { alpha = seg(0.70f, 0.90f) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                com.nongyu.appplus.timetable.ui.holiday.TimetableTitleBlock(
                    uiScale = uiScale,
                )

                TimetableToolbar(
                    uiScale = uiScale,
                    dayMode = dayMode,
                    onSettings = if (isBarMorphed) onDismissMorphedBar else onSettings,
                    onUpdateSchedule = if (isBarMorphed) onDismissMorphedBar else onUpdateSchedule,
                    gearRotation = gearRotation,
                    gearTakenOver = gearTakenOver,
                    onGearCenterChange = onGearCenterChange,
                    onOpenAcademic = {
                        if (isBarMorphed) {
                            onDismissMorphedBar()
                        } else {
                            com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                com.nongyu.appplus.shell.model.AppPageId.ACADEMIC,
                            )
                        }
                    },
                    onToggleDayWeek = {
                        if (isBarMorphed) {
                            onDismissMorphedBar()
                        } else {
                            val next = !dayMode
                            dayMode = next
                            onExternalDayModeChange?.invoke(next)
                        }
                    },
                    onAddSchedule = {
                        if (isBarMorphed) {
                            onDismissMorphedBar()
                        } else {
                            // 不带格子位置：由 Shell 弹「添加日程」表单（默认当前周的今天第 1 节）
                            onAddScheduleFromToolbar(
                                currentWeek,
                                (today.dayOfWeek.value - 1).coerceIn(0, if (showWeekends) 6 else 4),
                            )
                        }
                    },
                )
            }

            // ---- 非本周/非今日时的「回到本周」按钮（#16 决策：右侧贴边半圆）----
            val todayDayIndex = (today.dayOfWeek.value - 1).coerceIn(0, if (showWeekends) 6 else 4)
            val showBack = if (dayMode) {
                currentWeek != thisWeek || currentDay != todayDayIndex
            } else {
                currentWeek != thisWeek
            }
            if (showBack) {
                // 必须在外层 Box 上做 align：Modifier.align 是 BoxScope 的扩展，
                // 传进自定义 Composable 内部再应用会失效（实测按钮完全不显示）。
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = s(uiScale, 96.dp)),
                ) {
                    BackToWeekFab(
                        uiScale = uiScale,
                        onClick = {
                            currentWeek = thisWeek
                            currentDay = todayDayIndex
                        },
                    )
                }
            }

            // ---- 上下移动课表后：底部中间「回到课表」矢量按钮（点开详情/日程等底栏变形态时隐藏）----
            val coroutineScope = rememberCoroutineScope()
            val recenterThresholdPx = with(density) { (12f * uiScale).dp.roundToPx() }
            val isScrolledAway by remember(topExtPx, recenterThresholdPx) {
                derivedStateOf { kotlin.math.abs(gridScrollState.value - topExtPx) > recenterThresholdPx }
            }
            val showRecenterFab = isScrolledAway && !isBarMorphed && !isExamSetupPromptWeek
            val navBottomDp = with(density) { (navOccupiedPx ?: 0f).toDp() }
            AnimatedVisibility(
                visible = showRecenterFab,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f, animationSpec = tween(180)),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f, animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (navBottomDp - s(uiScale, 36.dp)).coerceAtLeast(s(uiScale, 8.dp))),
            ) {
                Box(
                    modifier = Modifier
                        .size(s(uiScale, 40.dp))
                        .clip(CircleShape)
                        .background(NongyuTheme.colors.surface.colorBackground.copy(alpha = 0.96f))
                        .border(
                            width = 1.dp,
                            color = NongyuTheme.colors.surface.colorOutline.copy(alpha = 0.45f),
                            shape = CircleShape,
                        )
                        .clickable {
                            coroutineScope.launch {
                                gridScrollState.animateScrollTo(topExtPx)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_timetable_recenter),
                        contentDescription = "回到课表",
                        tint = NongyuTheme.colors.brand.colorBrand,
                        modifier = Modifier.size(s(uiScale, 20.dp)),
                    )
                }
            }
        }
    }
}

/** 60dp 阈值等常量用 uiScale 缩放后的 Dp。 */
private fun s(uiScale: Float, dp: Dp): Dp = (dp.value * uiScale).dp

/**
 * 「回到本周/今天」按钮（票 #16 决策实现）：
 * 右侧贴边半圆（right:0、48×40、仅左侧圆角 20）、自绘箭头、淡入 160ms。
 *
 * 淡入用 graphicsLayer.alpha 由 0 动画到 1，**不用内嵌 AnimatedVisibility**：
 * 该组件本身就是「条件为真才组合」的，内嵌 visible 初值 false 再置 true
 * 在父级同帧重组时可能不触发（实测按钮不出现）。
 */
@Composable
private fun BackToWeekFab(
    uiScale: Float,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    // 用 animateFloatAsState 而不是 Animatable + LaunchedEffect：
    // 后者在父级频繁重组时可能被反复重启，导致透明度一直停在 0（实测按钮画出来了但全透明）。
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(160),
        label = "backFabAlpha",
    )
    Box(
        modifier = Modifier
            .width((48f * uiScale).dp)
            .height((40f * uiScale).dp)
            // 淡入用 graphicsLayer 且**放在 background 之前**：
            // Modifier.alpha 只影响它之后绘制的内容，若写在 background 之后
            // 会连底色一起透明；若 alpha 值恰为 0 则整个按钮看不见（实测踩到）。
            .graphicsLayer { this.alpha = alpha }
            // 只裁左侧圆角：贴右边，右边缘与屏幕齐平
            .clip(
                RoundedCornerShape(
                    topStart = (20f * uiScale).dp,
                    bottomStart = (20f * uiScale).dp,
                    topEnd = 0.dp,
                    bottomEnd = 0.dp,
                ),
            )
            .background(colors.brand.colorBrand)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier.size((18f * uiScale).dp),
        ) {
            // 自绘箭头（向上）：零依赖，不引图标库
            val w = size.width
            val h = size.height
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                width = (2.2f * uiScale).dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.5f, h * 0.82f)
                lineTo(w * 0.5f, h * 0.20f)
                moveTo(w * 0.20f, h * 0.48f)
                lineTo(w * 0.5f, h * 0.18f)
                lineTo(w * 0.80f, h * 0.48f)
            }
            drawPath(path, color = colors.brand.colorOnBrand, style = stroke)
        }
    }
}

/**
 * 表格最底部与导航栏之间额外留出的呼吸位（视觉留白，不参与避让计算）。
 *
 * 维护者要求「多一点间隙」，由 10dp 提到 20dp（翻倍）。
 * 这个值只影响观感：避让本身由 [navOccupiedPx] 保证，所以调大它不会重新引发遮挡，
 * 只会在窄屏上略微压缩每行高度。
 */
private val BOTTOM_BREATH = 20.dp
