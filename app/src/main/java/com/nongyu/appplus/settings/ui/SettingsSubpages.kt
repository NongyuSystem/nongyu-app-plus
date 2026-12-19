package com.nongyu.appplus.settings.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.login.session.DeviceIdStore
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.BindEmailRequest
import com.nongyu.appplus.net.model.ChangePasswordRequest
import com.nongyu.appplus.net.model.CreatePostRequest
import com.nongyu.appplus.net.model.DeviceSessionDto
import com.nongyu.appplus.net.model.PostDto
import com.nongyu.appplus.net.model.SendBindEmailCodeRequest
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.settings.logic.SettingsLinkage
import com.nongyu.appplus.settings.model.BrowserUaMode
import com.nongyu.appplus.shell.state.CurrentPageHolder
import com.nongyu.appplus.shell.state.CurrentSchedulesHolder
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.timetable.data.CourseCache
import com.nongyu.appplus.timetable.logic.TimetableScheduleApiHolder
import com.nongyu.appplus.timetable.model.ScheduleEntry
import com.nongyu.appplus.timetable.ui.TimetableWidgetHost
import com.nongyu.appplus.timetable.ui.TimetableWidgetKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive

/**
 * 设置页内部弹出的三级子页面 / WebView 弹窗类型。
 */
sealed interface SettingsSubpage {
    data object TimetableSchedules : SettingsSubpage
    data object TimetableImportExams : SettingsSubpage
    data object TimetableCourses : SettingsSubpage
    data object TimetableBackground : SettingsSubpage
    data object TimetableColorScheme : SettingsSubpage
    data object TimetableReminder : SettingsSubpage
    data object TimetableTutorial : SettingsSubpage
    data object AddDesktopWidget : SettingsSubpage
    data object AllowlistPolicy : SettingsSubpage
    data object OriginalWebTimetable : SettingsSubpage
    data object PermissionChecker : SettingsSubpage
    data object AppStartupPage : SettingsSubpage
    data object AppResetSettings : SettingsSubpage
    data object UserLoginDevices : SettingsSubpage
    data object UserBindEmail : SettingsSubpage
    data object UserChangePassword : SettingsSubpage
    data object UserPostManage : SettingsSubpage
    data object BecomeDeveloper : SettingsSubpage
    data class WebPage(val title: String, val url: String) : SettingsSubpage
    data class Feedback(val category: String) : SettingsSubpage
}

/**
 * 设置子页的**内容体**（供设置页右侧内容区直接内嵌）。
 *
 * 与「关于农屿」的分区切换一致：点条目时右侧内容区整体替换为这里的内容，
 * 点顶部返回箭头回到分区列表，**不弹独立子窗体**。
 *
 * 需要独立弹窗的两种场景（Feedback / 原版网页课表）见 [SettingsSubpageOverlay]。
 */
