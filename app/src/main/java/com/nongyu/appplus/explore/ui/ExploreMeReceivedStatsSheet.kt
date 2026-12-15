package com.nongyu.appplus.explore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.UserAvatar
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.PostDto
import com.nongyu.appplus.net.model.ReceivedInteractionItemDto
import com.nongyu.appplus.net.model.ReceivedSummaryDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class ReceivedStatsKind(val label: String, val iconRes: Int) {
    LIKES("获赞", R.drawable.ic_me_heart),
    FAVORITES("被收藏", R.drawable.ic_me_star),
    VIEWS("被浏览", R.drawable.ic_me_eye),
}

private data class WorkbenchPostGroup(
    val postId: Long,
    val title: String,
    val board: String,
    val dateLabel: String,
    val count: Int,
    val actors: List<ReceivedInteractionItemDto>,
)

/**
 * 作品工作台详情子页面（获赞 / 被收藏 / 被浏览）。
 */
@Composable
internal fun ExploreMeReceivedStatsSheet(
    kind: ReceivedStatsKind,
    posts: List<PostDto>,
    totalLikes: Int,
    totalFavorites: Int,
    totalViews: Int,
    uiScale: Float,
    isNight: Boolean,
    onSelectKind: (ReceivedStatsKind) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = NongyuTheme.colors
    val bg = if (isNight) Color(0xFF0E1412) else Color(0xFFF4F7F5)
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val roseColor = if (isNight) Color(0xFFFB7185) else Color(0xFFE11D48)
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val activeColor = when (kind) {
        ReceivedStatsKind.LIKES -> roseColor
        ReceivedStatsKind.FAVORITES -> amberColor
        ReceivedStatsKind.VIEWS -> blueColor
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var summary by remember { mutableStateOf<ReceivedSummaryDto?>(null) }
    var interactionItems by remember { mutableStateOf<List<ReceivedInteractionItemDto>>(emptyList()) }
    var isLoadingInteractions by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        summary = withContext(Dispatchers.IO) {
            runCatching { NetHolder.posts(context).receivedSummary().body() }.getOrNull()
        }
    }

    LaunchedEffect(kind) {
        if (kind == ReceivedStatsKind.VIEWS) {
            interactionItems = emptyList()
            isLoadingInteractions = false
            return@LaunchedEffect
        }
        isLoadingInteractions = true
        val typeParam = if (kind == ReceivedStatsKind.LIKES) "like" else "favorite"
        interactionItems = withContext(Dispatchers.IO) {
            runCatching {
                NetHolder.posts(context).receivedInteractions(type = typeParam, limit = 100).body()?.items
            }.getOrNull().orEmpty()
        }
        isLoadingInteractions = false
    }

    val postGroups = remember(kind, posts, interactionItems) {
        if (kind == ReceivedStatsKind.VIEWS) {
            posts.filter { it.clickCount > 0 }
                .sortedByDescending { it.clickCount }
                .map { p ->
                    val title = p.title?.trim().orEmpty().ifBlank {
                        p.body.orEmpty().trim().lineSequence().firstOrNull()?.take(28).orEmpty().ifBlank { "无标题帖子" }
                    }
                    WorkbenchPostGroup(
                        postId = p.id ?: 0L,
                        title = title,
                        board = p.board.orEmpty().ifBlank { "动态" },
                        dateLabel = p.publishedAt.orEmpty().take(10),
                        count = p.clickCount,
                        actors = emptyList(),
                    )
                }
        } else {
            val byPost = interactionItems.groupBy { it.post.id }
            val result = mutableListOf<WorkbenchPostGroup>()
            val seenIds = mutableSetOf<Long>()

            byPost.forEach { (pid, rows) ->
                seenIds.add(pid)
                val firstPost = rows.first().post
                val matchedDto = posts.firstOrNull { it.id == pid }
                val count = matchedDto?.let {
                    if (kind == ReceivedStatsKind.LIKES) it.likeCount else it.favoriteCount
                } ?: rows.size
                result.add(
                    WorkbenchPostGroup(
                        postId = pid,
                        title = firstPost.title.ifBlank { "无标题帖子" },
                        board = firstPost.board.ifBlank { "动态" },
                        dateLabel = rows.first().createdAt.take(10),
                        count = count,
                        actors = rows,
                    ),
                )
            }

            posts.forEach { p ->
                val pid = p.id ?: return@forEach
                if (pid in seenIds) return@forEach
                val count = if (kind == ReceivedStatsKind.LIKES) p.likeCount else p.favoriteCount
                if (count > 0) {
                    val title = p.title?.trim().orEmpty().ifBlank {
                        p.body.orEmpty().trim().lineSequence().firstOrNull()?.take(28).orEmpty().ifBlank { "无标题帖子" }
                    }
                    result.add(
                        WorkbenchPostGroup(
                            postId = pid,
                            title = title,
                            board = p.board.orEmpty().ifBlank { "动态" },
                            dateLabel = p.publishedAt.orEmpty().take(10),
                            count = count,
                            actors = emptyList(),
                        ),
                    )
                }
            }

            result.sortedByDescending { it.count }
        }
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {},
            )
            .padding(top = statusTop),
    ) {
        // 顶栏：返回 + 作品工作台 + 右上角 XML 图标切换
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_me_back),
                        contentDescription = "返回",
                        tint = titleColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = "作品工作台",
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardSoftBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ReceivedStatsKind.entries.forEach { tab ->
                    val selected = tab == kind
                    val tint = when (tab) {
                        ReceivedStatsKind.LIKES -> roseColor
                        ReceivedStatsKind.FAVORITES -> amberColor
                        ReceivedStatsKind.VIEWS -> blueColor
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) cardBg else Color.Transparent)
                            .clickable { if (!selected) onSelectKind(tab) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = tab.label,
                            tint = if (selected) tint else subColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 4.dp,
                bottom = navBottom + 88.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 今日获赞 / 今日被收藏 / 今日浏览概览卡片
            item {
                val displayLikes = summary?.totalLikes ?: totalLikes
                val displayFavorites = summary?.totalFavorites ?: totalFavorites
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TodaySummaryTile(
                        title = "今日获赞",
                        todayText = summary?.todayLikes?.toString() ?: "--",
                        totalText = "累计 $displayLikes",
                        accentColor = roseColor,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        highlighted = kind == ReceivedStatsKind.LIKES,
                        onClick = { onSelectKind(ReceivedStatsKind.LIKES) },
                        modifier = Modifier.weight(1f),
                    )
                    TodaySummaryTile(
                        title = "今日收藏",
                        todayText = summary?.todayFavorites?.toString() ?: "--",
                        totalText = "累计 $displayFavorites",
                        accentColor = amberColor,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        highlighted = kind == ReceivedStatsKind.FAVORITES,
                        onClick = { onSelectKind(ReceivedStatsKind.FAVORITES) },
                        modifier = Modifier.weight(1f),
                    )
                    TodaySummaryTile(
                        title = "累计浏览",
                        todayText = totalViews.toString(),
                        totalText = "全站点击",
                        accentColor = blueColor,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        highlighted = kind == ReceivedStatsKind.VIEWS,
                        onClick = { onSelectKind(ReceivedStatsKind.VIEWS) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 2. 关注你的用户卡片
            item {
                val watchers = summary?.watchers.orEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "最近关注你的用户",
                        color = titleColor,
                        fontSize = (14f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (watchers.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardSoftBg)
                                .padding(12.dp),
                        ) {
                            Text(
                                text = "暂无近期关注与互动用户记录",
                                color = subColor,
                                fontSize = (12f * uiScale).sp,
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            watchers.take(10).forEach { w ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardSoftBg)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    UserAvatar(
                                        avatarUrl = w.avatarUrl,
                                        userId = w.userId,
                                        clickAble = !w.anonymous && w.userId != null,
                                        size = 34.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = w.nickname.ifBlank { "用户" },
                                            color = titleColor,
                                            fontSize = (13f * uiScale).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "互动 ${w.interactionCount} 次",
                                            color = subColor,
                                            fontSize = (11f * uiScale).sp,
                                        )
                                    }
                                    Text(
                                        text = w.lastInteractedAt.take(10),
                                        color = subColor,
                                        fontSize = (11f * uiScale).sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. 作品卡片列表
            item {
                Text(
                    text = when (kind) {
                        ReceivedStatsKind.LIKES -> "获赞作品与点赞用户（${postGroups.size}）"
                        ReceivedStatsKind.FAVORITES -> "被收藏作品与收藏用户（${postGroups.size}）"
                        ReceivedStatsKind.VIEWS -> "被浏览作品明细（${postGroups.size}）"
                    },
                    color = subColor,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 2.dp, start = 2.dp),
                )
            }

            if (isLoadingInteractions && postGroups.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "正在加载...",
                            color = subColor,
                            fontSize = (12.5f * uiScale).sp,
                        )
                    }
                }
            } else if (postGroups.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "暂无${kind.label}作品记录",
                            color = subColor,
                            fontSize = (12.5f * uiScale).sp,
                        )
                    }
                }
            } else {
                items(postGroups, key = { "${kind.name}_${it.postId}" }) { group ->
                    ReceivedPostInteractionCard(
                        group = group,
                        kind = kind,
                        accentColor = activeColor,
                        cardBg = cardBg,
                        cardSoftBg = cardSoftBg,
                        cardBorder = cardBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodaySummaryTile(
    title: String,
    todayText: String,
    totalText: String,
    accentColor: Color,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) accentColor else cardBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = title,
            color = subColor,
            fontSize = (11.5f * uiScale).sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = todayText,
            color = titleColor,
            fontSize = (20f * uiScale).sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = totalText,
            color = accentColor,
            fontSize = (11f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ReceivedPostInteractionCard(
    group: WorkbenchPostGroup,
    kind: ReceivedStatsKind,
    accentColor: Color,
    cardBg: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = group.title,
                    color = titleColor,
                    fontSize = (14f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${group.board} · ${group.dateLabel}",
                    color = subColor,
                    fontSize = (11f * uiScale).sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${kind.label} ${group.count}",
                    color = accentColor,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (kind == ReceivedStatsKind.VIEWS) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardSoftBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "累计被浏览 ${group.count} 次",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                )
            }
        } else if (group.actors.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardSoftBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "已${kind.label} ${group.count} 次（暂无可展示的用户明细）",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                group.actors.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardSoftBg)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UserAvatar(
                            avatarUrl = item.actor.avatarUrl,
                            userId = item.actor.userId,
                            clickAble = !item.anonymous && item.actor.userId != null,
                            size = 28.dp,
                        )
                        Text(
                            text = item.actor.nickname.ifBlank { "用户" },
                            color = titleColor,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = item.createdAt.take(10),
                            color = subColor,
                            fontSize = (11f * uiScale).sp,
                        )
                    }
                }
            }
        }
    }
}
