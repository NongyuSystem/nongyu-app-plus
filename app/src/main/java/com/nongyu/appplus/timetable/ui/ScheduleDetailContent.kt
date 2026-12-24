package com.nongyu.appplus.timetable.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.timetable.logic.ScheduleTimeHelper
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import com.nongyu.appplus.timetable.model.PERIOD_COUNT
import com.nongyu.appplus.timetable.model.ScheduleEntry

/**
 * 日程展开卡（票 #14 的日程卡「开」态），**字段可直接编辑并即时保存**。
 *
 * 维护者口径（2026-11-11）：
 * - 只有开/关两态，没有课程详情卡那套三档；
 * - **卡片内部不退出**，只响应顶部滑动条；点卡片外才退出（由 MainShell 判断）；
 * - 日程内部要可以编辑 → 这里每个字段都是行内输入框，改动即回调 onUpdate。
 *
 * 为什么用「行内即时保存」而不是编辑按钮：
 * 六个字段如果都要点「编辑→改→保存」三步，在这么矮的卡片里操作负担太重；
 * 行内改动直接落库，观感上就是一份随时可改的备忘。
 */
@Composable
fun ScheduleDetailContent(
    entry: ScheduleEntry,
    uiScale: Float,
    onUpdate: (ScheduleEntry) -> Unit,
    onClose: () -> Unit,
    /** 下拉横杠：拖到底即关闭。 */
    onHandleDragDown: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: () -> Unit = {},
    onMeasureHeight: (Dp) -> Unit = {},
) {
    val colors = NongyuTheme.colors
    val context = LocalContext.current
    val density = LocalDensity.current
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    fun t(size: Float) = (size * uiScale).sp

    var headerPx by remember { mutableIntStateOf(0) }
    var bodyPx by remember { mutableIntStateOf(0) }
    var footerPx by remember { mutableIntStateOf(0) }

    var editTitle by remember(entry.id) { mutableStateOf(entry.title) }
    var editLocation by remember(entry.id) { mutableStateOf(entry.location) }
    var editContent by remember(entry.id) { mutableStateOf(entry.content) }
    var editIsExact by remember(entry.id) {
        mutableStateOf(entry.startMinute != null && entry.endMinute != null && entry.endMinute > entry.startMinute)
    }
    val initialExactRange = remember(entry.id) {
        if (entry.startMinute != null && entry.endMinute != null && entry.endMinute > entry.startMinute) {
            entry.startMinute to entry.endMinute
        } else {
            ScheduleTimeHelper.periodDefaultMinutes(entry.startPeriod, entry.endPeriod)
        }
    }
    var editStartMinute by remember(entry.id) { mutableIntStateOf(initialExactRange.first) }
    var editEndMinute by remember(entry.id) { mutableIntStateOf(initialExactRange.second) }
    var editStartPeriod by remember(entry.id) {
        mutableIntStateOf(entry.startPeriod.coerceIn(1, PERIOD_COUNT))
    }
    var editSpanPeriods by remember(entry.id) {
        mutableIntStateOf((entry.endPeriod - entry.startPeriod + 1).coerceIn(1, 4))
    }
    val verticalPadPx = with(density) { (s(4.dp) * 2).roundToPx() }
    val totalMeasuredPx = headerPx + bodyPx + footerPx + verticalPadPx
    LaunchedEffect(headerPx, bodyPx, footerPx) {
        if (headerPx > 0 && bodyPx > 0) {
            onMeasureHeight(with(density) { totalMeasuredPx.toDp() })
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // 卡片内部消费点击：不消费会穿透到「卡片外退出层」，点卡片内部就退出了
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { }
            .padding(horizontal = s(18.dp), vertical = s(4.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { headerPx = it.height },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- 可拖拽的横杠（命中区 56×18，视觉 40×4），与课程详情卡同一套 ----
            Box(
                modifier = Modifier
                    .width(s(56.dp))
                    .height(s(18.dp))
                    .pointerInput(entry.id) {
                        var acc = 0f
                        detectVerticalDragGestures(
                            onDragStart = { acc = 0f },
                            onVerticalDrag = { _, dy -> acc += dy },
                            onDragEnd = {
                                if (acc > 40.dp.toPx()) onHandleDragDown()
                            },
                            onDragCancel = { },
                        )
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

            Spacer(Modifier.height(s(6.dp)))
        }

        val isExam = entry.id.startsWith("exam_") || entry.title.startsWith("考试 · ")
        if (isExam) {
            // 与普通日程同构：外层滚动区给内层无限高度约束，内层量出自然高度。
            // 之前内层自带 verticalScroll，首帧卡片仍是导航栏高度时会把自然高度量成被截断的值，
            // 再回灌成卡片目标高度，导致只显示标题行。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { bodyPx = it.height; footerPx = 0 },
                ) {
                    ExamDetailBody(
                        entry = entry,
                        uiScale = uiScale,
                        onRemove = {
                            onDelete()
                            onClose()
                        },
                    )
                }
            }
        } else {
            // 可编辑字段区（内部单列量出自然高度；底部操作行固定在滚动区外）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { bodyPx = it.height },
                    verticalArrangement = Arrangement.spacedBy(s(4.dp)),
                ) {
                // 标题：大一号，直接改
                EditField(
                    value = editTitle,
                    placeholder = "标题",
                    uiScale = uiScale,
                    fontSize = 13f,
                    bold = true,
                    onValueChange = { editTitle = it },
                )

                val dayName = WEEKDAY_LABELS.getOrNull(entry.day) ?: ""
                val endP = (editStartPeriod + editSpanPeriods - 1).coerceAtMost(PERIOD_COUNT)
                val timeText = if (editIsExact) {
                    "$dayName ${ScheduleTimeHelper.formatMinutesHhMm(editStartMinute)}–" +
                        ScheduleTimeHelper.formatMinutesHhMm(editEndMinute)
                } else {
                    "$dayName 第$editStartPeriod" +
                        if (endP > editStartPeriod) "-$endP 节" else " 节"
                }
                ReadOnlyRow("时间", timeText, uiScale)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s(11.dp)))
                        .background(colors.surface.colorBackground)
                        .padding(s(3.dp)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(s(4.dp)),
                    ) {
                        DetailSegmentTab(
                            label = "按节次",
                            active = !editIsExact,
                            uiScale = uiScale,
                            modifier = Modifier.weight(1f),
                        ) {
                            editIsExact = false
                        }
                        DetailSegmentTab(
                            label = "特定时间",
                            active = editIsExact,
                            uiScale = uiScale,
                            modifier = Modifier.weight(1f),
                        ) {
                            editIsExact = true
                        }
                    }
                }

                if (!editIsExact) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(s(11.dp)))
                            .background(colors.surface.colorBackground)
                            .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.55f), RoundedCornerShape(s(11.dp)))
                            .padding(horizontal = s(8.dp), vertical = s(6.dp)),
                        verticalArrangement = Arrangement.spacedBy(s(5.dp)),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(s(3.dp)),
                        ) {
                            for (p in 1..PERIOD_COUNT) {
                                DetailPeriodChip(
                                    label = p.toString(),
                                    active = editStartPeriod == p,
                                    uiScale = uiScale,
                                    modifier = Modifier.weight(1f),
                                    horizontalPadding = 0.dp,
                                ) { editStartPeriod = p }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(s(5.dp)),
                        ) {
                            for (n in 1..4) {
                                DetailPeriodChip(
                                    label = "${n}节",
                                    active = editSpanPeriods == n,
                                    uiScale = uiScale,
                                    modifier = Modifier.weight(1f),
                                ) { editSpanPeriods = n }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(s(11.dp)))
                            .background(colors.surface.colorBackground)
                            .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.55f), RoundedCornerShape(s(11.dp)))
                            .padding(horizontal = s(8.dp), vertical = s(6.dp)),
                        horizontalArrangement = Arrangement.spacedBy(s(8.dp)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DetailTimePill(
                            label = ScheduleTimeHelper.formatMinutesHhMm(editStartMinute),
                            uiScale = uiScale,
                            modifier = Modifier.weight(1f),
                        ) {
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    val nextS = (h * 60 + m).coerceIn(0, 24 * 60 - 15)
                                    editStartMinute = nextS
                                    if (editEndMinute <= nextS) {
                                        editEndMinute = (nextS + 15).coerceAtMost(24 * 60)
                                    }
                                },
                                editStartMinute / 60,
                                editStartMinute % 60,
                                true,
                            ).show()
                        }
                        Text(
                            text = "至",
                            color = colors.surface.colorTextSecondary,
                            fontSize = t(9f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                        DetailTimePill(
                            label = ScheduleTimeHelper.formatMinutesHhMm(editEndMinute),
                            uiScale = uiScale,
                            modifier = Modifier.weight(1f),
                        ) {
                            val initMin = editEndMinute.coerceAtMost(23 * 60 + 59)
                            TimePickerDialog(
                                context,
                                { _, h, m ->
                                    editEndMinute = (h * 60 + m).coerceIn(editStartMinute + 15, 24 * 60)
                                },
                                initMin / 60,
                                initMin % 60,
                                true,
                            ).show()
                        }
                    }
                }

                EditField(
                    value = editLocation,
                    placeholder = "地点（点此填写）",
                    uiScale = uiScale,
                    fontSize = 9f,
                    label = "地点",
                    onValueChange = { editLocation = it },
                )

                EditField(
                    value = editContent,
                    placeholder = "内容（点此填写）",
                    uiScale = uiScale,
                    fontSize = 9f,
                    label = "内容",
                    singleLine = false,
                    onValueChange = { editContent = it },
                )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { footerPx = it.height },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(s(8.dp)))
                val dangerColor = Color(0xFFD94848)
                val btnShape = RoundedCornerShape(s(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s(8.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(btnShape)
                            .background(dangerColor)
                            .clickable(onClick = onDelete)
                            .padding(vertical = s(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "删除",
                            color = Color.White,
                            fontSize = t(10f),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(btnShape)
                            .background(colors.brand.colorBrand)
                            .clickable {
                                val updated = if (editIsExact) {
                                    val (sp, ep) = ScheduleTimeHelper.coveringPeriodRange(editStartMinute, editEndMinute)
                                    entry.copy(
                                        title = editTitle.ifBlank { entry.title },
                                        location = editLocation,
                                        content = editContent,
                                        startPeriod = sp,
                                        endPeriod = ep,
                                        startMinute = editStartMinute,
                                        endMinute = editEndMinute,
                                    )
                                } else {
                                    val ep = (editStartPeriod + editSpanPeriods - 1).coerceAtMost(PERIOD_COUNT)
                                    entry.copy(
                                        title = editTitle.ifBlank { entry.title },
                                        location = editLocation,
                                        content = editContent,
                                        startPeriod = editStartPeriod,
                                        endPeriod = ep,
                                        startMinute = null,
                                        endMinute = null,
                                    )
                                }
                                onUpdate(updated)
                                onClose()
                            }
                            .padding(vertical = s(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "保存",
                            color = colors.brand.colorOnBrand,
                            fontSize = t(10f),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.height(s(6.dp)))
            }
        }
    }
}

/** 行内可编辑字段：点哪都能直接输入，没有「编辑」按钮。 */
@Composable
private fun EditField(
    value: String,
    placeholder: String,
    uiScale: Float,
    fontSize: Float,
    onValueChange: (String) -> Unit,
    label: String? = null,
    bold: Boolean = false,
    singleLine: Boolean = true,
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    Column(modifier = Modifier.fillMaxWidth()) {
        if (label != null) {
            Text(
                text = label,
                color = colors.surface.colorTextSecondary.copy(alpha = 0.8f),
                fontSize = (7.5f * uiScale).sp,
                lineHeight = (9f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(s(2.dp)))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(s(7.dp)))
                .background(colors.surface.colorBackground.copy(alpha = 0.7f))
                .padding(horizontal = s(7.dp), vertical = s(4.dp)),
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = colors.surface.colorTextSecondary.copy(alpha = 0.5f),
                    fontSize = (fontSize * uiScale).sp,
                    lineHeight = ((fontSize + 2.5f) * uiScale).sp,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(
                    color = colors.surface.colorText,
                    fontSize = (fontSize * uiScale).sp,
                    fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium,
                ),
                singleLine = singleLine,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ReadOnlyRow(label: String, value: String, uiScale: Float) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = s(1.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s(6.dp)),
    ) {
        Text(
            text = label,
            color = colors.surface.colorTextSecondary.copy(alpha = 0.8f),
            fontSize = (7.5f * uiScale).sp,
            lineHeight = (9f * uiScale).sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            color = colors.brand.colorBrand,
            fontSize = (8.5f * uiScale).sp,
            lineHeight = (11f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ExamDetailBody(
    entry: ScheduleEntry,
    uiScale: Float,
    onRemove: () -> Unit,
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    fun t(size: Float) = (size * uiScale).sp

    val courseTitle = entry.title.removePrefix("考试 · ").trim().ifBlank { entry.title }
    val contentLines = entry.content.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val rawTimeLine = contentLines.firstOrNull { it.startsWith("时间：") }
        ?.removePrefix("时间：")?.trim().orEmpty()
    val methodLine = contentLines.firstOrNull { it.startsWith("考核方式：") }
        ?.removePrefix("考核方式：")?.trim().orEmpty()

    val locationParts = entry.location.split(" · ").map { it.trim() }.filter { it.isNotEmpty() }
    val seatPart = locationParts.firstOrNull { it.startsWith("座号") }
        ?.removePrefix("座号")?.trim().orEmpty()
    val roomPart = locationParts.filterNot { it.startsWith("座号") }.joinToString(" · ")

    val weekText = if (entry.weeksList.isNotEmpty()) "第${entry.weeksList.joinToString(",")}周 " else ""
    val dayText = WEEKDAY_LABELS.getOrNull(entry.day).orEmpty()
    val periodText = if (entry.endPeriod > entry.startPeriod) {
        "第${entry.startPeriod}-${entry.endPeriod}节"
    } else {
        "第${entry.startPeriod}节"
    }
    val slotText = "$weekText$dayText $periodText".trim()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(s(6.dp)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(s(6.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(s(6.dp)))
                        .background(colors.brand.colorBrand.copy(alpha = 0.14f))
                        .padding(horizontal = s(6.dp), vertical = s(2.dp)),
                ) {
                    Text(
                        text = "考试",
                        color = colors.brand.colorBrand,
                        fontSize = t(9f),
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = courseTitle,
                    color = colors.surface.colorText,
                    fontSize = t(13.5f),
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(s(8.dp)))
                    .background(Color(0xFFDC2626).copy(alpha = 0.1f))
                    .clickable(onClick = onRemove)
                    .padding(horizontal = s(8.dp), vertical = s(3.dp)),
            ) {
                Text(
                    text = "移除",
                    color = Color(0xFFDC2626),
                    fontSize = t(9.5f),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(s(10.dp)))
                .background(colors.surface.colorText.copy(alpha = 0.04f))
                .padding(horizontal = s(10.dp), vertical = s(8.dp)),
            verticalArrangement = Arrangement.spacedBy(s(4.dp)),
        ) {
            ReadOnlyRow("排课", slotText, uiScale)
            if (rawTimeLine.isNotEmpty()) {
                ReadOnlyRow("时间", rawTimeLine, uiScale)
            }
            if (roomPart.isNotEmpty()) {
                ReadOnlyRow("考场", roomPart, uiScale)
            }
            if (seatPart.isNotEmpty()) {
                ReadOnlyRow("座号", seatPart, uiScale)
            }
            if (methodLine.isNotEmpty()) {
                ReadOnlyRow("方式", methodLine, uiScale)
            }
        }
    }
}

@Composable
private fun DetailSegmentTab(
    label: String,
    active: Boolean,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val shape = RoundedCornerShape((8.5f * uiScale).dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (active) Color.White else Color.Transparent)
            .then(
                if (active) Modifier.border(1.dp, colors.surface.colorOutline.copy(alpha = 0.45f), shape)
                else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(vertical = (7f * uiScale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) colors.brand.colorBrand else colors.surface.colorTextSecondary,
            fontSize = (9f * uiScale).sp,
            lineHeight = (12f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DetailTimePill(
    label: String,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val shape = RoundedCornerShape((8f * uiScale).dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.White)
            .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = (7.5f * uiScale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = colors.surface.colorText,
            fontSize = (10f * uiScale).sp,
            lineHeight = (13f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun DetailPeriodChip(
    label: String,
    active: Boolean,
    uiScale: Float,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 10.dp,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val shape = RoundedCornerShape((8.dp.value * uiScale).dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (active) colors.brand.colorBrandMuted else Color.White)
            .border(
                1.dp,
                if (active) colors.brand.colorBrand.copy(alpha = 0.7f)
                else colors.surface.colorOutline.copy(alpha = 0.55f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(
                horizontal = (horizontalPadding.value * uiScale).dp,
                vertical = (5.dp.value * uiScale).dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) colors.brand.colorBrand else colors.surface.colorText,
            fontSize = (8.5f * uiScale).sp,
            lineHeight = (11f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}
