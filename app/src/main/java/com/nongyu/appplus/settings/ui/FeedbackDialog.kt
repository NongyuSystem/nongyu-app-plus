package com.nongyu.appplus.settings.ui

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.CreatePostRequest
import com.nongyu.appplus.shell.state.CurrentPageHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

private const val MAX_SCREENSHOTS = 4
private const val MAX_LOG_BYTES = 32 * 1024

internal fun resolveFeedbackCategoryKey(rawCategory: String): String = when (rawCategory.trim()) {
    "课程表", "timetable" -> "timetable"
    "浏览器", "browser" -> "browser"
    "软件", "app" -> "app"
    else -> "other"
}

private data class SelectedScreenshot(
    val uri: Uri,
    val displayName: String,
)

/**
 * 独立问题反馈弹窗，支持 6 种问题类型、截图与运行日志上传（POST /posts/attachments），
 * 并以 type=feedback 特殊贴提交到 POST /posts。
 */
@Composable
fun FeedbackDialog(
    initialCategory: String,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = NongyuTheme.colors
    val scope = rememberCoroutineScope()

    val cardBg = colors.surface.colorCard
    val cardBorder = colors.surface.colorOutline
    val titleColor = colors.surface.colorText
    val subColor = colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    val categories = remember {
        listOf(
            "timetable" to "课程表",
            "browser" to "浏览器",
            "app" to "软件",
            "other" to "其他",
        )
    }
    val issueTypes = remember {
        listOf(
            "crash" to "闪退崩溃",
            "bug" to "功能异常",
            "ui" to "界面显示",
            "sync" to "数据同步",
            "perf" to "性能卡顿",
            "suggestion" to "其他建议",
        )
    }
    val frequencies = remember {
        listOf(
            "always" to "每次必现",
            "sometimes" to "偶尔出现",
            "once" to "仅此一次",
        )
    }

    val initialKey = remember(initialCategory) { resolveFeedbackCategoryKey(initialCategory) }
    var selectedCategory by remember(initialKey) {
        mutableStateOf(categories.firstOrNull { it.first == initialKey } ?: categories.last())
    }
    var selectedIssue by remember { mutableStateOf(issueTypes.first()) }
    var selectedFreq by remember { mutableStateOf(frequencies[1]) }
    var draft by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var screenshots by remember { mutableStateOf<List<SelectedScreenshot>>(emptyList()) }
    var includeLogs by remember { mutableStateOf(true) }
    var submitting by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val existing = screenshots.map { it.uri }.toSet()
        val added = uris
            .filter { it !in existing }
            .take((MAX_SCREENSHOTS - screenshots.size).coerceAtLeast(0))
            .map { uri -> SelectedScreenshot(uri = uri, displayName = queryUriDisplayName(context, uri)) }
        if (added.isNotEmpty()) {
            screenshots = screenshots + added
        }
        if (uris.size + existing.size > MAX_SCREENSHOTS) {
            showTextToast(context, "最多附带 $MAX_SCREENSHOTS 张截图", uiScale = uiScale)
        }
    }

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .imePadding()
                .heightIn(max = 540.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${selectedCategory.second}问题反馈",
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                CloseCross(
                    size = 20.dp,
                    tint = subColor,
                    onClick = { if (!submitting) onDismiss() },
                    uiScale = uiScale,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {

                Text(
                    text = "所属模块",
                    color = titleColor,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        val active = cat.first == selectedCategory.first
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent else accent.copy(alpha = 0.08f))
                                .clickable(enabled = !submitting) { selectedCategory = cat }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cat.second,
                                color = if (active) Color.White else titleColor,
                                fontSize = (12f * uiScale).sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }

                Text(
                    text = "问题类型",
                    color = titleColor,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                issueTypes.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { item ->
                            val active = item.first == selectedIssue.first
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) accent else accent.copy(alpha = 0.08f))
                                    .clickable(enabled = !submitting) { selectedIssue = item }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = item.second,
                                    color = if (active) Color.White else titleColor,
                                    fontSize = (12f * uiScale).sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "出现频率",
                    color = titleColor,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    frequencies.forEach { freq ->
                        val active = freq.first == selectedFreq.first
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent else accent.copy(alpha = 0.08f))
                                .clickable(enabled = !submitting) { selectedFreq = freq }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = freq.second,
                                color = if (active) Color.White else titleColor,
                                fontSize = (12f * uiScale).sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (!submitting) draft = it },
                    label = { Text("问题描述（选填）") },
                    placeholder = { Text("例如：${selectedCategory.second}在某场景下出现${selectedIssue.second}...") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 3,
                )

                OutlinedTextField(
                    value = steps,
                    onValueChange = { if (!submitting) steps = it },
                    label = { Text("复现步骤（选填）") },
                    placeholder = { Text("1. 打开某页面  2. 点击某按钮  3. 出现异常") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1,
                    maxLines = 2,
                )

                OutlinedTextField(
                    value = contact,
                    onValueChange = { if (!submitting) contact = it },
                    label = { Text("联系方式（选填）") },
                    placeholder = { Text("QQ / 邮箱 / 手机号，方便开发者回访") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Text(
                    text = "附件（截图与日志）",
                    color = titleColor,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.10f))
                            .clickable(enabled = !submitting && screenshots.size < MAX_SCREENSHOTS) {
                                imagePicker.launch("image/*")
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+ 添加截图（${screenshots.size}/$MAX_SCREENSHOTS）",
                            color = accent,
                            fontSize = (12f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (includeLogs) accent else accent.copy(alpha = 0.08f))
                            .clickable(enabled = !submitting) { includeLogs = !includeLogs }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (includeLogs) "✓ 附带运行日志" else "附带运行日志",
                            color = if (includeLogs) Color.White else titleColor,
                            fontSize = (12f * uiScale).sp,
                            fontWeight = if (includeLogs) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }

                if (screenshots.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        screenshots.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.06f))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "截图 ${idx + 1}：${item.displayName}",
                                    color = titleColor,
                                    fontSize = (11.5f * uiScale).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "移除",
                                    color = accent,
                                    fontSize = (11.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable(enabled = !submitting) {
                                        screenshots = screenshots.filterNot { it.uri == item.uri }
                                    },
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
                    .background(if (submitting) accent.copy(alpha = 0.55f) else accent)
                    .clickable(enabled = !submitting) {
                        val trimmed = draft.trim()
                        if (trimmed.isEmpty() && screenshots.isEmpty() && !includeLogs) {
                            showTextToast(context, "请填写问题描述或添加截图/日志", uiScale = uiScale)
                            return@clickable
                        }
                        val finalBody = if (trimmed.isNotEmpty()) {
                            trimmed
                        } else {
                            "用户提交了${selectedCategory.second}「${selectedIssue.second}」反馈（见附件）"
                        }
                        val finalTitle = if (trimmed.isNotEmpty()) {
                            "[${selectedCategory.second}·${selectedIssue.second}] ${trimmed.take(28)}"
                        } else {
                            "[${selectedCategory.second}·${selectedIssue.second}] 问题反馈"
                        }
                        submitting = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                submitFeedbackWithAttachments(
                                    context = context,
                                    categoryKey = selectedCategory.first,
                                    categoryLabel = selectedCategory.second,
                                    issueKey = selectedIssue.first,
                                    issueLabel = selectedIssue.second,
                                    freqKey = selectedFreq.first,
                                    freqLabel = selectedFreq.second,
                                    title = finalTitle,
                                    body = finalBody,
                                    steps = steps.trim(),
                                    contact = contact.trim(),
                                    screenshots = screenshots,
                                    includeLogs = includeLogs,
                                )
                            }
                            submitting = false
                            if (result.success) {
                                showTextToast(context, "反馈已提交（帖子已创建）", uiScale = uiScale)
                                onDismiss()
                            } else {
                                showTextToast(context, result.errorMessage ?: "提交失败", uiScale = uiScale)
                            }
                        }
                    }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (submitting) "正在上传附件并提交..." else "提交反馈",
                    color = Color.White,
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private data class FeedbackSubmitResult(
    val success: Boolean,
    val errorMessage: String? = null,
)

private suspend fun submitFeedbackWithAttachments(
    context: Context,
    categoryKey: String,
    categoryLabel: String,
    issueKey: String,
    issueLabel: String,
    freqKey: String,
    freqLabel: String,
    title: String,
    body: String,
    steps: String,
    contact: String,
    screenshots: List<SelectedScreenshot>,
    includeLogs: Boolean,
): FeedbackSubmitResult {
    val api = NetHolder.posts(context)
    val uploadedIds = mutableListOf<String>()

    for (shot in screenshots) {
        val part = buildUriMultipart(context, shot.uri, shot.displayName)
            ?: return FeedbackSubmitResult(false, "读取截图失败：${shot.displayName}")
        val uploadResp = runCatching { api.uploadAttachment(part) }.getOrNull()
        val idOrUrl = uploadResp?.takeIf { it.isSuccessful }?.body()?.let { it.id ?: it.url }
        if (idOrUrl.isNullOrBlank()) {
            val code = uploadResp?.code()
            return FeedbackSubmitResult(
                false,
                if (code != null) "截图上传失败（HTTP $code）" else "截图上传网络异常",
            )
        }
        uploadedIds.add(idOrUrl)
    }

    var logUploaded = false
    if (includeLogs) {
        val logText = captureRecentLogcat()
        if (logText.isNotEmpty()) {
            val logBytes = logText.toByteArray(Charsets.UTF_8)
            val logPart = MultipartBody.Part.createFormData(
                "file",
                "nongyu-logcat-${System.currentTimeMillis()}.txt",
                logBytes.toRequestBody("text/plain; charset=utf-8".toMediaTypeOrNull()),
            )
            val logResp = runCatching { api.uploadAttachment(logPart) }.getOrNull()
            val logId = logResp?.takeIf { it.isSuccessful }?.body()?.let { it.id ?: it.url }
            if (logId.isNullOrBlank()) {
                val code = logResp?.code()
                return FeedbackSubmitResult(
                    false,
                    if (code != null) "日志上传失败（HTTP $code）" else "日志上传网络异常",
                )
            }
            uploadedIds.add(logId)
            logUploaded = true
        }
    }

    val detailMap = buildMap {
        put("type", JsonPrimitive("feedback"))
        put("category", JsonPrimitive(categoryKey))
        put("categoryLabel", JsonPrimitive(categoryLabel))
        put("issueType", JsonPrimitive(issueKey))
        put("issueTypeLabel", JsonPrimitive(issueLabel))
        put("frequency", JsonPrimitive(freqKey))
        put("frequencyLabel", JsonPrimitive(freqLabel))
        if (steps.isNotEmpty()) {
            put("steps", JsonPrimitive(steps))
        }
        if (contact.isNotEmpty()) {
            put("contact", JsonPrimitive(contact))
        }
        put("hasLogs", JsonPrimitive(logUploaded))
        put("screenshotCount", JsonPrimitive(screenshots.size))
        put("appVersion", JsonPrimitive("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"))
        put("osVersion", JsonPrimitive("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"))
        put("device", JsonPrimitive("${Build.MANUFACTURER} ${Build.MODEL}"))
        put("sourcePage", JsonPrimitive(CurrentPageHolder.current))
        put("clientTimeMs", JsonPrimitive(System.currentTimeMillis()))
    }

    val req = CreatePostRequest(
        board = "feedback",
        title = title,
        body = body,
        attachments = uploadedIds,
        detail = detailMap,
    )
    val postResp = runCatching { api.create(req) }.getOrNull()
    return if (postResp != null && postResp.isSuccessful) {
        FeedbackSubmitResult(true)
    } else {
        val code = postResp?.code()
        FeedbackSubmitResult(false, if (code != null) "提交失败（HTTP $code）" else "网络异常，提交失败")
    }
}

private fun queryUriDisplayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
    }
    return uri.lastPathSegment?.substringAfterLast('/') ?: "screenshot.png"
}

private fun buildUriMultipart(
    context: Context,
    uri: Uri,
    fileName: String,
): MultipartBody.Part? = runCatching {
    val mime = context.contentResolver.getType(uri) ?: "image/png"
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    MultipartBody.Part.createFormData(
        "file",
        fileName,
        bytes.toRequestBody(mime.toMediaTypeOrNull()),
    )
}.getOrNull()

private fun captureRecentLogcat(): String = runCatching {
    val process = ProcessBuilder("logcat", "-d", "-t", "200")
        .redirectErrorStream(true)
        .start()
    val raw = process.inputStream.bufferedReader().use { it.readText() }
    if (raw.length > MAX_LOG_BYTES) raw.takeLast(MAX_LOG_BYTES) else raw
}.getOrDefault("")
