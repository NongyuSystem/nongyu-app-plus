package com.nongyu.appplus.profile.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.PostDto
import com.nongyu.appplus.profile.logic.EnterAnimation
import com.nongyu.appplus.profile.logic.ProfileLogic
import com.nongyu.appplus.profile.model.ProfileSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「我」页面整卡 3D 翻转后的背面：农屿信息（农屿档案 / 我发的贴 / 我的评论）。
 */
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

    var posts by remember { mutableStateOf<List<PostDto>>(emptyList()) }
    var loadingPosts by remember { mutableStateOf(false) }
    var postsError by remember { mutableStateOf<String?>(null) }
    var deletingId by remember { mutableStateOf<Long?>(null) }

    fun reloadPosts() {
        if (loadingPosts) return
        loadingPosts = true
        postsError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { NetHolder.posts(context).list(mine = true, limit = 30) }
            }
            loadingPosts = false
            val resp = result.getOrNull()
            if (resp != null && resp.isSuccessful) {
                posts = resp.body()?.items.orEmpty()
            } else {
                postsError = "加载失败（${resp?.code() ?: "网络异常"}）"
            }
        }
    }

    LaunchedEffect(Unit) {
        reloadPosts()
    }

    val nongyuSummary = remember(profileSnapshot, displayName) {
        val nowSec = System.currentTimeMillis() / 1000L
        val remaining = profileSnapshot?.expiresAtUnixSeconds?.let { exp ->
            val rem = ProfileLogic.remaining(exp, nowSec)
            when {
                rem.isExpired -> "已过期"
                rem.isUnderDay -> "剩余 ${rem.totalMinutes / 60} 小时"
                else -> "剩余 ${rem.totalMinutes / 1440} 天 ${(rem.totalMinutes % 1440) / 60} 小时"
            }
        } ?: "未知"
        listOf(
            "农屿昵称" to (profileSnapshot?.nickname?.takeIf { it.isNotBlank() } ?: displayName),
            "绑定 QQ" to (profileSnapshot?.qq?.takeIf { it.isNotBlank() } ?: "未绑定"),
            "凭证有效期" to remaining,
            "客户端版本" to "v${BuildConfig.VERSION_NAME}",
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(20.dp)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部栏：翻回 + 标题 + 关闭
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isNight) Color(0xFF171B18) else accent.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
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
                Text(
                    text = "农屿信息",
                    color = titleColor,
                    fontSize = (15.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // ① 农屿档案卡
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(panelBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.12f))
                                .border(1.5.dp, accent.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = "农屿头像",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(
                                    text = EnterAnimation.avatarInitial(displayName),
                                    color = accent,
                                    fontSize = (18f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profileSnapshot?.nickname?.takeIf { it.isNotBlank() } ?: displayName,
                                color = titleColor,
                                fontSize = (15f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (profileSnapshot?.hasMeResponse == true) {
                                    "已连接农屿个人档案"
                                } else {
                                    "当前展示本地登录快照"
                                },
                                color = accent,
                                fontSize = (11.5f * uiScale).sp,
                            )
                        }
                    }

                    nongyuSummary.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            pair.forEach { (label, value) ->
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = label, color = subColor, fontSize = (11f * uiScale).sp)
                                    Text(
                                        text = value,
                                        color = titleColor,
                                        fontSize = (13f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // ② 我发的贴
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(panelBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "我发的贴（${posts.size}）",
                            color = titleColor,
                            fontSize = (15f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .clickable(enabled = !loadingPosts) { reloadPosts() }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = if (loadingPosts) "加载中..." else "刷新",
                                color = accent,
                                fontSize = (11.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    when {
                        loadingPosts && posts.isEmpty() -> {
                            Text("正在加载我发布的帖子...", color = subColor, fontSize = (12.5f * uiScale).sp)
                        }
                        postsError != null && posts.isEmpty() -> {
                            Text(postsError.orEmpty(), color = Color(0xFFD94A4A), fontSize = (12.5f * uiScale).sp)
                        }
                        posts.isEmpty() -> {
                            Text("暂未发布过帖子", color = subColor, fontSize = (12.5f * uiScale).sp)
                        }
                        else -> {
                            posts.forEach { post ->
                                val pid = post.id
                                val isDeleting = pid != null && deletingId == pid
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardBg)
                                        .border(0.8.dp, cardBorder, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = post.title?.takeIf { it.isNotBlank() } ?: "无标题帖子",
                                            color = titleColor,
                                            fontSize = (13.5f * uiScale).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (pid != null) {
                                            Text(
                                                text = if (isDeleting) "删除中..." else "删除",
                                                color = Color(0xFFD94A4A),
                                                fontSize = (11.5f * uiScale).sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier
                                                    .padding(start = 8.dp)
                                                    .clickable(enabled = !isDeleting) {
                                                        deletingId = pid
                                                        scope.launch {
                                                            val delResp = withContext(Dispatchers.IO) {
                                                                runCatching { NetHolder.posts(context).delete(pid) }.getOrNull()
                                                            }
                                                            deletingId = null
                                                            if (delResp != null && delResp.isSuccessful) {
                                                                posts = posts.filterNot { it.id == pid }
                                                                showTextToast(context, "已删除帖子", uiScale = uiScale)
                                                            } else {
                                                                showTextToast(context, "删除失败，请稍后重试", uiScale = uiScale)
                                                            }
                                                        }
                                                    },
                                            )
                                        }
                                    }
                                    post.body?.takeIf { it.isNotBlank() }?.let { bodyText ->
                                        Text(
                                            text = bodyText,
                                            color = subColor,
                                            fontSize = (12f * uiScale).sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val meta = listOfNotNull(
                                        post.board?.takeIf { it.isNotBlank() }?.let { "#$it" },
                                        post.publishedAt?.take(16)?.replace("T", " "),
                                    ).joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            color = subColor.copy(alpha = 0.78f),
                                            fontSize = (10.5f * uiScale).sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ③ 我的评论
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(panelBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "我的评论",
                        color = titleColor,
                        fontSize = (15f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "暂不支持拉取历史评论记录（当前后端仅支持在帖子详情内查看与删除本人评论）。",
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                        lineHeight = (17f * uiScale).sp,
                    )
                }
            }
        }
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