@Composable
fun SettingsSubpageBody(
    subpage: SettingsSubpage,
    settingsState: SettingsPanelState,
    uiScale: Float,
    isNight: Boolean,
    onDismiss: () -> Unit,
) {
        var inlineWebPage by remember { mutableStateOf<SettingsSubpage.WebPage?>(null) }
        if (inlineWebPage != null) {
            SettingsSubpageOverlay(
                subpage = inlineWebPage,
                uiScale = uiScale,
                onDismiss = { inlineWebPage = null },
                settingsState = settingsState,
            )
        }
        val colors = NongyuTheme.colors
        val bgColor = if (isNight) Color(0xFF141815) else Color.White
        val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
        val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
        val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
        val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
        val accent = colors.brand.colorBrand
        val context = LocalContext.current

        val pageTitle = when (subpage) {
            SettingsSubpage.TimetableSchedules -> "全部自定义日程"
            SettingsSubpage.TimetableImportExams -> "考试安排加入课程表"
            SettingsSubpage.TimetableCourses -> "本学期全部课程"
            SettingsSubpage.TimetableBackground -> "课程表背景图片"
            SettingsSubpage.TimetableColorScheme -> "卡片色系"
            SettingsSubpage.TimetableReminder -> "课程提醒设置"
            SettingsSubpage.TimetableTutorial -> "课程表完整教程"
            SettingsSubpage.AddDesktopWidget -> "添加桌面小组件"
            SettingsSubpage.AllowlistPolicy -> "校园站点访问策略"
            SettingsSubpage.PermissionChecker -> "软件权限检测"
            SettingsSubpage.AppStartupPage -> "启动时的页面"
            SettingsSubpage.AppResetSettings -> "恢复默认设置"
            SettingsSubpage.UserLoginDevices -> "登录设备"
            SettingsSubpage.UserBindEmail -> "绑定邮箱"
            SettingsSubpage.UserChangePassword -> "修改密码"
            SettingsSubpage.UserPostManage -> "帖子管理"
            SettingsSubpage.BecomeDeveloper -> "成为开发者"
            is SettingsSubpage.WebPage -> subpage.title
            is SettingsSubpage.Feedback -> "${subpage.category}问题反馈"
            SettingsSubpage.OriginalWebTimetable -> ""
        }

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        // 顶部返回条：与「关于农屿」的返回箭头一致，点它回到分区列表
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val w = size.width
                        val h = size.height
                        val p = Path().apply {
                            moveTo(w * 0.65f, h * 0.18f)
                            lineTo(w * 0.25f, h * 0.50f)
                            lineTo(w * 0.65f, h * 0.82f)
                        }
                        drawPath(
                            path = p,
                            color = titleColor,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }
                Text(
                    text = pageTitle,
                    color = titleColor,
                    fontSize = (20f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (subpage) {
                    SettingsSubpage.TimetableSchedules -> {
                        val schedules: List<ScheduleEntry> = CurrentSchedulesHolder.schedules
                        var selectionMode by remember { mutableStateOf(false) }
                        var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
                        val dangerColor = Color(0xFFDC2626)

                        LaunchedEffect(schedules.size) {
                            val validIds = schedules.map { it.id }.toSet()
                            selectedIds = selectedIds.intersect(validIds)
                            if (schedules.isEmpty()) selectionMode = false
                        }

                        if (schedules.isEmpty()) {
                            SubpageInfoCard(
                                title = "暂无自定义日程",
                                body = "当前没有用户自建日程。点击课表右上角「+」或在时间标尺选节次即可添加。",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else {
                            // 顶部操作栏：总数 / 多选 / 全选 / 批量删除
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (selectionMode) {
                                        "已选 ${selectedIds.size} / ${schedules.size} 项"
                                    } else {
                                        "共 ${schedules.size} 条日程"
                                    },
                                    color = titleColor,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!selectionMode) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.12f))
                                            .clickable {
                                                selectionMode = true
                                                selectedIds = emptySet()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "多选删除",
                                            color = accent,
                                            fontSize = (12f * uiScale).sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                } else {
                                    val allSelected = selectedIds.size == schedules.size
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.12f))
                                            .clickable {
                                                selectedIds = if (allSelected) {
                                                    emptySet()
                                                } else {
                                                    schedules.map { it.id }.toSet()
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = if (allSelected) "取消全选" else "全选",
                                            color = accent,
                                            fontSize = (12f * uiScale).sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }

                                    val canDelete = selectedIds.isNotEmpty()
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (canDelete) dangerColor else dangerColor.copy(alpha = 0.25f),
                                            )
                                            .clickable(enabled = canDelete) {
                                                val removedCount = TimetableScheduleApiHolder.api
                                                    ?.removeByIds(selectedIds) ?: 0
                                                selectedIds = emptySet()
                                                selectionMode = false
                                                showTextToast(
                                                    context,
                                                    "已删除 $removedCount 条日程",
                                                    uiScale = uiScale,
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "删除(${selectedIds.size})",
                                            color = Color.White,
                                            fontSize = (12f * uiScale).sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }

                                    Text(
                                        text = "取消",
                                        color = subColor,
                                        fontSize = (12f * uiScale).sp,
                                        modifier = Modifier
                                            .clickable {
                                                selectionMode = false
                                                selectedIds = emptySet()
                                            }
                                            .padding(horizontal = 4.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            schedules.forEach { item ->
                                val weeksText = if (item.weeksList.isNotEmpty()) {
                                    "第 ${item.weeksList.joinToString(",")} 周"
                                } else {
                                    "每周"
                                }
                                val isSelected = item.id in selectedIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(cardBg)
                                        .border(
                                            width = if (selectionMode && isSelected) 1.5.dp else 1.dp,
                                            color = if (selectionMode && isSelected) accent else cardBorder,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable {
                                            if (selectionMode) {
                                                selectedIds = if (isSelected) {
                                                    selectedIds - item.id
                                                } else {
                                                    selectedIds + item.id
                                                }
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (selectionMode) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) accent else Color.Transparent)
                                                .border(
                                                    1.5.dp,
                                                    if (isSelected) accent else subColor.copy(alpha = 0.5f),
                                                    CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isSelected) {
                                                Text(
                                                    text = "✓",
                                                    color = Color.White,
                                                    fontSize = (12f * uiScale).sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = item.title,
                                            color = titleColor,
                                            fontSize = (14.5f * uiScale).sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "$weeksText · 周${item.day + 1} · 第 ${item.startPeriod}-${item.endPeriod} 节" +
                                                if (item.location.isNotBlank()) " · ${item.location}" else "",
                                            color = subColor,
                                            fontSize = (12f * uiScale).sp,
                                        )
                                    }

                                    if (!selectionMode) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(dangerColor.copy(alpha = 0.10f))
                                                .clickable {
                                                    TimetableScheduleApiHolder.api?.removeById(item.id)
                                                    showTextToast(
                                                        context,
                                                        "已删除「${item.title}」",
                                                        uiScale = uiScale,
                                                    )
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                        ) {
                                            Text(
                                                text = "删除",
                                                color = dangerColor,
                                                fontSize = (11.5f * uiScale).sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    SettingsSubpage.TimetableImportExams -> {
                        val scope = rememberCoroutineScope()
                        var isLoading by remember { mutableStateOf(false) }
                        var errorMessage by remember { mutableStateOf<String?>(null) }
                        var mappedExams by remember {
                            mutableStateOf<List<com.nongyu.appplus.timetable.model.MappedExamSchedule>>(emptyList())
                        }
                        val termStart = remember(settingsState.snapshot.termStartEpochDay) {
                            val epochDay = settingsState.snapshot.termStartEpochDay
                            if (epochDay > 0L) {
                                java.time.LocalDate.ofEpochDay(epochDay)
                            } else {
                                java.time.LocalDate.now()
                            }
                        }

                        fun loadExams(forceRefresh: Boolean) {
                            if (isLoading) return
                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    com.nongyu.appplus.timetable.data.ExamRepository(context)
                                        .load(forceRefresh = forceRefresh)
                                }
                                isLoading = false
                                res.onSuccess { items ->
                                    val nowIso = java.time.Instant.now().toString()
                                    mappedExams = items.mapNotNull { item ->
                                        com.nongyu.appplus.timetable.logic.ExamScheduleMapper.map(
                                            exam = item,
                                            termStart = termStart,
                                            nowIso = nowIso,
                                        )
                                    }
                                    if (items.isNotEmpty() && mappedExams.isEmpty()) {
                                        errorMessage = "获取到 ${items.size} 条考试记录，但未能识别日期或星期格式"
                                    }
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "获取考试安排失败"
                                }
                            }
                        }

                        LaunchedEffect(Unit) {
                            loadExams(forceRefresh = false)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isLoading) { loadExams(forceRefresh = true) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (isLoading) "拉取中..." else "刷新考试安排",
                                    color = titleColor,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (mappedExams.isNotEmpty()) accent else cardBg)
                                    .border(
                                        1.dp,
                                        if (mappedExams.isNotEmpty()) accent else cardBorder,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable(enabled = mappedExams.isNotEmpty() && !isLoading) {
                                        val count = TimetableScheduleApiHolder.api?.upsertAll(
                                            mappedExams.map { it.entry },
                                        ) ?: 0
                                        com.nongyu.appplus.design.showTextToast(
                                            context,
                                            if (count > 0) "已将 $count 门考试加入课程表" else "所有考试已在课程表中",
                                            uiScale = uiScale,
                                        )
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "一键全部加入",
                                    color = if (mappedExams.isNotEmpty()) Color.White else subColor,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (errorMessage != null) {
                            SubpageInfoCard(
                                title = "加载提示",
                                body = errorMessage.orEmpty(),
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else if (!isLoading && mappedExams.isEmpty()) {
                            SubpageInfoCard(
                                title = "暂无考试安排",
                                body = "教务当前未返回考试安排记录，可点击上方「刷新考试安排」重试。",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else {
                            val existingIds = CurrentSchedulesHolder.schedules.map { it.id }.toSet()
                            mappedExams.forEach { mapped ->
                                val alreadyAdded = mapped.entry.id in existingIds
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(cardBg)
                                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = mapped.exam.courseName,
                                            color = titleColor,
                                            fontSize = (14f * uiScale).sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (alreadyAdded) cardBg else accent.copy(alpha = 0.14f),
                                                )
                                                .border(
                                                    1.dp,
                                                    if (alreadyAdded) cardBorder else accent.copy(alpha = 0.3f),
                                                    RoundedCornerShape(10.dp),
                                                )
                                                .clickable(enabled = !alreadyAdded) {
                                                    TimetableScheduleApiHolder.api?.upsertAll(listOf(mapped.entry))
                                                    com.nongyu.appplus.design.showTextToast(
                                                        context,
                                                        "已加入：${mapped.exam.courseName}",
                                                        uiScale = uiScale,
                                                    )
                                                }
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text(
                                                text = if (alreadyAdded) "已加入" else "加入课表",
                                                color = if (alreadyAdded) subColor else accent,
                                                fontSize = (11.5f * uiScale).sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "排课位置：${mapped.summaryLabel}" +
                                            if (!mapped.hasExactPeriod) "（未含具体时段，默认第1-2节）" else "",
                                        color = accent,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = mapped.entry.location.ifBlank { "地点待定" },
                                        color = subColor,
                                        fontSize = (12f * uiScale).sp,
                                    )
                                    Text(
                                        text = mapped.exam.examTime,
                                        color = subColor,
                                        fontSize = (11.5f * uiScale).sp,
                                    )
                                }
                            }
                        }
                    }

                    SettingsSubpage.TimetableCourses -> {
                        val courses = remember(context) { CourseCache(context).load() }
                        if (courses.isEmpty()) {
                            SubpageInfoCard(
                                title = "暂无已同步课程",
                                body = "本地课程缓存为空，请先在「课表」页完成教务同步后再查看。",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else {
                            courses.forEach { course ->
                                val detailParts = listOfNotNull(
                                    course.teacher?.takeIf { it.isNotBlank() },
                                    course.classroom?.replace("\n", " / ")?.takeIf { it.isNotBlank() },
                                    course.weeks?.takeIf { it.isNotBlank() }?.let { "第${it}周" },
                                    course.scheduleTime?.replace("\n", " / ")?.takeIf { it.isNotBlank() },
                                )
                                SubpageInfoCard(
                                    title = course.courseName?.takeIf { it.isNotBlank() } ?: "未命名课程",
                                    body = if (detailParts.isNotEmpty()) detailParts.joinToString(" · ") else "暂无上课时间与地点信息",
                                    titleColor = titleColor,
                                    subColor = subColor,
                                )
                            }
                        }
                    }

                    SettingsSubpage.TimetableReminder -> {
                        TimetableReminderSubpageContent(
                            settingsState = settingsState,
                            uiScale = uiScale,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                        )
                    }

                    SettingsSubpage.AppResetSettings -> {
                        AppResetSettingsSubpageContent(
                            settingsState = settingsState,
                            uiScale = uiScale,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                        )
                    }

                    SettingsSubpage.AppStartupPage -> {
                        val startupOptions = remember {
                            listOf(
                                "全部" to "启动后默认进入综合首页（全部服务与概览）",
                                "课表" to "启动后默认直接进入课程表",
                                "探索" to "启动后默认进入校园社区与探索页",
                                "个人" to "启动后默认进入个人主页与常用工具",
                            )
                        }
                        val currentTab = settingsState.snapshot.startupTab
                        Text(
                            text = "选择打开农屿后默认展示的主页面：",
                            color = subColor,
                            fontSize = (12.5f * uiScale).sp,
                        )
                        startupOptions.forEachIndexed { idx, (label, desc) ->
                            val selected = idx == currentTab
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) accent.copy(alpha = 0.12f) else subColor.copy(alpha = 0.08f))
                                    .border(
                                        width = if (selected) 1.2.dp else 0.dp,
                                        color = if (selected) accent else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        settingsState.updateSnapshot {
                                            SettingsLinkage.setStartupTab(this, idx)
                                        }
                                        showTextToast(context, "已设置启动页为「$label」", uiScale = uiScale)
                                    }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) accent else titleColor,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = desc,
                                        color = subColor,
                                        fontSize = 12.sp,
                                    )
                                }
                                if (selected) {
                                    Text(
                                        text = "当前",
                                        color = accent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    SettingsSubpage.TimetableColorScheme -> {
                        TimetableColorSchemeSubpage(
                            settingsState = settingsState,
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.TimetableBackground -> {
                        val bgStore = remember(context) {
                            com.nongyu.appplus.timetable.data.TimetableBackgroundStore(context)
                        }
                        var bgConfig by remember {
                            mutableStateOf(com.nongyu.appplus.timetable.data.TimetableBackgroundHolder.config.value)
                        }
                        val picker = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.OpenDocument(),
                        ) { uri ->
                            if (uri != null) {
                                val ok = bgStore.saveImageFromUri(uri)
                                if (ok) {
                                    val next = bgStore.load()
                                    bgConfig = next
                                    com.nongyu.appplus.timetable.data.TimetableBackgroundHolder.set(next)
                                    showTextToast(context, "已设置课表背景", uiScale = uiScale)
                                } else {
                                    showTextToast(context, "图片保存失败，请换一张图片", uiScale = uiScale)
                                }
                            }
                        }
                        val preview = remember(bgConfig.imagePath) {
                            bgConfig.imagePath?.let { path ->
                                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
                            }
                        }
                        SubpageInfoCard(
                            title = "当前背景",
                            body = if (bgConfig.imagePath != null) {
                                "已设置自定义课表背景；下方可调整遮罩透明度，让文字保持可读。"
                            } else {
                                "当前使用主题默认背景；可从相册选择一张图片作为课表背景。"
                            },
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        if (preview != null) {
                            Image(
                                bitmap = preview,
                                contentDescription = "课表背景预览",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent)
                                    .clickable { picker.launch(arrayOf("image/*")) }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (bgConfig.imagePath != null) "更换图片" else "选择图片",
                                    color = Color.White,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (bgConfig.imagePath != null) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(titleColor.copy(alpha = 0.08f))
                                        .clickable {
                                            bgStore.clearImage()
                                            val next = bgStore.load()
                                            bgConfig = next
                                            com.nongyu.appplus.timetable.data.TimetableBackgroundHolder.set(next)
                                            showTextToast(context, "已移除课表背景", uiScale = uiScale)
                                        }
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "移除背景",
                                        color = titleColor,
                                        fontSize = (13f * uiScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        Text(
                            text = "遮罩透明度：${(bgConfig.scrimAlpha * 100).toInt()}%",
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                        )
                        Slider(
                            value = bgConfig.scrimAlpha,
                            onValueChange = { value ->
                                val next = bgConfig.copy(scrimAlpha = value)
                                bgConfig = next
                                bgStore.saveScrimAlpha(value)
                                com.nongyu.appplus.timetable.data.TimetableBackgroundHolder.set(next)
                            },
                            valueRange = 0f..0.8f,
                        )
                    }

                    SettingsSubpage.AddDesktopWidget -> {
                        TimetableWidgetKind.entries.forEach { kind ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(titleColor.copy(alpha = 0.05f))
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "${kind.title} · ${kind.sizeLabel}",
                                        color = titleColor,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = kind.description,
                                        color = subColor,
                                        fontSize = 12.sp,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f))
                                        .clickable {
                                            val ok = TimetableWidgetHost.requestPin(context, kind)
                                            if (!ok) {
                                                showTextToast(
                                                    context,
                                                    "当前桌面不支持直接固定，请长按桌面空白处添加「${kind.title}」",
                                                    uiScale = uiScale,
                                                )
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = "添加",
                                        color = accent,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    SettingsSubpage.AllowlistPolicy -> {
                        SubpageInfoCard(
                            title = "访问范围",
                            body = "内置的「学校网站」页只放行 https 域名：\n• *.sicau.edu.cn（sicau.edu.cn 及全部子域）\n• 「校内网站清单」中已授权的站点域名（由后端 /school/sites 下发）",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        SubpageInfoCard(
                            title = "拦截规则",
                            body = "http 明文地址、以上范围之外的域名与跳转一律拦截，不会在 App 内置网页中打开。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        SubpageInfoCard(
                            title = "例外",
                            body = "WebVPN 登录弹窗用于学校统一身份认证，不受本策略限制；农屿官网等设置内打开的独立网页也不属于「校园站点」范围。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.TimetableTutorial -> {
                        SubpageInfoCard(
                            title = "1. 周/日视图切换",
                            body = "点击课表右上角视图按钮或在本设置中切换「周视图 / 日视图」，设置会自动持久化。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        SubpageInfoCard(
                            title = "2. 时间标尺与快速添加",
                            body = "拖动左侧时间标尺可快速定位节次并直接新建自定义日程。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        SubpageInfoCard(
                            title = "3. 课程详情与考勤备注",
                            body = "点击任意课程方块，底部栏将原地展开为课程详情卡，支持修改地点、周次与考勤记录。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.PermissionChecker -> {
                        val perms = remember(context) { inspectRuntimePermissions(context) }
                        perms.forEach { p ->
                            SubpageInfoCard(
                                title = "${p.label}：${if (p.granted) "已授予" else "未授予"}",
                                body = p.description,
                                titleColor = if (p.granted) accent else titleColor,
                                subColor = subColor,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent)
                                .clickable {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "前往系统权限设置",
                                color = Color.White,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    SettingsSubpage.UserLoginDevices -> {
                        val scope = rememberCoroutineScope()
                        val localDeviceId = remember(context) { DeviceIdStore.getOrCreate(context) }
                        var loading by remember { mutableStateOf(true) }
                        var busyAction by remember { mutableStateOf(false) }
                        var errorMsg by remember { mutableStateOf<String?>(null) }
                        var devices by remember { mutableStateOf<List<DeviceSessionDto>>(emptyList()) }

                        fun reloadDevices() {
                            scope.launch {
                                loading = true
                                errorMsg = null
                                val resp = withContext(Dispatchers.IO) {
                                    runCatching { NetHolder.identity(context).listDevices() }.getOrNull()
                                }
                                loading = false
                                if (resp != null && resp.isSuccessful) {
                                    devices = resp.body()?.items.orEmpty()
                                } else {
                                    val code = resp?.code()
                                    errorMsg = if (code != null) "获取设备列表失败（HTTP $code）" else "网络异常，暂时仅展示本机信息"
                                }
                            }
                        }

                        LaunchedEffect(Unit) { reloadDevices() }

                        SubpageInfoCard(
                            title = "本机设备：${Build.MANUFACTURER} ${Build.MODEL}",
                            body = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})\n设备标识：$localDeviceId",
                            titleColor = titleColor,
                            subColor = subColor,
                        )

                        if (loading) {
                            SubpageInfoCard(
                                title = "正在加载在线设备...",
                                body = "正在从账号中心获取会话记录",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else if (errorMsg != null && devices.isEmpty()) {
                            SubpageInfoCard(
                                title = "设备列表不可用",
                                body = errorMsg ?: "",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else if (devices.isEmpty()) {
                            SubpageInfoCard(
                                title = "暂无其他在线设备",
                                body = "当前仅本机处于登录状态",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else {
                            devices.forEach { dev ->
                                val sid = dev.sessionId
                                // 后端 DeviceView 的 current 是服务端判定的当前会话；
                                // 另外用本机设备标识兜底（老会话可能 deviceId 为空串）。
                                val isCurrent = dev.current ||
                                    (dev.deviceId.isNotBlank() && dev.deviceId == localDeviceId)
                                // 后端只下发 deviceId，没有设备名/平台/IP。
                                val name = dev.deviceId.takeIf { it.isNotBlank() } ?: "未知设备"
                                // 时间字段是 Unix 秒，格式化成可读文本。
                                val metaParts = listOfNotNull(
                                    "登录于 ${dev.createdAt.formatUnixSeconds()}",
                                    "有效期至 ${dev.expiresAt.formatUnixSeconds()}",
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(subColor.copy(alpha = 0.08f))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = if (isCurrent) "$name（当前设备）" else name,
                                            color = if (isCurrent) accent else titleColor,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (metaParts.isNotEmpty()) {
                                            Text(
                                                text = metaParts.joinToString(" · "),
                                                color = subColor,
                                                fontSize = 11.5.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (!isCurrent && sid != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xFFC6362B).copy(alpha = 0.12f))
                                                .clickable(enabled = !busyAction) {
                                                    busyAction = true
                                                    scope.launch {
                                                        val resp = withContext(Dispatchers.IO) {
                                                            runCatching { NetHolder.identity(context).revokeDevice(sid) }.getOrNull()
                                                        }
                                                        busyAction = false
                                                        if (resp != null && resp.isSuccessful) {
                                                            devices = devices.filterNot { it.sessionId == sid }
                                                            showTextToast(context, "已将该设备踢下线", uiScale = uiScale)
                                                        } else {
                                                            val code = resp?.code()
                                                            showTextToast(
                                                                context,
                                                                if (code != null) "操作失败（HTTP $code）" else "网络异常，操作失败",
                                                                uiScale = uiScale,
                                                            )
                                                        }
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = "踢下线",
                                                color = Color(0xFFC6362B),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accent.copy(alpha = 0.12f))
                                    .clickable(enabled = !loading && !busyAction) { reloadDevices() }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "刷新列表",
                                    color = accent,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1.3f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFC6362B).copy(alpha = if (busyAction) 0.55f else 1f))
                                    .clickable(enabled = !busyAction) {
                                        busyAction = true
                                        scope.launch {
                                            val resp = withContext(Dispatchers.IO) {
                                                runCatching { NetHolder.identity(context).revokeOtherDevices() }.getOrNull()
                                            }
                                            busyAction = false
                                            if (resp != null && resp.isSuccessful) {
                                                val revoked = resp.body()?.revoked
                                                val msg = if (revoked != null) "已踢下线 $revoked 台其他设备" else "已踢下线其他所有设备"
                                                showTextToast(context, msg, uiScale = uiScale)
                                                reloadDevices()
                                            } else {
                                                val code = resp?.code()
                                                showTextToast(
                                                    context,
                                                    if (code != null) "操作失败（HTTP $code）" else "网络异常，操作失败",
                                                    uiScale = uiScale,
                                                )
                                            }
                                        }
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "踢下线其他所有设备",
                                    color = Color.White,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    SettingsSubpage.UserBindEmail -> {
                        val scope = rememberCoroutineScope()
                        var email by remember { mutableStateOf("") }
                        var code by remember { mutableStateOf("") }
                        var countdown by remember { mutableIntStateOf(0) }
                        var sendingCode by remember { mutableStateOf(false) }
                        var submitting by remember { mutableStateOf(false) }

                        LaunchedEffect(countdown) {
                            if (countdown > 0) {
                                delay(1000L)
                                countdown -= 1
                            }
                        }

                        Text(
                            text = "绑定常用邮箱后，可用于邮箱验证码登录与账号安全通知。",
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { if (!submitting) email = it },
                            label = { Text("邮箱地址") },
                            placeholder = { Text("example@sicau.edu.cn") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = code,
                                onValueChange = { if (!submitting) code = it },
                                label = { Text("验证码") },
                                placeholder = { Text("6位数字验证码") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (countdown > 0 || sendingCode) accent.copy(alpha = 0.4f) else accent.copy(alpha = 0.14f)
                                    )
                                    .clickable(enabled = countdown == 0 && !sendingCode && !submitting) {
                                        val trimmedEmail = email.trim()
                                        if (!trimmedEmail.contains("@")) {
                                            showTextToast(context, "请输入正确的邮箱地址", uiScale = uiScale)
                                            return@clickable
                                        }
                                        sendingCode = true
                                        scope.launch {
                                            val resp = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    NetHolder.identity(context)
                                                        .sendBindEmailCode(SendBindEmailCodeRequest(trimmedEmail))
                                                }.getOrNull()
                                            }
                                            sendingCode = false
                                            if (resp != null && resp.isSuccessful) {
                                                countdown = 60
                                                showTextToast(context, "验证码已发送，请查收邮箱", uiScale = uiScale)
                                            } else {
                                                val httpCode = resp?.code()
                                                showTextToast(
                                                    context,
                                                    if (httpCode != null) "发送失败（HTTP $httpCode）" else "网络异常，发送失败",
                                                    uiScale = uiScale,
                                                )
                                            }
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        sendingCode -> "发送中"
                                        countdown > 0 -> "${countdown}s"
                                        else -> "发送验证码"
                                    },
                                    color = if (countdown > 0 || sendingCode) Color.White else accent,
                                    fontSize = (12.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (submitting) accent.copy(alpha = 0.55f) else accent)
                                .clickable(enabled = !submitting) {
                                    val trimmedEmail = email.trim()
                                    val trimmedCode = code.trim()
                                    if (!trimmedEmail.contains("@")) {
                                        showTextToast(context, "请输入正确的邮箱地址", uiScale = uiScale)
                                        return@clickable
                                    }
                                    if (trimmedCode.isEmpty()) {
                                        showTextToast(context, "请输入邮箱验证码", uiScale = uiScale)
                                        return@clickable
                                    }
                                    submitting = true
                                    scope.launch {
                                        val resp = withContext(Dispatchers.IO) {
                                            runCatching {
                                                NetHolder.identity(context)
                                                    .bindEmail(BindEmailRequest(trimmedEmail, trimmedCode))
                                            }.getOrNull()
                                        }
                                        submitting = false
                                        if (resp != null && resp.isSuccessful) {
                                            showTextToast(context, "邮箱绑定成功", uiScale = uiScale)
                                            onDismiss()
                                        } else {
                                            val httpCode = resp?.code()
                                            showTextToast(
                                                context,
                                                if (httpCode != null) "绑定失败（HTTP $httpCode）" else "网络异常，绑定失败",
                                                uiScale = uiScale,
                                            )
                                        }
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (submitting) "提交中..." else "确认绑定",
                                color = Color.White,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    SettingsSubpage.UserChangePassword -> {
                        val scope = rememberCoroutineScope()
                        var oldPwd by remember { mutableStateOf("") }
                        var newPwd by remember { mutableStateOf("") }
                        var confirmPwd by remember { mutableStateOf("") }
                        var submitting by remember { mutableStateOf(false) }

                        Text(
                            text = "修改平台账号登录密码（统一身份认证密码请前往学校信息门户修改）。",
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                        )
                        OutlinedTextField(
                            value = oldPwd,
                            onValueChange = { if (!submitting) oldPwd = it },
                            label = { Text("当前密码（首次设置可留空）") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = newPwd,
                            onValueChange = { if (!submitting) newPwd = it },
                            label = { Text("新密码（至少 6 位）") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = confirmPwd,
                            onValueChange = { if (!submitting) confirmPwd = it },
                            label = { Text("确认新密码") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (submitting) accent.copy(alpha = 0.55f) else accent)
                                .clickable(enabled = !submitting) {
                                    if (newPwd.length < 6) {
                                        showTextToast(context, "新密码长度至少 6 位", uiScale = uiScale)
                                        return@clickable
                                    }
                                    if (newPwd != confirmPwd) {
                                        showTextToast(context, "两次输入的新密码不一致", uiScale = uiScale)
                                        return@clickable
                                    }
                                    submitting = true
                                    scope.launch {
                                        val oldTrimmed = oldPwd.trim().takeIf { it.isNotEmpty() }
                                        val resp = withContext(Dispatchers.IO) {
                                            runCatching {
                                                NetHolder.identity(context).changePassword(
                                                    ChangePasswordRequest(
                                                        oldPassword = oldTrimmed,
                                                        newPassword = newPwd,
                                                    )
                                                )
                                            }.getOrNull()
                                        }
                                        submitting = false
                                        if (resp != null && resp.isSuccessful) {
                                            showTextToast(context, "密码修改成功", uiScale = uiScale)
                                            onDismiss()
                                        } else {
                                            val httpCode = resp?.code()
                                            showTextToast(
                                                context,
                                                if (httpCode != null) "修改失败（HTTP $httpCode）" else "网络异常，修改失败",
                                                uiScale = uiScale,
                                            )
                                        }
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (submitting) "提交中..." else "确认修改",
                                color = Color.White,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    SettingsSubpage.UserPostManage -> {
                        val scope = rememberCoroutineScope()
                        var loading by remember { mutableStateOf(true) }
                        var deletingId by remember { mutableStateOf<Long?>(null) }
                        var errorMsg by remember { mutableStateOf<String?>(null) }
                        var posts by remember { mutableStateOf<List<PostDto>>(emptyList()) }

                        fun reloadPosts() {
                            scope.launch {
                                loading = true
                                errorMsg = null
                                val resp = withContext(Dispatchers.IO) {
                                    runCatching { NetHolder.posts(context).list(mine = true, limit = 30) }.getOrNull()
                                }
                                loading = false
                                if (resp != null && resp.isSuccessful) {
                                    posts = resp.body()?.items.orEmpty()
                                } else {
                                    val code = resp?.code()
                                    errorMsg = if (code != null) "加载失败（HTTP $code）" else "网络异常，无法加载我的帖子"
                                }
                            }
                        }

                        LaunchedEffect(Unit) { reloadPosts() }

                        if (loading) {
                            SubpageInfoCard(
                                title = "正在加载我的帖子...",
                                body = "正在查询个人已发布帖子与反馈",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else if (errorMsg != null) {
                            SubpageInfoCard(
                                title = "加载失败",
                                body = errorMsg ?: "",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else if (posts.isEmpty()) {
                            SubpageInfoCard(
                                title = "暂无已发布帖子",
                                body = "你还没有在社区或反馈区发布过帖子。",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else {
                            posts.forEach { post ->
                                val pid = post.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(subColor.copy(alpha = 0.08f))
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = post.title?.takeIf { it.isNotBlank() } ?: "未命名帖子",
                                            color = titleColor,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val preview = post.body?.takeIf { it.isNotBlank() }
                                            ?: post.board?.let { "板块：$it" }
                                            ?: ""
                                        if (preview.isNotEmpty()) {
                                            Text(
                                                text = preview,
                                                color = subColor,
                                                fontSize = 11.5.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (pid != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xFFC6362B).copy(alpha = 0.12f))
                                                .clickable(enabled = deletingId == null) {
                                                    deletingId = pid
                                                    scope.launch {
                                                        val resp = withContext(Dispatchers.IO) {
                                                            runCatching { NetHolder.posts(context).delete(pid) }.getOrNull()
                                                        }
                                                        deletingId = null
                                                        if (resp != null && resp.isSuccessful) {
                                                            posts = posts.filterNot { it.id == pid }
                                                            showTextToast(context, "帖子已删除", uiScale = uiScale)
                                                        } else {
                                                            val code = resp?.code()
                                                            showTextToast(
                                                                context,
                                                                if (code != null) "删除失败（HTTP $code）" else "网络异常，删除失败",
                                                                uiScale = uiScale,
                                                            )
                                                        }
                                                    }
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = if (deletingId == pid) "删除中" else "删除",
                                                color = Color(0xFFC6362B),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.12f))
                                .clickable(enabled = !loading && deletingId == null) { reloadPosts() }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "刷新帖子列表",
                                color = accent,
                                fontSize = (13f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    SettingsSubpage.BecomeDeveloper -> {
                        SubpageInfoCard(
                            title = "加入我们 · IoT 工作室",
                            body = "农屿 Nongyu 是 IoT 工作室旗下产品，面向川农师生开放技术共创（Android / Go 后端 / UI 设计 / 校园活动运营），欢迎访问 IoT 工作室官网了解详情与加入方式。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent)
                                .clickable {
                                    inlineWebPage = SettingsSubpage.WebPage(
                                        title = "IoT 工作室官网",
                                        url = "http://113.44.193.72/",
                                    )
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "打开 IoT 工作室官网",
                                color = Color.White,
                                fontSize = (13f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

            is SettingsSubpage.Feedback,
            is SettingsSubpage.WebPage,
            SettingsSubpage.OriginalWebTimetable -> Unit
        }
    }
}
}

/**
 * 需要独立弹窗的两种设置子页：Feedback（带附件的反馈表单）与原版网页课表（WebView）。
 * 其余子页已改为在设置页右侧内容区切换，见 [SettingsSubpageBody]。
 */
@Composable
fun SettingsSubpageOverlay(
    subpage: SettingsSubpage?,
    uiScale: Float,
    onDismiss: () -> Unit,
    settingsState: SettingsPanelState? = null,
) {
    when (subpage) {
        is SettingsSubpage.Feedback -> FeedbackDialog(
            initialCategory = subpage.category,
            uiScale = uiScale,
            onDismiss = onDismiss,
        )
        SettingsSubpage.OriginalWebTimetable -> Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val ctx = LocalContext.current
            val browserPrefs = remember(ctx) { SettingsStore(ctx).read() }
            val targetUrl = if (browserPrefs.alwaysUseWebVpnInBrowser && !browserPrefs.disableWebVpn) {
                com.nongyu.appplus.webvpn.model.WebVpnGateway.ORIGIN
            } else {
                "https://jiaowu.sicau.edu.cn/web/web/web/index"
            }
            BuiltInWebDialog(
                title = "教务原版课表网页",
                url = targetUrl,
                uiScale = uiScale,
                onDismiss = onDismiss,
            )
        }
        is SettingsSubpage.WebPage -> Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            BuiltInWebDialog(
                title = subpage.title,
                url = subpage.url,
                uiScale = uiScale,
                onDismiss = onDismiss,
            )
        }
        SettingsSubpage.TimetableColorScheme -> if (settingsState != null) {
            Dialog(onDismissRequest = onDismiss) {
                val colors = NongyuTheme.colors
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surface.colorBackground)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "卡片色系",
                            color = colors.surface.colorText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "完成",
                            color = colors.brand.colorBrand,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TimetableColorSchemeSubpage(
                            settingsState = settingsState,
                            titleColor = colors.surface.colorText,
                            subColor = colors.surface.colorTextSecondary,
                        )
                    }
                }
            }
        }
        else -> Unit
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BuiltInWebDialog(
    title: String,
    url: String,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val context = LocalContext.current
    val browserPrefs = remember(context) { SettingsStore(context).read() }
    val closeAndMaybeClear = {
        if (browserPrefs.clearBrowserOnClose) {
            com.nongyu.appplus.settings.data.BrowserWebViewConfig.clearWebData()
        }
        onDismiss()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = closeAndMaybeClear,
            )
            .padding(horizontal = 16.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.colorCard)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = colors.surface.colorText,
                    fontSize = (15f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.brand.colorBrand.copy(alpha = 0.12f))
                        .clickable(onClick = closeAndMaybeClear)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "关闭",
                        color = colors.brand.colorBrand,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        com.nongyu.appplus.settings.data.BrowserWebViewConfig.applyUserAgent(this, browserPrefs)
                        webViewClient = WebViewClient()
                        loadUrl(url)
                    }
                },
            )
        }
    }
}

/**
 * 把 Unix 秒格式化成 `yyyy-MM-dd HH:mm`。
 *
 * 后端 `DeviceView` 的 `createdAt` / `expiresAt` 都是 Unix 秒（int64），
 * 用它直接转本地时间显示。非正数视为「未知」。
 */
private fun Long.formatUnixSeconds(): String {
    if (this <= 0L) return "未知"
    return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
        .format(java.util.Date(this * 1000L))
}

@Composable
private fun SubpageInfoCard(
    title: String,
    body: String,
    titleColor: Color,
    subColor: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(titleColor.copy(alpha = 0.05f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = body,
            color = subColor,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )
    }
}

private data class RuntimePermItem(
    val label: String,
    val description: String,
    val granted: Boolean,
)

private fun inspectRuntimePermissions(context: Context): List<RuntimePermItem> {
    fun has(perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    val items = mutableListOf(
        RuntimePermItem(
            label = "定位权限",
            description = "用于判定校内/校外网络环境与切换校区天气",
            granted = has(Manifest.permission.ACCESS_FINE_LOCATION) ||
                has(Manifest.permission.ACCESS_COARSE_LOCATION),
        ),
        RuntimePermItem(
            label = "系统日历权限",
            description = "用于将课程与自定义日程同步至系统日历",
            granted = has(Manifest.permission.READ_CALENDAR) &&
                has(Manifest.permission.WRITE_CALENDAR),
        ),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        items += RuntimePermItem(
            label = "通知权限",
            description = "用于课前/日程开始前发送系统通知提醒",
            granted = has(Manifest.permission.POST_NOTIFICATIONS),
        )
    }
    return items
}
