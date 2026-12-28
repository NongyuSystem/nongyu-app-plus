package com.nongyu.appplus.school.ui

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
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.TaskAckRequest
import com.nongyu.appplus.net.model.TaskBoardItemDto
import com.nongyu.appplus.net.model.TaskBoardResponse
import com.nongyu.appplus.net.model.TaskRecipesResponse
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.school.data.LearningPlatformRepository
import com.nongyu.appplus.school.logic.TaskTimeFormat
import com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
import com.nongyu.appplus.webvpn.model.WebVpnTrigger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 课程学习平台（EOL 任务板）根页面。
 *
 * SSOT 页面码：`learning_platform`（深链 `nongyu://page/learning_platform`），
 * 入口为学务工作台的「课程学习平台」卡片与「平台任务」指标卡。
 * 只使用后端 `internal/school/tasks/` 已提供的真实接口，不含任何 mock 数据。
 */
@Composable
fun LearningPlatformScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF232A25) else Color(0xFFF4F8F6)
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var board by remember { mutableStateOf<TaskBoardResponse?>(null) }
    var recipes by remember { mutableStateOf<TaskRecipesResponse?>(null) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    var includeDismissed by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible, includeDismissed, refreshTick) {
        if (!visible) return@LaunchedEffect
        loading = true
        errorMsg = null
        syncMessage = null
        val snapshot = withContext(Dispatchers.IO) {
            LearningPlatformRepository(NetHolder.tasks(context)).load(includeDismissed)
        }
        board = snapshot.board
        recipes = snapshot.recipes
        errorMsg = snapshot.error
        syncMessage = snapshot.message
        loading = false
    }

    fun sendAck(action: String, taskKey: String) {
        scope.launch {
            val api = NetHolder.tasks(context)
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    api.ack(TaskAckRequest(op = "ack", action = action, taskKeys = listOf(taskKey)))
                }.getOrNull()
            }
            if (res?.isSuccessful == true) {
                showTextToast(context, if (action == "read") "已标记已读" else "已忽略该任务")
                refreshTick++
            } else {
                showTextToast(context, "操作失败：HTTP ${res?.code() ?: "网络异常"}")
            }
        }
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "课程学习平台",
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
            // 顶部汇总卡片
            val summary = board?.summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SummaryStatCard("全部任务", summary?.total?.toString() ?: "—", cardBg, cardBorder, titleColor, subColor, Modifier.weight(1f))
                SummaryStatCard("未提交", summary?.unsubmitted?.toString() ?: "—", cardBg, cardBorder, accent, subColor, Modifier.weight(1f))
                SummaryStatCard("未读", summary?.unread?.toString() ?: "—", cardBg, cardBorder, titleColor, subColor, Modifier.weight(1f))
            }

            // 同步状态与配方状态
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
                    Text("同步水位", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
                    Text(
                        text = if (loading) "加载中..." else "刷新",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !loading) { refreshTick++ }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                val syncState = board?.syncState
                val lastSyncText = TaskTimeFormat.format(syncState?.lastSyncAt).ifBlank { "尚未同步" }
                Text(
                    text = "上次同步：$lastSyncText${if (syncState?.stale == true) "（数据可能过期）" else ""}",
                    fontSize = 12.sp,
                    color = subColor,
                )
                recipes?.let { r ->
                    val recipeText = buildString {
                        append(if (r.needSync) "需要同步" else "暂不需要同步")
                        when (r.session) {
                            "ok" -> append(" · WebVPN 已连接")
                            "unavailable" -> append(" · WebVPN 未登录")
                        }
                        if (!r.reason.isNullOrBlank()) append(" · ${r.reason}")
                    }
                    Text(
                        text = recipeText,
                        fontSize = 11.sp,
                        color = subColor,
                    )
                }
                if (!syncMessage.isNullOrBlank()) {
                    Text(
                        text = syncMessage.orEmpty(),
                        fontSize = 11.sp,
                        color = accent,
                    )
                }
                val webVpnNeeded = recipes?.let { it.needSync && it.session != "ok" } == true ||
                    syncMessage?.contains("WebVPN") == true
                if (webVpnNeeded) {
                    Text(
                        text = "去登录 WebVPN",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
                            }
                            .padding(vertical = 4.dp, horizontal = 6.dp),
                    )
                }
                val nearestDeadline = TaskTimeFormat.format(summary?.nearestDeadline)
                if (nearestDeadline.isNotBlank()) {
                    Text(
                        text = "最近截止：$nearestDeadline",
                        fontSize = 12.sp,
                        color = accent,
                    )
                }
            }

            // 筛选栏（本地按 status 过滤；includeDismissed 传给后端）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChipItem("全部", statusFilter == null, accent, cardBg, cardBorder, titleColor) { statusFilter = null }
                FilterChipItem("未提交", statusFilter == "unsubmitted", accent, cardBg, cardBorder, titleColor) { statusFilter = "unsubmitted" }
                FilterChipItem("已提交", statusFilter == "submitted", accent, cardBg, cardBorder, titleColor) { statusFilter = "submitted" }
                FilterChipItem("已锁定", statusFilter == "locked", accent, cardBg, cardBorder, titleColor) { statusFilter = "locked" }
                FilterChipItem("含已忽略", includeDismissed, accent, cardBg, cardBorder, titleColor) { includeDismissed = !includeDismissed }
            }

            if (errorMsg != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                ) {
                    Text(errorMsg.orEmpty(), fontSize = 13.sp, color = Color(0xFFD9534F))
                }
            }

            val allItems = board?.items.orEmpty()
            val filtered = remember(allItems, statusFilter) {
                if (statusFilter == null) allItems else allItems.filter { it.status == statusFilter }
            }

            if (!loading && errorMsg == null && filtered.isEmpty()) {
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
                        text = if (allItems.isEmpty()) "暂无任务，请刷新同步；若仍未出现，请检查 WebVPN 登录" else "当前筛选下暂无任务",
                        fontSize = 13.sp,
                        color = subColor,
                    )
                }
            } else {
                filtered.forEach { item ->
                    TaskBoardItemCard(
                        item = item,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        accent = accent,
                        onMarkRead = { sendAck("read", item.taskKey) },
                        onDismissTask = { sendAck("dismiss", item.taskKey) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    bg: Color,
    border: Color,
    valueColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = valueColor)
        Text(label, fontSize = 11.sp, color = labelColor)
    }
}

@Composable
private fun FilterChipItem(
    label: String,
    selected: Boolean,
    accent: Color,
    bg: Color,
    border: Color,
    textColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) accent else bg)
            .border(1.dp, if (selected) accent else border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else textColor,
        )
    }
}

