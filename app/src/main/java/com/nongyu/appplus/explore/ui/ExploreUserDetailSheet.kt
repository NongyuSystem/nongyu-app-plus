package com.nongyu.appplus.explore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.LocalAvatarBitmapLoader
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.UserAvatar
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.OpenDirectBody
import com.nongyu.appplus.net.model.PublicProfileDto
import com.nongyu.appplus.net.model.SendFriendRequestBody
import com.nongyu.appplus.profile.data.AvatarImageLoader
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.state.PageNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreUserDetailSheet(
    userId: Long,
    initialAvatarUrl: String?,
    uiScale: Float,
    isNight: Boolean,
    onDismiss: () -> Unit,
    onOpenPost: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val bitmapLoader = LocalAvatarBitmapLoader.current

    val bg = if (isNight) Color(0xFF0E1412) else Color(0xFFF4F7F5)
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    val roseColor = if (isNight) Color(0xFFFB7185) else Color(0xFFE11D48)
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB)

    var profile by remember(userId) { mutableStateOf<PublicProfileDto?>(null) }
    var coverBitmap by remember(userId) { mutableStateOf<ImageBitmap?>(null) }
    var posts by remember(userId) { mutableStateOf<List<ExploreCardItem>>(emptyList()) }
    var nextCursor by remember(userId) { mutableStateOf<String?>(null) }
    var isLoading by remember(userId) { mutableStateOf(true) }
    var isLoadingMore by remember(userId) { mutableStateOf(false) }
    var tagsExpanded by remember(userId) { mutableStateOf(false) }
    var isSendingFriend by remember(userId) { mutableStateOf(false) }
    var friendRequested by remember(userId) { mutableStateOf(false) }

    LaunchedEffect(userId) {
        isLoading = true
        withContext(Dispatchers.IO) {
            val social = NetHolder.social(context)
            val postsApi = NetHolder.posts(context)
            val profResp = runCatching { social.getUserPublicProfile(userId) }.getOrNull()
            val profBody = if (profResp?.isSuccessful == true) profResp.body() else null
            val profErr = if (profBody != null) null else NetJson.backendErrorMessage(profResp)

            val postsResp = runCatching { postsApi.listPublicByAuthor(userId, limit = 20) }.getOrNull()
            val postsBody = if (postsResp?.isSuccessful == true) postsResp.body() else null
            val mapped = postsBody?.items.orEmpty().mapIndexed { idx, dto ->
                mapPostDtoToCardItem(dto, idx, "user_${userId}_post")
            }

            val loadedCover = profBody?.coverUrl?.takeIf { it.isNotBlank() }?.let { url ->
                AvatarImageLoader.load(
                    context,
                    url,
                    maxPx = AvatarImageLoader.COVER_MAX_PX,
                )?.asImageBitmap()
            }

            withContext(Dispatchers.Main) {
                profile = profBody
                coverBitmap = loadedCover
                posts = mapped
                nextCursor = postsBody?.next?.takeIf { it.isNotBlank() }
                isLoading = false
                if (profErr != null) {
                    showTextToast(context, profErr, uiScale = uiScale)
                }
            }
        }
    }

    val p = profile
    val nickname = p?.nickname?.ifBlank { "用户 $userId" } ?: "用户 $userId"
    val hasCoverPhoto = coverBitmap != null
    val coverForeground = if (hasCoverPhoto) Color.White else titleColor
    val coverSubForeground = if (hasCoverPhoto) Color.White.copy(alpha = 0.8f) else subColor

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            // 1. 封面区（与「我」同款）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(184.dp)
                    .background(if (isNight) Color(0xFF1E2923) else Color(0xFFEAF1EC)),
            ) {
                val cBmp = coverBitmap
                if (cBmp != null) {
                    Image(
                        bitmap = cBmp,
                        contentDescription = "封面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.24f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.52f),
                                    ),
                                ),
                            ),
                    )
                }

                // 顶部返回 + 加好友按钮
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pillBg = if (hasCoverPhoto) Color(0x660F1713) else cardSoftBg
                    val pillBorder = if (hasCoverPhoto) Color.White.copy(alpha = 0.24f) else cardBorder
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(pillBg)
                            .border(1.dp, pillBorder, CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_me_back),
                            contentDescription = "返回",
                            tint = coverForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    val isFriend = p?.isFriend == true
                    if (p?.anonymous != true) {
                        if (isFriend) {
                            var showFriendMenu by remember { mutableStateOf(false) }
                            var isOpeningChat by remember { mutableStateOf(false) }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accent)
                                        .clickable(enabled = !isOpeningChat) {
                                            isOpeningChat = true
                                            scope.launch {
                                                val (cid, err) = withContext(Dispatchers.IO) {
                                                    val resp = runCatching {
                                                        NetHolder.social(context).openDirectConversation(
                                                            OpenDirectBody(peerId = userId),
                                                        )
                                                    }.getOrNull()
                                                    if (resp?.isSuccessful == true) {
                                                        (resp.body()?.id ?: 0L) to null
                                                    } else {
                                                        0L to NetJson.backendErrorMessage(resp)
                                                    }
                                                }
                                                isOpeningChat = false
                                                if (cid > 0L) {
                                                    onDismiss()
                                                    PageNavigator.navigateTo(AppPageId.exploreMeChat(cid))
                                                } else {
                                                    err?.let { showTextToast(context, it, uiScale = uiScale) }
                                                }
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = if (isOpeningChat) "打开中..." else "发消息",
                                        color = Color.White,
                                        fontSize = (11.5f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                Box {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(pillBg)
                                            .border(1.dp, pillBorder, CircleShape)
                                            .clickable { showFriendMenu = true }
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "已是好友 ▾",
                                            color = coverForeground,
                                            fontSize = (11.5f * uiScale).sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showFriendMenu,
                                        onDismissRequest = { showFriendMenu = false },
                                        containerColor = cardBg,
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "删除好友",
                                                    color = Color(0xFFDC2626),
                                                    fontSize = (13f * uiScale).sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            },
                                            onClick = {
                                                showFriendMenu = false
                                                scope.launch {
                                                    val (ok, msg) = withContext(Dispatchers.IO) {
                                                        val resp = runCatching {
                                                            NetHolder.social(context).removeFriend(userId)
                                                        }.getOrNull()
                                                        if (resp?.isSuccessful == true) {
                                                            true to "已删除好友"
                                                        } else {
                                                            false to NetJson.backendErrorMessage(resp)
                                                        }
                                                    }
                                                    if (ok) {
                                                        profile = p?.copy(isFriend = false)
                                                    }
                                                    msg?.let { showTextToast(context, it, uiScale = uiScale) }
                                                }
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "拉黑用户",
                                                    color = Color(0xFFDC2626),
                                                    fontSize = (13f * uiScale).sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            },
                                            onClick = {
                                                showFriendMenu = false
                                                scope.launch {
                                                    val (ok, msg) = withContext(Dispatchers.IO) {
                                                        val resp = runCatching {
                                                            NetHolder.social(context).blockUser(userId)
                                                        }.getOrNull()
                                                        if (resp?.isSuccessful == true) {
                                                            true to "已拉黑该用户"
                                                        } else {
                                                            false to NetJson.backendErrorMessage(resp)
                                                        }
                                                    }
                                                    if (ok) {
                                                        profile = p?.copy(isFriend = false)
                                                    }
                                                    msg?.let { showTextToast(context, it, uiScale = uiScale) }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        } else {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isFriend || friendRequested -> pillBg
                                        else -> accent
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (isFriend || friendRequested) pillBorder else accent,
                                    CircleShape,
                                )
                                .clickable(enabled = !isFriend && !friendRequested && !isSendingFriend) {
                                    isSendingFriend = true
                                    scope.launch {
                                        val (ok, msg) = withContext(Dispatchers.IO) {
                                            val resp = runCatching {
                                                NetHolder.social(context).sendFriendRequest(
                                                    SendFriendRequestBody(
                                                        toUserId = userId,
                                                        message = "你好，请求添加好友",
                                                    ),
                                                )
                                            }.getOrNull()
                                            if (resp?.isSuccessful == true) {
                                                true to "已发送好友申请"
                                            } else {
                                                false to NetJson.backendErrorMessage(resp)
                                            }
                                        }
                                        isSendingFriend = false
                                        if (ok) friendRequested = true
                                        msg?.let { showTextToast(context, it, uiScale = uiScale) }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = when {
                                    friendRequested -> "已申请"
                                    isSendingFriend -> "发送中..."
                                    else -> "添加好友"
                                },
                                color = if (friendRequested) coverForeground else Color.White,
                                fontSize = (11.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        }
                    }
                }

                // 封面底部：昵称在头像右侧 + 用户 ID 放旁边
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 104.dp, end = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        text = nickname,
                        color = coverForeground,
                        fontSize = (20f * uiScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (p?.anonymous != true) {
                        val displayId = p?.userId ?: userId
                        Text(
                            text = "ID $displayId",
                            color = coverSubForeground,
                            fontSize = (10f * uiScale).sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }

            // 2. 头像跨交界线 + 称号 + 用户自主开启的公开字段 + 公开标签
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 88.dp)
                            .height(24.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val badge = p?.badge.orEmpty()
                        if (badge.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(amberColor.copy(alpha = 0.14f))
                                    .border(1.dp, amberColor.copy(alpha = 0.25f), CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_me_badge),
                                    contentDescription = "称号",
                                    tint = amberColor,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = badge,
                                    color = amberColor,
                                    fontSize = (11f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    // 可选公开字段（仅展示用户主动开启的字段）
                    val schoolLine = listOfNotNull(
                        p?.college?.takeIf { it.isNotBlank() },
                        p?.major?.takeIf { it.isNotBlank() },
                        p?.grade?.takeIf { it.isNotBlank() },
                        p?.className?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (schoolLine.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = schoolLine,
                            color = subColor,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    val extraPublic = listOfNotNull(
                        p?.gender?.takeIf { it.isNotBlank() },
                        p?.nation?.takeIf { it.isNotBlank() },
                        p?.politicalStatus?.takeIf { it.isNotBlank() },
                        p?.studyDuration?.takeIf { it.isNotBlank() },
                        p?.specialty?.takeIf { it.isNotBlank() },
                        p?.qq?.takeIf { it.isNotBlank() }?.let { "QQ $it" },
                    ).joinToString(" · ")
                    if (extraPublic.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = extraPublic,
                            color = subColor.copy(alpha = 0.85f),
                            fontSize = (11.5f * uiScale).sp,
                        )
                    }

                    val tags = p?.publicTags.orEmpty()
                    if (tags.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        val visibleTags = if (tagsExpanded || tags.size <= 2) tags else tags.take(2)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            visibleTags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(cardSoftBg)
                                        .border(1.dp, cardBorder, CircleShape)
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "# $tag",
                                        color = subColor,
                                        fontSize = (11f * uiScale).sp,
                                    )
                                }
                            }
                            if (!tagsExpanded && tags.size > 2) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.10f))
                                        .border(1.dp, accent.copy(alpha = 0.25f), CircleShape)
                                        .clickable { tagsExpanded = true }
                                        .padding(horizontal = 9.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = "...",
                                        color = accent,
                                        fontSize = (11f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }

                UserAvatar(
                    avatarUrl = p?.avatarUrl?.takeIf { it.isNotBlank() } ?: initialAvatarUrl,
                    userId = userId,
                    clickAble = false,
                    size = 74.dp,
                    borderColor = cardBg,
                    borderWidth = 3.dp,
                    containerColor = accent,
                    contentColor = Color.White,
                    modifier = Modifier
                        .offset(x = 16.dp, y = (-44).dp)
                        .shadow(6.dp, CircleShape),
                )
            }

            Spacer(Modifier.height(10.dp))

            // 3. 公开帖统计（与「我」同款：上方图标、下方数字，无文字；不含匿名帖）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatCell(
                    iconRes = R.drawable.ic_me_heart,
                    tint = roseColor,
                    count = p?.stats?.likeCount ?: 0,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = {},
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(1.dp).height(28.dp).background(cardBorder))
                StatCell(
                    iconRes = R.drawable.ic_me_star,
                    tint = amberColor,
                    count = p?.stats?.favoriteCount ?: 0,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = {},
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(1.dp).height(28.dp).background(cardBorder))
                StatCell(
                    iconRes = R.drawable.ic_me_eye,
                    tint = blueColor,
                    count = p?.stats?.clickCount ?: 0,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = {},
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(16.dp))

            // 4. TA 的公开消息（流式 2 列卡片，仅含已发布且非匿名帖）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "公开消息",
                    color = titleColor,
                    fontSize = (15f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (isLoading) "加载中..." else "共 ${p?.stats?.postCount ?: posts.size} 篇",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                )
            }

            Spacer(Modifier.height(8.dp))

            if (!isLoading && posts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无公开消息",
                        color = subColor,
                        fontSize = (12.5f * uiScale).sp,
                    )
                }
            } else if (posts.isNotEmpty()) {
                val leftCol = posts.filterIndexed { index, _ -> index % 2 == 0 }
                val rightCol = posts.filterIndexed { index, _ -> index % 2 == 1 }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        leftCol.forEach { item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                    .clickable(enabled = item.postId > 0L) { onOpenPost(item.postId) },
                            ) {
                                ExploreCardContent(
                                    item = item,
                                    uiScale = uiScale,
                                    isNight = isNight,
                                    cardBg = cardBg,
                                    titleColor = titleColor,
                                    subColor = subColor,
                                    accent = accent,
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rightCol.forEach { item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                    .clickable(enabled = item.postId > 0L) { onOpenPost(item.postId) },
                            ) {
                                ExploreCardContent(
                                    item = item,
                                    uiScale = uiScale,
                                    isNight = isNight,
                                    cardBg = cardBg,
                                    titleColor = titleColor,
                                    subColor = subColor,
                                    accent = accent,
                                )
                            }
                        }
                    }
                }

                val cursor = nextCursor
                if (cursor != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                            .clickable(enabled = !isLoadingMore) {
                                isLoadingMore = true
                                scope.launch {
                                    val (moreItems, next) = withContext(Dispatchers.IO) {
                                        val resp = runCatching {
                                            NetHolder.posts(context).listPublicByAuthor(
                                                userId = userId,
                                                cursor = cursor,
                                                limit = 20,
                                            )
                                        }.getOrNull()
                                        val body = if (resp?.isSuccessful == true) resp.body() else null
                                        val baseIdx = posts.size
                                        val mapped = body?.items.orEmpty().mapIndexed { idx, dto ->
                                            mapPostDtoToCardItem(dto, baseIdx + idx, "user_${userId}_post")
                                        }
                                        mapped to body?.next?.takeIf { it.isNotBlank() }
                                    }
                                    posts = posts + moreItems
                                    nextCursor = next
                                    isLoadingMore = false
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isLoadingMore) "加载中..." else "加载更多",
                            color = accent,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
