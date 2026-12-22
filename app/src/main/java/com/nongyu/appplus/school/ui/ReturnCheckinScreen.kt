package com.nongyu.appplus.school.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SignTaskDetailResponse
import com.nongyu.appplus.net.model.SignTaskDto
import com.nongyu.appplus.net.model.SignTaskErrorResponse
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.school.logic.MatchedCheckinLocation
import com.nongyu.appplus.school.logic.ReturnCheckinAction
import com.nongyu.appplus.school.logic.ReturnCheckinLogic
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.ContextualBarSpec
import com.nongyu.appplus.shell.state.ProvideContextualBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import kotlin.math.roundToInt

/**
 * 回校签到任务列表页（SSOT：`academic:return_checkin`）。
 *
 * 对应后端 `GET /school/xsgz/sign-task/my-tasks`（不缓存，每次实时查询）。
 * 面向用户的展示文案统一使用「回校签到」语义。
 */
@Composable
fun ReturnCheckinListScreen(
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
    var tasks by remember { mutableStateOf<List<SignTaskDto>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var schoolAuthRequired by remember { mutableStateOf(false) }

    LaunchedEffect(visible, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        errorMsg = null
        schoolAuthRequired = false
        val api = NetHolder.signTask(context)
        val res = withContext(Dispatchers.IO) {
            runCatching { api.myTasks() }.getOrNull()
        }
        when {
            res == null -> {
                tasks = emptyList()
                errorMsg = "请求回校签到列表失败（网络异常）"
            }
            res.isSuccessful -> {
                tasks = res.body()?.tasks.orEmpty()
            }
            else -> {
                tasks = emptyList()
                val err = parseSignTaskError(res)
                schoolAuthRequired = err.code == "school_auth_required"
                errorMsg = ReturnCheckinLogic.formatErrorMessage(err.code, err.message, res.code())
            }
        }
        loading = false
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "回校签到",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        headerTrailing = {
            Text(
                text = if (loading) "刷新中…" else "刷新",
                color = titleColor,
                fontSize = (11.5f * uiScale).sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(cardSoftBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(999.dp))
                    .clickable(enabled = !loading) { refreshTick++ }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (loading && tasks.isEmpty()) {
                Text(
                    text = "正在获取回校签到任务…",
                    color = subColor,
                    fontSize = (12.5f * uiScale).sp,
                )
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
                    if (schoolAuthRequired) {
                        Text(
                            text = "请返回设置或重新登录学校统一身份认证后再试。",
                            color = subColor,
                            fontSize = (11.5f * uiScale).sp,
                        )
                    }
                }
            }

            if (!loading && errorMsg == null && tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "当前暂无回校签到任务",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                    )
                }
            }

            tasks.forEach { task ->
                val action = ReturnCheckinLogic.actionOf(task)
                val badgeColor = when (action) {
                    ReturnCheckinAction.CHECK_IN -> accent
                    ReturnCheckinAction.CHECK_OUT -> amberColor
                    ReturnCheckinAction.DETAIL -> subColor
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .clickable(enabled = task.uuid.isNotBlank()) {
                            onOpenPage(AppPageId.academicReturnCheckinDetail(task.uuid))
                        }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = task.taskName.ifBlank { "回校签到任务" },
                            color = titleColor,
                            fontSize = (14f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Text(
                            text = "${action.label} ›",
                            color = badgeColor,
                            fontSize = (11f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeColor.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    task.signInTimeDescription?.takeIf { it.isNotBlank() }?.let { desc ->
                        Text(text = desc, color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    val meta = buildList {
                        task.signInTypeName?.takeIf { it.isNotBlank() }?.let { add(it) }
                        task.stateName?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (task.isBackSign && !task.backStateName.isNullOrBlank()) {
                            add("签退：${task.backStateName}")
                        }
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(text = meta, color = subColor, fontSize = (11.5f * uiScale).sp)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * 回校签到任务详情与签到/签退执行页（SSOT：`academic:return_checkin:detail:<uuid>`）。
 */
@Composable
fun ReturnCheckinDetailScreen(
    uuid: String?,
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

    var loading by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var uploadingPhoto by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<SignTaskDetailResponse?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var selectedMethod by remember(uuid) { mutableStateOf<String?>(null) }
    var currentLocation by remember(uuid) { mutableStateOf<Pair<Double, Double>?>(null) }
    var matchedLocation by remember(uuid) { mutableStateOf<MatchedCheckinLocation?>(null) }
    var uploadedGroupId by remember(uuid) { mutableStateOf<String?>(null) }

    fun captureLocation() {
        val loc = readBestLastKnownLocation(context)
        if (loc == null) {
            showTextToast(context, "暂未获取到定位，请确认已开启定位权限与 GPS", uiScale = uiScale)
            return
        }
        currentLocation = loc.latitude to loc.longitude
        matchedLocation = ReturnCheckinLogic.matchLocation(
            latitude = loc.latitude,
            longitude = loc.longitude,
            locations = detail?.locations.orEmpty(),
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            captureLocation()
        } else {
            showTextToast(context, "未授予定位权限，无法完成定位签到", uiScale = uiScale)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploadingPhoto = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("读取照片失败")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val part = MultipartBody.Part.createFormData(
                        name = "file",
                        filename = "checkin.jpg",
                        body = bytes.toRequestBody(mime.toMediaTypeOrNull()),
                    )
                    NetHolder.signTask(context).uploadAttachment(part)
                }.getOrNull()
            }
            uploadingPhoto = false
            when {
                res == null -> showTextToast(context, "照片上传失败（网络异常）", uiScale = uiScale)
                res.isSuccessful && res.body()?.ok == true && !res.body()?.groupId.isNullOrBlank() -> {
                    uploadedGroupId = res.body()?.groupId
                    showTextToast(context, "照片上传成功", uiScale = uiScale)
                }
                else -> {
                    val err = parseSignTaskError(res)
                    showTextToast(context, ReturnCheckinLogic.formatErrorMessage(err.code, err.message, res.code()), uiScale = uiScale)
                }
            }
        }
    }

    LaunchedEffect(visible, uuid, refreshTick) {
        if (!visible) return@LaunchedEffect
        val taskUuid = uuid?.takeIf { it.isNotBlank() }
        if (taskUuid == null) {
            errorMsg = "缺少回校签到任务标识"
            return@LaunchedEffect
        }
        loading = true
        errorMsg = null
        val res = withContext(Dispatchers.IO) {
            runCatching { NetHolder.signTask(context).detail(taskUuid) }.getOrNull()
        }
        when {
            res == null -> {
                detail = null
                errorMsg = "获取任务详情失败（网络异常）"
            }
            res.isSuccessful -> {
                val body = res.body()
                detail = body
                val methods = body?.task?.signInType.orEmpty()
                if (selectedMethod == null && methods.isNotEmpty()) {
                    selectedMethod = methods.first()
                }
            }
            else -> {
                detail = null
                val err = parseSignTaskError(res)
                errorMsg = ReturnCheckinLogic.formatErrorMessage(err.code, err.message, res.code())
            }
        }
        loading = false
    }

    val activeTask = detail?.task
    val activeAction = activeTask?.let { ReturnCheckinLogic.actionOf(it) }
    val activeCanAct = activeAction == ReturnCheckinAction.CHECK_IN || activeAction == ReturnCheckinAction.CHECK_OUT
    val activeMethods = activeTask?.signInType?.ifEmpty { listOf("LOCATION") } ?: listOf("LOCATION")
    val activeMethod = selectedMethod ?: activeMethods.first()
    val activeNeedsLocation = activeMethod.equals("LOCATION", true) || activeMethod.equals("PHOTO_LOCATION", true)
    val activeNeedsPhoto = activeMethod.equals("PHOTO", true) || activeMethod.equals("PHOTO_LOCATION", true)

    val triggerAcquireLocation: () -> Unit = {
        if (hasLocationPermission(context)) {
            captureLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    val triggerSubmitCheckin: () -> Unit = {
        val task = detail?.task
        val action = task?.let { ReturnCheckinLogic.actionOf(it) }
        if (task != null && (action == ReturnCheckinAction.CHECK_IN || action == ReturnCheckinAction.CHECK_OUT) && !submitting && !uploadingPhoto) {
            when {
                activeNeedsLocation && currentLocation == null -> {
                    triggerAcquireLocation()
                }
                activeNeedsLocation && matchedLocation?.signInOutRange == 1 && !task.isOutSign -> {
                    showTextToast(context, "不在签到范围内", uiScale = uiScale)
                }
                activeNeedsPhoto && uploadedGroupId.isNullOrBlank() -> {
                    photoPickerLauncher.launch("image/*")
                }
                else -> {
                    submitting = true
                    errorMsg = null
                    val req = ReturnCheckinLogic.buildSignInRequest(
                        task = task,
                        action = action,
                        method = activeMethod,
                        latitude = currentLocation?.first,
                        longitude = currentLocation?.second,
                        matched = matchedLocation,
                        attachmentGroupId = uploadedGroupId,
                    )
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching { NetHolder.signTask(context).signIn(req) }.getOrNull()
                        }
                        submitting = false
                        when {
                            res == null -> errorMsg = "提交回校签到失败（网络异常）"
                            res.isSuccessful && res.body()?.ok == true -> {
                                showTextToast(
                                    context,
                                    res.body()?.message?.takeIf { it.isNotBlank() } ?: "回校签到成功",
                                    uiScale = uiScale,
                                )
                                refreshTick++
                            }
                            else -> {
                                val err = parseSignTaskError(res)
                                errorMsg = ReturnCheckinLogic.formatErrorMessage(err.code, err.message, res.code())
                            }
                        }
                    }
                }
            }
        }
    }

    ProvideContextualBar(
        if (visible && activeTask != null && activeCanAct) {
            val match = matchedLocation
            val barValue = when {
                !activeNeedsLocation -> ReturnCheckinLogic.typeLabel(activeMethod)
                currentLocation == null -> "尚未获取定位"
                match?.signInOutRange == 0 -> "已在范围内（${match.distanceMeters.roundToInt()}m）"
                else -> "距离最近 ${if ((match?.distanceMeters ?: Double.MAX_VALUE) < 1e7) "${match!!.distanceMeters.roundToInt()}m" else "未知"}（范围外）"
            }
            val barActionLabel = when {
                submitting -> "提交中…"
                activeNeedsLocation && currentLocation == null -> "获取定位"
                activeNeedsPhoto && uploadedGroupId.isNullOrBlank() -> "上传照片"
                activeAction == ReturnCheckinAction.CHECK_OUT -> "提交签退"
                else -> "提交签到"
            }
            ContextualBarSpec(
                id = "academic:return_checkin:detail:${uuid.orEmpty()}",
                label = if (activeNeedsLocation) "当前定位" else "签到方式",
                value = barValue,
                actionLabel = barActionLabel,
                actionEnabled = !submitting && !uploadingPhoto,
                onAction = triggerSubmitCheckin,
            )
        } else {
            null
        },
    )

    ProfileSubpageScaffold(
        visible = visible,
        title = "回校签到详情",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = { if (!submitting && !uploadingPhoto) onDismiss() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading && detail == null) {
                Text("正在加载回校签到详情…", color = subColor, fontSize = (13f * uiScale).sp)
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

            val currentDetail = detail
            val task = currentDetail?.task
            if (task != null) {
                val action = ReturnCheckinLogic.actionOf(task)
                // 任务概要卡
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = task.taskName.ifBlank { "回校签到任务" },
                        color = titleColor,
                        fontSize = (15f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    task.signInTimeDescription?.takeIf { it.isNotBlank() }?.let {
                        Text("签到时间：$it", color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    task.signInTypeName?.takeIf { it.isNotBlank() }?.let {
                        Text("签到方式：$it", color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    task.stateName?.takeIf { it.isNotBlank() }?.let {
                        Text("当前状态：$it", color = accent, fontSize = (12f * uiScale).sp, fontWeight = FontWeight.Medium)
                    }
                    if (task.isBackSign && !task.backStateName.isNullOrBlank()) {
                        Text("签退状态：${task.backStateName}", color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    task.signInTime?.takeIf { it.isNotBlank() }?.let {
                        Text("已签到时间：$it", color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    task.remark?.takeIf { it.isNotBlank() }?.let {
                        Text("说明：$it", color = subColor, fontSize = (12f * uiScale).sp)
                    }
                    if (task.isOutSign) {
                        Text("允许范围外签到", color = subColor, fontSize = (11.5f * uiScale).sp)
                    }
                }

                // 签到地点列表
                if (currentDetail.locations.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("指定签到地点", color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.Bold)
                        currentDetail.locations.forEach { loc ->
                            Text(
                                text = "· ${loc.locationName}（半径 ${loc.rangeDistance.roundToInt()} 米）",
                                color = subColor,
                                fontSize = (12f * uiScale).sp,
                            )
                        }
                    }
                }

                // 批次状态
                val batches = task.listBatch.orEmpty()
                if (batches.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("批次记录", color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.Bold)
                        batches.forEach { (window, status) ->
                            Text("$window：$status", color = subColor, fontSize = (12f * uiScale).sp)
                        }
                    }
                }

                // 签到 / 签退操作区
                if (action == ReturnCheckinAction.CHECK_IN || action == ReturnCheckinAction.CHECK_OUT) {
                    val methods = task.signInType.ifEmpty { listOf("LOCATION") }
                    val method = selectedMethod ?: methods.first()
                    val needsLocation = method.equals("LOCATION", true) || method.equals("PHOTO_LOCATION", true)
                    val needsPhoto = method.equals("PHOTO", true) || method.equals("PHOTO_LOCATION", true)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("现场${if (action == ReturnCheckinAction.CHECK_OUT) "签退" else "签到"}", color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.Bold)

                        if (methods.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                methods.forEach { m ->
                                    val chosen = m == method
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (chosen) accent else bgColor)
                                            .border(1.dp, if (chosen) accent else cardBorder, RoundedCornerShape(999.dp))
                                            .clickable { selectedMethod = m }
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = ReturnCheckinLogic.typeLabel(m),
                                            color = if (chosen) Color.White else titleColor,
                                            fontSize = (12f * uiScale).sp,
                                        )
                                    }
                                }
                            }
                        }

                        if (needsLocation) {
                            val match = matchedLocation
                            val locText = when {
                                currentLocation == null -> "尚未获取当前位置"
                                match?.signInOutRange == 0 ->
                                    "已在「${match.location?.locationName.orEmpty()}」范围内（约 ${match.distanceMeters.roundToInt()} 米）"
                                else ->
                                    "距离最近地点约 ${if ((match?.distanceMeters ?: Double.MAX_VALUE) < 1e7) "${match!!.distanceMeters.roundToInt()} 米" else "未知"}（范围外）"
                            }
                            Text(locText, color = subColor, fontSize = (12f * uiScale).sp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgColor)
                                    .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                                    .clickable { triggerAcquireLocation() }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (currentLocation == null) "获取当前定位" else "重新获取定位",
                                    color = accent,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (needsPhoto) {
                            Text(
                                text = when {
                                    uploadingPhoto -> "正在上传照片…"
                                    !uploadedGroupId.isNullOrBlank() -> "照片已上传（可提交）"
                                    else -> "尚未上传现场照片"
                                },
                                color = subColor,
                                fontSize = (12f * uiScale).sp,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgColor)
                                    .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !uploadingPhoto) { photoPickerLauncher.launch("image/*") }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (uploadedGroupId.isNullOrBlank()) "选择现场照片并上传" else "重新选择照片",
                                    color = accent,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun readBestLastKnownLocation(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
    return providers.mapNotNull { provider ->
        runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }
}

private fun parseSignTaskError(resp: Response<*>): SignTaskErrorResponse {
    val env = NetJson.parseErrorEnvelope(resp.errorBody())
    return SignTaskErrorResponse(code = env?.code, message = env?.message)
}
