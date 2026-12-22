package com.nongyu.appplus.school.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.LeaveConfigDto
import com.nongyu.appplus.net.model.LeaveDetailPayload
import com.nongyu.appplus.net.model.LeaveDetailRequest
import com.nongyu.appplus.net.model.LeaveListItemDto
import com.nongyu.appplus.net.model.LeaveListRequest
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.school.logic.FileQueryLogic
import com.nongyu.appplus.school.logic.LeaveLogic
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.ContextualBarSpec
import com.nongyu.appplus.shell.state.ProvideContextualBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 学工「请假申请」列表页（SSOT：`academic:leave`）。
 */
@Composable
fun LeaveListScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var config by remember { mutableStateOf<LeaveConfigDto?>(null) }
    var currentPage by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var items by remember { mutableStateOf<List<LeaveListItemDto>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun loadPage(page: Int, append: Boolean) {
        if (append) loadingMore = true else loading = true
        errorMsg = null
        val api = NetHolder.xsgzLeave(context)
        if (!append) {
            val cfgRes = withContext(Dispatchers.IO) { runCatching { api.config() }.getOrNull() }
            if (cfgRes?.isSuccessful == true) {
                config = cfgRes.body()
            }
        }
        val res = withContext(Dispatchers.IO) {
            runCatching { api.list(LeaveListRequest(currentPage = page, pageSize = 10)) }.getOrNull()
        }
        when {
            res == null -> {
                if (!append) items = emptyList()
                errorMsg = "请求请假列表失败（网络异常）"
            }
            res.isSuccessful -> {
                val body = res.body()
                val newData = body?.data.orEmpty()
                currentPage = body?.currentPage ?: page
                totalPages = body?.pages ?: 1
                items = if (append) items + newData else newData
            }
            else -> {
                if (!append) items = emptyList()
                val err = NetJson.parseErrorEnvelope(res.errorBody())
                errorMsg = LeaveLogic.formatErrorMessage(err?.code, err?.message, res.code())
            }
        }
        loading = false
        loadingMore = false
    }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loadPage(page = 1, append = false)
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "请假申请",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        headerTrailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "刷新",
                    color = titleColor,
                    fontSize = (11.5f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(999.dp))
                        .clickable(enabled = !loading) { refreshTick++ }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent)
                        .clickable { onOpenPage(AppPageId.ACADEMIC_LEAVE_APPLY) }
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text("+ 申请", color = Color.White, fontSize = (11.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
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
            config?.let { cfg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (cfg.isOpenApply == 1) "当前开放请假申请" else "当前未开放新请假申请",
                        color = if (cfg.isOpenApply == 1) accent else subColor,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                    if (cfg.isNeedSign) {
                        Text("需签名", color = subColor, fontSize = (11.5f * uiScale).sp)
                    }
                }
            }

            if (loading && items.isEmpty()) {
                Text("正在获取请假记录…", color = subColor, fontSize = (12.5f * uiScale).sp)
            }

            errorMsg?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22DC2626))
                        .border(1.dp, Color(0x55DC2626), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(msg, color = Color(0xFFDC2626), fontSize = (12.5f * uiScale).sp)
                }
            }

            if (!loading && errorMsg == null && items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("暂无请假记录", color = subColor, fontSize = (13f * uiScale).sp)
                }
            }

            items.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = item.uuid.isNotBlank()) {
                            onOpenPage(AppPageId.academicLeaveDetail(item.uuid))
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
                            text = item.leaveTypeName?.takeIf { it.isNotBlank() } ?: "请假单",
                            color = titleColor,
                            fontSize = (14f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        val stateBadge = item.flowCurrMsg?.takeIf { it.isNotBlank() }
                            ?: if (item.canReport) "待销假" else "查看详情 ›"
                        Text(
                            text = stateBadge,
                            color = accent,
                            fontSize = (11f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    val timeRange = listOfNotNull(
                        item.leaveBeginTime?.takeIf { it.isNotBlank() },
                        item.leaveEndTime?.takeIf { it.isNotBlank() },
                    ).joinToString(" ~ ")
                    if (timeRange.isNotBlank()) {
                        Text(timeRange, color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    val meta = buildList {
                        item.leaveDays?.let { add("共 $it 天") }
                        if (item.canCancel) add("可撤假")
                        if (item.canReport) add("可销假")
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(meta, color = subColor, fontSize = (11.5f * uiScale).sp)
                    }
                }
            }

            if (currentPage < totalPages) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .clickable(enabled = !loadingMore) {
                            scope.launch { loadPage(page = currentPage + 1, append = true) }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (loadingMore) "加载中…" else "加载更多（$currentPage/$totalPages）",
                        color = titleColor,
                        fontSize = (12.5f * uiScale).sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * 学工「假条详情 / 销假 / 撤假」页（SSOT：`academic:leave:detail:<uuid>`）。
 */
@Composable
fun LeaveDetailScreen(
    uuid: String?,
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loading by remember { mutableStateOf(false) }
    var acting by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<LeaveDetailPayload?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible, uuid, refreshTick) {
        if (!visible) return@LaunchedEffect
        val id = uuid?.takeIf { it.isNotBlank() }
        if (id == null) {
            errorMsg = "缺少假条标识"
            return@LaunchedEffect
        }
        loading = true
        errorMsg = null
        val res = withContext(Dispatchers.IO) {
            runCatching { NetHolder.xsgzLeave(context).detail(LeaveDetailRequest(uuid = id)) }.getOrNull()
        }
        when {
            res == null -> errorMsg = "获取假条详情失败（网络异常）"
            res.isSuccessful -> detail = res.body()
            else -> {
                val err = NetJson.parseErrorEnvelope(res.errorBody())
                errorMsg = LeaveLogic.formatErrorMessage(err?.code, err?.message, res.code())
            }
        }
        loading = false
    }

    val detailInfo = detail?.leaveInfoRespDto
    val detailCanceled = detailInfo != null && (LeaveLogic.stringOf(detailInfo, "isCanceled") == "1" || LeaveLogic.stringOf(detailInfo, "isCanceled") == "true")
    val detailReported = detailInfo != null && (LeaveLogic.stringOf(detailInfo, "isReportBack") == "1" || LeaveLogic.stringOf(detailInfo, "isReportBack") == "true")
    val detailUuid = uuid?.takeIf { it.isNotBlank() }

    val triggerReportBack: () -> Unit = {
        if (detailUuid != null && !acting) {
            acting = true
            errorMsg = null
            val nowStr = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
            val payload = LeaveLogic.buildReportBackPayload(
                uuid = detailUuid,
                reportBackWay = 1,
                reportBackTime = nowStr,
            )
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching { NetHolder.xsgzLeave(context).reportBack(payload) }.getOrNull()
                }
                acting = false
                if (res?.isSuccessful == true && res.body()?.ok == true) {
                    showTextToast(context, "销假申请已提交", uiScale = uiScale)
                    refreshTick++
                } else {
                    val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                    errorMsg = LeaveLogic.formatErrorMessage(err?.code, err?.message, res?.code())
                }
            }
        }
    }

    val triggerCancelLeave: () -> Unit = {
        if (detailUuid != null && !acting) {
            acting = true
            errorMsg = null
            val payload = LeaveLogic.buildCancelPayload(detailUuid)
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching { NetHolder.xsgzLeave(context).cancel(payload) }.getOrNull()
                }
                acting = false
                if (res?.isSuccessful == true && res.body()?.ok == true) {
                    showTextToast(context, "已撤销请假", uiScale = uiScale)
                    refreshTick++
                } else {
                    val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                    errorMsg = LeaveLogic.formatErrorMessage(err?.code, err?.message, res?.code())
                }
            }
        }
    }

    ProvideContextualBar(
        if (visible && detailInfo != null && detailUuid != null && !detailCanceled) {
            val stateText = if (detailReported) "已销假" else "待销假"
            ContextualBarSpec(
                id = "academic:leave:detail:$detailUuid",
                label = "当前状态",
                value = stateText,
                actionLabel = when {
                    acting -> "提交中…"
                    detailReported -> "撤销请假"
                    else -> "销假"
                },
                actionEnabled = !acting,
                onAction = if (detailReported) triggerCancelLeave else triggerReportBack,
            )
        } else {
            null
        },
    )

    ProfileSubpageScaffold(
        visible = visible,
        title = "假条详情",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = { if (!acting) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading && detail == null) {
                Text("正在加载假条详情…", color = subColor, fontSize = (13f * uiScale).sp)
            }
            errorMsg?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22DC2626))
                        .border(1.dp, Color(0x55DC2626), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(msg, color = Color(0xFFDC2626), fontSize = (12.5f * uiScale).sp)
                }
            }

            val info = detail?.leaveInfoRespDto
            if (info != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("请假信息", color = titleColor, fontSize = (14f * uiScale).sp, fontWeight = FontWeight.Bold)
                    LeaveLogic.stringOf(info, "leaveBeginTime")?.let { Text("开始时间：$it", color = subColor, fontSize = (12.5f * uiScale).sp) }
                    LeaveLogic.stringOf(info, "leaveEndTime")?.let { Text("结束时间：$it", color = subColor, fontSize = (12.5f * uiScale).sp) }
                    LeaveLogic.stringOf(info, "leaveReason")?.let { Text("请假原因：$it", color = titleColor, fontSize = (12.5f * uiScale).sp) }
                    LeaveLogic.stringOf(info, "mobileNumber")?.let { Text("联系电话：$it", color = subColor, fontSize = (12f * uiScale).sp) }
                    LeaveLogic.stringOf(info, "guarderName")?.let { g ->
                        val tel = LeaveLogic.stringOf(info, "guarderTel").orEmpty()
                        Text("紧急联系人：$g $tel", color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    LeaveLogic.stringOf(info, "flowCurrNodeOperateRole")?.let {
                        Text("当前节点：$it", color = accent, fontSize = (12f * uiScale).sp)
                    }
                }

                val isCanceled = LeaveLogic.stringOf(info, "isCanceled") == "1" || LeaveLogic.stringOf(info, "isCanceled") == "true"
                val isReported = LeaveLogic.stringOf(info, "isReportBack") == "1" || LeaveLogic.stringOf(info, "isReportBack") == "true"
                val targetUuid = uuid?.takeIf { it.isNotBlank() }

                if (targetUuid != null && !isCanceled && !isReported) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFDC2626), RoundedCornerShape(12.dp))
                            .clickable(enabled = !acting, onClick = triggerCancelLeave)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("撤销请假", color = Color(0xFFDC2626), fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * 学工「新增请假申请」表单页（SSOT：`academic:leave:apply`）。
 */
@Composable
fun LeaveApplyScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val bgColor = if (isNight) Color(0xFF0E1512) else Color.White
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    val today = remember { LocalDate.now() }
    val apiFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    var config by remember { mutableStateOf<LeaveConfigDto?>(null) }
    var beginDateTime by remember { mutableStateOf(today.atTime(8, 0)) }
    var endDateTime by remember { mutableStateOf(today.atTime(18, 0)) }
    var reason by remember { mutableStateOf("") }
    var isOut by remember { mutableStateOf(false) }
    var isLeaveCity by remember { mutableStateOf(false) }
    var attachmentGroupId by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("读取附件失败")
                    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    val part = MultipartBody.Part.createFormData(
                        name = "file",
                        filename = "leave_attachment",
                        body = bytes.toRequestBody(mime.toMediaTypeOrNull()),
                    )
                    NetHolder.xsgzLeave(context).uploadAttachment(part)
                }.getOrNull()
            }
            uploading = false
            if (res?.isSuccessful == true && res.body()?.ok == true && !res.body()?.groupId.isNullOrBlank()) {
                attachmentGroupId = res.body()?.groupId.orEmpty()
                showTextToast(context, "附件上传成功", uiScale = uiScale)
            } else {
                val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                showTextToast(context, LeaveLogic.formatErrorMessage(err?.code, err?.message, res?.code()), uiScale = uiScale)
            }
        }
    }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val res = withContext(Dispatchers.IO) { runCatching { NetHolder.xsgzLeave(context).config() }.getOrNull() }
        if (res?.isSuccessful == true) config = res.body()
    }

    val totalMinutes = Duration.between(beginDateTime, endDateTime).toMinutes()
    val durationValue = when {
        totalMinutes <= 0L -> "结束需晚于开始"
        totalMinutes < 24L * 60L -> "${totalMinutes / 60} 小时 ${totalMinutes % 60} 分钟"
        else -> {
            val days = totalMinutes / (24.0 * 60.0)
            "${String.format(java.util.Locale.US, "%.1f", days)} 天"
        }
    }
    val durationHint = if (totalMinutes <= 0L) durationValue else "预计请假时长：$durationValue"

    val triggerSubmitLeave: () -> Unit = {
        if (!submitting && !uploading) {
            if (!endDateTime.isAfter(beginDateTime)) {
                errorMsg = "结束时间必须晚于开始时间"
            } else if (reason.isBlank()) {
                errorMsg = "请填写请假原因"
            } else {
                submitting = true
                errorMsg = null
                val year = beginDateTime.year
                val termNo = if (beginDateTime.monthValue >= 9 || beginDateTime.monthValue == 1) 1 else 2
                val beginYear = if (termNo == 1 && beginDateTime.monthValue >= 9) year else year - 1
                val payload = LeaveLogic.buildApplyPayload(
                    beginTime = beginDateTime.format(apiFormatter),
                    endTime = endDateTime.format(apiFormatter),
                    reason = reason,
                    isOut = isOut,
                    isLeaveCity = isLeaveCity,
                    beginYear = beginYear,
                    endYear = beginYear + 1,
                    termNo = termNo,
                    attachmentGroupUuid = attachmentGroupId,
                )
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching { NetHolder.xsgzLeave(context).apply(body = payload) }.getOrNull()
                    }
                    submitting = false
                    if (res?.isSuccessful == true && res.body()?.ok == true) {
                        showTextToast(context, "请假申请已提交", uiScale = uiScale)
                        onDismiss()
                    } else {
                        val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                        errorMsg = LeaveLogic.formatErrorMessage(err?.code, err?.message, res?.code())
                    }
                }
            }
        }
    }

    ProvideContextualBar(
        if (visible) {
            ContextualBarSpec(
                id = "academic:leave:apply",
                label = "预计时长",
                value = durationValue,
                actionLabel = if (submitting) "提交中…" else "提交申请",
                actionEnabled = !submitting && !uploading,
                onAction = triggerSubmitLeave,
            )
        } else {
            null
        },
    )

    ProfileSubpageScaffold(
        visible = visible,
        title = "发起请假",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = { if (!submitting && !uploading) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val noticeText = FileQueryLogic.stripSimpleHtml(config?.leaveNotice)
            if (noticeText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(noticeText, color = subColor, fontSize = (12f * uiScale).sp)
                }
            }

            errorMsg?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x22DC2626))
                        .border(1.dp, Color(0x55DC2626), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(msg, color = Color(0xFFDC2626), fontSize = (12.5f * uiScale).sp)
                }
            }

            LeaveDateTimePickerCard(
                label = "开始时间",
                value = beginDateTime,
                dateFormatter = dateFormatter,
                timeFormatter = timeFormatter,
                cardBg = cardBg,
                bgColor = bgColor,
                borderColor = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                accent = accent,
                uiScale = uiScale,
                onDatePicked = { y, m, d ->
                    val updated = beginDateTime.withYear(y).withMonth(m).withDayOfMonth(d)
                    beginDateTime = updated
                    if (!endDateTime.isAfter(updated)) {
                        endDateTime = updated.plusHours(4)
                    }
                },
                onTimePicked = { h, min ->
                    val updated = beginDateTime.withHour(h).withMinute(min).withSecond(0)
                    beginDateTime = updated
                    if (!endDateTime.isAfter(updated)) {
                        endDateTime = updated.plusHours(2)
                    }
                },
            )

            LeaveDateTimePickerCard(
                label = "结束时间",
                value = endDateTime,
                dateFormatter = dateFormatter,
                timeFormatter = timeFormatter,
                cardBg = cardBg,
                bgColor = bgColor,
                borderColor = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                accent = accent,
                uiScale = uiScale,
                onDatePicked = { y, m, d ->
                    endDateTime = endDateTime.withYear(y).withMonth(m).withDayOfMonth(d)
                },
                onTimePicked = { h, min ->
                    endDateTime = endDateTime.withHour(h).withMinute(min).withSecond(0)
                },
            )

            // 快捷时长与预计时长提示
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("半天" to 4L, "1 天" to 24L, "3 天" to 72L, "7 天" to 168L).forEach { (label, hours) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(999.dp))
                            .clickable { endDateTime = beginDateTime.plusHours(hours) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(label, color = accent, fontSize = (11.5f * uiScale).sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Text(
                text = durationHint,
                color = if (totalMinutes <= 0L) Color(0xFFDC2626) else subColor,
                fontSize = (11.5f * uiScale).sp,
            )

            LeaveInputField("请假原因", reason, { reason = it }, bgColor, cardBorder, titleColor, subColor, accent, uiScale)

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { isOut = !isOut }) {
                Checkbox(checked = isOut, onCheckedChange = { isOut = it })
                Text("是否离校", color = titleColor, fontSize = (13f * uiScale).sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { isLeaveCity = !isLeaveCity }) {
                Checkbox(checked = isLeaveCity, onCheckedChange = { isLeaveCity = it })
                Text("是否离开当前城市", color = titleColor, fontSize = (13f * uiScale).sp)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                    .clickable(enabled = !uploading) { filePicker.launch("*/*") }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when {
                        uploading -> "正在上传附件…"
                        attachmentGroupId.isNotBlank() -> "附件已上传（点击重传）"
                        else -> "上传证明附件（选填，上限 20 MiB）"
                    },
                    color = accent,
                    fontSize = (13f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LeaveDateTimePickerCard(
    label: String,
    value: LocalDateTime,
    dateFormatter: DateTimeFormatter,
    timeFormatter: DateTimeFormatter,
    cardBg: Color,
    bgColor: Color,
    borderColor: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
    onDatePicked: (year: Int, month: Int, day: Int) -> Unit,
    onTimePicked: (hour: Int, minute: Int) -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, color = subColor, fontSize = (12f * uiScale).sp, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1.4f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .clickable {
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> onDatePicked(y, m + 1, d) },
                            value.year,
                            value.monthValue - 1,
                            value.dayOfMonth,
                        ).show()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(value.format(dateFormatter), color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                    Text("选日期", color = accent, fontSize = (11.5f * uiScale).sp)
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .clickable {
                        TimePickerDialog(
                            context,
                            { _, h, min -> onTimePicked(h, min) },
                            value.hour,
                            value.minute,
                            true,
                        ).show()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(value.format(timeFormatter), color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                    Text("选时间", color = accent, fontSize = (11.5f * uiScale).sp)
                }
            }
        }
    }
}

@Composable
private fun LeaveInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    bgColor: Color,
    borderColor: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = subColor, fontSize = (12f * uiScale).sp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(color = titleColor, fontSize = (13f * uiScale).sp),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
