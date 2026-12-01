package com.nongyu.appplus.timetable.ui

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.timetable.logic.COURSE_TIMES
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import com.nongyu.appplus.timetable.model.CourseEntry

/**
 * 课程详情卡内容。
 *
 * ## 两个形态（维护者 2026-11-10 拍板）
 * - **简介态**：课名 + 时间 + **横向三个胶囊标签**（地点 / 教师 / 周次）
 * - **详情态**：**左键右值**两列格式，且可修改：
 *   - 地点值可点 → 地点修改子窗体（三档范围）；旁边有自绘 SVG 导航按钮 → 导航占位子窗体
 *   - 考勤：按该课实际节次动态生成标签，默认已结束的课已考勤，点击可取消/恢复
 *   - 评论：mock 后端列表，可增删
 *   - 备注：多行输入，写本地持久层
 *
 * 顶部横杠可拖（仅横杠区），上拖进详情态、下拖回简介态、拖到底退出。
 * 全部不用 emoji。
 */
@Composable
fun CourseDetailContent(
    course: CourseEntry,
    uiScale: Float,
    onDismiss: () -> Unit,
    fullStage: Boolean,
    /** 高度进度 0..1：0 = 简介态，1 = 详情态满高。内容分帧动画据此驱动。 */
    expandProgress: Float,
    /** 是否正在收拢退出：此时两种形态都应淡出，不让胶囊重新浮现。 */
    collapsing: Boolean = false,
    /** 第四态标志：最底部显示「删除这天的这节课」。 */
    showDelete: Boolean = false,
    onDelete: () -> Unit = {},
    onHandleDrag: (deltaDp: Float) -> Unit,
    onHandleDragEnd: () -> Unit,
    /** 地点覆盖值（已解析后的显示值）。 */
    location: String,
    /** 教师显示值（可被覆盖）。 */
    teacher: String,
    /** 教师行内编辑确认回调。 */
    onTeacherChange: (String) -> Unit,
    /** 周次显示值。 */
    weekText: String,
    /** 打开周次编辑子窗体（日历 + 固定周 + 例外天）。 */
    onWeekEdit: () -> Unit,
    /** 考勤记录：ISO 日期 → 是否已上（按「哪一次课」记录，不再按节次）。 */
    attendance: Map<String, Boolean>,
    /** 学期课次统计：总课次 / 已上 / 剩余。 */
    attendanceStats: com.nongyu.appplus.timetable.logic.AttendanceStats.Stats?,
    /** 学期首日，用于把周次换算成日期。 */
    termStart: java.time.LocalDate,
    /** 点击某一次课（传 ISO 日期）切换考勤。 */
    onAttendanceToggle: (String) -> Unit,
    /** 备注文本与写入回调。 */
    note: String,
    onNoteChange: (String) -> Unit,
    /** 评论列表（已裁剪到最多 3 条）。 */
    comments: List<com.nongyu.appplus.timetable.logic.ReviewLine>,
    /** 是否还有更多评价（决定是否显示 more）。 */
    hasMoreReviews: Boolean,
    onCommentAdd: (String) -> Unit,
    /** 点某条评价看详情（占位跳转）。 */
    onCommentDetail: () -> Unit,
    /** 点 more 查看更多（占位跳转）。 */
    onCommentMore: () -> Unit,
    /** 打开地点修改子窗体。 */
    onLocationEdit: () -> Unit,
    /** 打开导航占位子窗体。 */
    onLocationNav: () -> Unit,
    otherSlots: List<CourseEntry> = emptyList(),
    onMeasureHeights: (briefDp: Dp?, fullDp: Dp?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val colors = NongyuTheme.colors
    val density = LocalDensity.current
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    fun t(size: Float): androidx.compose.ui.unit.TextUnit = (size * uiScale).sp

    var headerHeightPx by remember(course.id) { mutableIntStateOf(0) }
    var briefRowHeightPx by remember(course.id) { mutableIntStateOf(0) }
    var fullContentHeightPx by remember(course.id) { mutableIntStateOf(0) }
    LaunchedEffect(headerHeightPx, briefRowHeightPx, fullContentHeightPx, uiScale) {
        if (headerHeightPx <= 0) return@LaunchedEffect
        val outerVerticalPadDp = 14f * uiScale // top 4dp + bottom 10dp
        val briefDp = if (briefRowHeightPx > 0) {
            with(density) { (headerHeightPx + briefRowHeightPx).toDp() } + outerVerticalPadDp.dp
        } else {
            null
        }
        val fullDp = if (fullContentHeightPx > 0) {
            with(density) { (headerHeightPx + fullContentHeightPx).toDp() } + outerVerticalPadDp.dp
        } else {
            null
        }
        onMeasureHeights(briefDp, fullDp)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // 「卡片内部不退出」的关键：卡片本身要**消费掉**落在它范围内的点击，
            // 否则点击会穿透到下面那层「卡片外退出层」，表现就是点卡片内部也退出。
            //
            // 之前删过一次这个消费层（当时是为了修「第二次上划收不到手势」），
            // 那次错的是「加在整卡根部、把横杠的 pointerInput 也盖住了」。
            // 现在横杠的 pointerInput 在子节点上、声明更靠内，
            // 命中测试会先给子节点，横杠照常可拖。
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { /* 只消费，不动作 */ }
            .padding(start = s(18.dp), end = s(18.dp), top = s(4.dp), bottom = s(10.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
                    )
                    if (headerHeightPx != placeable.height) {
                        headerHeightPx = placeable.height
                    }
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- 可拖拽的横杠（命中区 56×18，视觉 40×4，使用 root 坐标防止卡片跟随移动引发抖动） ----
            var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Box(
                modifier = Modifier
                    .width(s(56.dp))
                    .height(s(18.dp))
                    .onGloballyPositioned { handleCoords = it }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var lastRootY = handleCoords?.localToRoot(down.position)?.y ?: down.position.y
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    onHandleDragEnd()
                                    break
                                }
                                val curRootY = handleCoords?.localToRoot(change.position)?.y ?: change.position.y
                                val dy = curRootY - lastRootY
                                lastRootY = curRootY
                                if (kotlin.math.abs(dy) > 0.1f) {
                                    change.consume()
                                    onHandleDrag(-dy / density.density)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(s(40.dp))
                        .height(s(4.dp))
                        .clip(RoundedCornerShape(s(2.dp)))
                        .background(colors.surface.colorOutline.copy(alpha = 0.55f)),
                )
            }

            Spacer(Modifier.height(s(4.dp)))

            // ---- 课名 ----
            Text(
                text = course.name,
                color = colors.surface.colorText,
                fontSize = t(15f),
                lineHeight = t(18f),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(s(2.dp)))
            Text(
                text = timeLine(course),
                color = colors.brand.colorBrand,
                fontSize = t(9.5f),
                lineHeight = t(12f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(s(8.dp)))
        }

        // ---- 形态切换：全部由 expandProgress 驱动（跟随高度的弹簧动画逐帧变化）----
        //
        // 为什么不用 AnimatedVisibility：那是一次性的淡入淡出，与高度的 spring
        // 不同步，视觉上「高度在动、内容啪一下换掉」。这里让内容的位置/透明度
        // 直接由高度进度算出来，做到「根据高度位置做动画帧」（维护者要求）。
        //
        // - briefProgress  = 1 - expand：简介态胶囊随展开淡出并轻微上移
        // - detailProgress = expand：详情态 K-V 从下方滑入
        // 两者在同一坐标系里交叉，读起来像「三个胶囊移动、摊开成左键右值」。
        // 收拢退出时高度降到 navHeight，expandProgress 会被 coerce 到 0，
        // 若不处理，胶囊会「重新浮现」一下再消失。这里统一乘一个退出淡出系数。
        val exitFade = if (collapsing) 0f else 1f
        val briefProgress = ((1f - expandProgress) * exitFade).coerceIn(0f, 1f)
        val detailProgress = (expandProgress * exitFade).coerceIn(0f, 1f)

        if (briefProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
                        )
                        if (briefRowHeightPx != placeable.height) {
                            briefRowHeightPx = placeable.height
                        }
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .graphicsLayer {
                        alpha = briefProgress
                        translationY = -(1f - briefProgress) * 12f * density.density
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(s(6.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BriefChip(location, uiScale)
                    BriefChip(teacher, uiScale)
                    BriefChip(weekText, uiScale)
                }
            }
        }

        if (detailProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // 占满剩余高度但不强制撑高：否则内容按全高测量，
                    // 会把后面第四态的删除按钮挤出卡片可视区（实测看不到）。
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .graphicsLayer {
                        alpha = detailProgress
                        // 从盒子底部滑入（局部位移，不是全屏）
                        translationY = (1f - detailProgress) * 28f * density.density
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { fullContentHeightPx = it.height },
                ) {
                KeyValueRow("地点", location, uiScale, onClick = onLocationEdit) {
                    LocationNavButton(uiScale, onLocationNav)
                }
                TeacherRow(teacher, uiScale, onTeacherChange)
                KeyValueRow("周次", weekText, uiScale, onClick = onWeekEdit)
                if (otherSlots.isNotEmpty()) {
                    KeyValueRow(
                        "其他时段",
                        otherSlots.take(3).joinToString("、") { slotBrief(it) },
                        uiScale,
                    )
                }

                Spacer(Modifier.height(s(8.dp)))
                SectionDivider(uiScale)
                Spacer(Modifier.height(s(6.dp)))
                StagedSlideIn(progress = expandProgress, threshold = 0.30f, density = density) {
                    AttendanceSection(
                        course = course,
                        attendance = attendance,
                        stats = attendanceStats,
                        termStart = termStart,
                        onToggle = onAttendanceToggle,
                        uiScale = uiScale,
                    )
                }

                Spacer(Modifier.height(s(8.dp)))
                SectionDivider(uiScale)
                Spacer(Modifier.height(s(6.dp)))
                StagedSlideIn(progress = expandProgress, threshold = 0.52f, density = density) {
                    CommentSection(
                    comments = comments,
                    hasMore = hasMoreReviews,
                    onAdd = onCommentAdd,
                    onDetail = onCommentDetail,
                    onMore = onCommentMore,
                    uiScale = uiScale,
                )
                }

                Spacer(Modifier.height(s(8.dp)))
                SectionDivider(uiScale)
                Spacer(Modifier.height(s(6.dp)))
                StagedSlideIn(progress = expandProgress, threshold = 0.74f, density = density) {
                    NoteSection(note, onNoteChange, uiScale)
                }
                Spacer(Modifier.height(s(6.dp)))
                }
            }
        }

        // 第四态删除按钮放在**滚动区之外**、卡片最底部固定位置。
        // 放进 verticalScroll 的 Column 里会被裁在可视区外（实测第四态看不到按钮），
        // 因为详情态内容本就超出容器高度、靠滚动查看。
        if (showDelete) {
            Spacer(Modifier.height(s(8.dp)))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(s(10.dp)))
                    .background(colors.brand.colorBrandMuted.copy(alpha = 0.45f))
                    .clickable(onClick = onDelete)
                    .padding(vertical = s(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "删除这天的这节课",
                    color = Color(0xFFB3261E),
                    fontSize = (9.5f * uiScale).sp,
                    lineHeight = (13f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * 教师行内输入：点值原地变输入框，回车 / 失焦确认（维护者选「行内输入」，
 * 不做子窗体、不做三档范围，与地点/周次的编辑形态刻意区分）。
 */
@Composable
private fun TeacherRow(value: String, uiScale: Float, onConfirm: (String) -> Unit) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    var editing by remember { mutableStateOf(false) }
    var draft by remember(value) { mutableStateOf(value) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = s(2.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "教师",
            color = colors.surface.colorTextSecondary.copy(alpha = 0.65f),
            fontSize = (8f * uiScale).sp,
            lineHeight = (11f * uiScale).sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(s(48.dp)),
        )
        if (editing) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                textStyle = TextStyle(
                    color = colors.brand.colorBrand,
                    fontSize = (8.5f * uiScale).sp,
                ),
                singleLine = true,
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onDone = {
                        editing = false
                        onConfirm(draft)
                    },
                ),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(s(6.dp)))
                    .background(colors.surface.colorBackground)
                    .padding(horizontal = s(6.dp), vertical = s(3.dp)),
            )
        } else {
            Text(
                text = value,
                color = colors.surface.colorText,
                fontSize = (8.5f * uiScale).sp,
                lineHeight = (11f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clickable { draft = value; editing = true },
            )
        }
    }
}

/**
 * 按「高度位置」错峰滑出：卡片越往下长，越靠下的分区才依次从**盒子底部**滑入。
 *
 * 不是全屏滑入，而是每个分区各自一段短位移（24dp）＋淡入。
 * [threshold] 是该分区开始出现所需的展开进度；进度从 threshold 到 1 线性完成。
 */
@Composable
private fun StagedSlideIn(
    progress: Float,
    threshold: Float,
    density: androidx.compose.ui.unit.Density,
    content: @Composable () -> Unit,
) {
    val local = ((progress - threshold) / (1f - threshold)).coerceIn(0f, 1f)
    if (local <= 0f) return
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = local
            translationY = (1f - local) * 24f * density.density
        },
    ) {
        content()
    }
}

