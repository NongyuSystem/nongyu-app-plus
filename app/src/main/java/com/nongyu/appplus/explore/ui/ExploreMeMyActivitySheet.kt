package com.nongyu.appplus.explore.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.nongyu.appplus.net.model.MyCommentItemDto
import com.nongyu.appplus.net.model.MyReactionItemDto
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.profile.data.AvatarImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 发起侧「我的互动」列表的三个模式。 */
internal enum class MyActivityMode(val label: String, val iconRes: Int) {
    MY_LIKES("我的点赞", R.drawable.ic_me_heart),
    MY_FAVORITES("我的收藏", R.drawable.ic_me_star),
    MY_COMMENTS("我的评论", R.drawable.ic_me_message),
}

private sealed interface MyActivityFetchResult {
    data class Reactions(val items: List<MyReactionItemDto>, val next: String?) : MyActivityFetchResult
    data class Comments(val items: List<MyCommentItemDto>, val next: String?) : MyActivityFetchResult
    data class Error(val message: String) : MyActivityFetchResult
}

private data class MyActivityPageState(
    val reactions: List<MyReactionItemDto> = emptyList(),
    val comments: List<MyCommentItemDto> = emptyList(),
    val next: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val errorMessage: String? = null,
)

private suspend fun fetchMyActivity(
    context: Context,
    mode: MyActivityMode,
    cursor: String?,
): MyActivityFetchResult = withContext(Dispatchers.IO) {
    runCatching {
        val api = NetHolder.posts(context)
        when (mode) {
            MyActivityMode.MY_LIKES, MyActivityMode.MY_FAVORITES -> {
                val type = if (mode == MyActivityMode.MY_LIKES) "like" else "favorite"
                val response = api.myReactions(type = type, cursor = cursor)
                if (!response.isSuccessful) {
                    MyActivityFetchResult.Error(NetJson.backendErrorMessage(response) ?: "加载失败，请重试")
                } else {
                    val body = response.body()
                    if (body == null) {
                        MyActivityFetchResult.Error("加载失败，请重试")
                    } else {
                        MyActivityFetchResult.Reactions(
                            items = body.items,
                            next = body.next?.takeIf { it.isNotBlank() },
                        )
                    }
                }
            }
            MyActivityMode.MY_COMMENTS -> {
                val response = api.myComments(cursor = cursor)
                if (!response.isSuccessful) {
                    MyActivityFetchResult.Error(NetJson.backendErrorMessage(response) ?: "加载失败，请重试")
                } else {
                    val body = response.body()
                    if (body == null) {
                        MyActivityFetchResult.Error("加载失败，请重试")
                    } else {
                        MyActivityFetchResult.Comments(
                            items = body.items,
                            next = body.next?.takeIf { it.isNotBlank() },
                        )
                    }
                }
            }
        }
    }.getOrElse { MyActivityFetchResult.Error("加载失败，请重试") }
}

/**
 * 发起侧「我的互动」列表页：我的点赞 / 我的收藏 / 我的评论。
 *
 * 数据来自 `GET posts/me/reactions` 与 `GET posts/me/comments`，`next` 原样回传给下一页 `cursor`。
 * 行点击打开帖子详情；自己的评论支持调用 `DELETE posts/:id/replies/:replyId` 删除并移除该行。
 */
