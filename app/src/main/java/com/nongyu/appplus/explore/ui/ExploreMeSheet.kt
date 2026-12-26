package com.nongyu.appplus.explore.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.responsiveBottomBarClearanceDp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.PostDto
import com.nongyu.appplus.profile.data.AvatarImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val COVER_FILE_NAME = "explore_me_cover.jpg"

private enum class StatSourceKind(val title: String) {
    LIKES("获赞来源"),
    FAVORITES("收藏来源"),
    VIEWS("浏览来源"),
}

private data class StatSourceItem(
    val postTitle: String,
    val count: Int,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExploreMeSheet(
    uiScale: Float,
    isNight: Boolean,
    campusLabel: String,
    initialAvatar: ImageBitmap?,
    showFriendsSheet: Boolean,
    onOpenFriends: () -> Unit,
    onCloseFriends: () -> Unit,
    showNewFriendsDialog: Boolean,
    onOpenNewFriends: () -> Unit,
    onCloseNewFriends: () -> Unit,
    showQrDialog: Boolean,
    onOpenQr: () -> Unit,
    onCloseQr: () -> Unit,
    showScanSheet: Boolean,
    onOpenScan: () -> Unit,
    onCloseScan: () -> Unit,
    showCreateGroupDialog: Boolean,
    onOpenCreateGroup: () -> Unit,
    onCloseCreateGroup: () -> Unit,
    showMessagesSheet: Boolean,
    onOpenMessages: () -> Unit,
    onCloseMessages: () -> Unit,
    chatTarget: ChatLaunchTarget? = null,
    onOpenChat: (ChatLaunchTarget) -> Unit = {},
    onChatConversationResolved: (Long) -> Unit = {},
    onCloseChat: () -> Unit = {},
    receivedStatsKind: ReceivedStatsKind? = null,
    onOpenReceivedStats: (ReceivedStatsKind) -> Unit = {},
    onCloseReceivedStats: () -> Unit = {},
    onOpenMyActivity: (MyActivityMode) -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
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
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB)

    var nickname by remember { mutableStateOf("农屿用户") }
    var userIdText by remember { mutableStateOf("") }
    var badgeText by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf<List<String>>(emptyList()) }
    var tagsExpanded by remember { mutableStateOf(false) }

    var avatarBitmap by remember { mutableStateOf(initialAvatar) }
    var coverBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    var myPostDtos by remember { mutableStateOf<List<PostDto>>(emptyList()) }
    var myPosts by remember { mutableStateOf<List<ExploreCardItem>>(emptyList()) }
    var totalLikes by remember { mutableIntStateOf(0) }
    var totalFavorites by remember { mutableIntStateOf(0) }
    var totalViews by remember { mutableIntStateOf(0) }
    var unreadMessageCount by remember { mutableIntStateOf(0) }
    var isLoadingPosts by remember { mutableStateOf(true) }
    var activeStatSource by remember { mutableStateOf<StatSourceKind?>(null) }

    val coverFile = remember(context) { File(context.filesDir, COVER_FILE_NAME) }
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        coverFile.outputStream().use { out -> input.copyTo(out) }
                    }
                    BitmapFactory.decodeFile(coverFile.absolutePath)?.asImageBitmap()
                }.getOrNull()
                if (bmp != null) {
                    withContext(Dispatchers.Main) {
                        coverBitmap = bmp
                        showTextToast(context, "已更换封面", uiScale = uiScale)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            if (coverFile.isFile) {
                runCatching { BitmapFactory.decodeFile(coverFile.absolutePath)?.asImageBitmap() }
                    .getOrNull()?.let { bmp ->
                        withContext(Dispatchers.Main) { coverBitmap = bmp }
                    }
            }

            // 1. 农屿公开身份：GET /identity/me/nongyu（userId / nickname / coverUrl / badge / avatarUrl / publicTags）
            val nongyuOutcome = NetHolder.api(context).meNongyu()
            val nongyu = (nongyuOutcome as? com.nongyu.appplus.net.core.ApiCall.Outcome.Success)?.value
            val cached = NetHolder.profileStore(context).read()
            val resolvedNickname = nongyu?.nickname?.trim().orEmpty()
                .ifBlank { cached?.nickname?.trim().orEmpty() }
                .ifBlank { "农屿用户" }
            val resolvedId = (nongyu?.userId?.takeIf { it > 0L } ?: cached?.userId?.takeIf { it > 0L })
                ?.toString().orEmpty()
            val resolvedBadge = nongyu?.badge?.trim().orEmpty()
                .ifBlank { cached?.badge?.trim().orEmpty() }
            val resolvedTags = nongyu?.publicTags ?: cached?.publicTags.orEmpty()
            val resolvedAvatarUrl = nongyu?.avatarUrl?.trim().orEmpty()
                .ifBlank { cached?.avatarUrl?.trim().orEmpty() }
            val resolvedCoverUrl = nongyu?.coverUrl?.trim().orEmpty()
                .ifBlank { cached?.coverUrl?.trim().orEmpty() }

            withContext(Dispatchers.Main) {
                nickname = resolvedNickname
                userIdText = resolvedId
                badgeText = resolvedBadge
                tags = resolvedTags
            }

            if (resolvedAvatarUrl.isNotEmpty() && avatarBitmap == null) {
                AvatarImageLoader.load(context, resolvedAvatarUrl)
                    ?.asImageBitmap()
                    ?.let { bmp ->
                        withContext(Dispatchers.Main) { avatarBitmap = bmp }
                    }
            }
            if (resolvedCoverUrl.isNotEmpty() && coverBitmap == null) {
                AvatarImageLoader.load(
                    context,
                    resolvedCoverUrl,
                    maxPx = AvatarImageLoader.COVER_MAX_PX,
                )
                    ?.asImageBitmap()
                    ?.let { bmp ->
                        withContext(Dispatchers.Main) { coverBitmap = bmp }
                    }
            }

            // 2. 我发的贴（GET /posts?mine=true）
            val resp = runCatching {
                NetHolder.posts(context).list(mine = true, limit = 50)
            }.getOrNull()
            val dtos = if (resp?.isSuccessful == true) resp.body()?.items.orEmpty() else emptyList()
            val mapped = dtos.mapIndexed { idx, dto -> mapPostDtoToCardItem(dto, idx, "my_post") }
            val likesSum = dtos.sumOf { it.likeCount }
            val favSum = dtos.sumOf { it.favoriteCount }
            val viewSum = dtos.sumOf { it.clickCount }

            val unreadResp = runCatching { NetHolder.messages(context).unreadCount() }.getOrNull()
            val unread = if (unreadResp?.isSuccessful == true) unreadResp.body()?.count ?: 0 else 0

            withContext(Dispatchers.Main) {
                myPostDtos = dtos
                myPosts = mapped
                totalLikes = likesSum
                totalFavorites = favSum
                totalViews = viewSum
                unreadMessageCount = unread
                isLoadingPosts = false
            }
        }
    }

    BackHandler(onBack = {
        if (activeStatSource != null) activeStatSource = null else onDismiss()
    })

    val scrollState = rememberScrollState()
    val stickyThresholdPx = with(density) { 130.dp.toPx() }
    val showStickyBar = scrollState.value > stickyThresholdPx
    val hasCoverPhoto = coverBitmap != null
    val coverForeground = if (hasCoverPhoto || isNight) Color.White else titleColor
    val coverSubForeground = if (hasCoverPhoto || isNight) {
        Color.White.copy(alpha = 0.72f)
    } else {
        subColor
    }

    val bottomBarClearance = responsiveBottomBarClearanceDp(uiScale).dp

    // 外层容器铺满全屏（供全屏聊天页等底栏延展到底），「我」内容区与列表页各自预留响应式导航栏空间
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomBarClearance),
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 16.dp),
        ) {
            // 1. 封面区域：默认柔和纯色（日间浅薄荷灰 #EAF1EC、夜间深墨 #1E2923），自定义封面图时叠渐变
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

                // 封面顶部操作栏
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
                            contentDescription = "返回探索",
                            tint = coverForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillBg)
                                .border(1.dp, pillBorder, CircleShape)
                                .clickable {
                                    com.nongyu.appplus.shell.state.PageNavigator.navigateTo(
                                        targetPage = com.nongyu.appplus.shell.model.AppPageId.PROFILE_ME,
                                        sourcePage = com.nongyu.appplus.shell.model.AppPageId.EXPLORE_ME,
                                    )
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_profile_school),
                                contentDescription = "个人档案",
                                tint = coverForeground,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "个人档案",
                                color = coverForeground,
                                fontSize = (11f * uiScale).sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillBg)
                                .border(1.dp, pillBorder, CircleShape)
                                .clickable { coverPicker.launch("image/*") }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_composer_cover),
                                contentDescription = "更换封面",
                                tint = coverForeground,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "更换封面",
                                color = coverForeground,
                                fontSize = (11f * uiScale).sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // 封面底部：昵称在头像右侧 + 用户 ID 最小化放旁边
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
                    if (userIdText.isNotEmpty()) {
                        Text(
                            text = "ID $userIdText",
                            color = coverSubForeground,
                            fontSize = (10f * uiScale).sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }

            // 2. 无突兀分割线的自然衔接区：头像跨交界线上移 2/5，下方仅展示非隐私信息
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
                        if (badgeText.isNotEmpty()) {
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
                                    text = badgeText,
                                    color = amberColor,
                                    fontSize = (11f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    if (campusLabel.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = campusLabel,
                            color = subColor,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (tags.isNotEmpty()) {
                        Spacer(Modifier.height(9.dp))
                        if (!tagsExpanded) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val visibleCount = 2.coerceAtMost(tags.size)
                                for (i in 0 until visibleCount) {
                                    TagChip(
                                        text = tags[i],
                                        highlight = i == 0,
                                        accent = accent,
                                        cardSoftBg = cardSoftBg,
                                        cardBorder = cardBorder,
                                        subColor = subColor,
                                        uiScale = uiScale,
                                    )
                                }
                                if (tags.size > visibleCount) {
                                    TagChip(
                                        text = "...",
                                        highlight = true,
                                        accent = accent,
                                        cardSoftBg = cardSoftBg,
                                        cardBorder = cardBorder,
                                        subColor = subColor,
                                        uiScale = uiScale,
                                        onClick = { tagsExpanded = true },
                                    )
                                }
                            }
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                tags.forEachIndexed { idx, tag ->
                                    TagChip(
                                        text = tag,
                                        highlight = idx == 0,
                                        accent = accent,
                                        cardSoftBg = cardSoftBg,
                                        cardBorder = cardBorder,
                                        subColor = subColor,
                                        uiScale = uiScale,
                                    )
                                }
                                TagChip(
                                    text = "收起",
                                    highlight = true,
                                    accent = accent,
                                    cardSoftBg = cardSoftBg,
                                    cardBorder = cardBorder,
                                    subColor = subColor,
                                    uiScale = uiScale,
                                    onClick = { tagsExpanded = false },
                                )
                            }
                        }
                    }
                }

                // 头像：74dp 圆，跨封面与下方区域交界线（上移约 3/5 在上方，2/5 在下方）
                com.nongyu.appplus.design.UserAvatar(
                    avatarUrl = null,
                    userId = userIdText.toLongOrNull(),
                    clickAble = false,
                    size = 74.dp,
                    borderColor = cardBg,
                    borderWidth = 3.dp,
                    containerColor = accent,
                    contentColor = Color.White,
                    preloadedBitmap = avatarBitmap,
                    modifier = Modifier
                        .offset(x = 16.dp, y = (-44).dp)
                        .shadow(6.dp, CircleShape),
                )
            }

            Spacer(Modifier.height(10.dp))

            // 3. 两个 7/3 分的同行：朋友（7），信息（3）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.7f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .clickable { onOpenFriends() }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_me_friends),
                                contentDescription = "朋友",
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = "朋友",
                            color = titleColor,
                            fontSize = (13.5f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "我的好友与群聊会话",
                        color = subColor,
                        fontSize = (11f * uiScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.3f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .clickable { onOpenMessages() }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(blueColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_me_message),
                                contentDescription = "信息",
                                tint = blueColor,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (unreadMessageCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFDC2626))
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (unreadMessageCount > 99) "99+" else unreadMessageCount.toString(),
                                    color = Color.White,
                                    fontSize = (10f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Text(
                        text = "信息",
                        color = titleColor,
                        fontSize = (13.5f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 4. 三个同行：点赞数、收藏数、浏览数（上方图标，下方数字，无文字；可点击看来源）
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
                    count = totalLikes,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = { activeStatSource = StatSourceKind.LIKES },
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(1.dp).height(28.dp).background(cardBorder))
                StatCell(
                    iconRes = R.drawable.ic_me_star,
                    tint = amberColor,
                    count = totalFavorites,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = { activeStatSource = StatSourceKind.FAVORITES },
                    modifier = Modifier.weight(1f),
                )
                Box(modifier = Modifier.width(1.dp).height(28.dp).background(cardBorder))
                StatCell(
                    iconRes = R.drawable.ic_me_eye,
                    tint = blueColor,
                    count = totalViews,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = {},
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(10.dp))

            // 5. 发起侧我的互动：点赞、收藏、评论；浏览记录暂无后端接口，保留占位
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
            ) {
                ActionListRow(
                    iconRes = R.drawable.ic_me_heart,
                    tint = roseColor,
                    label = "我的点赞",
                    titleColor = titleColor,
                    subColor = subColor,
                    uiScale = uiScale,
                    onClick = { onOpenMyActivity(MyActivityMode.MY_LIKES) },
                )
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                ActionListRow(
                    iconRes = R.drawable.ic_me_star,
                    tint = amberColor,
                    label = "我的收藏",
                    titleColor = titleColor,
                    subColor = subColor,
                    uiScale = uiScale,
                    onClick = { onOpenMyActivity(MyActivityMode.MY_FAVORITES) },
                )
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                ActionListRow(
                    iconRes = R.drawable.ic_me_message,
                    tint = blueColor,
                    label = "我的评论",
                    titleColor = titleColor,
                    subColor = subColor,
                    uiScale = uiScale,
                    onClick = { onOpenMyActivity(MyActivityMode.MY_COMMENTS) },
                )
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                ActionListRow(
                    iconRes = R.drawable.ic_me_eye,
                    tint = blueColor,
                    label = "我的浏览",
                    titleColor = titleColor,
                    subColor = subColor,
                    uiScale = uiScale,
                    onClick = { showTextToast(context, "我的浏览记录（下一步接入）") },
                )
            }

            Spacer(Modifier.height(14.dp))

            // 6. 最下方：流式的「我发的贴」
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我发的贴",
                    color = titleColor,
                    fontSize = (14.5f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (isLoadingPosts) "加载中..." else "共 ${myPosts.size} 篇",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                )
            }

            Spacer(Modifier.height(8.dp))

            if (!isLoadingPosts && myPosts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无发帖记录",
                        color = subColor,
                        fontSize = (12.5f * uiScale).sp,
                    )
                }
            } else if (myPosts.isNotEmpty()) {
                val leftCol = myPosts.filterIndexed { index, _ -> index % 2 == 0 }
                val rightCol = myPosts.filterIndexed { index, _ -> index % 2 == 1 }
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
            }
        }

        // 吸顶折叠顶栏（上滑超过封面时出现）
        AnimatedVisibility(
            visible = showStickyBar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .background(cardBg)
                    .border(1.dp, cardBorder)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                com.nongyu.appplus.design.UserAvatar(
                    avatarUrl = null,
                    userId = userIdText.toLongOrNull(),
                    clickAble = false,
                    size = 32.dp,
                    containerColor = accent,
                    contentColor = Color.White,
                    preloadedBitmap = avatarBitmap,
                )
                Text(
                    text = nickname,
                    color = titleColor,
                    fontSize = (15f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(cardSoftBg)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_me_back),
                        contentDescription = "返回探索",
                        tint = titleColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // 获赞 / 收藏 / 浏览来源弹窗
        val sourceKind = activeStatSource
        if (sourceKind != null) {
            val sources = remember(sourceKind, myPostDtos) {
                myPostDtos.mapNotNull { dto ->
                    val count = when (sourceKind) {
                        StatSourceKind.LIKES -> dto.likeCount
                        StatSourceKind.FAVORITES -> dto.favoriteCount
                        StatSourceKind.VIEWS -> dto.clickCount
                    }
                    if (count > 0) {
                        StatSourceItem(
                            postTitle = dto.title?.ifBlank { "无标题帖子" }.orEmpty().ifBlank { "无标题帖子" },
                            count = count,
                        )
                    } else {
                        null
                    }
                }.sortedByDescending { it.count }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = { activeStatSource = null },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {},
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = sourceKind.title,
                            color = titleColor,
                            fontSize = (15f * uiScale).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "关闭",
                            color = accent,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { activeStatSource = null },
                        )
                    }
                    if (sources.isEmpty()) {
                        Text(
                            text = "暂无来源帖子记录",
                            color = subColor,
                            fontSize = (12.5f * uiScale).sp,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            sources.take(10).forEach { src ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardSoftBg)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = src.postTitle,
                                        color = titleColor,
                                        fontSize = (12.5f * uiScale).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    )
                                    Text(
                                        text = src.count.toString(),
                                        color = accent,
                                        fontSize = (13f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .clickable {
                                val targetKind = if (sourceKind == StatSourceKind.FAVORITES) {
                                    ReceivedStatsKind.FAVORITES
                                } else {
                                    ReceivedStatsKind.LIKES
                                }
                                activeStatSource = null
                                onOpenReceivedStats(targetKind)
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "查看详情",
                            color = accent,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        }
        var switchViaSwipe by remember { mutableStateOf(false) }
        var lastChatTarget by remember { mutableStateOf<ChatLaunchTarget?>(null) }
        LaunchedEffect(chatTarget) {
            if (chatTarget != null) lastChatTarget = chatTarget
        }

        if (showFriendsSheet || showMessagesSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg),
            )
        }

        AnimatedVisibility(
            visible = showFriendsSheet,
            enter = if (switchViaSwipe) {
                slideInHorizontally(animationSpec = tween(260)) { -it }
            } else {
                fadeIn(animationSpec = tween(140))
            },
            exit = if (switchViaSwipe) {
                slideOutHorizontally(animationSpec = tween(260)) { -it }
            } else {
                ExitTransition.None
            },
        ) {
            ExploreMeFriendsSheet(
                uiScale = uiScale,
                isNight = isNight,
                unreadMessageCount = unreadMessageCount,
                animateStagger = !switchViaSwipe,
                modifier = Modifier.padding(bottom = bottomBarClearance),
                showNewFriendsDialog = showNewFriendsDialog,
                onOpenNewFriends = onOpenNewFriends,
                onCloseNewFriends = onCloseNewFriends,
                showQrDialog = showQrDialog,
                onOpenQr = onOpenQr,
                onCloseQr = onCloseQr,
                showScanSheet = showScanSheet,
                onOpenScan = onOpenScan,
                onCloseScan = onCloseScan,
                showCreateGroupDialog = showCreateGroupDialog,
                onOpenCreateGroup = onOpenCreateGroup,
                onCloseCreateGroup = onCloseCreateGroup,
                onSwitchToMessages = { viaSwipe ->
                    switchViaSwipe = viaSwipe
                    onOpenMessages()
                },
                onOpenChat = onOpenChat,
                onDismiss = {
                    switchViaSwipe = false
                    onCloseFriends()
                },
            )
        }

        AnimatedVisibility(
            visible = showMessagesSheet,
            enter = if (switchViaSwipe) {
                slideInHorizontally(animationSpec = tween(260)) { it }
            } else {
                fadeIn(animationSpec = tween(140))
            },
            exit = if (switchViaSwipe) {
                slideOutHorizontally(animationSpec = tween(260)) { it }
            } else {
                ExitTransition.None
            },
        ) {
            ExploreMeMessagesSheet(
                uiScale = uiScale,
                isNight = isNight,
                animateStagger = !switchViaSwipe,
                modifier = Modifier.padding(bottom = bottomBarClearance),
                onUnreadChanged = { unreadMessageCount = it },
                onSwitchToFriends = { viaSwipe ->
                    switchViaSwipe = viaSwipe
                    onOpenFriends()
                },
                onOpenConversation = onOpenChat,
                onDismiss = {
                    switchViaSwipe = false
                    onCloseMessages()
                },
            )
        }

        AnimatedVisibility(
            visible = chatTarget != null,
            enter = slideInHorizontally(animationSpec = tween(280)) { it } + fadeIn(animationSpec = tween(220)),
            exit = slideOutHorizontally(animationSpec = tween(240)) { it } + fadeOut(animationSpec = tween(180)),
        ) {
            val activeTarget = chatTarget ?: lastChatTarget
            if (activeTarget != null) {
                ExploreChatSheet(
                    target = activeTarget,
                    uiScale = uiScale,
                    isNight = isNight,
                    onConversationResolved = onChatConversationResolved,
                    onDismiss = onCloseChat,
                )
            }
        }

        if (receivedStatsKind != null) {
            ExploreMeReceivedStatsSheet(
                kind = receivedStatsKind,
                posts = myPostDtos,
                totalLikes = totalLikes,
                totalFavorites = totalFavorites,
                totalViews = totalViews,
                uiScale = uiScale,
                isNight = isNight,
                onSelectKind = onOpenReceivedStats,
                onDismiss = onCloseReceivedStats,
            )
        }
    }
}

@Composable
private fun TagChip(
    text: String,
    highlight: Boolean,
    accent: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    subColor: Color,
    uiScale: Float,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (highlight) accent.copy(alpha = 0.14f) else cardSoftBg)
            .border(
                1.dp,
                if (highlight) accent.copy(alpha = 0.25f) else cardBorder,
                CircleShape,
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = if (highlight) accent else subColor,
            fontSize = (11f * uiScale).sp,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
internal fun StatCell(
    iconRes: Int,
    tint: Color,
    count: Int,
    titleColor: Color,
    uiScale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = count.toString(),
            color = titleColor,
            fontSize = (16f * uiScale).sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun ActionListRow(
    iconRes: Int,
    tint: Color,
    label: String,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = label,
            color = titleColor,
            fontSize = (13.5f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            painter = painterResource(R.drawable.ic_me_chevron),
            contentDescription = null,
            tint = subColor,
            modifier = Modifier.size(15.dp),
        )
    }
}

internal fun mapPostDtoToCardItem(dto: PostDto, idx: Int, idPrefix: String = "post"): ExploreCardItem {
    val boardLabel = when (dto.board) {
        "course_review" -> "课程评价"
        "teacher_review" -> "教师评价"
        "feedback" -> "建议反馈"
        else -> "校园动态"
    }
    return ExploreCardItem(
        id = "${idPrefix}_${dto.id ?: idx}",
        feedId = dto.id ?: 0L,
        postId = dto.id ?: 0L,
        category = ExploreCategory.POST,
        badgeText = boardLabel,
        title = dto.title?.ifBlank { "无标题" }.orEmpty().ifBlank { "无标题" },
        body = dto.body?.trim().orEmpty(),
        metaLeft = "",
        metaRight = dto.publishedAt?.take(10).orEmpty(),
        hasCoverBand = !dto.attachmentUrls.isNullOrEmpty() || (idx % 3 == 0),
        reviewStatus = dto.status,
        moderationReason = dto.moderationReason,
        likeCount = dto.likeCount,
        favoriteCount = dto.favoriteCount,
    )
}
