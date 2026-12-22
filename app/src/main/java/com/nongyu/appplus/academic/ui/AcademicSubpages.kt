package com.nongyu.appplus.academic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.academic.logic.CourseReviewSyncPayload
import com.nongyu.appplus.academic.logic.EvaluationFormSpec
import com.nongyu.appplus.academic.logic.EvaluationHtmlParser
import com.nongyu.appplus.academic.logic.EvaluationItem
import com.nongyu.appplus.academic.logic.EvaluationSubmitOutcome
import com.nongyu.appplus.timetable.data.CourseReviewRepository
import com.nongyu.appplus.academic.logic.KaikeCourseItem
import com.nongyu.appplus.academic.logic.KaikeParser
import com.nongyu.appplus.academic.model.AcademicCourseGroup
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.core.RecipeFetcher
import com.nongyu.appplus.net.model.CacheDataType
import com.nongyu.appplus.net.model.CacheResult
import com.nongyu.appplus.net.model.IssuedCookie
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.ContextualBarSpec
import com.nongyu.appplus.shell.state.ProvideContextualBar
import com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
import com.nongyu.appplus.webvpn.model.WebVpnTrigger
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AcademicCourseListScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var courses by remember { mutableStateOf<List<AcademicCourseGroup>>(emptyList()) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        courses = withContext(Dispatchers.IO) {
            loadAcademicCourses(context)
        }
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "课程列表",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (courses.isEmpty()) {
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
                        text = "暂无课程数据",
                        color = titleColor,
                        fontSize = (14f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "请先前往「课表」页面拉取最新课表，拉取后这里会自动按课程聚合展示。",
                        color = subColor,
                        fontSize = (12.5f * uiScale).sp,
                    )
                }
            } else {
                Text(
                    text = "共 ${courses.size} 门课程（数据来自本机已同步课表）",
                    color = subColor,
                    fontSize = (12f * uiScale).sp,
                )
                courses.forEach { course ->
                    AcademicCourseCard(
                        course = course,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        accent = accent,
                        uiScale = uiScale,
                        onClick = {},
                    )
                }
            }
        }
    }
}