@Composable
internal fun ExploreMeMyActivitySheet(
    mode: MyActivityMode,
    uiScale: Float,
    isNight: Boolean,
    onSelectMode: (MyActivityMode) -> Unit,
    onOpenPost: (Long) -> Unit,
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
    val roseColor = if (isNight) Color(0xFFFB7185) else Color(0xFFE11D48)
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val activeColor = when (mode) {
        MyActivityMode.MY_LIKES -> roseColor
        MyActivityMode.MY_FAVORITES -> amberColor
        MyActivityMode.MY_COMMENTS -> blueColor
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var state by remember { mutableStateOf(MyActivityPageState()) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(mode, reloadNonce) {
        state = MyActivityPageState(loading = true)
        when (val result = fetchMyActivity(context, mode, cursor = null)) {
            is MyActivityFetchResult.Reactions -> state = MyActivityPageState(
                reactions = result.items,
                next = result.next,
            )
            is MyActivityFetchResult.Comments -> state = MyActivityPageState(
                comments = result.items,
                next = result.next,
            )
            is MyActivityFetchResult.Error -> state = MyActivityPageState(errorMessage = result.message)
        }
    }

    val loadMore: () -> Unit = {
        val current = state
        val cursor = current.next
        if (!current.loading && !current.loadingMore && cursor != null) {
            scope.launch {
                state = state.copy(loadingMore = true, errorMessage = null)
                when (val result = fetchMyActivity(context, mode, cursor = cursor)) {
                    is MyActivityFetchResult.Reactions -> state = state.copy(
                        reactions = state.reactions + result.items,
                        next = result.next,
                        loadingMore = false,
                    )
                    is MyActivityFetchResult.Comments -> state = state.copy(
                        comments = state.comments + result.items,
                        next = result.next,
                        loadingMore = false,
                    )
                    is MyActivityFetchResult.Error -> state = state.copy(
                        loadingMore = false,
                        errorMessage = result.message,
                    )
                }
            }
        }
    }

    val deleteComment: (MyCommentItemDto) -> Unit = { item ->
        if (item.isMine && item.id > 0L && item.postId > 0L) {
            scope.launch {
                val error = withContext(Dispatchers.IO) {
                    runCatching {
                        val response = NetHolder.posts(context).deleteReply(item.postId, item.id)
                        if (response.isSuccessful) null else NetJson.backendErrorMessage(response) ?: "删除失败"
                    }.getOrElse { "删除失败" }
                }
                if (error == null) {
                    state = state.copy(
                        comments = state.comments.filterNot {
                            it.id == item.id && it.postId == item.postId
                        },
                    )
                    showTextToast(context, "已删除评论", uiScale = uiScale)
                } else {
                    showTextToast(context, error, uiScale = uiScale)
                }
            }
        }
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .padding(top = statusTop),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                text = "我的互动",
                color = titleColor,
                fontSize = (16f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(cardSoftBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MyActivityMode.entries.forEach { tab ->
                val selected = tab == mode
                val tint = when (tab) {
                    MyActivityMode.MY_LIKES -> roseColor
                    MyActivityMode.MY_FAVORITES -> amberColor
                    MyActivityMode.MY_COMMENTS -> blueColor
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) cardBg else Color.Transparent)
                        .clickable { if (!selected) onSelectMode(tab) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(tab.iconRes),
                        contentDescription = tab.label,
                        tint = if (selected) tint else subColor,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) tint else subColor,
                        fontSize = (11.5f * uiScale).sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 8.dp,
                bottom = navBottom + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val rowCount = if (mode == MyActivityMode.MY_COMMENTS) {
                state.comments.size
            } else {
                state.reactions.size
            }
            when {
                state.loading -> {
                    item { MyActivityStatusCard("正在加载...", cardBg, cardBorder, subColor, uiScale) }
                }
                state.errorMessage != null && rowCount == 0 -> {
                    item {
                        MyActivityStatusCard(
                            text = state.errorMessage ?: "加载失败，请重试",
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            subColor = subColor,
                            uiScale = uiScale,
                            actionLabel = "重试",
                            onAction = { reloadNonce++ },
                        )
                    }
                }
                rowCount == 0 -> {
                    item { MyActivityStatusCard("暂无${mode.label}记录", cardBg, cardBorder, subColor, uiScale) }
                }
                else -> {
                    if (mode == MyActivityMode.MY_COMMENTS) {
                        items(state.comments, key = { "comment_${it.id}_${it.postId}" }) { entry ->
                            MyCommentRow(
                                item = entry,
                                accentColor = activeColor,
                                roseColor = roseColor,
                                cardBg = cardBg,
                                cardSoftBg = cardSoftBg,
                                cardBorder = cardBorder,
                                titleColor = titleColor,
                                subColor = subColor,
                                isNight = isNight,
                                uiScale = uiScale,
                                onOpenPost = { onOpenPost(entry.postId) },
                                onDelete = { deleteComment(entry) },
                            )
                        }
                    } else {
                        items(state.reactions, key = { "reaction_${it.id}_${it.post.id}" }) { entry ->
                            MyReactionRow(
                                item = entry,
                                accentColor = activeColor,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                titleColor = titleColor,
                                subColor = subColor,
                                isNight = isNight,
                                uiScale = uiScale,
                                onOpenPost = { onOpenPost(entry.post.id) },
                            )
                        }
                    }
                    if (state.next != null) {
                        item {
                            MyActivityStatusCard(
                                text = if (state.loadingMore) "正在加载更多..." else "加载更多",
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                subColor = if (state.loadingMore) subColor else activeColor,
                                uiScale = uiScale,
                                actionLabel = if (state.loadingMore) null else "点击加载",
                                onAction = loadMore,
                            )
                        }
                    }
                    if (state.errorMessage != null) {
                        item {
                            Text(
                                text = state.errorMessage ?: "",
                                color = roseColor,
                                fontSize = (11.5f * uiScale).sp,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyActivityStatusCard(
    text: String,
    cardBg: Color,
    cardBorder: Color,
    subColor: Color,
    uiScale: Float,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .then(if (actionLabel != null) Modifier.clickable(onClick = onAction) else Modifier)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = if (actionLabel != null) "$text · $actionLabel" else text,
            color = subColor,
            fontSize = (12.5f * uiScale).sp,
        )
    }
}

@Composable
private fun MyReactionRow(
    item: MyReactionItemDto,
    accentColor: Color,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    isNight: Boolean,
    uiScale: Float,
    onOpenPost: () -> Unit,
) {
    val post = item.post
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenPost)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MyActivityCoverThumb(url = post.coverUrl, isNight = isNight, cardBorder = cardBorder, uiScale = uiScale)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = post.title.ifBlank { "无标题帖子" },
                color = titleColor,
                fontSize = (13.5f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${post.board.ifBlank { "动态" }} · ${item.createdAt.take(10)}",
                color = subColor,
                fontSize = (11f * uiScale).sp,
                maxLines = 1,
            )
            Text(
                text = "赞 ${post.likeCount} · 藏 ${post.favoriteCount} · 评 ${post.replyCount}",
                color = accentColor,
                fontSize = (11f * uiScale).sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MyCommentRow(
    item: MyCommentItemDto,
    accentColor: Color,
    roseColor: Color,
    cardBg: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    isNight: Boolean,
    uiScale: Float,
    onOpenPost: () -> Unit,
    onDelete: () -> Unit,
) {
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
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenPost),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MyActivityCoverThumb(url = item.post.coverUrl, isNight = isNight, cardBorder = cardBorder, uiScale = uiScale)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = item.post.title.ifBlank { "无标题帖子" },
                    color = titleColor,
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.post.board.ifBlank { "动态" }} · ${item.publishedAt.take(10)}",
                    color = subColor,
                    fontSize = (11f * uiScale).sp,
                    maxLines = 1,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_me_chevron),
                contentDescription = "打开帖子",
                tint = subColor,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = item.body,
            color = titleColor,
            fontSize = (12.5f * uiScale).sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(cardSoftBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (item.parentReplyId > 0L) {
                Text(
                    text = "回复评论 #${item.parentReplyId}",
                    color = accentColor,
                    fontSize = (11f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "赞 ${item.likeCount}",
                color = subColor,
                fontSize = (11f * uiScale).sp,
            )
            Spacer(Modifier.weight(1f))
            if (item.isMine) {
                Text(
                    text = "删除",
                    color = roseColor,
                    fontSize = (11.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onDelete),
                )
            }
        }
    }
}

@Composable
private fun MyActivityCoverThumb(
    url: String,
    isNight: Boolean,
    cardBorder: Color,
    uiScale: Float,
) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        if (url.isBlank()) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            AvatarImageLoader.load(
                context,
                url,
                maxPx = AvatarImageLoader.CHAT_THUMB_MAX_PX,
            )?.asImageBitmap()
        }
    }
    val loaded = bitmap
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0))
            .border(1.dp, cardBorder, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = "帖子封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = "帖",
                color = if (isNight) Color(0xFF9EB0A5) else Color(0xFF6B7A72),
                fontSize = (12f * uiScale).sp,
            )
        }
    }
}
