package com.nongyu.appplus.profile.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.shadow
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.UserAvatar
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.PublicFieldsDto
import com.nongyu.appplus.net.model.SearchableDto
import com.nongyu.appplus.profile.data.AvatarImageLoader
import com.nongyu.appplus.profile.data.CampusLocationProvider
import com.nongyu.appplus.profile.logic.CampusLocatorLogic
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.state.PageNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「我」页面 3D 翻转后的背面：农屿信息。
 *
 * 版式对齐「探索 → 我这里」的用户信息区（2026-12-15 维护者要求）：
 * 封面 + 跨封面头像 + 昵称 / ID + 称号 / 校区 / 标签 + 朋友 / 信息 + 获赞 / 收藏 / 浏览
 * + 我的点赞 / 收藏 / 浏览。
 *
 * **不含帖子流**（维护者明确「帖子不放个人我这里」）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileMeNongyuBackFace(
    displayName: String,
    profileSnapshot: ProfileSnapshot?,
    avatarBitmap: ImageBitmap?,
    isNight: Boolean,
    uiScale: Float,
    cardBg: Color,
    cardBorder: Color,
    panelBg: Color,
    titleColor: Color,
    subColor: Color,
    onFlipBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val accent = colors.brand.colorBrand
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cardSoftBg = panelBg
    val roseColor = if (isNight) Color(0xFFFB7185) else Color(0xFFE11D48)
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)
    val blueColor = if (isNight) Color(0xFF60A5FA) else Color(0xFF2463EB)

    var nickname by remember { mutableStateOf(displayName) }
    var userIdText by remember { mutableStateOf("") }
    var badgeText by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf<List<String>>(emptyList()) }
    var tagsExpanded by remember { mutableStateOf(false) }
    var campusLabel by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf("") }
    var coverBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var totalLikes by remember { mutableIntStateOf(0) }
    var totalFavorites by remember { mutableIntStateOf(0) }
    var totalViews by remember { mutableIntStateOf(0) }
    var unreadMessageCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            // 1. 校区标签（与探索页同一口径）
            val detected = CampusLocationProvider.detectCampus(context)
            val resolvedCampus = CampusLocatorLogic.weatherQueryCampus(detected).label

            // 2. 农屿公开身份：GET /identity/me/nongyu（userId / nickname / coverUrl / badge / avatarUrl / publicTags）
            val nongyuOutcome = NetHolder.api(context).meNongyu()
            val nongyu = (nongyuOutcome as? com.nongyu.appplus.net.core.ApiCall.Outcome.Success)?.value
            val cached = NetHolder.profileStore(context).read()
            val resolvedNickname = nongyu?.nickname?.trim().orEmpty()
                .ifBlank { cached?.nickname?.trim().orEmpty() }
                .ifBlank { displayName }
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

            // 3. 我发的贴（仅用于统计获赞 / 收藏 / 浏览；不展示帖子列表）
            val resp = runCatching {
                NetHolder.posts(context).list(mine = true, limit = 50)
            }.getOrNull()
            val dtos = if (resp?.isSuccessful == true) resp.body()?.items.orEmpty() else emptyList()
            val likesSum = dtos.sumOf { it.likeCount }
            val favSum = dtos.sumOf { it.favoriteCount }
            val viewSum = dtos.sumOf { it.clickCount }

            // 4. 未读消息数
            val unreadResp = runCatching { NetHolder.messages(context).unreadCount() }.getOrNull()
            val unread = if (unreadResp?.isSuccessful == true) unreadResp.body()?.count ?: 0 else 0

            val coverBmp = resolvedCoverUrl.takeIf { it.isNotEmpty() }
                ?.let {
                    AvatarImageLoader.load(
                        context,
                        it,
                        maxPx = AvatarImageLoader.COVER_MAX_PX,
                    )?.asImageBitmap()
                }

            withContext(Dispatchers.Main) {
                campusLabel = resolvedCampus
                nickname = resolvedNickname
                userIdText = resolvedId
                badgeText = resolvedBadge
                tags = resolvedTags
                avatarUrl = resolvedAvatarUrl
                coverBitmap = coverBmp
                totalLikes = likesSum
                totalFavorites = favSum
                totalViews = viewSum
                unreadMessageCount = unread
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(20.dp)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部栏：标题居中；切换键与关闭按钮一起靠右（切换键在关闭键左侧）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isNight) Color(0xFF171B18) else accent.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "农屿信息",
                    color = titleColor,
                    fontSize = (15.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                ProfileFlipPillButton(
                    iconRes = R.drawable.ic_profile_nongyu,
                    label = "农屿",
                    highlighted = true,
                    accent = accent,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = onFlipBack,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(cardBg.copy(alpha = 0.88f))
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(13.dp)) {
                        val strokeW = 1.8.dp.toPx()
                        drawLine(
                            color = titleColor,
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = titleColor,
                            start = Offset(size.width, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                // 1. 封面区域
                val hasCoverPhoto = coverBitmap != null
                val coverForeground = if (hasCoverPhoto || isNight) Color.White else titleColor
                val coverSubForeground = if (hasCoverPhoto || isNight) {
                    Color.White.copy(alpha = 0.72f)
                } else {
                    subColor
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .background(if (isNight) Color(0xFF1E2923) else Color(0xFFEAF1EC)),
                ) {
                    val cBmp = coverBitmap
                    if (cBmp != null) {
                        androidx.compose.foundation.Image(
                            bitmap = cBmp,
                            contentDescription = "封面",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    androidx.compose.ui.graphics.Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.24f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.52f),
                                        ),
                                    ),
                                ),
                        )
                    }

                    // 封面底部：昵称 + 用户 ID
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

                // 2. 自然衔接区：头像跨交界线 + 称号 / 校区 / 标签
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
                                        ProfileTagChip(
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
                                        ProfileTagChip(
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
                                        ProfileTagChip(
                                            text = tag,
                                            highlight = idx == 0,
                                            accent = accent,
                                            cardSoftBg = cardSoftBg,
                                            cardBorder = cardBorder,
                                            subColor = subColor,
                                            uiScale = uiScale,
                                        )
                                    }
                                    ProfileTagChip(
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

                    // 头像：64dp 圆，跨封面与下方区域交界线
                    UserAvatar(
                        avatarUrl = avatarUrl.takeIf { it.isNotEmpty() },
                        userId = userIdText.toLongOrNull(),
                        clickAble = false,
                        size = 64.dp,
                        borderColor = cardBg,
                        borderWidth = 3.dp,
                        containerColor = accent,
                        contentColor = Color.White,
                        preloadedBitmap = avatarBitmap,
                        modifier = Modifier
                            .offset(x = 16.dp, y = (-36).dp)
                            .shadow(6.dp, CircleShape),
                    )
                }

                Spacer(Modifier.height(10.dp))

                // 3. 朋友 / 信息 7:3 卡片
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.7f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                showTextToast(context, "朋友列表请从探索页进入", uiScale = uiScale)
                            }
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
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                showTextToast(context, "信息请从探索页进入", uiScale = uiScale)
                            }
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

                // 4. 获赞 / 收藏 / 浏览统计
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
                    ProfileStatCell(
                        iconRes = R.drawable.ic_me_heart,
                        tint = roseColor,
                        count = totalLikes,
                        titleColor = titleColor,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                        onClick = { showTextToast(context, "获赞来源请从探索页查看", uiScale = uiScale) },
                    )
                    Box(modifier = Modifier.width(1.dp).height(28.dp).background(cardBorder))
                    ProfileStatCell(
                        iconRes = R.drawable.ic_me_star,
                        tint = amberColor,
                        count = totalFavorites,
                        titleColor = titleColor,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                        onClick = { showTextToast(context, "收藏来源请从探索页查看", uiScale = uiScale) },
                    )
                    Box(modifier = Modifier.width(1.dp).height(28.dp).background(cardBorder))
                    ProfileStatCell(
                        iconRes = R.drawable.ic_me_eye,
                        tint = blueColor,
                        count = totalViews,
                        titleColor = titleColor,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                        onClick = { showTextToast(context, "浏览来源请从探索页查看", uiScale = uiScale) },
                    )
                }

                Spacer(Modifier.height(10.dp))

                // 5. 我的点赞 / 收藏 / 浏览
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
                ) {
                    ProfileActionListRow(
                        iconRes = R.drawable.ic_me_heart,
                        tint = roseColor,
                        label = "我的点赞",
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        onClick = { showTextToast(context, "我的点赞列表请从探索页查看", uiScale = uiScale) },
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                    ProfileActionListRow(
                        iconRes = R.drawable.ic_me_star,
                        tint = amberColor,
                        label = "我的收藏",
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        onClick = { showTextToast(context, "我的收藏列表请从探索页查看", uiScale = uiScale) },
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                    ProfileActionListRow(
                        iconRes = R.drawable.ic_me_eye,
                        tint = blueColor,
                        label = "我的浏览",
                        titleColor = titleColor,
                        subColor = subColor,
                        uiScale = uiScale,
                        onClick = { showTextToast(context, "我的浏览记录请从探索页查看", uiScale = uiScale) },
                    )
                }

                // 6. 前往探索主页（我的）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                        .clickable {
                            PageNavigator.navigateTo(
                                targetPage = AppPageId.EXPLORE_ME,
                                sourcePage = AppPageId.PROFILE_ME,
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_nav_compass),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "前往探索 · 我的主页",
                            color = accent,
                            fontSize = (13.5f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_me_chevron),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp),
                    )
                }

                // 7. 公开资料与隐私配置（可被搜索 + 可公开字段白名单）
                PublicFieldsConfigCard(
                    uiScale = uiScale,
                    cardBg = cardBg,
                    cardSoftBg = cardSoftBg,
                    cardBorder = cardBorder,
                    titleColor = titleColor,
                    subColor = subColor,
                    accent = accent,
                )

                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