@Composable
fun AcademicCourseSelectionScreen(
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
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)

    var loading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var semester by remember { mutableStateOf("") }
    var courses by remember { mutableStateOf<List<KaikeCourseItem>>(emptyList()) }
    var statusText by remember { mutableStateOf("正在获取开课目录…") }
    var searchQuery by remember { mutableStateOf("") }
    var onlyRemaining by remember { mutableStateOf(false) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            val res = runCatching {
                NetHolder.cache(context).get(CacheDataType.KAIKE.wireValue)
            }.getOrNull()
            when {
                res == null -> KaikeLoadOutcome.Message("获取开课目录失败（网络异常）")
                !res.isSuccessful -> KaikeLoadOutcome.Message("开课目录接口返回 HTTP ${res.code()}")
                else -> when (val body = res.body()?.discriminate()) {
                    is CacheResult.Hit -> {
                        val parsed = KaikeParser.parse(body.envelope.payload)
                        if (parsed != null && parsed.courses.isNotEmpty()) {
                            KaikeLoadOutcome.Data(parsed.semester, parsed.courses)
                        } else {
                            KaikeLoadOutcome.Message("当前学期暂无缓存的开课记录")
                        }
                    }
                    is CacheResult.Miss -> KaikeLoadOutcome.Message("后端已就绪开课目录取数配方，但暂未缓存数据；可点击下方「打开校内网站」前往教务系统查看与选课。")
                    null -> KaikeLoadOutcome.Message("开课目录响应为空")
                }
            }
        }
        when (loaded) {
            is KaikeLoadOutcome.Data -> {
                semester = loaded.semester
                courses = loaded.courses
                statusText = if (loaded.semester.isNotBlank()) {
                    "${loaded.semester} · 共 ${loaded.courses.size} 门开课"
                } else {
                    "共 ${loaded.courses.size} 门开课"
                }
            }
            is KaikeLoadOutcome.Message -> {
                courses = emptyList()
                statusText = loaded.text
            }
        }
        loading = false
    }

    val filtered = remember(courses, searchQuery, onlyRemaining) {
        KaikeParser.filter(courses, searchQuery, onlyRemaining)
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "选课 / 开课目录",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 顶部提示卡片 + 校内网站直达
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (loading) "正在获取开课目录…" else statusText,
                        color = subColor,
                        fontSize = (11.5f * uiScale).sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "刷新",
                        color = titleColor,
                        fontSize = (11f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(cardSoftBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(999.dp))
                            .clickable { refreshTick++ }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = "选课/抢课提交接口暂未对齐，此处展示真实开课目录与余量；如需提交选课请前往校内网站教务系统。",
                    color = amberColor,
                    fontSize = (11f * uiScale).sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent)
                            .clickable { onOpenPage("profile:school_site") }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "打开校内网站选课",
                            color = Color.White,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                            .clickable { onOpenPage(AppPageId.ACADEMIC_COURSES) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "我的课程列表",
                            color = titleColor,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (courses.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "搜索课程名、教师、学院或课程号…",
                                color = subColor,
                                fontSize = (12f * uiScale).sp,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = titleColor, fontSize = (12.5f * uiScale).sp),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = if (onlyRemaining) "仅看有余量 ✓" else "仅看有余量",
                        color = if (onlyRemaining) Color.White else titleColor,
                        fontSize = (11.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (onlyRemaining) accent else cardSoftBg)
                            .border(1.dp, if (onlyRemaining) accent else cardBorder, RoundedCornerShape(10.dp))
                            .clickable { onlyRemaining = !onlyRemaining }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    )
                }

                Text(
                    text = "匹配 ${filtered.size} 门（最多展示前 80 条）",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                )

                filtered.take(80).forEach { item ->
                    val rem = item.remainingInt
                    val hasSeat = rem != null && rem > 0
                    val seatColor = if (hasSeat) accent else amberColor
                    val seatText = when {
                        rem == null -> "人数未知"
                        rem > 0 -> "余 $rem"
                        else -> "已满"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.courseName,
                                color = titleColor,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = seatText,
                                color = seatColor,
                                fontSize = (11f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(seatColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                        val meta = listOfNotNull(
                            item.teacher.takeIf { it.isNotBlank() },
                            item.classroom.takeIf { it.isNotBlank() },
                            item.credits.takeIf { it.isNotBlank() }?.let { "$it 学分" },
                            item.campus.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(text = meta, color = subColor, fontSize = (11.5f * uiScale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        val timeLine = listOfNotNull(
                            item.scheduleTime.takeIf { it.isNotBlank() },
                            item.weekRange.takeIf { it.isNotBlank() },
                        ).joinToString(" ")
                        if (timeLine.isNotBlank()) {
                            Text(text = timeLine, color = accent, fontSize = (11f * uiScale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

private sealed interface KaikeLoadOutcome {
    data class Data(val semester: String, val courses: List<KaikeCourseItem>) : KaikeLoadOutcome
    data class Message(val text: String) : KaikeLoadOutcome
}

@Composable
fun AcademicEvaluationScreen(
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
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)

    var loading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var statusText by remember { mutableStateOf("正在加载评教列表…") }
    var needsWebVpn by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<EvaluationItem>>(emptyList()) }
    var listUrl by remember { mutableStateOf<String?>(null) }
    var listCookies by remember { mutableStateOf<List<IssuedCookie>>(emptyList()) }
    var batchRunning by remember { mutableStateOf(false) }
    var batchProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        needsWebVpn = false
        val outcome = fetchEvaluationList(context)
        when (outcome) {
            is EvalLoadOutcome.Success -> {
                items = outcome.items
                listUrl = outcome.listUrl
                listCookies = outcome.cookies
                statusText = if (outcome.items.isEmpty()) {
                    "当前学期暂无需要评价的课程"
                } else {
                    val todo = outcome.items.count { !it.evaluated }
                    "共 ${outcome.items.size} 门课程 · 待评教 $todo 门"
                }
            }
            is EvalLoadOutcome.NeedWebVpn -> {
                items = emptyList()
                needsWebVpn = true
                statusText = outcome.message
            }
            is EvalLoadOutcome.Error -> {
                items = emptyList()
                statusText = outcome.message
            }
        }
        loading = false
    }

    val pendingItems = remember(items) { items.filter { !it.evaluated } }

    fun runOneClickExcellent() {
        if (batchRunning || loading) return
        if (pendingItems.isEmpty()) {
            showTextToast(context, "当前没有待评教课程", uiScale = uiScale)
            return
        }
        val baseUrl = listUrl
        if (baseUrl.isNullOrBlank()) {
            showTextToast(context, "未获取到评教地址，请先刷新", uiScale = uiScale)
            return
        }
        val cookiePairs = listCookies.mapNotNull { c ->
            val name = c.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            RecipeFetcher.CookiePair(name, c.value.orEmpty())
        }
        scope.launch {
            batchRunning = true
            var successCount = 0
            var failCount = 0
            var firstError: String? = null
            for ((index, item) in pendingItems.withIndex()) {
                batchProgress = (index + 1) to pendingItems.size
                val formUrl = EvaluationHtmlParser.resolveFormUrl(baseUrl, item)
                if (formUrl == null) {
                    failCount++
                    if (firstError == null) firstError = "${item.courseName} 缺少表单地址"
                    continue
                }
                val stepResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val html = RecipeFetcher.fetch(
                            address = formUrl,
                            method = "GET",
                            cookies = cookiePairs,
                        )
                        val spec = EvaluationHtmlParser.parseForm(html, formUrl, item)
                        val body = EvaluationHtmlParser.buildSubmitBody(
                            form = spec,
                            ratings = spec.dimensions.associate { it.fieldName to 1 },
                            suggestions = emptyMap(),
                        )
                        val resp = RecipeFetcher.postForm(
                            address = spec.actionUrl,
                            cookies = cookiePairs,
                            encodedFormBody = body,
                            referer = formUrl,
                        )
                        EvaluationHtmlParser.interpretSubmitResponse(
                            statusCode = resp.statusCode,
                            location = resp.location,
                            html = resp.body,
                        )
                    }
                }
                var stopBatch = false
                stepResult.onSuccess { outcome ->
                    when (outcome) {
                        is EvaluationSubmitOutcome.Success -> successCount++
                        is EvaluationSubmitOutcome.Error -> {
                            failCount++
                            if (firstError == null) firstError = outcome.message
                            if (outcome.message.contains("WebVPN") || outcome.message.contains("会话")) {
                                needsWebVpn = true
                                stopBatch = true
                            }
                        }
                    }
                }.onFailure { e ->
                    failCount++
                    if (firstError == null) firstError = e.message ?: "网络异常"
                }
                if (stopBatch) break
            }
            batchRunning = false
            batchProgress = null
            val summaryMsg = when {
                failCount == 0 -> "一键评优完成：成功 $successCount 门"
                successCount == 0 -> "一键评优失败：${firstError ?: "请检查 WebVPN 状态"}"
                else -> "一键评优完成：成功 $successCount 门，失败 $failCount 门"
            }
            showTextToast(context, summaryMsg, uiScale = uiScale)
            refreshTick++
        }
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "评教",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = { if (!batchRunning) onDismiss() },
        headerTrailing = {
            if (pendingItems.isNotEmpty() || batchRunning) {
                val btnText = batchProgress?.let { (cur, total) -> "评优中 $cur/$total" } ?: "一键评优"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (batchRunning) accent.copy(alpha = 0.55f) else accent)
                        .clickable(enabled = !batchRunning && !loading) { runOneClickExcellent() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = btnText,
                        color = Color.White,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (loading) "正在获取评教列表…" else statusText,
                    color = subColor,
                    fontSize = (12f * uiScale).sp,
                    modifier = Modifier.weight(1f),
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

            if (needsWebVpn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent)
                            .clickable { WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "登录 WebVPN",
                            color = Color.White,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                            .clickable { onOpenPage("profile:school_site") }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "打开校内网站",
                            color = titleColor,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            items.forEach { item ->
                val tagColor = if (item.evaluated) accent else amberColor
                val tagText = if (item.evaluated) "已评价" else "去评教 ›"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = !item.evaluated) {
                            onOpenPage(AppPageId.academicEvaluationForm(item.bh))
                        }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.courseName,
                            color = titleColor,
                            fontSize = (14f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = tagText,
                            color = tagColor,
                            fontSize = (11f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(tagColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    val meta = listOfNotNull(
                        item.teacher.takeIf { it.isNotBlank() },
                        item.term.takeIf { it.isNotBlank() },
                        item.courseNature.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                        )
                    }
                }
            }
        }
    }
}

private suspend fun fetchEvaluationList(context: android.content.Context): EvalLoadOutcome =
    withContext(Dispatchers.IO) {
        val res = runCatching {
            NetHolder.cache(context).get(CacheDataType.EVALUATION.wireValue)
        }.getOrNull()
        when {
            res == null -> EvalLoadOutcome.Error("请求评教接口失败（网络异常）")
            !res.isSuccessful -> EvalLoadOutcome.Error("评教接口返回 HTTP ${res.code()}")
            else -> {
                when (val body = res.body()?.discriminate()) {
                    is CacheResult.Miss -> {
                        val addr = body.address?.takeIf { it.isNotBlank() }
                        if (body.needsWebVpnLogin()) {
                            EvalLoadOutcome.NeedWebVpn("请先登录 WebVPN 后再拉取评教列表。")
                        } else if (addr == null) {
                            EvalLoadOutcome.Error("后端未返回评教列表地址。")
                        } else {
                            val cookiePairs = body.cookies.mapNotNull { c ->
                                val name = c.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                                RecipeFetcher.CookiePair(name, c.value.orEmpty())
                            }
                            runCatching {
                                val html = RecipeFetcher.fetch(
                                    address = addr,
                                    method = body.method,
                                    cookies = cookiePairs,
                                )
                                val parsed = EvaluationHtmlParser.parse(html)
                                EvalLoadOutcome.Success(parsed, addr, body.cookies)
                            }.getOrElse { e ->
                                EvalLoadOutcome.NeedWebVpn("拉取评教页失败：${e.message ?: "可能需要重新登录 WebVPN"}")
                            }
                        }
                    }
                    is CacheResult.Hit -> EvalLoadOutcome.Error("当前评教接口返回了缓存形态，请稍后刷新。")
                    null -> EvalLoadOutcome.Error("评教接口响应为空。")
                }
            }
        }
    }

private sealed interface EvalLoadOutcome {
    data class Success(
        val items: List<EvaluationItem>,
        val listUrl: String,
        val cookies: List<IssuedCookie>,
    ) : EvalLoadOutcome

    data class NeedWebVpn(val message: String) : EvalLoadOutcome
    data class Error(val message: String) : EvalLoadOutcome
}

/**
 * 教务评教表单子页（`academic:evaluation:form` / `academic:evaluation:form:<bh>`）。
 *
 * 使用 [ProfileSubpageScaffold] 渲染在内容区内部，不遮盖底部导航栏，并支持深链直达。
 */
@Composable
fun AcademicEvaluationFormScreen(
    bh: String?,
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onSubmitted: () -> Unit = onDismiss,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val bgColor = if (isNight) Color(0xFF0E1512) else Color.White
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val borderColor = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val accent = colors.brand.colorBrand

    var loadingForm by remember { mutableStateOf(true) }
    var needsWebVpn by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var targetItem by remember { mutableStateOf<EvaluationItem?>(null) }
    var formUrl by remember { mutableStateOf<String?>(null) }
    var cookiePairs by remember { mutableStateOf<List<RecipeFetcher.CookiePair>>(emptyList()) }
    var formSpec by remember { mutableStateOf<EvaluationFormSpec?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var pendingReviewSync by remember { mutableStateOf<CourseReviewSyncPayload?>(null) }
    var syncAnonymous by remember { mutableStateOf(false) }
    var syncingReview by remember { mutableStateOf(false) }

    val ratings = remember(bh, refreshTick) { mutableStateMapOf<String, Int>() }
    val suggestions = remember(bh, refreshTick) { mutableStateMapOf<String, String>() }

    LaunchedEffect(visible, bh, refreshTick) {
        if (!visible) return@LaunchedEffect
        loadingForm = true
        needsWebVpn = false
        errorMsg = null
        formSpec = null

        when (val outcome = fetchEvaluationList(context)) {
            is EvalLoadOutcome.NeedWebVpn -> {
                needsWebVpn = true
                errorMsg = outcome.message
            }
            is EvalLoadOutcome.Error -> {
                errorMsg = outcome.message
            }
            is EvalLoadOutcome.Success -> {
                val chosen = if (!bh.isNullOrBlank()) {
                    outcome.items.firstOrNull {
                        it.bh == bh || it.rawHref?.contains("bh=$bh", ignoreCase = true) == true
                    }
                } else {
                    outcome.items.firstOrNull { !it.evaluated }
                }
                if (chosen == null) {
                    errorMsg = if (bh.isNullOrBlank()) "当前没有待评教课程" else "未找到课程编号 $bh 对应的评教条目"
                } else if (chosen.evaluated) {
                    targetItem = chosen
                    errorMsg = "「${chosen.courseName}」已完成评价"
                } else {
                    targetItem = chosen
                    val resolvedUrl = EvaluationHtmlParser.resolveFormUrl(outcome.listUrl, chosen)
                    if (resolvedUrl == null) {
                        errorMsg = "未解析到评教表单地址"
                    } else {
                        val pairs = outcome.cookies.mapNotNull { c ->
                            val name = c.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                            RecipeFetcher.CookiePair(name, c.value.orEmpty())
                        }
                        cookiePairs = pairs
                        formUrl = resolvedUrl
                        val loaded = withContext(Dispatchers.IO) {
                            runCatching {
                                val html = RecipeFetcher.fetch(
                                    address = resolvedUrl,
                                    method = "GET",
                                    cookies = pairs,
                                )
                                EvaluationHtmlParser.parseForm(html, resolvedUrl, chosen)
                            }
                        }
                        loaded.onSuccess { spec ->
                            formSpec = spec
                            spec.dimensions.forEach { dim ->
                                if (!ratings.containsKey(dim.fieldName)) ratings[dim.fieldName] = 1
                            }
                        }.onFailure { e ->
                            errorMsg = "加载评教表单失败：${e.message ?: "请检查 WebVPN 登录状态"}"
                        }
                    }
                }
            }
        }
        loadingForm = false
    }

    val currentSpec = formSpec
    val submitEvaluation: () -> Unit = {
        val spec = formSpec
        if (spec != null && !submitting) {
            val missingReason = spec.dimensions.firstOrNull { dim ->
                (ratings[dim.fieldName] ?: 1) == 3 &&
                    suggestions[dim.suggestionField].orEmpty().isBlank()
            }
            if (missingReason != null) {
                errorMsg = "「${missingReason.title}」选择了不满意，请先说明理由"
            } else {
                submitting = true
                errorMsg = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val body = EvaluationHtmlParser.buildSubmitBody(
                                form = spec,
                                ratings = ratings.toMap(),
                                suggestions = suggestions.toMap(),
                            )
                            val resp = RecipeFetcher.postForm(
                                address = spec.actionUrl,
                                cookies = cookiePairs,
                                encodedFormBody = body,
                                referer = formUrl,
                            )
                            EvaluationHtmlParser.interpretSubmitResponse(
                                statusCode = resp.statusCode,
                                location = resp.location,
                                html = resp.body,
                            )
                        }
                    }
                    submitting = false
                    result.onSuccess { outcome ->
                        when (outcome) {
                            is EvaluationSubmitOutcome.Success -> {
                                showTextToast(context, outcome.message, uiScale = uiScale)
                                val currentTarget = targetItem
                                if (currentTarget != null && currentTarget.courseName.isNotBlank()) {
                                    pendingReviewSync = EvaluationHtmlParser.toCourseReviewPayload(
                                        item = currentTarget,
                                        dimensions = spec.dimensions,
                                        ratings = ratings.toMap(),
                                        suggestions = suggestions.toMap(),
                                    )
                                } else {
                                    onSubmitted()
                                }
                            }
                            is EvaluationSubmitOutcome.Error -> {
                                errorMsg = outcome.message
                            }
                        }
                    }.onFailure { e ->
                        errorMsg = "提交失败：${e.message ?: "网络异常"}"
                    }
                }
            }
        }
    }

    ProvideContextualBar(
        if (visible && currentSpec != null) {
            val total = currentSpec.dimensions.size
            val satisfied = currentSpec.dimensions.count { (ratings[it.fieldName] ?: 1) == 1 }
            val unsatisfied = currentSpec.dimensions.count { (ratings[it.fieldName] ?: 1) == 3 }
            val summary = if (unsatisfied > 0) {
                "$total 项 · $unsatisfied 项不满意"
            } else {
                "$total 项 · $satisfied 项满意"
            }
            ContextualBarSpec(
                id = "academic:evaluation:form:${bh.orEmpty()}",
                label = "当前评分",
                value = summary,
                actionLabel = if (submitting) "提交中…" else "提交评教",
                actionEnabled = !submitting,
                onAction = submitEvaluation,
            )
        } else {
            null
        },
    )

    ProfileSubpageScaffold(
        visible = visible,
        title = targetItem?.let { "评教 · ${it.courseName}" } ?: "课程评教",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = { if (!submitting) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            targetItem?.teacher?.takeIf { it.isNotBlank() }?.let { teacher ->
                Text(
                    text = "授课教师：$teacher",
                    color = subColor,
                    fontSize = (12.5f * uiScale).sp,
                )
            }

            if (loadingForm) {
                Text("正在拉取评教表单…", color = subColor, fontSize = (13f * uiScale).sp)
            }

            errorMsg?.let { msg ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22DC2626))
                        .border(1.dp, Color(0x55DC2626), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(msg, color = Color(0xFFDC2626), fontSize = (12.5f * uiScale).sp)
                    if (needsWebVpn) {
                        Text(
                            text = "去登录 WebVPN",
                            color = accent,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
                                }
                                .padding(vertical = 4.dp),
                        )
                    } else if (formSpec == null && !loadingForm) {
                        Text(
                            text = "重试",
                            color = accent,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { refreshTick++ }
                                .padding(vertical = 4.dp),
                        )
                    }
                }
            }

            val spec = formSpec
            if (spec != null) {
                spec.dimensions.forEachIndexed { idx, dim ->
                    val selected = ratings[dim.fieldName] ?: 1
                    val suggestion = suggestions[dim.suggestionField].orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${idx + 1}. ${dim.title}",
                            color = titleColor,
                            fontSize = (14f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = dim.description,
                            color = subColor,
                            fontSize = (11.5f * uiScale).sp,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(1 to "A. 满意", 2 to "B. 基本满意", 3 to "C. 不满意").forEach { (code, label) ->
                                val isChosen = selected == code
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isChosen) accent else bgColor)
                                        .border(1.dp, if (isChosen) accent else borderColor, RoundedCornerShape(10.dp))
                                        .clickable(enabled = !submitting) {
                                            ratings[dim.fieldName] = code
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isChosen) Color.White else titleColor,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                                .border(
                                    width = 1.dp,
                                    color = if (selected == 3 && suggestion.isBlank()) Color(0xFFF59E0B) else borderColor,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            if (suggestion.isEmpty()) {
                                Text(
                                    text = if (selected == 3) "请说明不满意原因（必填）" else "教学建议（选填）",
                                    color = subColor,
                                    fontSize = (12f * uiScale).sp,
                                )
                            }
                            BasicTextField(
                                value = suggestion,
                                onValueChange = { suggestions[dim.suggestionField] = it },
                                enabled = !submitting,
                                textStyle = TextStyle(color = titleColor, fontSize = (12.5f * uiScale).sp),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    pendingReviewSync?.let { payload ->
        AlertDialog(
            onDismissRequest = {
                if (!syncingReview) {
                    pendingReviewSync = null
                    onSubmitted()
                }
            },
            title = { Text("是否同步发到课程评价贴") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = buildString {
                            append("课程：${payload.courseName}")
                            if (payload.teacherName.isNotBlank()) append("\n教师：${payload.teacherName}")
                            append("\n综合评分：${payload.rating}/5")
                            append("\n\n${payload.body}")
                        },
                        fontSize = (13f * uiScale).sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !syncingReview) { syncAnonymous = !syncAnonymous },
                    ) {
                        Checkbox(
                            checked = syncAnonymous,
                            onCheckedChange = { if (!syncingReview) syncAnonymous = it },
                        )
                        Text("匿名发布", fontSize = (13f * uiScale).sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !syncingReview,
                    onClick = {
                        syncingReview = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                CourseReviewRepository(context).add(
                                    teacherName = payload.teacherName,
                                    courseName = payload.courseName,
                                    rating = payload.rating,
                                    body = payload.body,
                                    anonymous = syncAnonymous,
                                )
                            }
                            syncingReview = false
                            res.onSuccess {
                                showTextToast(context, "已同步发布到课程评价贴", uiScale = uiScale)
                                pendingReviewSync = null
                                onSubmitted()
                            }.onFailure { e ->
                                showTextToast(context, e.message ?: "同步发布失败", uiScale = uiScale)
                            }
                        }
                    },
                ) {
                    Text(if (syncingReview) "发布中…" else "同步发布")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !syncingReview,
                    onClick = {
                        pendingReviewSync = null
                        onSubmitted()
                    },
                ) {
                    Text("暂不同步")
                }
            },
        )
    }
}

@Composable
private fun AcademicPortalPlaceholderScreen(
    visible: Boolean,
    title: String,
    badge: String,
    heading: String,
    description: String,
    primaryActionText: String,
    onPrimaryAction: () -> Unit,
    secondaryActionText: String,
    onSecondaryAction: () -> Unit,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)

    ProfileSubpageScaffold(
        visible = visible,
        title = title,
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = heading,
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = badge,
                    color = amberColor,
                    fontSize = (10.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(amberColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Text(
                text = description,
                color = subColor,
                fontSize = (13f * uiScale).sp,
                lineHeight = (19f * uiScale).sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent)
                        .clickable(onClick = onPrimaryAction)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = primaryActionText,
                        color = Color.White,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .clickable(onClick = onSecondaryAction)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = secondaryActionText,
                        color = titleColor,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AcademicCourseCard(
    course: AcademicCourseGroup,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = course.name,
            color = titleColor,
            fontSize = (14f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val meta = listOfNotNull(
            course.teachers.takeIf { it.isNotBlank() },
            course.rooms.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                color = subColor,
                fontSize = (12f * uiScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (course.scheduleSummaries.isNotEmpty()) {
            Text(
                text = course.scheduleSummaries.joinToString(" / "),
                color = accent,
                fontSize = (11f * uiScale).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