/** 简介态的一个胶囊标签。 */
@Composable
private fun BriefChip(text: String, uiScale: Float) {
    if (text.isBlank()) return
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(s(8.dp)))
            .background(colors.brand.colorBrandMuted.copy(alpha = 0.55f))
            .padding(horizontal = s(7.dp), vertical = s(3.dp)),
    ) {
        Text(
            text = text,
            color = colors.surface.colorTextSecondary,
            fontSize = (7.5f * uiScale).sp,
            lineHeight = (10f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 详情态的一行「左键 : 右值」，值可点击（改地点），右侧可挂导航按钮。 */
@Composable
private fun KeyValueRow(
    label: String,
    value: String,
    uiScale: Float,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = s(2.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = colors.surface.colorTextSecondary.copy(alpha = 0.65f),
            fontSize = (8f * uiScale).sp,
            lineHeight = (11f * uiScale).sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(s(48.dp)),
        )
        Text(
            text = value,
            color = if (onClick != null) colors.brand.colorBrand else colors.surface.colorText,
            fontSize = (8.5f * uiScale).sp,
            lineHeight = (11f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        )
        if (trailing != null) {
            Spacer(Modifier.width(s(4.dp)))
            trailing()
        }
    }
}

@Composable
private fun SectionDivider(uiScale: Float) {
    val colors = NongyuTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height((1f * uiScale).dp)
            .background(colors.surface.colorOutline.copy(alpha = 0.35f)),
    )
}

/**
 * 考勤：按课程实际覆盖的节次动态生成标签（编号用真实节次号），
 * 已考勤 = 主题深绿，未考勤 = 主题灰。点击切换。
 */
@Composable
private fun AttendanceSection(
    course: CourseEntry,
    attendance: Map<String, Boolean>,
    stats: com.nongyu.appplus.timetable.logic.AttendanceStats.Stats?,
    termStart: java.time.LocalDate,
    onToggle: (String) -> Unit,
    uiScale: Float,
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp

    val dates = com.nongyu.appplus.timetable.logic.AttendanceStats
        .sessionDates(course, termStart)
    if (dates.isEmpty() || stats == null || !stats.hasData) return

    val today = java.time.LocalDate.now()
    val attendedCount = dates.count { attendance[it.toString()] == true }
    val occurredCount = dates.count { !it.isAfter(today) }
    val absentCount = (occurredCount - attendedCount).coerceAtLeast(0)
    val canAskLeave = (dates.size - occurredCount - absentCount).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "考勤 · 已上 $attendedCount / 共 ${dates.size} 次",
            color = colors.surface.colorText,
            fontSize = (9.5f * uiScale).sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(s(2.dp)))
        Text(
            text = "缺勤 $absentCount 次 · 还能请假 $canAskLeave 次",
            color = colors.surface.colorTextSecondary,
            fontSize = (7.5f * uiScale).sp,
        )
        Spacer(Modifier.height(s(5.dp)))
        // 一次课 = 一个小格子；日期就是它的身份。
        //
        // 2026-11-23：格子由 18dp 正方加宽到 30dp（装得下「11/23」），
        // 所以每行能放几个不能再写死 8 —— 那会在窄卡里挤出边界。
        // 改为按**实测可用宽度**推算，卡片变宽自动多放几个。
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val cellW = with(density) { s(30.dp).toPx() }
            val gapW = with(density) { s(4.dp).toPx() }
            val perRow = if (cellW > 0f) {
                ((constraints.maxWidth + gapW) / (cellW + gapW)).toInt().coerceAtLeast(1)
            } else {
                6
            }
            Column(verticalArrangement = Arrangement.spacedBy(s(3.dp))) {
                dates.chunked(perRow).forEach { rowDates ->
                    Row(horizontalArrangement = Arrangement.spacedBy(s(4.dp))) {
                        rowDates.forEach { date ->
                            val iso = date.toString()
                            val on = attendance[iso] == true
                            val occurred = !date.isAfter(today)
                            Box(
                                modifier = Modifier
                                    // 标签是「11/23」这种 5 字符日期，正方形会挤到贴边；
                                    // 加宽后左右有留白，高度不变以免占更多竖向空间。
                                    .size(width = s(30.dp), height = s(18.dp))
                                    .clip(RoundedCornerShape(s(4.dp)))
                                    .background(
                                        when {
                                            on -> colors.brand.colorBrand
                                            occurred -> colors.surface.colorOutline.copy(alpha = 0.75f)
                                            else -> colors.surface.colorOutline.copy(alpha = 0.30f)
                                        },
                                    )
                                    .clickable { onToggle(iso) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${date.monthValue}/${date.dayOfMonth}",
                                    color = if (on) {
                                        colors.brand.colorOnBrand
                                    } else {
                                        colors.surface.colorTextSecondary
                                    },
                                    fontSize = (6.5f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 评论：最多 3 条；超过则在底部显示 more；点评论看详情、点 more 看更多（占位跳转）。 */
@Composable
private fun CommentSection(
    comments: List<com.nongyu.appplus.timetable.logic.ReviewLine>,
    hasMore: Boolean,
    onAdd: (String) -> Unit,
    onDetail: () -> Unit,
    onMore: () -> Unit,
    uiScale: Float,
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "评论",
            color = colors.surface.colorText,
            fontSize = (9.5f * uiScale).sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(s(4.dp)))
        comments.forEach { c ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onDetail() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "· ${c.text}",
                    // 自己发的评价颜色加深（用主文字色）；别人的用次要色
                    color = if (c.isMine) {
                        colors.surface.colorText
                    } else {
                        colors.surface.colorTextSecondary
                    },
                    fontSize = (8f * uiScale).sp,
                    fontWeight = if (c.isMine) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "详情",
                    color = colors.brand.colorBrand.copy(alpha = 0.8f),
                    fontSize = (7.5f * uiScale).sp,
                )
            }
            Spacer(Modifier.height(s(2.dp)))
        }
        // 超过 3 条时底部显示 more（占位：点击跳帖子详情，即将开放）
        if (hasMore) {
            Text(
                text = "more ›",
                color = colors.brand.colorBrand.copy(alpha = 0.8f),
                fontSize = (7.5f * uiScale).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onMore() },
            )
            Spacer(Modifier.height(s(2.dp)))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(s(8.dp)))
                    .background(colors.surface.colorBackground)
                    .padding(horizontal = s(8.dp), vertical = s(5.dp)),
            ) {
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = TextStyle(
                        color = colors.surface.colorText,
                        fontSize = (8f * uiScale).sp,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(s(6.dp)))
            Text(
                text = "添加",
                color = colors.brand.colorBrand,
                fontSize = (8f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable {
                    onAdd(draft)
                    draft = ""
                },
            )
        }
    }
}

/** 备注：多行输入，改动即写持久层（由外部 onNoteChange 落盘）。 */
@Composable
private fun NoteSection(note: String, onNoteChange: (String) -> Unit, uiScale: Float) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "备注",
            color = colors.surface.colorText,
            fontSize = (9.5f * uiScale).sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(s(4.dp)))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(s(8.dp)))
                .background(colors.surface.colorBackground)
                .padding(s(8.dp)),
        ) {
            BasicTextField(
                value = note,
                onValueChange = onNoteChange,
                textStyle = TextStyle(
                    color = colors.surface.colorText,
                    fontSize = (8f * uiScale).sp,
                ),
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 「周一 1-2 节 · 08:10-09:50」。 */
private fun timeLine(course: CourseEntry): String {
    val day = WEEKDAY_LABELS.getOrNull(course.day) ?: ""
    val periods = if (course.startPeriod == course.endPeriod) {
        "${course.startPeriod}"
    } else {
        "${course.startPeriod}-${course.endPeriod}"
    }
    val start = COURSE_TIMES.getOrNull(course.startPeriod - 1)?.start
    val end = COURSE_TIMES.getOrNull(course.endPeriod - 1)?.end
    val clock = if (start != null && end != null) " · $start-$end" else ""
    return "$day $periods 节$clock"
}

private fun slotBrief(course: CourseEntry): String {
    val day = WEEKDAY_LABELS.getOrNull(course.day) ?: ""
    val periods = if (course.startPeriod == course.endPeriod) {
        "${course.startPeriod}"
    } else {
        "${course.startPeriod}-${course.endPeriod}"
    }
    return "$day$periods"
}

/** 周次描述：不规则周次优先，其次区间 + 单双周。供详情卡与周次子窗体共用。 */
fun weeksLabelOf(course: CourseEntry): String {
    val list = course.weeksList
    if (!list.isNullOrEmpty()) {
        return if (list.size <= 4) {
            "第" + list.joinToString("、") + "周"
        } else {
            "第${list.first()}-${list.last()}周等${list.size}周"
        }
    }
    val base = "${course.weeks.start}-${course.weeks.end}周"
    return when {
        course.odd && !course.even -> "$base · 单周"
        !course.odd && course.even -> "$base · 双周"
        else -> base
    }
}
