package com.nongyu.appplus.school.ui

import android.app.DatePickerDialog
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
import com.nongyu.appplus.net.model.DayBoarderBatchDto
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.school.logic.DayBoarderLogic
import com.nongyu.appplus.school.logic.FileQueryLogic
import com.nongyu.appplus.school.logic.LeaveLogic
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.ContextualBarSpec
import com.nongyu.appplus.shell.state.ProvideContextualBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 学工「校外住宿（走读）」批次与我的申请列表页（SSOT：`academic:day_boarder`）。
 */
@Composable
fun DayBoarderListScreen(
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

    var loading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var batch by remember { mutableStateOf<DayBoarderBatchDto?>(null) }
    var apps by remember { mutableStateOf<List<JsonObject>>(emptyList()) }
    var safetyLetter by remember { mutableStateOf<JsonObject?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        errorMsg = null
        val api = NetHolder.xsgzDayBoarder(context)
        val batchRes = withContext(Dispatchers.IO) { runCatching { api.batch() }.getOrNull() }
        val appsRes = withContext(Dispatchers.IO) { runCatching { api.myApplications() }.getOrNull() }
        val letterRes = withContext(Dispatchers.IO) { runCatching { api.safetyLetter() }.getOrNull() }

        if (batchRes?.isSuccessful == true) {
            batch = batchRes.body()
        }
        if (letterRes?.isSuccessful == true) {
            safetyLetter = letterRes.body()
        }
        when {
            appsRes == null -> {
                apps = emptyList()
                errorMsg = "获取校外住宿申请失败（网络异常）"
            }
            appsRes.isSuccessful -> {
                apps = appsRes.body().orEmpty()
            }
            else -> {
                apps = emptyList()
                val err = NetJson.parseErrorEnvelope(appsRes.errorBody())
                errorMsg = DayBoarderLogic.formatErrorMessage(err?.code, err?.message, appsRes.code())
            }
        }
        loading = false
    }

    val batchOpen = DayBoarderLogic.isBatchOpen(batch)

    ProfileSubpageScaffold(
        visible = visible,
        title = "校外住宿（走读）",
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
                if (batchOpen) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent)
                            .clickable { onOpenPage(AppPageId.ACADEMIC_DAY_BOARDER_APPLY) }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text("+ 申请", color = Color.White, fontSize = (11.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                    }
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
            if (loading && batch == null && apps.isEmpty()) {
                Text("正在获取校外住宿信息…", color = subColor, fontSize = (12.5f * uiScale).sp)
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

            // 当前申请批次卡
            batch?.let { b ->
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
                            text = b.batchName?.takeIf { it.isNotBlank() } ?: "当前申请批次",
                            color = titleColor,
                            fontSize = (14f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = if (batchOpen) "可申请" else "未开放",
                            color = if (batchOpen) accent else subColor,
                            fontSize = (11f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background((if (batchOpen) accent else subColor).copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    if (!b.applyBeginDate.isNullOrBlank() || !b.applyEndDate.isNullOrBlank()) {
                        Text(
                            text = "申请窗口：${b.applyBeginDate.orEmpty()} ~ ${b.applyEndDate.orEmpty()}",
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                        )
                    }
                    if (!b.beginDate.isNullOrBlank() || !b.endDate.isNullOrBlank()) {
                        Text(
                            text = "住宿周期：${b.beginDate.orEmpty()} ~ ${b.endDate.orEmpty()}",
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                        )
                    }
                    b.remark?.takeIf { it.isNotBlank() }?.let { remark ->
                        Text(
                            text = FileQueryLogic.stripSimpleHtml(remark),
                            color = subColor,
                            fontSize = (11.5f * uiScale).sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Text("我的申请", color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.Bold)

            if (!loading && errorMsg == null && apps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("暂无校外住宿 / 走读申请记录", color = subColor, fontSize = (13f * uiScale).sp)
                }
            }

            apps.forEach { app ->
                val uuid = LeaveLogic.stringOf(app, "uuid").orEmpty()
                val typeInt = LeaveLogic.stringOf(app, "applyType")?.toIntOrNull() ?: 0
                val title = LeaveLogic.stringOf(app, "batchName")
                    ?: DayBoarderLogic.applyTypeLabel(typeInt)
                val statusText = LeaveLogic.stringOf(app, "stateName")
                    ?: LeaveLogic.stringOf(app, "flowCurrMsg")
                    ?: "查看详情 ›"
                val address = LeaveLogic.stringOf(app, "address")
                val dateRange = LeaveLogic.stringOf(app, "beginAndEndDate")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = uuid.isNotBlank()) {
                            onOpenPage(AppPageId.academicDayBoarderDetail(uuid))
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
                            text = title,
                            color = titleColor,
                            fontSize = (14f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(statusText, color = accent, fontSize = (11.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                    }
                    dateRange?.let { Text("周期：$it", color = subColor, fontSize = (12f * uiScale).sp) }
                    address?.let { Text("地址：$it", color = subColor, fontSize = (12f * uiScale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }

            // 安全责任承诺书预览
            val letterContent = FileQueryLogic.stripSimpleHtml(LeaveLogic.stringOf(safetyLetter, "content"))
            if (letterContent.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("安全责任承诺书", color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.Bold)
                    Text(letterContent, color = subColor, fontSize = (12f * uiScale).sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * 学工「校外住宿（走读）」申请详情页（SSOT：`academic:day_boarder:detail:<uuid>`）。
 */
@Composable
fun DayBoarderDetailScreen(
    uuid: String?,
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

    var loading by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<JsonObject?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(visible, uuid) {
        if (!visible) return@LaunchedEffect
        val id = uuid?.takeIf { it.isNotBlank() }
        if (id == null) {
            errorMsg = "缺少申请标识"
            return@LaunchedEffect
        }
        loading = true
        errorMsg = null
        val res = withContext(Dispatchers.IO) {
            runCatching { NetHolder.xsgzDayBoarder(context).application(id) }.getOrNull()
        }
        when {
            res == null -> errorMsg = "获取申请详情失败（网络异常）"
            res.isSuccessful -> data = res.body()
            else -> {
                val err = NetJson.parseErrorEnvelope(res.errorBody())
                errorMsg = DayBoarderLogic.formatErrorMessage(err?.code, err?.message, res.code())
            }
        }
        loading = false
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "走读申请详情",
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
            if (loading) Text("正在加载详情…", color = subColor, fontSize = (13f * uiScale).sp)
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
            data?.let { obj ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val fields = listOf(
                        "申请周期" to LeaveLogic.stringOf(obj, "beginAndEndDate"),
                        "校外地址" to LeaveLogic.stringOf(obj, "address"),
                        "房东姓名" to LeaveLogic.stringOf(obj, "roomManagerName"),
                        "房东电话" to LeaveLogic.stringOf(obj, "roomManagerTel"),
                        "监护人" to LeaveLogic.stringOf(obj, "guardianName"),
                        "监护人电话" to LeaveLogic.stringOf(obj, "guardianTel"),
                        "申请日期" to LeaveLogic.stringOf(obj, "applicationDate"),
                        "当前状态" to LeaveLogic.stringOf(obj, "stateName"),
                    )
                    fields.forEach { (label, value) ->
                        if (!value.isNullOrBlank()) {
                            Text("$label：$value", color = titleColor, fontSize = (13f * uiScale).sp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * 学工「校外住宿（走读）」新建申请页（SSOT：`academic:day_boarder:apply`）。
 */
@Composable
fun DayBoarderApplyScreen(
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
    val fmt = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd") }

    var batch by remember { mutableStateOf<DayBoarderBatchDto?>(null) }
    var applyType by remember { mutableIntStateOf(2) }
    var beginDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(today.plusMonths(3)) }
    var address by remember { mutableStateOf("") }
    var roomManagerName by remember { mutableStateOf("") }
    var roomManagerTel by remember { mutableStateOf("") }
    var guardianName by remember { mutableStateOf("") }
    var guardianTel by remember { mutableStateOf("") }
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
                        filename = "day_boarder_attachment",
                        body = bytes.toRequestBody(mime.toMediaTypeOrNull()),
                    )
                    NetHolder.xsgzDayBoarder(context).uploadAttachment(part)
                }.getOrNull()
            }
            uploading = false
            if (res?.isSuccessful == true && res.body()?.ok == true && !res.body()?.groupId.isNullOrBlank()) {
                attachmentGroupId = res.body()?.groupId.orEmpty()
                showTextToast(context, "附件上传成功", uiScale = uiScale)
            } else {
                val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                showTextToast(context, DayBoarderLogic.formatErrorMessage(err?.code, err?.message, res?.code()), uiScale = uiScale)
            }
        }
    }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val res = withContext(Dispatchers.IO) { runCatching { NetHolder.xsgzDayBoarder(context).batch() }.getOrNull() }
        if (res?.isSuccessful == true) batch = res.body()
    }

    val triggerSubmitDayBoarder: () -> Unit = {
        if (!submitting && !uploading) {
            val b = batch
            when {
                b == null || b.uuid.isBlank() -> {
                    errorMsg = "未获取到有效申请批次"
                }
                address.isBlank() || guardianName.isBlank() || guardianTel.isBlank() -> {
                    errorMsg = "请填写住址、监护人姓名与电话"
                }
                else -> {
                    submitting = true
                    errorMsg = null
                    val payload = DayBoarderLogic.buildApplyPayload(
                        applyType = applyType,
                        batchUuid = b.uuid,
                        flowBranchNo = b.flowBranchNo,
                        beginDate = beginDate.format(fmt),
                        endDate = endDate.format(fmt),
                        roomManagerName = roomManagerName,
                        roomManagerTel = roomManagerTel,
                        address = address,
                        guardianName = guardianName,
                        guardianTel = guardianTel,
                        applicationDate = today.format(fmt),
                        attachmentGroupUuid = attachmentGroupId,
                    )
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching { NetHolder.xsgzDayBoarder(context).apply(payload) }.getOrNull()
                        }
                        submitting = false
                        if (res?.isSuccessful == true && res.body()?.ok == true) {
                            showTextToast(context, "校外住宿申请已提交", uiScale = uiScale)
                            onDismiss()
                        } else {
                            val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                            errorMsg = DayBoarderLogic.formatErrorMessage(err?.code, err?.message, res?.code())
                        }
                    }
                }
            }
        }
    }

    ProvideContextualBar(
        if (visible) {
            ContextualBarSpec(
                id = "academic:day_boarder:apply",
                label = "申请类型",
                value = DayBoarderLogic.applyTypeLabel(applyType),
                actionLabel = if (submitting) "提交中…" else "提交申请",
                actionEnabled = !submitting && !uploading,
                onAction = triggerSubmitDayBoarder,
            )
        } else {
            null
        },
    )

    ProfileSubpageScaffold(
        visible = visible,
        title = "发起走读申请",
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

            // 申请类型
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "在外住宿", 2 to "走读").forEach { (code, label) ->
                    val chosen = applyType == code
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (chosen) accent else cardBg)
                            .border(1.dp, if (chosen) accent else cardBorder, RoundedCornerShape(999.dp))
                            .clickable { applyType = code }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(label, color = if (chosen) Color.White else titleColor, fontSize = (12.5f * uiScale).sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // 住宿日期范围选择
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            DatePickerDialog(context, { _, y, m, d -> beginDate = LocalDate.of(y, m + 1, d) }, beginDate.year, beginDate.monthValue - 1, beginDate.dayOfMonth).show()
                        }
                        .padding(10.dp),
                ) {
                    Text("开始：${beginDate.format(fmt)}", color = titleColor, fontSize = (12.5f * uiScale).sp)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                        .clickable {
                            DatePickerDialog(context, { _, y, m, d -> endDate = LocalDate.of(y, m + 1, d) }, endDate.year, endDate.monthValue - 1, endDate.dayOfMonth).show()
                        }
                        .padding(10.dp),
                ) {
                    Text("结束：${endDate.format(fmt)}", color = titleColor, fontSize = (12.5f * uiScale).sp)
                }
            }

            DayBoarderField("校外住址", address, { address = it }, bgColor, cardBorder, titleColor, subColor, accent, uiScale)
            DayBoarderField("房东姓名", roomManagerName, { roomManagerName = it }, bgColor, cardBorder, titleColor, subColor, accent, uiScale)
            DayBoarderField("房东电话", roomManagerTel, { roomManagerTel = it }, bgColor, cardBorder, titleColor, subColor, accent, uiScale)
            DayBoarderField("监护人姓名", guardianName, { guardianName = it }, bgColor, cardBorder, titleColor, subColor, accent, uiScale)
            DayBoarderField("监护人电话", guardianTel, { guardianTel = it }, bgColor, cardBorder, titleColor, subColor, accent, uiScale)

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
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DayBoarderField(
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