@Composable
private fun TaskBoardItemCard(
    item: TaskBoardItemDto,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    onMarkRead: () -> Unit,
    onDismissTask: () -> Unit,
) {
    val statusLabel = when (item.status) {
        "unsubmitted" -> "未提交"
        "submitted" -> "已提交"
        "locked" -> "已锁定"
        else -> item.status
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.courseName.ifBlank { "课程 ${item.classId}" },
                fontSize = 12.sp,
                color = accent,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = statusLabel,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (item.status == "unsubmitted") Color(0xFFD97706) else subColor,
            )
        }
        Text(
            text = item.taskName,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
        )
        Text(
            text = buildString {
                if (!item.taskType.isNullOrBlank()) append("${item.taskType} · ")
                append("截止：${TaskTimeFormat.format(item.deadline).ifBlank { "无" }}")
                if (item.isNew) append(" · 新")
            },
            fontSize = 11.sp,
            color = subColor,
        )
        if (!item.read || !item.dismissed) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!item.read) {
                    Text(
                        text = "标记已读",
                        fontSize = 12.sp,
                        color = accent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onMarkRead)
                            .padding(vertical = 2.dp, horizontal = 4.dp),
                    )
                }
                if (!item.dismissed) {
                    Text(
                        text = "忽略",
                        fontSize = 12.sp,
                        color = subColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismissTask)
                            .padding(vertical = 2.dp, horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