private val PUBLIC_FIELD_OPTIONS: List<Pair<String, String>> = listOf(
    "college" to "学院",
    "major" to "专业",
    "className" to "班级",
    "grade" to "年级",
    "gender" to "性别",
    "nation" to "民族",
    "politicalStatus" to "政治面貌",
    "studyDuration" to "学制",
    "specialty" to "专业方向",
    "qq" to "QQ",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PublicFieldsConfigCard(
    uiScale: Float,
    cardBg: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) {
        context.getSharedPreferences("nongyu_public_prefs", android.content.Context.MODE_PRIVATE)
    }
    var searchable by remember {
        mutableStateOf(prefs.getBoolean("searchable", true))
    }
    var anonymousMode by remember {
        mutableStateOf(prefs.getBoolean("anonymous_mode", false))
    }
    var selectedFields by remember {
        mutableStateOf(prefs.getStringSet("public_fields", emptySet()).orEmpty().toSet())
    }
    var isSavingFields by remember { mutableStateOf(false) }
    var isSavingSearchable by remember { mutableStateOf(false) }
    var isSavingAnonymous by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val me = withContext(Dispatchers.IO) {
            runCatching { NetHolder.identity(context).meNongyu().body() }.getOrNull()
        }
        if (me != null) {
            searchable = me.searchable
            anonymousMode = me.anonymousMode
            prefs.edit()
                .putBoolean("searchable", me.searchable)
                .putBoolean("anonymous_mode", me.anonymousMode)
                .apply()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "公开资料配置",
            color = titleColor,
            fontSize = (14f * uiScale).sp,
            fontWeight = FontWeight.ExtraBold,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cardSoftBg)
                .clickable(enabled = !isSavingSearchable) {
                    val next = !searchable
                    isSavingSearchable = true
                    scope.launch {
                        val (ok, err) = withContext(Dispatchers.IO) {
                            val resp = runCatching {
                                NetHolder.identity(context).setSearchable(SearchableDto(next))
                            }.getOrNull()
                            if (resp?.isSuccessful == true) {
                                true to null
                            } else {
                                false to NetJson.backendErrorMessage(resp)
                            }
                        }
                        isSavingSearchable = false
                        if (ok) {
                            searchable = next
                            prefs.edit().putBoolean("searchable", next).apply()
                            showTextToast(
                                context,
                                if (next) "已允许被搜索" else "已关闭被搜索",
                                uiScale = uiScale,
                            )
                        } else if (err != null) {
                            showTextToast(context, err, uiScale = uiScale)
                        }
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "允许通过搜索找到我",
                    color = titleColor,
                    fontSize = (13f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "关闭后他人无法按昵称或 ID 搜到你",
                    color = subColor,
                    fontSize = (11f * uiScale).sp,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (searchable) accent else cardBg)
                    .border(1.dp, if (searchable) accent else cardBorder, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (searchable) "已开启" else "已关闭",
                    color = if (searchable) Color.White else subColor,
                    fontSize = (11f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cardSoftBg)
                .clickable(enabled = !isSavingAnonymous) {
                    val next = !anonymousMode
                    isSavingAnonymous = true
                    scope.launch {
                        val (res, err) = withContext(Dispatchers.IO) {
                            val resp = runCatching {
                                NetHolder.identity(context).setAnonymousMode(
                                    com.nongyu.appplus.net.model.AnonymousModeRequest(next),
                                )
                            }.getOrNull()
                            if (resp?.isSuccessful == true) {
                                resp.body() to null
                            } else {
                                null to NetJson.backendErrorMessage(resp)
                            }
                        }
                        isSavingAnonymous = false
                        if (res != null) {
                            anonymousMode = res.anonymous
                            searchable = res.searchable
                            prefs.edit()
                                .putBoolean("anonymous_mode", res.anonymous)
                                .putBoolean("searchable", res.searchable)
                                .apply()
                            showTextToast(
                                context,
                                if (res.anonymous) "已开启完全匿名模式" else "已关闭完全匿名模式",
                                uiScale = uiScale,
                            )
                        } else if (err != null) {
                            showTextToast(context, err, uiScale = uiScale)
                        }
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "完全匿名（隐身）",
                    color = titleColor,
                    fontSize = (13f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "开启后他人无法搜索你，主页与互动仅显示匿名与头像",
                    color = subColor,
                    fontSize = (11f * uiScale).sp,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (anonymousMode) accent else cardBg)
                    .border(1.dp, if (anonymousMode) accent else cardBorder, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (anonymousMode) "已开启" else "已关闭",
                    color = if (anonymousMode) Color.White else subColor,
                    fontSize = (11f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = "他人查看我的主页时可展示以下学籍字段（默认全关）",
            color = subColor,
            fontSize = (11.5f * uiScale).sp,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PUBLIC_FIELD_OPTIONS.forEach { (key, label) ->
                val checked = key in selectedFields
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (checked) accent.copy(alpha = 0.14f) else cardSoftBg)
                        .border(1.dp, if (checked) accent else cardBorder, CircleShape)
                        .clickable {
                            selectedFields = if (checked) selectedFields - key else selectedFields + key
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (checked) "✓ $label" else label,
                        color = if (checked) accent else subColor,
                        fontSize = (11.5f * uiScale).sp,
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSavingFields) accent.copy(alpha = 0.45f) else accent)
                .clickable(enabled = !isSavingFields) {
                    isSavingFields = true
                    val list = selectedFields.sorted()
                    scope.launch {
                        val (ok, err, saved) = withContext(Dispatchers.IO) {
                            val resp = runCatching {
                                NetHolder.identity(context).setPublicFields(PublicFieldsDto(list))
                            }.getOrNull()
                            if (resp?.isSuccessful == true) {
                                Triple(true, null, resp.body()?.fields ?: list)
                            } else {
                                Triple(false, NetJson.backendErrorMessage(resp), list)
                            }
                        }
                        isSavingFields = false
                        if (ok) {
                            selectedFields = saved.toSet()
                            prefs.edit().putStringSet("public_fields", saved.toSet()).apply()
                            showTextToast(context, "公开资料设置已保存", uiScale = uiScale)
                        } else if (err != null) {
                            showTextToast(context, err, uiScale = uiScale)
                        }
                    }
                }
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isSavingFields) "保存中..." else "保存公开设置",
                color = Color.White,
                fontSize = (12.5f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ProfileTagChip(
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
private fun ProfileStatCell(
    @DrawableRes iconRes: Int,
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
private fun ProfileActionListRow(
    @DrawableRes iconRes: Int,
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

@Composable
internal fun ProfileFlipPillButton(
    @DrawableRes iconRes: Int,
    label: String,
    highlighted: Boolean,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (highlighted) accent.copy(alpha = 0.14f) else cardBg.copy(alpha = 0.88f))
            .border(
                1.dp,
                if (highlighted) accent.copy(alpha = 0.45f) else cardBorder,
                CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = if (highlighted) accent else titleColor,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = if (highlighted) accent else titleColor,
            fontSize = (12f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
