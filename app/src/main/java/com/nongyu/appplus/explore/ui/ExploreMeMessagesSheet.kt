package com.nongyu.appplus.explore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.MessageDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ExploreMeMessagesSheet(
    uiScale: Float,
    isNight: Boolean,
    onUnreadChanged: (Int) -> Unit,
    onSwitchToFriends: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors

    val bg = if (isNight) Color(0xFF0E1412) else Color(0xFFF4F7F5)
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB)
    val dangerColor = if (isNight) Color(0xFFF87171) else Color(0xFFDC2626)

    var messages by remember { mutableStateOf<List<MessageDto>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val api = NetHolder.messages(context)
            val listResp = runCatching { api.list(limit = 50) }.getOrNull()
            val countResp = runCatching { api.unreadCount() }.getOrNull()
            withContext(Dispatchers.Main) {
                if (listResp?.isSuccessful == true) {
                    val items = listResp.body()?.items.orEmpty()
                    messages = items
                    val count = if (countResp?.isSuccessful == true) {
                        countResp.body()?.count ?: items.count { it.readAt.isNullOrBlank() }
                    } else {
                        items.count { it.readAt.isNullOrBlank() }
                    }
                    unreadCount = count
                    onUnreadChanged(count)
                    errorMessage = null
                } else {
                    errorMessage = "暂时无法加载站内信息"
                }
                isLoading = false
            }
        }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg)
                    .border(1.dp, cardBorder)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_me_back),
                        contentDescription = "返回",
                        tint = titleColor,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Text(
                    text = "信息",
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                if (unreadCount > 0) {
                    Text(
                        text = "全部已读",
                        color = accent,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.12f))
                            .clickable {
                                scope.launch(Dispatchers.IO) {
                                    val ok = runCatching {
                                        NetHolder.messages(context).markAllRead().isSuccessful
                                    }.getOrDefault(false)
                                    withContext(Dispatchers.Main) {
                                        if (ok) {
                                            messages = messages.map {
                                                if (it.readAt.isNullOrBlank()) it.copy(readAt = "read") else it
                                            }
                                            unreadCount = 0
                                            onUnreadChanged(0)
                                            showTextToast(context, "已全部标为已读", uiScale = uiScale)
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
                if (onSwitchToFriends != null) {
                    // 右侧单按钮切换：当前为「信息」，显示 XML 矢量图「朋友」按钮
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(cardSoftBg)
                            .border(1.dp, cardBorder, CircleShape)
                            .clickable(onClick = onSwitchToFriends),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_me_friends),
                            contentDescription = "切换到朋友",
                            tint = titleColor,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "加载信息中...",
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    errorMessage != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    messages.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "暂无站内信息",
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    else -> {
                        messages.forEach { msg ->
                            val isUnread = msg.readAt.isNullOrBlank()
                            val msgId = msg.id ?: 0L
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(
                                        1.dp,
                                        if (isUnread) blueColor.copy(alpha = 0.45f) else cardBorder,
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable {
                                        if (isUnread && msgId > 0L) {
                                            scope.launch(Dispatchers.IO) {
                                                val ok = runCatching {
                                                    NetHolder.messages(context).markRead(msgId).isSuccessful
                                                }.getOrDefault(false)
                                                if (ok) {
                                                    withContext(Dispatchers.Main) {
                                                        messages = messages.map {
                                                            if (it.id == msgId) it.copy(readAt = "read") else it
                                                        }
                                                        val nextUnread = (unreadCount - 1).coerceAtLeast(0)
                                                        unreadCount = nextUnread
                                                        onUnreadChanged(nextUnread)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    if (isUnread) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(dangerColor),
                                        )
                                    }
                                    Text(
                                        text = msg.title?.ifBlank { "系统信息" }.orEmpty().ifBlank { "系统信息" },
                                        color = titleColor,
                                        fontSize = (13.5f * uiScale).sp,
                                        fontWeight = if (isUnread) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (msgId > 0L) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_composer_close),
                                            contentDescription = "删除消息",
                                            tint = subColor,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    scope.launch(Dispatchers.IO) {
                                                        val ok = runCatching {
                                                            NetHolder.messages(context).delete(msgId).isSuccessful
                                                        }.getOrDefault(false)
                                                        if (ok) {
                                                            withContext(Dispatchers.Main) {
                                                                messages = messages.filterNot { it.id == msgId }
                                                                if (isUnread) {
                                                                    val nextUnread = (unreadCount - 1).coerceAtLeast(0)
                                                                    unreadCount = nextUnread
                                                                    onUnreadChanged(nextUnread)
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                        )
                                    }
                                }
                                if (!msg.body.isNullOrBlank()) {
                                    Text(
                                        text = msg.body.trim(),
                                        color = subColor,
                                        fontSize = (12f * uiScale).sp,
                                        lineHeight = (17f * uiScale).sp,
                                    )
                                }
                                Spacer(Modifier.height(1.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = msg.sourceDomain?.takeIf { it.isNotBlank() }
                                            ?: msg.kind?.takeIf { it.isNotBlank() }
                                            ?: "站内信",
                                        color = accent,
                                        fontSize = (10.5f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = msg.createdAt.orEmpty().take(16).replace("T", " "),
                                        color = subColor.copy(alpha = 0.8f),
                                        fontSize = (10.5f * uiScale).sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
