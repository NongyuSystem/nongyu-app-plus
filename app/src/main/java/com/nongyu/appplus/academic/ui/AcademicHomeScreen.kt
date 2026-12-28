package com.nongyu.appplus.academic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.academic.logic.AcademicCatalog
import com.nongyu.appplus.academic.logic.AcademicCourseGrouper
import com.nongyu.appplus.academic.model.AcademicCourseGroup
import com.nongyu.appplus.academic.model.AcademicRawCourse
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.CacheDataType
import com.nongyu.appplus.profile.data.MeLocalCacheStore
import com.nongyu.appplus.profile.logic.MeSummaryParser
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.timetable.data.LocalCourseReader
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 学务工作台根页面（SSOT：`academic`，深链 `nongyu://page/academic`）。
 *
 * 与「第二课堂」主页视觉对齐：
 * - 顶部状态条与刷新按钮
 * - 我的学务档案卡（真实本地课表课程数 / 已出成绩数 / 学习平台待办数，绝无 mock）
 * - 两列「常用服务」网格（1.选课/抢课 2.课程列表 3.分数 4.评教 5.课程学习平台）
 * - 底部「本学期课程速览」
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AcademicHomeScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var refreshTick by remember { mutableIntStateOf(0) }
    var groupedCourses by remember { mutableStateOf<List<AcademicCourseGroup>>(emptyList()) }
    var scoreCount by remember { mutableStateOf<Int?>(null) }
    var pendingTaskCount by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        val localCourses = withContext(Dispatchers.IO) {
            loadAcademicCourses(context)
        }
        groupedCourses = localCourses

        val cachedScores = withContext(Dispatchers.IO) {
            MeLocalCacheStore(context).read(CacheDataType.SCORE.wireValue)
                ?.let { MeSummaryParser.parseScores(it, fetchedAt = null) }
        }
        scoreCount = cachedScores?.total

        val tasksPending = withContext(Dispatchers.IO) {
            runCatching {
                val res = NetHolder.tasks(context).board(includeDismissed = false)
                if (res.isSuccessful) {
                    // 「平台任务」指标展示待处理（未提交）数量；已提交/已锁定不计入。
                    res.body()?.summary?.unsubmitted
                } else {
                    null
                }
            }.getOrNull()
        }
        pendingTaskCount = tasksPending
        loading = false
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "学务工作台",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部提示条 + 刷新
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (loading) "正在同步学务信息…" else "教务课程 · 成绩 · 学习平台一站入口",
                    color = accent,
                    fontSize = (11.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = if (isNight) 0.18f else 0.10f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
                Text(
                    text = "刷新",
                    color = titleColor,
                    fontSize = (11.5f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(999.dp))
                        .clickable { refreshTick++ }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }

            // 1. 我的学务档案卡
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            if (isNight) {
                                listOf(Color(0xFF1D2C24), Color(0xFF151E19))
                            } else {
                                listOf(Color(0xFFE5F3EB), Color(0xFFF4F9F6))
                            },
                        ),
                    )
                    .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "我的学务档案",
                        color = titleColor,
                        fontSize = (15f * uiScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "查看课程 ›",
                        color = accent,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onOpenPage(AppPageId.ACADEMIC_COURSES) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AcademicMetricTile(
                        value = if (groupedCourses.isEmpty()) "--" else groupedCourses.size.toString(),
                        label = "本学期课程",
                        bg = cardBg,
                        border = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenPage(AppPageId.ACADEMIC_COURSES) },
                    )
                    AcademicMetricTile(
                        value = scoreCount?.toString() ?: "--",
                        label = "已出成绩",
                        bg = cardBg,
                        border = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenPage(AppPageId.PROFILE_SCORE) },
                    )
                    AcademicMetricTile(
                        value = pendingTaskCount?.toString() ?: "--",
                        label = "平台任务",
                        bg = cardBg,
                        border = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenPage(AppPageId.LEARNING_PLATFORM) },
                    )
                }
            }

            // 2. 常用服务（两列宽卡片，复用二课主页风格）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "常用服务",
                    color = titleColor,
                    fontSize = (14.5f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "校内网站 ›",
                    color = accent,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onOpenPage("profile:school_site") },
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 2,
            ) {
                AcademicCatalog.entries.forEach { spec ->
                    val tintColor = when (spec.id) {
                        "course_selection" -> Color(0xFF8B5CF6)
                        "courses" -> accent
                        "score" -> Color(0xFF0EA5E9)
                        "evaluation" -> Color(0xFFF59E0B)
                        "return_checkin" -> Color(0xFF10B981)
                        "file_query" -> Color(0xFF6366F1)
                        "leave" -> Color(0xFFEC4899)
                        "day_boarder" -> Color(0xFF06B6D4)
                        else -> Color(0xFF14B8A6)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(0.483f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .clickable { onOpenPage(spec.targetPage) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tintColor.copy(alpha = if (isNight) 0.22f else 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = spec.badge,
                                color = tintColor,
                                fontSize = (14f * uiScale).sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = spec.title,
                                color = titleColor,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = spec.subtitle,
                                color = subColor,
                                fontSize = (10.5f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // 3. 本学期课程速览
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "本学期课程速览",
                    color = titleColor,
                    fontSize = (14.5f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "全部课程 ›",
                    color = accent,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onOpenPage(AppPageId.ACADEMIC_COURSES) },
                )
            }

            if (groupedCourses.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "暂无本地课程数据",
                        color = titleColor,
                        fontSize = (13.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "请先前往「课表」页面同步本学期课表后查看。",
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                    )
                }
            } else {
                groupedCourses.take(4).forEach { course ->
                    AcademicCourseCard(
                        course = course,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        accent = accent,
                        uiScale = uiScale,
                        onClick = { onOpenPage(AppPageId.ACADEMIC_COURSES) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AcademicMetricTile(
    value: String,
    label: String,
    bg: Color,
    border: Color,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = value,
            color = titleColor,
            fontSize = (18f * uiScale).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
        Text(
            text = label,
            color = subColor,
            fontSize = (11f * uiScale).sp,
            maxLines = 1,
        )
    }
}

internal fun loadAcademicCourses(context: android.content.Context): List<AcademicCourseGroup> {
    val entries = LocalCourseReader.read(context)
    val raw = entries.map { e ->
        val dayLabel = WEEKDAY_LABELS.getOrNull(e.day).orEmpty()
        val weekText = "${e.weeks.start}-${e.weeks.end}周"
        AcademicRawCourse(
            name = e.name,
            teacher = e.teacher,
            room = e.room,
            dayLabel = dayLabel,
            startPeriod = e.startPeriod,
            endPeriod = e.endPeriod,
            weekRangeText = weekText,
        )
    }
    return AcademicCourseGrouper.group(raw)
}
