package com.nongyu.appplus.timetable.ui

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import com.nongyu.appplus.timetable.logic.RoomLineBreaker
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.graphics.BlurMaskFilter
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import com.nongyu.appplus.timetable.model.groupedByDay
import com.nongyu.appplus.timetable.logic.CoursePalette
import com.nongyu.appplus.timetable.model.PERIOD_COUNT
import com.nongyu.appplus.timetable.model.TOTAL_WEEKS
import com.nongyu.appplus.timetable.logic.COURSE_TIMES
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import com.nongyu.appplus.timetable.logic.gapKindAfter
import com.nongyu.appplus.timetable.logic.weekLabelCn
import com.nongyu.appplus.timetable.logic.totalWeeksLabelCn
import com.nongyu.appplus.timetable.data.weekOfTerm
import com.nongyu.appplus.timetable.data.mondayOfWeek
import com.nongyu.appplus.timetable.data.mondayOfTermWeek
import com.nongyu.appplus.timetable.data.TermStartHolder
import com.nongyu.appplus.timetable.logic.RowGapKind
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.ScheduleEntry

/**
 * 课表「表格布局」——第 1 步（票 #15，维护者第二轮修订后）。
 *
 * 注意用词：这是**布局**，不是「表格」——**不画任何网格线**（维护者第 4 条要求）。
 * 分栏与分行只靠格子之间的间隔、以及每行/每列自带的小圆角矩形来区分。
 *
 * 维护者七条修订：
 * 1. 顶部留白抬高，给右上角 4 个按钮（设置 / 更新课表 / 切换日周 / 添加日程）留位置。
 * 2. 第一列加宽，每节显示「起始时间 / 节次号 / 结束时间」竖排（照抄旧农屿 `WeekGrid.tsx`）。
 * 3. 上下左右都留出空隙。
 * 4. **不画表格线**。
 * 5. 今天的颜色再淡一点。
 * 6. 星期日期与左侧时间列都改成**圆角矩形盒子**，彼此之间有间隔、不贴在一起；
 *    日期盒用淡绿，时间列用**淡绿 → 绿黄渐变**，且「一个圆角矩形用一个色」。
 * 7. 字体加粗。
 *
 * 结构约束（来自本项目已踩过的坑）：
 * 表头行与网格行都必须用「固定左侧列 + 7 × weight(1f)」同一基准，左侧占位宽度必须完全相等，
 * 否则表头会与每天的列整体错位一位。
 */
/*
 * 节次 / 周数 / 作息 / 星期名的**唯一真源**在 TimetableData.kt。
 * 这里不再重复定义 —— 之前两处各写一份，改一处就得记得改另一处，迟早不同步。
 */

/**
 * 节次列宽度。
 * 旧农屿 `WeekGrid.tsx` 的 `TIME_COL_WIDTH = 36`，这里取 40dp：
 * 维护者第 2 条要「加宽一点」，且要能竖排放下「08:10 / 1 / 08:55」三行。
 */
private val PERIOD_COLUMN_WIDTH = 40.dp

/**
 * 左侧**节次时间列可见盒子**相对列宽的比例（表头不受影响）。
 *
 * 维护者要求「第一列的课表时间变窄，表头不变，且定住左侧的头」——
 * 即只往右收、左边缘与表头盒严格对齐、7 个课程列起点不动。
 *
 * 实现用 `padding(end = leftColumnWidth * (1 - 该比例))` 收窄可见盒子，
 * 而不是改 Column 的基准宽度：那个宽度是右侧课程区的起点基准，
 * 真改会让课程列整体左移（就是上一轮修好的 13px 错位）。
 *
 * 0.82 = 时间盒可见宽度取列宽的 82%（收窄约 7dp，40dp → 32.8dp），
 * 仍能竖排放下「08:10 / 1 / 08:55」三行（最宽的 08:10 用 6.5sp）。
 */
private const val PERIOD_BOX_WIDTH_RATIO = 0.82f

/** 表头（星期）行高。 */
private val HEADER_ROW_HEIGHT = 42.dp

/**
 * 顶部为右上角 4 个按钮预留的高度（维护者第 1 条）。
 * hotfix：维护者反馈「留的位置太少」，由 44dp 提到 66dp（+50%）。
 */
private val TOOLBAR_RESERVE_HEIGHT = 70.dp

/** 格子之间、盒子与边缘之间的呼吸间隔（维护者第 3、6 条）。 */
private val GRID_GAP = 4.dp
private val OUTER_PADDING = 10.dp

/**
 * 纵向间距：按「第 p 节**之后**」的空档长度取三档 dp。
 *
 * 依据旧农屿作息（`courseTimes.ts`）算出的真实空档，只有三种长度：
 * | 空档 | 分钟 | dp |
 * | --- | --- | --- |
 * | 1→2、3→4、5→6、7→8、9→10 | 10 | [GAP_NORMAL] |
 * | 2→3、6→7 | 20 | [GAP_LONG] |
 * | **4→5（午休 150 分）、8→9（晚饭 90 分）** | 长 | [GAP_MEAL] |
 *
 * 注意取值方向：`gapAfter(period)` 里的 period 是**前一节**的编号，
 * 上一版把 1↔2 判成大间距、2↔3 判成小间距，方向写反，整列节奏才显得乱。
 */
private val GAP_NORMAL = 3.dp
private val GAP_LONG = 6.dp
private val GAP_MEAL = 10.dp

/**
 * 第 [period] 节**之后**的纵向间距（period 是前一节编号，1..9 才有意义）。
 *
 * 判定「哪一档」交给数据层 [gapKindAfter]（唯一真源，可单测）；
 * 这里只负责把档位映射成 dp。之前是两边各写一份 when，
 * 改一处就会不同步。
 */
private fun gapAfter(period: Int): Dp = when (gapKindAfter(period)) {
    RowGapKind.Meal -> GAP_MEAL
    RowGapKind.Long -> GAP_LONG
    RowGapKind.Normal -> GAP_NORMAL
}

