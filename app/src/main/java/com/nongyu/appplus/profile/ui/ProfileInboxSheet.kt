package com.nongyu.appplus.profile.ui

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.data.SchoolAnnouncementRepository
import com.nongyu.appplus.profile.model.SchoolAnnouncementView

private sealed interface InboxUiState {
    data object Loading : InboxUiState
    data class Loaded(val items: List<SchoolAnnouncementView>) : InboxUiState
    data class Error(val message: String) : InboxUiState
}

/**
 * 第 12 步：「信息」校内通知与公告页（复用 ProfileSubpageScaffold 与 SchoolAnnouncementRepository）。
 */
@Composable
fun ProfileInboxSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repo = remember(context) { SchoolAnnouncementRepository(NetHolder.announcements(context)) }
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var state by remember { mutableStateOf<InboxUiState>(InboxUiState.Loading) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible, refreshKey) {
        if (visible) {
            state = InboxUiState.Loading
            state = when (val res = repo.load(System.currentTimeMillis())) {
                is SchoolAnnouncementRepository.Result.Success -> InboxUiState.Loaded(res.items)
                is SchoolAnnouncementRepository.Result.Failure -> InboxUiState.Error(res.message)
            }
        }
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "信息",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "校内通知与公告",
                color = subColor,
                fontSize = (13f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(cardBg)
                    .border(1.dp, cardBorder, CircleShape)
                    .clickable { refreshKey++ },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_about_update),
                    contentDescription = "刷新",
                    tint = accent,
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                // 底部避让由 ProfileSubpageScaffold 统一负责
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val cur = state) {
                InboxUiState.Loading -> {
                    InboxStatusCard(
                        title = "正在加载校内信息…",
                        subtitle = "正在同步当前生效的公告与通知",
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                    )
                }
                is InboxUiState.Error -> {
                    InboxStatusCard(
                        title = "暂未获取到校内信息",
                        subtitle = cur.message,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        actionLabel = "点击重试",
                        accent = accent,
                        onAction = { refreshKey++ },
                    )
                }
                is InboxUiState.Loaded -> {
                    if (cur.items.isEmpty()) {
                        InboxStatusCard(
                            title = "暂无校内通知",
                            subtitle = "当前没有生效中的校内公告，有新通知时会在这里展示。",
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            titleColor = titleColor,
                            subColor = subColor,
                            uiScale = uiScale,
                        )
                    } else {
                        cur.items.forEach { item ->
                            AnnouncementCard(
                                item = item,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                titleColor = titleColor,
                                subColor = subColor,
                                accent = accent,
                                uiScale = uiScale,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementCard(
    item: SchoolAnnouncementView,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(1.dp, if (item.pinned) accent.copy(alpha = 0.45f) else cardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (item.pinned) {
                Text(
                    text = "置顶",
                    color = Color.White,
                    fontSize = (10f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(
                text = item.title,
                color = titleColor,
                fontSize = (14.5f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
        }
        if (item.body.isNotBlank()) {
            Text(
                text = item.body,
                color = subColor,
                fontSize = (13f * uiScale).sp,
                lineHeight = (19f * uiScale).sp,
            )
        }
        val timeText = item.publishedAt?.takeIf { it.isNotBlank() }
        if (timeText != null) {
            Text(
                text = timeText,
                color = subColor.copy(alpha = 0.78f),
                fontSize = (11f * uiScale).sp,
            )
        }
    }
}

@Composable
private fun InboxStatusCard(
    title: String,
    subtitle: String,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
    actionLabel: String? = null,
    accent: Color = Color.Unspecified,
    onAction: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(1.dp, cardBorder, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = (14.5f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            color = subColor,
            fontSize = (12.5f * uiScale).sp,
            lineHeight = (18f * uiScale).sp,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = actionLabel,
                color = accent,
                fontSize = (13f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}