/**
 * 时间列三行之间的固定行距。
 *
 * 用固定 dp 而不是 `Arrangement.Center` 的自然堆叠：
 * 自然堆叠下三行的行高由各自字号决定（6.5 / 11 / 6.5sp），
 * 块的重心会偏移，表现为「首行离盒顶远、末行离盒底近」。
 * 固定行距 + 显式 lineHeight 后，上下留白严格对称。
 */
private val TIME_LINE_GAP = 1.dp

/** 圆角（维护者第 6 条要圆角矩形）。 */
private val CELL_CORNER = 10.dp
private val HEADER_CORNER = 12.dp

/*
 * COURSE_TIMES / WEEKDAY_LABELS 见 TimetableData.kt（唯一真源）。
 */

/**
 * @param uiScale 屏宽自适应系数，由 MainShell 以 411dp 为基准算出（与导航栏同一套）。
 * @param currentWeek 当前显示第几周。**暂固定为 1**：学期起始日属于课表数据模型（票 #12 未拍板）。
 * @param courses 要渲染的课程块列表（已按天分组前的原始列表）。
 *   第 2 步（#13）起由这里接收数据；缺省为空，表格骨架仍可单独使用。
 */
@Composable
fun TimetableGrid(
    uiScale: Float,
    modifier: Modifier = Modifier,
    currentWeek: Int = 1,
    totalWeeks: Int = TOTAL_WEEKS,
    courses: List<CourseEntry> = emptyList(),
    /** 非 null = 按天模式，只渲染这一天（0..6），该列占满课程区宽度。 */
    onlyDay: Int? = null,
    /** 是否显示周六/周日列；按天模式下仅影响可切换到哪一天，不影响单天渲染。 */
    showWeekends: Boolean = true,
    /** 纵向滚动状态（支持脱离 08:10–21:10 上下滑动查看全天 00:00–24:00）。 */
    scrollState: ScrollState = rememberScrollState(),
    /** 当前页对应的「今天」列索引（0..6）；非本周时传 -1（不显示外发光）。 */
    todayColumnIndex: Int = -1,
    /** 当前一天中的第几分钟（0..1439），驱动快开始/进行中外发光强度。 */
    nowMinuteOfDay: Int = 0,
    /** 课程与日程共用的卡片色系配置。 */
    colorConfig: com.nongyu.appplus.timetable.logic.TimetableColorConfig = CoursePalette.activeConfig,
    /** 时间条不均分布：true = 节次等高且午休压缩；false = 按真实分钟等比分布。 */
    nonUniformTimeAxis: Boolean = com.nongyu.appplus.timetable.logic.TimetableGeometry.nonUniformTimeAxis,
    /** 底栏是否处于变形态；为 true 时空白槽、扩展带与表头点击仅退出变形态且无水波纹。 */
    isBarMorphed: Boolean = false,
    onDismissMorphedBar: () -> Unit = {},
    /** 用户新增的日程（画成与课程卡类似的卡片）。 */
    schedules: List<ScheduleEntry> = emptyList(),
    onCourseClick: (CourseEntry) -> Unit = {},
    /** 点空白格：(day 0..6, period 1..10)。 */
    onBlankSlotClick: (day: Int, period: Int) -> Unit = { _, _ -> },
    /** 点日程卡 / 下拉横杠：开或关该日程的展开态。 */
    onScheduleClick: (ScheduleEntry) -> Unit = {},
    /**
     * 入场：课程卡出现进度 0..1（票 #60 需求 4.3「课程盒子一个一个出现」）。
     * 每张卡按**起始节次**错峰，同一列越靠上的课越早出现。
     */
    cardAppear: Float = 1f,
    /**
     * 滑动动画的目标状态（周, 天）。变化时**只让右侧课程区**左右滑动；
     * 左侧节次列与顶部表头保持不动（表头文字原地更新）。
     * 见 TimetableScreen 的调用点。
     */
    pageKey: Pair<Int, Int> = 0 to -1,
    /**
     * 上报「节次行的真实屏幕范围」（top, height，像素）。
     *
     * 时间条必须与这段区域严格对齐，而这段区域的位置受状态栏、工具条预留、
     * 表头、各种 padding 共同影响 —— 手算公式已经错过两次（漏底栏、漏工具条）。
     * 所以让节次列自己把实测值报出去，外部按它定位，从根上消掉算错的可能。
     */
    onPeriodColumnBounds: (topPx: Float, heightPx: Float) -> Unit = { _, _ -> },
    /**
     * 点左上角「第N周 / 共N周」表头：打开跳周（周模式）或跳天（天模式）的日历。
     *
     * 维护者要求：这个表头是**快速跳转入口**，点开已有日历直接选日期过去，
     * 比一周一周滑动快得多。
     */
    onWeekHeaderClick: () -> Unit = {},
) {
    val coursesByDay = remember(courses) { courses.groupedByDay() }
    val visibleDays = remember(showWeekends) {
        if (showWeekends) WEEKDAY_LABELS.indices.toList() else (0..4).toList()
    }
    // 课程名 → 色槽：保证**同屏课程必然不同色**（撞槽自动顺延），
    // 且结果只取决于课程名集合，与渲染顺序无关。
    val hueSlots = remember(courses) { CoursePalette.assignHueSlots(courses.map { it.name }) }
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp

    val leftColumnWidth = s(PERIOD_COLUMN_WIDTH)
    val headerRowHeight = s(HEADER_ROW_HEIGHT)
    val gap = s(GRID_GAP)
    val timeLineGap = s(TIME_LINE_GAP)

    // 时间列三行共用同一份「行高裁切」策略。
    //
    // 为什么需要它：Text 默认行高 = 字号 × 字体默认倍数，且会在字形上下留白。
    // 三行字号不同（6.5 / 11 / 6.5sp），留白量也不同，实测 11sp 的节次号
    // 节点高 33px 而 6.5sp 的时间行只有 19px —— 结果三行的视觉间距里外不均
    // （首行→节次号 22px，节次号→末行仅 3px），看上去就是「上下不对称」。
    // Trim.Both 会把行高裁到字形边界，配合显式 lineHeight 让三行真正等高。
    val timeTextStyle = androidx.compose.ui.text.TextStyle(
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
        ),
    )
    // 表头「星期 / 日期」两行也必须用同一套行高裁切。
    //
    // 维护者反馈：真机上日期贴着盒子底部、不居中，而左上角「第N周/共N周」正常。
    // 根因是左上角两行写了显式 lineHeight，这里没写 —— Text 会用字体默认的
    // ascent/descent + 字体自带上下留白，不同机型字体度量不同，
    // 真机上日期行 descent 偏大，整行被往下推到贴底；蓝叠上恰好居中所以没暴露。
    // 统一成 Trim.Both + 显式 lineHeight 后，行高裁到字形边界，上下留白严格对称。
    val headerTextStyle = androidx.compose.ui.text.TextStyle(
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
        ),
    )
    val outerPadding = s(OUTER_PADDING)
    val cellCorner = s(CELL_CORNER)
    val headerCorner = s(HEADER_CORNER)

    // 「今天」= 系统当天的星期索引（0..6，周一为 0）。
    val todayIndex = remember {
        val today = LocalDate.now()
        ChronoUnit.DAYS.between(today.with(DayOfWeek.MONDAY), today).toInt().takeIf { it in 0..6 } ?: -1
    }
    // 显示这一周的周一：**从 termStart 正推**（见 mondayOfTermWeek 的说明）。
    // 之前用「本周周一 + (currentWeek - weekOfTerm(now, termStart))」反推，
    // 当今天超过 TOTAL_WEEKS 被钳制时，termStart 信息丢失，
    // 导致改开学日期后第 1 周表头固定停在 9/14（维护者实测反馈）。
    val termStart by TermStartHolder.termStart
    val mondayOfWeek = remember(currentWeek, termStart) {
        mondayOfTermWeek(termStart, currentWeek)
    }
    // 只有「显示的这一周」就是本周时，才把今天高亮；切到别的周不高亮任何一天。
    // 用与切周上限一致的 totalWeeks，否则第 17 周及以后会被默认上限 16 钳住，
    // 表头按开学日正推后把「今天」贴到错误日期（实测 12/30 显示成 12/23）。
    val showingThisWeek = currentWeek == weekOfTerm(LocalDate.now(), termStart, maxWeek = totalWeeks)

    // 维护者第 6 条：
    // - 日期盒：淡淡的品牌绿；今天是更明显一点的淡绿（第 5 条「再淡一点」——比旧版整列铺底淡得多）。
    // - 时间列：淡绿 → 绿黄渐变，且**一格一个纯色**（所以每格从渐变中按位置取一个色值，不跨格铺渐变）。
    val dateTint = colors.brand.colorBrand.copy(alpha = 0.06f)
    val todayTint = colors.brand.colorBrand.copy(alpha = 0.13f)
    val brandGreen = colors.brand.colorBrand
    val greenYellow = Color(0xFFB9CE3F)

    // 时间列渐变的起止色（淡绿 → 绿黄），按行位置在两者之间取色。
    val timeColStart = blend(colors.surface.colorCard, brandGreen, 0.10f)
    val timeColEnd = blend(colors.surface.colorCard, greenYellow, 0.34f)

    Column(modifier = modifier.fillMaxSize()) {
        // ---------- 顶部：给右上角 4 个按钮留位置（维护者第 1 条） ----------
        Box(modifier = Modifier.fillMaxWidth().height(s(TOOLBAR_RESERVE_HEIGHT)))

        // ---------- 表头行：星期 / 日期都做成独立圆角盒子（维护者第 6 条） ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerRowHeight)
                .padding(start = outerPadding, end = outerPadding),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            // 左上角：第 N 周 / 共 M 周。宽度与网格节次列完全相等（不加间隔，靠 Row 的 spacedBy 统一给）。
            //
            // 注意：维护者要求「变窄的是下面的时间列，表头保持不变」，
            // 所以这里**不做任何收窄**，保持与时间列的基准宽度一致。
            Box(
                modifier = Modifier
                    .width(leftColumnWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(headerCorner))
                    .background(timeColStart)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = if (isBarMorphed) onDismissMorphedBar else onWeekHeaderClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // 第一行「第N周」加粗、字号略大；第二行「共N周」小字号弱化。
                    // 层级靠字号与字重表达，不靠把文字调浅到看不清（对比度会掉）。
                    //
                    // 字号从 9.5sp 收到 8.5sp：维护者反馈第一行偏大。
                    // 两行之间显式留 spacingBetween，不能再让它们紧贴——
                    // 之前 lineHeight 恰好抵掉，两行边界完全相接（实测 271/271），
                    // 视觉上挤成一团。
                    Text(
                        text = weekLabelCn(currentWeek),
                        color = colors.brand.colorBrand,
                        fontSize = (8.5f * uiScale).sp,
                        lineHeight = (10f * uiScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )
                    // 行间距与「周一/周二」之间的水平间隔取同一个值（GRID_GAP），
                    // 这样两行看起来像同一套网格排出来的，而不是随手定的间距。
                    Spacer(modifier = Modifier.height(gap))
                    Text(
                        text = totalWeeksLabelCn(totalWeeks),
                        color = colors.surface.colorTextSecondary.copy(alpha = 0.80f),
                        fontSize = (6.5f * uiScale).sp,
                        lineHeight = (8f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // 七天：每天都独占一个圆角盒子，盒子之间用 Arrangement.spacedBy 隔开。
            // 表头与网格必须用**同一份**要渲染的天，否则按天模式会「表头七天、网格一天」，
            // 列宽也对不上（实测天模式下课程卡消失、七天表头还在）。
            val headerDays = onlyDay?.let { listOf(it) } ?: visibleDays
            headerDays.forEach { day ->
                val label = WEEKDAY_LABELS[day]
                // 只有「显示的是本周」时，今天才高亮；切到别的周一律不高亮。
                val isToday = showingThisWeek && day == todayIndex
                val date = mondayOfWeek.plusDays(day.toLong())
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(headerCorner))
                        .background(if (isToday) todayTint else dateTint),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (isToday) colors.brand.colorBrand else colors.surface.colorText,
                            fontSize = (9f * uiScale).sp,
                            lineHeight = (11f * uiScale).sp,
                            style = headerTextStyle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center,
                        )
                        // 两行之间加一点空隙：与左上角「第N周/共N周」、以及
                        // 周一/周二之间的水平间隔取同一个 GRID_GAP，
                        // 看起来像同一套网格排出来的。
                        // 之前两行边界完全相接（实测 272/272），视觉上挤成一团。
                        Spacer(modifier = Modifier.height(gap))
                        Text(
                            text = "${date.monthValue}/${date.dayOfMonth}",
                            color = if (isToday) colors.brand.colorBrand
                            else colors.surface.colorTextSecondary,
                            fontSize = (7f * uiScale).sp,
                            lineHeight = (9f * uiScale).sp,
                            style = headerTextStyle,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        // 表头与网格之间也留一道缝（维护者第 3、6 条）
        Box(modifier = Modifier.height(gap))

        // ---------- 网格主体 ----------
        //
        // 结构上分左右两块，各自负责不同的东西：
        // - 左侧时间列：逐行渲染，行高与行间距决定「整张表的时间标尺」；
        // - 右侧课程区：**按天分列**，每列内部按课程块垂直排布。
        //
        // 为什么右侧不能继续逐行渲染：
        // 需求 14 要求大课（如 123456 连堂）的卡片「一整个连在一起」。
        // 逐行渲染时每个格子互相独立，跨节只能靠横向合并格子实现，
        // 而 Compose 的 Row 里没有「跨行」概念 —— 必须换成「每列一个 Column，
        // 块用 weight(spanRows) 占多份高度」的排法，块天然跨行。
        //
        // 两侧如何对齐：课程区用与时间列**完全相同的行结构**（10 个 weight(1f)
        // + 同样的三档间距），所以第 n 行的上下边界在两侧一致，卡片才能正对节次。
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = outerPadding, end = outerPadding)
                .onGloballyPositioned { coords ->
                    val topLeft = coords.localToRoot(androidx.compose.ui.geometry.Offset.Zero)
                    onPeriodColumnBounds(topLeft.y, coords.size.height.toFloat())
                },
        ) {
            val periodBlockHeight = maxHeight
            val fullDayGeo = remember(periodBlockHeight.value, nonUniformTimeAxis) {
                com.nongyu.appplus.timetable.logic.TimetableGeometry.buildFullDay(
                    periodBlockHeightDp = periodBlockHeight.value,
                    nonUniform = nonUniformTimeAxis,
                )
            }
            val topExtDp = fullDayGeo.topExtensionDp.dp
            val bottomExtDp = fullDayGeo.bottomExtensionDp.dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fullDayGeo.totalHeightDp.dp),
                ) {
                    // ---- 背景与左侧时间列（00:00 ~ 24:00）----
                    Column(modifier = Modifier.fillMaxSize()) {
                        ExtensionTimeBand(
                            startMinute = 0,
                            endMinute = com.nongyu.appplus.timetable.logic.TimetableGeometry.PERIOD_START_MINUTE,
                            hourMarks = listOf(0, 2, 4, 6),
                            bandHeight = topExtDp,
                            leftColumnWidth = leftColumnWidth,
                            gap = gap,
                            uiScale = uiScale,
                            dayCount = if (onlyDay != null) 1 else visibleDays.size,
                            labelColor = colors.surface.colorTextSecondary.copy(alpha = 0.65f),
                            lineColor = colors.surface.colorOutline.copy(alpha = 0.35f),
                            onTap = if (isBarMorphed) onDismissMorphedBar else null,
                        )

                        Row(modifier = Modifier.fillMaxWidth().height(periodBlockHeight)) {
                            // -------- 左：节次时间列（逐行）--------
                            Column(
                                modifier = Modifier.width(leftColumnWidth),
                            ) {
                                for (period in 1..PERIOD_COUNT) {
                                    val time = COURSE_TIMES[period - 1]
                                    val rowRatio = (period - 1).toFloat() / (PERIOD_COUNT - 1).toFloat()
                                    val timeCellColor = blend(timeColStart, timeColEnd, rowRatio)

                                    val rowWeight = if (nonUniformTimeAxis) {
                                        1f
                                    } else {
                                        com.nongyu.appplus.timetable.logic.TimetableGeometry.periodMinutes(period)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(rowWeight)
                                            .fillMaxWidth()
                                            .padding(end = leftColumnWidth * (1f - PERIOD_BOX_WIDTH_RATIO))
                                            .clip(RoundedCornerShape(cellCorner))
                                            .background(timeCellColor),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            TimeRowText(time.start, 6.5f, uiScale, colors.surface.colorTextSecondary,
                                                timeTextStyle, Modifier.weight(1f))
                                            TimeRowText(period.toString(), 11f, uiScale, colors.surface.colorText,
                                                timeTextStyle, Modifier.weight(1f), extraBold = true)
                                            TimeRowText(time.end, 6.5f, uiScale, colors.surface.colorTextSecondary,
                                                timeTextStyle, Modifier.weight(1f))
                                        }
                                    }

                                    if (period < PERIOD_COUNT) {
                                        if (nonUniformTimeAxis) {
                                            Box(modifier = Modifier.height(s(gapAfter(period))))
                                        } else {
                                            Box(
                                                modifier = Modifier.weight(
                                                    com.nongyu.appplus.timetable.logic.TimetableGeometry.gapMinutesAfter(period),
                                                ),
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f).fillMaxHeight())
                        }

                        ExtensionTimeBand(
                            startMinute = com.nongyu.appplus.timetable.logic.TimetableGeometry.PERIOD_END_MINUTE,
                            endMinute = com.nongyu.appplus.timetable.logic.TimetableGeometry.FULL_DAY_MINUTES,
                            hourMarks = listOf(22, 23, 24),
                            bandHeight = bottomExtDp,
                            leftColumnWidth = leftColumnWidth,
                            gap = gap,
                            uiScale = uiScale,
                            dayCount = if (onlyDay != null) 1 else visibleDays.size,
                            labelColor = colors.surface.colorTextSecondary.copy(alpha = 0.65f),
                            lineColor = colors.surface.colorOutline.copy(alpha = 0.35f),
                            onTap = if (isBarMorphed) onDismissMorphedBar else null,
                        )
                    }

                    // -------- 右：全天课程与日程区（00:00 ~ 24:00，按天分列）--------
                    AnimatedContent(
                        targetState = pageKey,
                        transitionSpec = {
                            val forward = targetState.first > initialState.first ||
                                (targetState.first == initialState.first && targetState.second > initialState.second)
                            val dir = if (forward) 1 else -1
                            (
                                slideInHorizontally(tween(240)) { full -> dir * full / 3 } + fadeIn(tween(200))
                                ).togetherWith(
                                slideOutHorizontally(tween(200)) { full -> -dir * full / 3 } + fadeOut(tween(140)),
                                )
                        },
                        label = "courseArea",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = leftColumnWidth),
                    ) { _ ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = gap),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            val daysToRender = onlyDay?.let { listOf(it) } ?: visibleDays
                            for (day in daysToRender) {
                                CourseDayColumn(
                                    courses = coursesByDay[day],
                                    uiScale = uiScale,
                                    gapOf = { gapAfter(it) },
                                    gap = gap,
                                    cardCorner = cellCorner,
                                    fullDayGeo = fullDayGeo,
                                    topExtDp = topExtDp,
                                    periodBlockHeight = periodBlockHeight,
                                    isToday = day == todayColumnIndex,
                                    nowMinuteOfDay = nowMinuteOfDay,
                                    colorConfig = colorConfig,
                                    nonUniformTimeAxis = nonUniformTimeAxis,
                                    schedules = schedules.filter { it.day == day },
                                    onCourseClick = onCourseClick,
                                    onBlankSlotClick = { period ->
                                        if (isBarMorphed) onDismissMorphedBar()
                                        else onBlankSlotClick(day, period)
                                    },
                                    onScheduleClick = onScheduleClick,
                                    cardAppear = cardAppear,
                                    slotOf = { name ->
                                        hueSlots[name] ?: CoursePalette.preferredSlot(name)
                                    },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 底部呼吸位
        Box(modifier = Modifier.height(outerPadding))
    }
}

/**
 * 快开始 / 进行中卡片白色外发光效果（`glow` 0..1）：
 * 用高斯模糊白色光晕 + 细白描边绘制，不触发重排。
 */
private fun Modifier.cardOuterGlow(
    glow: Float,
    corner: Dp,
): Modifier = if (glow <= 0.01f) {
    this
} else {
    this.drawBehind {
        val g = glow.coerceIn(0f, 1f)
        val baseCornerPx = corner.toPx()
        val blurPx = (10.dp * g).toPx().coerceAtLeast(1f)
        val spreadPx = (1.5.dp * g).toPx()
        drawIntoCanvas { canvas ->
            val paint = Paint().asFrameworkPaint().apply {
                isAntiAlias = true
                color = Color.White.copy(alpha = 0.92f * g).toArgb()
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawRoundRect(
                -spreadPx,
                -spreadPx,
                size.width + spreadPx,
                size.height + spreadPx,
                baseCornerPx + spreadPx,
                baseCornerPx + spreadPx,
                paint,
            )
        }
        drawRoundRect(
            color = Color.White.copy(alpha = 0.80f * g),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(baseCornerPx, baseCornerPx),
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }
}

/** 在 [from] 与 [to] 之间按 [ratio]（0..1）线性混色，返回不透明纯色。 */
private fun blend(from: Color, to: Color, ratio: Float): Color {
    val r = ratio.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * r,
        green = from.green + (to.green - from.green) * r,
        blue = from.blue + (to.blue - from.blue) * r,
        alpha = 1f,
    )
}

/**
 * 时间列里的一行文字（起始时间 / 节次号 / 结束时间共用）。
 *
 * 为什么传 weight 修饰符进来而不是在这里写死：
 * 三行要各占 1/3 槽高，但 weight 只能在 Column 的直接子项上生效，
 * 所以由调用方把 `Modifier.weight(1f)` 传进来；居中仍由外层 Box 的
 * contentAlignment 负责（直接给 Text 加 weight 会让字形贴槽底）。
 */
@Composable
private fun TimeRowText(
    text: String,
    sizeSp: Float,
    uiScale: Float,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    extraBold: Boolean = false,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = color,
            fontSize = (sizeSp * uiScale).sp,
            lineHeight = (sizeSp * 1.15f * uiScale).sp,
            fontWeight = if (extraBold) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            style = style,
        )
    }
}

/**
 * 一天的课程列：**按课程块垂直排布**，块可跨多行。
 *
 * ## 为什么不是逐格画
 * 需求 14：大课（如 123456 连堂）的卡片要「一整个连在一起」。
 * 逐格画时每个格子互相独立，无法跨行；这里改成「一天一个 Column，
 * 每个课程块占多份高度」，块天然跨行、天然连成一片。
 *
 * ## 怎么保证与左侧节次对齐（这里踩过两次坑）
 *
 * 左侧时间列结构是：`10 × 行(weight 1) + 9 × 间距(固定 dp)`。
 * 因此每天这一列的**纵向内容**必须严格复刻同一个骨架，
 * 否则第 n 行在两侧的 y 范围会逐步漂移。
 *
 * 做法：**不合并行**，而是逐行生成 10 个 `weight(1f)` 槽位（与左侧一一对应），
 * 相邻槽位之间插入与左侧**同一个** `gapOf(p)` 固定间距。
 * 课程卡片不在槽位内画，而是作为一个**覆盖层**叠在对应的若干槽位上：
 * - 用 `Modifier.weight(spanRows)` 在**独立的 Column** 里占高度是不行的（间距算不准）；
 * - 正确做法是用 `Layout`/`Box` 把卡片按「首节槽位顶边」到「末节槽位底边」定位。
 *
 * 这里采用最简单的可靠写法：先按骨架依次排出「行槽位 + 间距」作为占位，
 * 再用一个 `Box` 覆盖层，靠 `onGloballyPositioned` 记录每个节次槽位的 y 范围，
 * 把卡片绝对定位到 `[首节顶, 末节底]`。骨架与左侧完全一致 ⇒ 永不漂移。
 */
@Composable
private fun CourseDayColumn(
    courses: List<CourseEntry>,
    uiScale: Float,
    gapOf: (Int) -> Dp,
    gap: Dp,
    cardCorner: Dp,
    fullDayGeo: com.nongyu.appplus.timetable.logic.TimetableGeometry.FullDayMapper,
    topExtDp: Dp,
    periodBlockHeight: Dp,
    isToday: Boolean,
    nowMinuteOfDay: Int,
    slotOf: (String) -> Int,
    colorConfig: com.nongyu.appplus.timetable.logic.TimetableColorConfig = CoursePalette.activeConfig,
    nonUniformTimeAxis: Boolean = com.nongyu.appplus.timetable.logic.TimetableGeometry.nonUniformTimeAxis,
    /** 该天用户新增的日程（画成与课程卡类似的卡片）。 */
    schedules: List<ScheduleEntry> = emptyList(),
    onCourseClick: (CourseEntry) -> Unit = {},
    /** 点日程卡：开/关展开态。 */
    onScheduleClick: (ScheduleEntry) -> Unit = {},
    /** 点空白槽位：(period 1..10)。是否真的空白由本列判断后被占据的节次过滤。 */
    onBlankSlotClick: (period: Int) -> Unit = {},
    /** 入场：课程卡出现进度 0..1，按起始节次错峰（票 #60）。 */
    cardAppear: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val topExtPx = with(density) { topExtDp.toPx() }

    // 记录每个节次槽位在**本列骨架内（08:10..21:10）**的 y 顶/底（像素），用于把按节次排布的卡片精确定位
    val slotTops = remember { FloatArray(PERIOD_COUNT + 1) }
    val slotBottoms = remember { FloatArray(PERIOD_COUNT + 1) }
    var layoutVersion by remember { mutableIntStateOf(0) }

    BoxWithConstraints(modifier = modifier) {
        val colWidthDp = maxWidth
        val laneGap = (2f * uiScale).dp

        // 哪些节次已经被课程/日程占据：只有**真空位**才响应「点击添加」
        val occupiedPeriods = remember(courses, schedules) {
            buildSet {
                courses.forEach { c -> (c.startPeriod..c.endPeriod).forEach { add(it) } }
                schedules.forEach { s ->
                    val sm = s.startMinute
                    val em = s.endMinute
                    if (sm != null && em != null && em > sm) {
                        for (p in 1..PERIOD_COUNT) {
                            val ps = com.nongyu.appplus.timetable.logic.TimetableGeometry
                                .hourMinuteToMinutes(COURSE_TIMES[p - 1].start)
                            val pe = com.nongyu.appplus.timetable.logic.TimetableGeometry
                                .hourMinuteToMinutes(COURSE_TIMES[p - 1].end)
                            if (ps < em && pe > sm) add(p)
                        }
                    } else {
                        (s.startPeriod..s.endPeriod).forEach { add(it) }
                    }
                }
            }
        }

        val lanes = remember(courses, schedules) {
            com.nongyu.appplus.timetable.logic.TimetableOverlapLayout.assignLanes(courses, schedules)
        }

        // ---- 骨架：与左侧时间列逐行一一对应（放在 08:10..21:10 区间）----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topExtDp)
                .height(periodBlockHeight),
        ) {
            for (period in 1..PERIOD_COUNT) {
                val rowWeight = if (nonUniformTimeAxis) {
                    1f
                } else {
                    com.nongyu.appplus.timetable.logic.TimetableGeometry.periodMinutes(period)
                }
                Box(
                    modifier = Modifier
                        .weight(rowWeight)
                        .fillMaxWidth()
                        .then(
                            if (period !in occupiedPeriods) {
                                val blankSource = remember { MutableInteractionSource() }
                                Modifier
                                    .clip(RoundedCornerShape(cardCorner))
                                    .clickable(
                                        interactionSource = blankSource,
                                        indication = null,
                                    ) { onBlankSlotClick(period) }
                            } else {
                                Modifier
                            },
                        )
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInParent()
                            slotTops[period] = b.top
                            slotBottoms[period] = b.bottom
                            if (period == PERIOD_COUNT) layoutVersion++
                        },
                )
                if (period < PERIOD_COUNT) {
                    if (nonUniformTimeAxis) {
                        Box(modifier = Modifier.height(gapOf(period)))
                    } else {
                        Box(
                            modifier = Modifier.weight(
                                com.nongyu.appplus.timetable.logic.TimetableGeometry.gapMinutesAfter(period),
                            ),
                        )
                    }
                }
            }
        }

        // ---- 覆盖层：把每张课程卡与日程卡放到全天（00:00..24:00）精确位置 + 重叠横向偏移 ----
        if (layoutVersion >= 0) {
            val fullHeightDp = fullDayGeo.totalHeightDp.coerceAtLeast(1f)

            courses.forEach { block ->
                val top = slotTops[block.startPeriod]
                val bottom = slotBottoms[block.endPeriod]
                if (bottom > top) {
                    val yTopDp = with(density) { (topExtPx + top).toDp() }
                    val yBottomDp = with(density) { (topExtPx + bottom).toDp() }
                    val bFrac = (yBottomDp.value / fullHeightDp).coerceIn(0.06f, 1f)
                    val tFrac = (yTopDp.value / fullHeightDp).coerceIn(0f, bFrac - 0.01f)
                    val span = (bFrac - tFrac).coerceAtLeast(0.06f)
                    val local = if (cardAppear <= -0.15f) 1f else ((bFrac - cardAppear) / span).coerceIn(0f, 1f)

                    val placement = lanes[com.nongyu.appplus.timetable.logic.TimetableOverlapLayout.Kind.COURSE to block.id]
                    val laneCount = placement?.laneCount ?: 1
                    val laneIndex = placement?.laneIndex ?: 0
                    val laneWidthDp = if (laneCount <= 1) colWidthDp
                    else ((colWidthDp - laneGap * (laneCount - 1)) / laneCount).coerceAtLeast(12.dp)
                    val laneOffsetXDp = if (laneCount <= 1) 0.dp
                    else (laneWidthDp + laneGap) * laneIndex

                    val interval = com.nongyu.appplus.timetable.logic.TimetableOverlapLayout.courseInterval(block)
                    val glow = com.nongyu.appplus.timetable.logic.CardGlowLogic.glowIntensity(
                        isToday = isToday,
                        nowMinute = nowMinuteOfDay,
                        startMinute = interval.startMinute,
                        endMinute = interval.endMinute,
                    )

                    CourseCard(
                        block = block,
                        slot = slotOf(block.name),
                        colorConfig = colorConfig,
                        onClick = { onCourseClick(block) },
                        uiScale = uiScale,
                        corner = cardCorner,
                        isNarrow = laneCount > 1,
                        glow = glow,
                        modifier = Modifier
                            .width(laneWidthDp)
                            .graphicsLayer { alpha = local }
                            .height((yBottomDp - yTopDp).coerceAtLeast(14.dp))
                            .offset(x = laneOffsetXDp, y = yTopDp),
                    )
                }
            }

            schedules.forEach { sc ->
                val sm = sc.startMinute
                val em = sc.endMinute
                val (yTopDp, yBottomDp) = if (sm != null && em != null && em > sm) {
                    val t = fullDayGeo.yDpAtMinute(sm).dp
                    val b = fullDayGeo.yDpAtMinute(em).dp
                    t to b
                } else {
                    val top = slotTops[sc.startPeriod]
                    val bottom = slotBottoms[sc.endPeriod]
                    if (bottom > top) {
                        with(density) { (topExtPx + top).toDp() } to with(density) { (topExtPx + bottom).toDp() }
                    } else {
                        0.dp to 0.dp
                    }
                }
                if (yBottomDp > yTopDp) {
                    val bFrac = (yBottomDp.value / fullHeightDp).coerceIn(0.06f, 1f)
                    val tFrac = (yTopDp.value / fullHeightDp).coerceIn(0f, bFrac - 0.01f)
                    val scSpan = (bFrac - tFrac).coerceAtLeast(0.06f)
                    val scLocal = if (cardAppear <= -0.15f) 1f else ((bFrac - cardAppear) / scSpan).coerceIn(0f, 1f)

                    val placement = lanes[com.nongyu.appplus.timetable.logic.TimetableOverlapLayout.Kind.SCHEDULE to sc.id]
                    val laneCount = placement?.laneCount ?: 1
                    val laneIndex = placement?.laneIndex ?: 0
                    val laneWidthDp = if (laneCount <= 1) colWidthDp
                    else ((colWidthDp - laneGap * (laneCount - 1)) / laneCount).coerceAtLeast(12.dp)
                    val laneOffsetXDp = if (laneCount <= 1) 0.dp
                    else (laneWidthDp + laneGap) * laneIndex

                    val interval = com.nongyu.appplus.timetable.logic.TimetableOverlapLayout.scheduleInterval(sc)
                    val glow = com.nongyu.appplus.timetable.logic.CardGlowLogic.glowIntensity(
                        isToday = isToday,
                        nowMinute = nowMinuteOfDay,
                        startMinute = interval.startMinute,
                        endMinute = interval.endMinute,
                    )

                    ScheduleCard(
                        entry = sc,
                        uiScale = uiScale,
                        corner = cardCorner,
                        colorConfig = colorConfig,
                        isNarrow = laneCount > 1,
                        glow = glow,
                        onClick = { onScheduleClick(sc) },
                        modifier = Modifier
                            .width(laneWidthDp)
                            .graphicsLayer { alpha = scLocal }
                            .height((yBottomDp - yTopDp).coerceAtLeast(14.dp))
                            .offset(x = laneOffsetXDp, y = yTopDp),
                    )
                }
            }
        }
    }
}

/**
 * 用户新增的日程卡片：与课程卡同一套尺寸/圆角/居中排版。
 *
 * 底色按日程自选的 [ScheduleEntry.colorIndex] 取色；老数据没有 colorIndex 时
 * 回落到品牌淡底（不是从教务来的课，所以不与课程卡的哈希色混用）。
 */
@Composable
private fun ScheduleCard(
    entry: ScheduleEntry,
    uiScale: Float,
    corner: Dp,
    colorConfig: com.nongyu.appplus.timetable.logic.TimetableColorConfig = CoursePalette.activeConfig,
    /** 点卡片任意位置：打开/关闭日程详情态（维护者要求「只有开关两态」）。 */
    onClick: () -> Unit = {},
    isNarrow: Boolean = false,
    glow: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val isExam = entry.id.startsWith("exam_") || entry.title.startsWith("考试 · ")
    val isSpanning = entry.endPeriod > entry.startPeriod ||
        ((entry.endMinute ?: 0) - (entry.startMinute ?: 0) >= 90)
    // 非考试日程与课程卡共用同一套色系与明度，文字统一使用深中性灰；
    // 考试卡片保留暖琥珀实心底色以突出考试优先级。
    val bg = if (isExam) {
        Color(0xFFFFEDE0)
    } else {
        Color(
            com.nongyu.appplus.timetable.logic.SchedulePalette.backgroundArgb(
                index = entry.colorIndex ?: 0,
                spanning = isSpanning,
                config = colorConfig,
            ).toInt(),
        )
    }
    val baseFg = if (isExam) Color(0xFFB45309) else Color(CoursePalette.PRIMARY_TEXT_ARGB.toInt())
    val baseFgSecondary = if (isExam) baseFg.copy(alpha = 0.88f) else Color(CoursePalette.SECONDARY_TEXT_ARGB.toInt())
    val g = glow.coerceIn(0f, 1f)
    val fg = if (g > 0f) blend(baseFg, Color.White, g) else baseFg
    val fgSecondary = if (g > 0f) blend(baseFgSecondary, Color.White, g) else baseFgSecondary
    Box(
        modifier = modifier
            .cardOuterGlow(glow = glow, corner = corner)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            // 点日程卡任意位置都算「操作这张卡」，由 Shell 决定开还是关
            .clickable { onClick() }
            .padding(
                horizontal = ((if (isNarrow) 2f else 4f) * uiScale).dp,
                vertical = (2f * uiScale).dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val displayTitle = if (isExam) {
                entry.title.removePrefix("考试 · ").trim().ifBlank { entry.title }
            } else {
                entry.title
            }
            val displayLocation = if (isExam) {
                entry.location
                    .replace(Regex("^[^:：\\s]+校区[:：]\\s*"), "")
                    .replace("座号 ", "座")
                    .trim()
            } else {
                entry.location
            }
            if (isExam) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape((4f * uiScale).dp))
                        .background(fg.copy(alpha = 0.16f))
                        .padding(horizontal = (4f * uiScale).dp, vertical = (1f * uiScale).dp),
                ) {
                    Text(
                        text = "考试",
                        color = fg,
                        fontSize = (6.5f * uiScale).sp,
                        lineHeight = (8f * uiScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(Modifier.height((1.5f * uiScale).dp))
            }
            Text(
                text = displayTitle,
                color = fg,
                fontSize = ((if (isNarrow) 6.8f else 8.5f) * uiScale).sp,
                lineHeight = ((if (isNarrow) 8.5f else 10f) * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = if (isNarrow) 3 else 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (displayLocation.isNotBlank()) {
                Text(
                    text = displayLocation,
                    color = fgSecondary,
                    fontSize = ((if (isNarrow) 5.5f else 6.5f) * uiScale).sp,
                    lineHeight = ((if (isNarrow) 7f else 8f) * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * 课程卡片：整卡单色、明显圆角、内容居中，显示课程名 + 地点（需求 3 / 4）。
 *
 * ## 颜色
 * 颜色**由课程名哈希决定**（[CoursePalette]），不是固定色板：
 * 同名课永远同色，加课删课、换周次都不会让已有课程换色。
 * 色相随名字变，饱和度与亮度全表统一，所以整体仍是一套糖果色而非随机取色。
 * 跨节大课的底色比单节稍深（同一色相），让连堂一眼可辨。
 *
 * ## 视觉口径
 * 来自本项目已验证过的经验：
 * - **不要左侧竖色条**（会让窄格显得零碎），整卡一个底色；
 * - 内容**居中**而不是顶部对齐，否则块一高就头重脚轻；
 * - 圆角要够大（12dp 量级）才看得出是「卡片」而不是「一块色」。
 */
@Composable
private fun CourseCard(
    block: CourseEntry,
    slot: Int,
    colorConfig: com.nongyu.appplus.timetable.logic.TimetableColorConfig = CoursePalette.activeConfig,
    uiScale: Float,
    corner: Dp,
    onClick: () -> Unit = {},
    isNarrow: Boolean = false,
    glow: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val bg = Color(CoursePalette.backgroundArgb(slot, block.isSpanning, colorConfig).toInt())
    val baseFg = Color(CoursePalette.textArgb(slot).toInt())
    val baseFgSecondary = Color(CoursePalette.secondaryTextArgb(slot).toInt())
    val g = glow.coerceIn(0f, 1f)
    val fg = if (g > 0f) blend(baseFg, Color.White, g) else baseFg
    val fgSecondary = if (g > 0f) blend(baseFgSecondary, Color.White, g) else baseFgSecondary

    Box(
        modifier = modifier
            .cardOuterGlow(glow = glow, corner = corner)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(
                horizontal = ((if (isNarrow) 2f else 4f) * uiScale).dp,
                vertical = (3f * uiScale).dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = block.name,
                color = fg,
                fontSize = ((if (isNarrow) 6.8f else 8.5f) * uiScale).sp,
                lineHeight = ((if (isNarrow) 8.5f else 10f) * uiScale).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = when {
                    isNarrow && block.isSpanning -> 4
                    isNarrow -> 3
                    block.isSpanning -> 3
                    else -> 2
                },
                overflow = TextOverflow.Ellipsis,
            )
            // 教室：宽度不够时不再直接截断成「10-B2…」，
            // 改为「有横杠就在横杠处换行、没横杠就按卡片可容纳字数换行」（RoomLineBreaker）。
            // maxChars 由卡片实测宽度推算：不同天的列宽、屏幕密度、uiScale 都不同，
            // 写死字数会在某些屏上仍然溢出、某些屏上过早换行。
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                val roomFontSp = if (isNarrow) 5.5f else 6.5f
                val charWidthPx = with(density) { (roomFontSp * uiScale).sp.toPx() }
                val maxChars = if (charWidthPx > 0f) {
                    (constraints.maxWidth / charWidthPx).toInt().coerceAtLeast(1)
                } else {
                    Int.MAX_VALUE
                }
                val lines = RoomLineBreaker.displayLines(block.room, maxChars)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    lines.take(2).forEach { line ->
                        Text(
                            text = line,
                            color = fgSecondary,
                            fontSize = (roomFontSp * uiScale).sp,
                            lineHeight = ((if (isNarrow) 7f else 8f) * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                            // 单行内不再左对齐：Text 自身也占满宽并居中，
                            // 这样单行/多行两种情况的居中基准完全一致
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 08:10 之前（早间）与 21:10 之后（夜间）的全天扩展带：
 * 左侧标出整点时刻，右侧按天保留淡淡的整点分割线。
 */
@Composable
private fun ExtensionTimeBand(
    startMinute: Int,
    endMinute: Int,
    hourMarks: List<Int>,
    bandHeight: Dp,
    leftColumnWidth: Dp,
    gap: Dp,
    uiScale: Float,
    dayCount: Int,
    labelColor: Color,
    lineColor: Color,
    onTap: (() -> Unit)? = null,
) {
    val span = (endMinute - startMinute).coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(bandHeight)
            .then(
                if (onTap != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTap,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .width(leftColumnWidth)
                .fillMaxHeight(),
        ) {
            hourMarks.forEach { hour ->
                val minute = hour * 60
                if (minute in startMinute..endMinute) {
                    val frac = (minute - startMinute).toFloat() / span.toFloat()
                    val yOffset = bandHeight * frac - (6f * uiScale).dp
                    Text(
                        text = "%02d:00".format(hour % 24),
                        color = labelColor,
                        fontSize = (7f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = yOffset.coerceIn(0.dp, (bandHeight - (12f * uiScale).dp).coerceAtLeast(0.dp))),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = gap),
        ) {
            hourMarks.forEach { hour ->
                val minute = hour * 60
                if (minute in (startMinute + 1) until endMinute) {
                    val frac = (minute - startMinute).toFloat() / span.toFloat()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = bandHeight * frac)
                            .height(0.5.dp)
                            .background(lineColor),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                repeat(dayCount) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}
