package com.nongyu.appplus.explore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.data.ExplorePostInteractionRepository
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.core.ApiCall
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.PostDto
import com.nongyu.appplus.net.model.PostReplyDto
import com.nongyu.appplus.profile.data.AvatarImageLoader
import com.nongyu.appplus.shell.state.ProvideCustomBottomBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 帖子详情页：按 `GET /posts/:id` 展示帖子正文、结构化字段、附件与回复。
 *
 * 第 1 步：页面底部常驻互动栏，点赞 / 收藏 / 发表评论经
 * [ExplorePostInteractionRepository] 调真实后端，失败回滚并提示。
 */
@Composable
internal fun ExplorePostDetailSheet(
    postId: Long,
    uiScale: Float,
    isNight: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = NongyuTheme.colors

    val cardBg = if (isNight) Color(0xFF19221D) else Color.White
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFF2F7F4)
    val cardBorder = if (isNight) Color(0xFF2A3730) else Color(0xFFDDE7E0)
    val titleColor = if (isNight) Color(0xFFEEF4F0) else Color(0xFF142019)
    val subColor = if (isNight) Color(0xFF9EB0A5) else Color(0xFF5F7066)
    val accent = if (isNight) colors.brand.colorBrand else Color(0xFF1F7A54)
    val dangerColor = if (isNight) Color(0xFFF87171) else Color(0xFFDC2626)

    val scope = rememberCoroutineScope()
    var post by remember(postId) { mutableStateOf<PostDto?>(null) }
    var replies by remember(postId) { mutableStateOf<List<PostReplyDto>>(emptyList()) }
    var isLoading by remember(postId) { mutableStateOf(true) }
    var errorMessage by remember(postId) { mutableStateOf<String?>(null) }
    var reloadKey by remember(postId) { mutableIntStateOf(0) }

    var liked by remember(postId) { mutableStateOf(false) }
    var favorited by remember(postId) { mutableStateOf(false) }
    var likeCount by remember(postId) { mutableIntStateOf(0) }
    var favoriteCount by remember(postId) { mutableIntStateOf(0) }
    var replyCount by remember(postId) { mutableIntStateOf(0) }
    var commentOpen by remember(postId) { mutableStateOf(false) }
    var commentsPage by rememberSaveable(postId) { mutableStateOf(false) }
    var commentDraft by remember(postId) { mutableStateOf("") }
    var interactionBusy by remember(postId) { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val threshold = with(LocalDensity.current) { 48.dp.roundToPx() }
    val showBarTitle by remember(threshold) { derivedStateOf { scrollState.value > threshold } }
    val titleProgress by animateFloatAsState(if (showBarTitle) 1f else 0f, tween(180), label = "postTitle")
    var replyReactions by remember(postId) {
        mutableStateOf<Map<Long, Pair<Boolean, Int>>>(emptyMap())
    }
    var replyTarget by remember(postId) { mutableStateOf<Pair<Long, Int>?>(null) }
    var expandedComments by remember(postId) { mutableStateOf<Set<Long>>(emptySet()) }
    var reportTarget by remember(postId) { mutableStateOf<ReportTarget?>(null) }
    var reportReason by remember(postId) { mutableStateOf<String?>(null) }
    var reportNote by remember(postId) { mutableStateOf("") }
    /** 发帖人头像：只有「本人发布的非匿名帖」能拿到头像——见下方 [posterAvatar] 注释。 */
    var posterAvatar by remember(postId) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(postId, reloadKey) {
        isLoading = true
        errorMessage = null
        withContext(Dispatchers.IO) {
            val resp = runCatching { NetHolder.posts(context).detail(postId) }.getOrNull()
            val body = resp?.body()
            val detail = body?.data
            withContext(Dispatchers.Main) {
                when {
                    resp == null -> errorMessage = "网络异常，无法加载帖子"
                    !resp.isSuccessful -> errorMessage =
                        NetJson.backendErrorMessage(resp) ?: "加载失败（HTTP ${resp.code()}）"
                    detail == null -> errorMessage = "帖子不存在或已被删除"
                    else -> {
                        post = detail
                        val loadedReplies = body.replies.orEmpty()
                        replies = loadedReplies
                        replyReactions = buildMap {
                            loadedReplies.forEach { item ->
                                val rid = item.id ?: return@forEach
                                put(rid, (item.likedByMe == true) to item.likeCount)
                            }
                        }
                        liked = detail.likedByMe == true
                        favorited = detail.favoritedByMe == true
                        likeCount = detail.likeCount
                        favoriteCount = detail.favoriteCount
                        replyCount = detail.replyCount
                    }
                }
                isLoading = false
            }
        }
    }

    val minePoster = post?.isMine == true && post?.anonymous != true

    // 发帖人头像：后端 `GET /posts/:id` 对读者匿名（响应不含 authorId），因此只有
    // 「自己发布的非匿名帖」能确定作者就是当前用户：用 `GET /identity/me/nongyu`
    // 拿头像地址（失败回落本地画像缓存），再经 AvatarImageLoader（自动带 NY1 签名
    // 与 Bearer）加载。匿名帖 / 他人帖看不到作者身份，只显示「匿」/「农」字占位，
    // 不伪造头像。
    LaunchedEffect(postId, minePoster) {
        if (minePoster && posterAvatar == null) {
            posterAvatar = withContext(Dispatchers.IO) {
                val avatarUrl = runCatching {
                    val outcome = NetHolder.api(context).meNongyu()
                    (outcome as? ApiCall.Outcome.Success)?.value?.avatarUrl?.trim().orEmpty()
                }.getOrNull().orEmpty().ifBlank {
                    NetHolder.profileStore(context).read()?.avatarUrl?.trim().orEmpty()
                }
                if (avatarUrl.isBlank()) {
                    null
                } else {
                    AvatarImageLoader.load(context, avatarUrl)?.asImageBitmap()
                }
            }
        }
    }

    fun openReport(kind: String, id: Long, summary: String) {
        reportTarget = ReportTarget(kind, id, summary)
        reportReason = null
        reportNote = ""
    }

    // 举报弹层走独立 Dialog 窗口，返回键由 Dialog 的 onDismissRequest 处理。
    BackHandler(enabled = reportTarget == null) {
        when {
            commentOpen -> commentOpen = false
            commentsPage -> { commentsPage = false; replyTarget = null }
            else -> onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cardBg).imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg)
                    .height(50.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clickable { if (commentsPage) { commentsPage = false; commentOpen = false; replyTarget = null } else onDismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_me_back),
                        contentDescription = "返回",
                        tint = titleColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = if (commentsPage) "评论详情" else post?.title?.ifBlank { "无标题" }.orEmpty(),
                    color = titleColor,
                    fontSize = (15.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .offset(y = (4f * (1f - titleProgress)).dp).alpha(titleProgress),
                )
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clickable(enabled = post != null && !commentsPage) {
                            val c = post ?: return@clickable
                            openReport(
                                "post",
                                postId,
                                c.title?.ifBlank { "无标题" }.orEmpty(),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.size(18.dp)) {
                        for (x in listOf(5, 12, 19)) drawCircle(subColor, size.width / 18f, Offset(size.width * x / 24f, center.y))
                    }
                }
            }
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(cardBorder.copy(alpha = titleProgress)))

            val likeActive = if (isNight) Color(0xFFFB7185) else Color(0xFFE11D48)
            val favActive = if (isNight) Color(0xFFFBBF24) else Color(0xFFC76A0B)
            val current = post
            when {
                isLoading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "正在加载帖子...",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                    )
                }
                current == null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Spacer(Modifier.height(40.dp))
                    Text(
                        text = errorMessage ?: "帖子不存在或已被删除",
                        color = titleColor,
                        fontSize = (14f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "点击重试",
                        color = accent,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { reloadKey++ },
                    )
                }
                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .navigationBarsPadding()
                        .verticalScroll(if (commentsPage) rememberScrollState() else scrollState)
                        // 底部给上下文底栏（高 50dp + 上下各 18dp 留白）让出空间，
                        // 最后一张附件/最后一条评论能滚到栏上方不被盖住。
                        .padding(start = 16.dp, end = 16.dp, top = 15.dp, bottom = (28f + 96f * uiScale).dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (commentsPage) {
                        Text("全部评论", color = titleColor, fontSize = (17f * uiScale).sp, fontWeight = FontWeight.ExtraBold)
                        Text("${replies.size} 条评论 · 按热度排序", color = subColor, fontSize = (11.5f * uiScale).sp)
                        ExploreBilibiliComments(
                            replies = replies,
                            reactions = replyReactions,
                            expanded = expandedComments,
                            replyTarget = replyTarget,
                            uiScale = uiScale,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            likeActive = likeActive,
                            onReplyClick = { rid, floor ->
                                replyTarget = if (replyTarget?.first == rid) null else rid to floor
                                commentOpen = true
                            },
                            onToggleExpand = { rid ->
                                expandedComments = if (rid in expandedComments) expandedComments - rid else expandedComments + rid
                            },
                            onReportComment = { rid, floor, body -> openReport("comment", rid, "#${floor}楼：$body") },
                            onToggleLike = { rid ->
                                if (!interactionBusy) {
                                    val prev = replyReactions[rid] ?: (false to 0)
                                    val next = !prev.first
                                    replyReactions = replyReactions + (rid to (next to prev.second + if (next) 1 else -1))
                                    interactionBusy = true
                                    scope.launch {
                                        val ok = ExplorePostInteractionRepository.setCommentLike(context, postId, rid, next).isSuccess
                                        interactionBusy = false
                                        if (!ok) {
                                            replyReactions = replyReactions + (rid to prev)
                                            showTextToast(context, "评论点赞失败，请稍后重试", uiScale, long = true)
                                        }
                                    }
                                }
                            },
                        )
                    } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val (chipInk, chipFill) = when (current.board) {
                            "notice" -> Color(0xFFC76A0B) to Color(0xFFFFF3E5)
                            "activity" -> Color(0xFF7C3AED) to Color(0xFFF3E8FF)
                            "sc", "second_class" -> Color(0xFF1F7A54) to Color(0xFFE5F3EC)
                            else -> Color(0xFF2463EB) to Color(0xFFEAF2FF)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = postBoardLabel(current.board),
                                color = chipInk,
                                fontSize = (10.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(chipFill)
                                    .padding(horizontal = 9.dp, vertical = 2.dp),
                            )
                            if (current.status == "pending" || current.status == "rejected") {
                                Text(
                                    text = if (current.status == "pending") "审核中" else "未通过",
                                    color = dangerColor,
                                    fontSize = (10.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(dangerColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }

                        Text(
                            text = current.title?.ifBlank { "无标题" }.orEmpty(),
                            color = titleColor,
                            fontSize = (19f * uiScale).sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = (27f * uiScale).sp,
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val authorAvatar = posterAvatar
                            if (minePoster && authorAvatar != null) {
                                Image(
                                    bitmap = authorAvatar,
                                    contentDescription = "发帖人头像",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, cardBorder, CircleShape),
                                )
                            } else {
                                Box(Modifier.size(26.dp).background(Color(0xFFE5F3EC), CircleShape), contentAlignment = Alignment.Center) {
                                    Text(if (current.anonymous) "匿" else "农", color = Color(0xFF1F7A54),
                                        fontSize = (11f * uiScale).sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = buildString {
                                    append(formatPostTime(current.publishedAt))
                                    append(" · ")
                                    append(
                                        when {
                                            current.isMine == true -> "我发布的"
                                            current.anonymous -> "匿名用户"
                                            else -> "农屿用户"
                                        },
                                    )
                                    if (!current.editedAt.isNullOrBlank()) append(" · 已编辑")
                                    if (current.isMine == true && current.clickCount > 0) append(" · 浏览 ${current.clickCount}")
                                },
                                color = subColor,
                                fontSize = (11.5f * uiScale).sp,
                            )

                        }
                    }
                    Spacer(Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
                    current.body?.takeIf { it.isNotBlank() }?.let {
                        PostBody(it, titleColor, subColor, accent, cardSoftBg, uiScale)
                    }
                    val detailRows = current.detail.orEmpty().mapNotNull { (key, value) -> postDetailFieldLabel(key, value) }
                    if (detailRows.isNotEmpty()) {
                        Column(Modifier.fillMaxWidth().background(cardSoftBg, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            detailRows.chunked(2).forEach { pair ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    pair.forEach { (label, value) ->
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(label, color = subColor, fontSize = (10f * uiScale).sp)
                                            Text(value, color = if (label.endsWith("时间")) accent else titleColor,
                                                fontSize = (12f * uiScale).sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (!current.moderationReason.isNullOrBlank()) {
                        Text(
                            text = "审核说明：${current.moderationReason}",
                            color = dangerColor,
                            fontSize = (12f * uiScale).sp,
                            lineHeight = (18f * uiScale).sp,
                        )
                    }

                    // 附件地址：优先用后端详情下发的 `attachmentUrls`（鉴权流式代理相对路径）；
                    // 若详情只给了对象 key（`attachments`，如 `posts/2026/12/xxx.png`），按后端
                    // 同一路由 `GET /posts/attachments/<key>` 拼出地址，避免图片整段消失。
                    val attachmentUrls = current.attachmentUrls.orEmpty()
                        .filter { it.isNotBlank() }
                        .ifEmpty {
                            current.attachments.orEmpty().mapNotNull { rawKey ->
                                val key = rawKey.trim()
                                when {
                                    key.isBlank() -> null
                                    key.startsWith("http://") || key.startsWith("https://") ||
                                        key.startsWith("/") -> key
                                    else -> "/posts/attachments/$key"
                                }
                            }
                        }
                    attachmentUrls.forEachIndexed { index, url ->
                        PostAttachmentImage(
                            url = url,
                            index = index,
                            total = attachmentUrls.size,
                            isNight = isNight,
                            cardBorder = cardBorder,
                            uiScale = uiScale,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(cardBorder),
                    )

                    ExploreBilibiliComments(
                        previewOnly = true,
                        onOpenAll = { commentsPage = true; commentOpen = false },
                        replies = replies,
                        reactions = replyReactions,
                        expanded = expandedComments,
                        replyTarget = replyTarget,
                        uiScale = uiScale,
                        titleColor = titleColor,
                        subColor = subColor,
                        accent = accent,
                        likeActive = likeActive,
                        onReplyClick = { rid, floor ->
                            replyTarget = if (replyTarget?.first == rid) null else rid to floor
                            commentsPage = true
                            commentOpen = true
                        },
                        onToggleExpand = { rid ->
                            expandedComments = if (rid in expandedComments) {
                                expandedComments - rid
                            } else {
                                expandedComments + rid
                            }
                        },
                        onReportComment = { rid, floor, body ->
                            openReport("comment", rid, "#${floor}楼：$body")
                        },
                        onToggleLike = { rid ->
                            if (interactionBusy) return@ExploreBilibiliComments
                            val prev = replyReactions[rid] ?: (false to 0)
                            val next = !prev.first
                            replyReactions = replyReactions + (
                                rid to (next to prev.second + if (next) 1 else -1)
                                )
                            interactionBusy = true
                            scope.launch {
                                val ok = ExplorePostInteractionRepository
                                    .setCommentLike(context, postId, rid, next)
                                    .isSuccess
                                interactionBusy = false
                                if (!ok) {
                                    replyReactions = replyReactions + (rid to prev)
                                    showTextToast(
                                        context,
                                        "评论点赞失败，请稍后重试",
                                        uiScale,
                                        long = true,
                                    )
                                }
                            }
                        },
                    )
                }
            }
            }
            if (current != null) {
                // 底部互动栏不画在页面里，而是用上下文底栏「原地替换」主导航栏
                // （与二课活动详情 ProvideContextualBar、聊天输入栏 ProvideCustomBottomBar
                // 同一套机制）：底栏容器/圆角/安全区/键盘顶起都交给外壳，页面只提供内容。
                ProvideCustomBottomBar(
                    id = "explore:post:$postId",
                    imeAware = true,
                    showOrb = false,
                    heightDp = 50f,
                ) {
                ExplorePostDetailActionBar(
                    replyCount = replyCount,
                    likeCount = likeCount,
                    favoriteCount = favoriteCount,
                    liked = liked,
                    favorited = favorited,
                    commentOpen = commentOpen,
                    commentsPage = commentsPage,
                    commentDraft = commentDraft,
                    replyTargetFloor = replyTarget?.second,
                    busy = interactionBusy,
                    uiScale = uiScale,
                    inputBg = if (isNight) cardSoftBg else Color(0xFFEEF3F0),
                    titleColor = titleColor,
                    subColor = subColor,
                    accent = accent,
                    likeActive = likeActive,
                    favActive = favActive,
                    onOpenComment = {
                        if (commentsPage) commentOpen = true
                        else {
                            commentsPage = true
                            commentOpen = false
                        }
                    },
                    onDraftChange = { commentDraft = it },
                    onCancelReply = {
                        replyTarget = null
                        commentDraft = ""
                    },
                    onSendComment = {
                        val text = commentDraft.trim()
                        if (text.isEmpty() || interactionBusy) {
                            return@ExplorePostDetailActionBar
                        }
                        val parentId = replyTarget?.first ?: 0L
                        interactionBusy = true
                        scope.launch {
                            val ok = ExplorePostInteractionRepository
                                .addComment(context, postId, text, parentId)
                                .isSuccess
                            interactionBusy = false
                            if (ok) {
                                commentDraft = ""
                                commentOpen = false
                                replyTarget = null
                                showTextToast(context, "评论已发布", uiScale)
                                reloadKey++
                            } else {
                                showTextToast(context, "评论失败，请稍后重试", uiScale, long = true)
                            }
                        }
                    },
                    onToggleLike = {
                        if (interactionBusy) return@ExplorePostDetailActionBar
                        val next = !liked
                        liked = next
                        likeCount += if (next) 1 else -1
                        interactionBusy = true
                        scope.launch {
                            val ok = ExplorePostInteractionRepository
                                .setPostLike(context, postId, next)
                                .isSuccess
                            interactionBusy = false
                            if (!ok) {
                                liked = !next
                                likeCount += if (next) -1 else 1
                                showTextToast(context, "点赞操作失败，请稍后重试", uiScale, long = true)
                            }
                        }
                    },
                    onToggleFavorite = {
                        if (interactionBusy) return@ExplorePostDetailActionBar
                        val next = !favorited
                        favorited = next
                        favoriteCount += if (next) 1 else -1
                        interactionBusy = true
                        scope.launch {
                            val ok = ExplorePostInteractionRepository
                                .setPostFavorite(context, postId, next)
                                .isSuccess
                            interactionBusy = false
                            if (!ok) {
                                favorited = !next
                                favoriteCount += if (next) -1 else 1
                                showTextToast(context, "收藏操作失败，请稍后重试", uiScale, long = true)
                            }
                        }
                    },
                )
                }
            }
        }
        val activeReport = reportTarget
        if (activeReport != null) {
            // 举报弹层用独立 Dialog 窗口：底栏现在是外壳里的上下文底栏，窗口层级才会盖住它。
            Dialog(
                onDismissRequest = {
                    reportTarget = null
                    reportReason = null
                    reportNote = ""
                },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
            ExploreReportSheet(
                target = activeReport,
                reason = reportReason,
                note = reportNote,
                uiScale = uiScale,
                bg = cardBg,
                softBg = cardSoftBg,
                border = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                accent = accent,
                onPickReason = { reportReason = it },
                onNoteChange = { reportNote = it },
                onDismiss = {
                    reportTarget = null
                    reportReason = null
                    reportNote = ""
                },
                onSubmit = {
                    reportTarget = null
                    reportReason = null
                    reportNote = ""
                    showTextToast(context, "举报已提交，感谢反馈", uiScale)
                },
            )
            }
        }
    }
}

private data class ReportTarget(
    val kind: String,
    val id: Long,
    val summary: String,
)

private val reportReasons = listOf(
    "垃圾广告",
    "色情低俗",
    "人身攻击",
    "不实信息",
    "其他违规",
)

/**
 * 举报底部弹层：与原型一致，提交只弹提示。
 * 当前后端帖子域没有举报端点，因此不构造假请求、不假称已上报服务端。
 */
@Composable
private fun ExploreReportSheet(
    target: ReportTarget,
    reason: String?,
    note: String,
    uiScale: Float,
    bg: Color,
    softBg: Color,
    border: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    onPickReason: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .clickable {}
                .background(bg)
                .border(1.dp, border, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "举报${if (target.kind == "post") "帖子" else "评论"}",
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "✕",
                    color = subColor,
                    fontSize = (15f * uiScale).sp,
                    modifier = Modifier.clickable(onClick = onDismiss),
                )
            }
            Text(
                text = target.summary,
                color = subColor,
                fontSize = (12f * uiScale).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            reportReasons.forEach { item ->
                val selected = reason == item
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) softBg else Color.Transparent)
                        .border(
                            1.dp,
                            if (selected) accent else border,
                            RoundedCornerShape(10.dp),
                        )
                        .clickable { onPickReason(item) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, if (selected) accent else subColor, CircleShape)
                            .background(if (selected) accent else Color.Transparent),
                    )
                    Text(
                        text = item,
                        color = if (selected) accent else titleColor,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(softBg)
                    .border(1.dp, border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                BasicTextField(
                    value = note,
                    onValueChange = onNoteChange,
                    textStyle = TextStyle(
                        color = titleColor,
                        fontSize = (12.5f * uiScale).sp,
                    ),
                    cursorBrush = SolidColor(accent),
                )
                if (note.isEmpty()) {
                    Text(
                        text = "补充说明（选填）",
                        color = subColor,
                        fontSize = (12.5f * uiScale).sp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(softBg)
                        .border(1.dp, border, RoundedCornerShape(20.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "取消",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (reason != null) accent else softBg)
                        .clickable(enabled = reason != null, onClick = onSubmit),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "提交",
                        color = if (reason != null) Color.White else subColor,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExplorePostDetailActionBar(
    replyCount: Int,
    likeCount: Int,
    favoriteCount: Int,
    liked: Boolean,
    favorited: Boolean,
    commentOpen: Boolean,
    commentsPage: Boolean,
    commentDraft: String,
    replyTargetFloor: Int?,
    busy: Boolean,
    uiScale: Float,
    inputBg: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    likeActive: Color,
    favActive: Color,
    onOpenComment: () -> Unit,
    onDraftChange: (String) -> Unit,
    onCancelReply: () -> Unit,
    onSendComment: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    // 渲染在上下文底栏容器内（外壳已提供圆角容器底色、水平/垂直留白、导航栏安全区
    // 与键盘顶起），这里只负责一行内容：输入胶囊 + 评论/收藏/点赞三个图标。
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(inputBg)
                    .clickable(onClick = onOpenComment)
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (commentOpen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (replyTargetFloor != null) {
                            Text(
                                text = "取消",
                                color = subColor,
                                fontSize = (11.5f * uiScale).sp,
                                modifier = Modifier.clickable(onClick = onCancelReply),
                            )
                        }
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(replyTargetFloor) { focus.requestFocus() }
                        BasicTextField(
                            value = commentDraft,
                            onValueChange = onDraftChange,
                            modifier = Modifier.weight(1f).focusRequester(focus),
                            textStyle = TextStyle(
                                color = titleColor,
                                fontSize = (13f * uiScale).sp,
                            ),
                            cursorBrush = SolidColor(accent),
                            singleLine = true,
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_composer_send),
                            contentDescription = "发送评论",
                            tint = if (commentDraft.isNotBlank() && !busy) accent else subColor,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(enabled = commentDraft.isNotBlank() && !busy) {
                                    onSendComment()
                                },
                        )
                    }
                } else {
                    Text(
                        text = if (replyTargetFloor != null) {
                            "回复 @${replyTargetFloor}楼："
                        } else {
                            "点我并评论"
                        },
                        color = subColor,
                        fontSize = (12.5f * uiScale).sp,
                    )
                }
            }
            if (!commentsPage) {
            DetailActionIcon(
                iconRes = R.drawable.ic_me_message,
                count = replyCount,
                active = false,
                activeColor = subColor,
                subColor = subColor,
                uiScale = uiScale,
                onClick = onOpenComment,
            )
            DetailActionIcon(
                iconRes = R.drawable.ic_me_star,
                count = favoriteCount,
                active = favorited,
                activeColor = favActive,
                subColor = subColor,
                uiScale = uiScale,
                onClick = onToggleFavorite,
            )
            DetailActionIcon(
                iconRes = R.drawable.ic_me_heart,
                count = likeCount,
                active = liked,
                activeColor = likeActive,
                subColor = subColor,
                uiScale = uiScale,
                onClick = onToggleLike,
            )
            }
    }
}

@Composable
private fun DetailActionIcon(
    iconRes: Int,
    count: Int,
    active: Boolean,
    activeColor: Color,
    subColor: Color,
    uiScale: Float,
    onClick: () -> Unit,
) {
    val tint = if (active) activeColor else subColor
    Row(
        modifier = Modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = count.toString(),
            color = tint,
            fontSize = (11.5f * uiScale).sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun PostBody(body: String, ink: Color, muted: Color, accent: Color, soft: Color, scale: Float) {
    val lines = remember(body) { body.lines() }
    val heading = remember { Regex("^#{1,6} +") }
    Column(Modifier.fillMaxWidth()) {
        lines.forEachIndexed { index, raw ->
            val line = raw.trim()
            val size = (14f * scale).sp
            val height = (24f * scale).sp
            when {
                line.isBlank() -> if (index > 0 && index < lines.lastIndex && !heading.containsMatchIn(lines[index + 1])) {
                    Spacer(Modifier.height(4.dp))
                }
                heading.containsMatchIn(line) -> Text(line.trimStart('#', ' '),
                    Modifier.padding(top = if (index > 0) 14.dp else 0.dp, bottom = 5.dp),
                    color = accent, fontSize = (15f * scale).sp, fontWeight = FontWeight.Bold, lineHeight = height)
                line.startsWith(">") -> Box(Modifier.fillMaxWidth().padding(vertical = 9.dp)
                    .drawBehind { drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), this.size.height)) }.padding(start = 3.dp)) {
                    Text(line.drop(1).trimStart(), Modifier.fillMaxWidth()
                        .background(soft, RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                        .padding(horizontal = 11.dp, vertical = 7.dp), color = muted, fontSize = size, lineHeight = height)
                }
                line.startsWith("- ") || line.startsWith("* ") -> Row {
                    Text(" •  ", color = ink, fontSize = size, lineHeight = (26.6f * scale).sp)
                    Text(line.drop(2), color = ink, fontSize = size, lineHeight = (26.6f * scale).sp)
                }
                else -> Text(raw, color = ink, fontSize = size, lineHeight = height)
            }
        }
    }
}

@Composable
private fun PostAttachmentImage(
    url: String,
    index: Int,
    total: Int,
    isNight: Boolean,
    cardBorder: Color,
    uiScale: Float,
) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(url) { mutableStateOf(true) }
    var fullscreen by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url, loading) {
        if (loading) {
            bitmap = withContext(Dispatchers.IO) {
                AvatarImageLoader.load(
                    context,
                    url,
                    maxPx = AvatarImageLoader.POST_ATTACHMENT_MAX_PX,
                )?.asImageBitmap()
            }
            loading = false
        }
    }
    val loaded = bitmap
    val muted = if (isNight) Color(0xFF9EB0A5) else Color(0xFF5F7066)
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(220.dp).clip(shape).border(1.dp, cardBorder, shape)
            .clickable(enabled = !loading) { if (loaded == null) loading = true else fullscreen = true },
            contentAlignment = Alignment.Center) {
            if (loaded != null) Image(loaded, "帖子附件", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(if (loading) "附件加载中…" else "加载失败，点击重试", color = muted, fontSize = (12f * uiScale).sp)
        }
        if (loaded != null) {
            val cap = if (total > 1) "图片 ${index + 1}/$total · 点击可看大图" else "点击可看大图"
            Text(cap, Modifier.padding(horizontal = 2.dp), color = muted,
                fontSize = (10f * uiScale).sp, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            if (fullscreen) {
                Dialog(onDismissRequest = { fullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Image(loaded, "点击关闭大图", Modifier.fillMaxSize().background(Color.Black).clickable { fullscreen = false },
                        contentScale = ContentScale.Fit)
                }
            }
        }
    }
}

/**
 * B 站式评论区：一级评论按点赞数降序（同数按楼层升序），
 * 多级回复按 parentReplyId 组织，点「共 N 条回复」折叠展开，与正文左对齐。
 *
 * 后端 replyView 匿名不下发作者，因此不伪造头像、昵称、等级与地区。
 */
@Composable
private fun ExploreBilibiliComments(
    replies: List<PostReplyDto>,
    previewOnly: Boolean = false,
    onOpenAll: () -> Unit = {},
    reactions: Map<Long, Pair<Boolean, Int>>,
    expanded: Set<Long>,
    replyTarget: Pair<Long, Int>?,
    uiScale: Float,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    likeActive: Color,
    onReplyClick: (Long, Int) -> Unit,
    onToggleExpand: (Long) -> Unit,
    onToggleLike: (Long) -> Unit,
    onReportComment: (Long, Int, String) -> Unit,
) {
    var newest by remember { mutableStateOf(false) }
    val roots = remember(replies, newest) {
        val tree = buildCommentTree(replies)
        if (newest) tree.sortedByDescending { it.reply.publishedAt } else tree
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (newest) "最新评论" else "热门评论",
                color = titleColor,
                fontSize = (14f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text("  ${replies.size}", color = accent, fontSize = (12f * uiScale).sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Row(Modifier.clickable { newest = !newest }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Canvas(Modifier.size(14.dp)) {
                    listOf(16, 11, 7).forEachIndexed { index, length ->
                        val y = size.height * (7 + index * 5) / 24f
                        drawLine(subColor, Offset(size.width / 6, y), Offset(size.width * (4 + length) / 24f, y), 1.dp.toPx())
                    }
                }
                Text(if (newest) "按时间" else "按热度", color = subColor, fontSize = (11.5f * uiScale).sp)
            }
        }
        if (roots.isEmpty()) {
            Text(
                text = "还没有评论，来抢沙发吧",
                color = subColor,
                fontSize = (12.5f * uiScale).sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            roots.forEach { root ->
                val rid = root.reply.id ?: return@forEach
                val descendants = flatDescendants(root)
                val isExpanded = rid in expanded
                CommentRow(
                    node = root,
                    replyToFloor = null,
                    isReplyTarget = replyTarget?.first == rid,
                    reactions = reactions,
                    uiScale = uiScale,
                    titleColor = titleColor,
                    subColor = subColor,
                    accent = accent,
                    likeActive = likeActive,
                    onReplyClick = onReplyClick,
                    onToggleLike = onToggleLike,
                    onReportComment = onReportComment,
                    trailingText = if (descendants.isEmpty()) null else {
                        if (isExpanded) "收起 ${descendants.size} 条回复 ⌃" else "共 ${descendants.size} 条回复 ⌄"
                    },
                    onTrailingClick = { onToggleExpand(rid) },
                )
                if (isExpanded) {
                    descendants.forEach { child ->
                        CommentRow(
                            node = child,
                            replyToFloor = child.replyToFloor,
                            isReplyTarget = replyTarget?.first == child.reply.id,
                            reactions = reactions,
                            uiScale = uiScale,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            likeActive = likeActive,
                            onReplyClick = onReplyClick,
                            onToggleLike = onToggleLike,
                    onReportComment = onReportComment,
                            trailingText = null,
                            onTrailingClick = {},
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .height(1.dp)
                        .background(subColor.copy(alpha = 0.18f)),
                )
            }
        }
        if (previewOnly && replies.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.08f))
                .clickable(onClick = onOpenAll).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("查看全部评论", Modifier.weight(1f), color = accent, fontSize = (12f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                Text("${replies.size} 条  ›", color = subColor, fontSize = (11.5f * uiScale).sp)
            }
        }
    }
}

@Composable
private fun CommentRow(
    node: CommentNode,
    replyToFloor: Int?,
    isReplyTarget: Boolean,
    reactions: Map<Long, Pair<Boolean, Int>>,
    uiScale: Float,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    likeActive: Color,
    onReplyClick: (Long, Int) -> Unit,
    onToggleLike: (Long) -> Unit,
    onReportComment: (Long, Int, String) -> Unit,
    trailingText: String?,
    onTrailingClick: () -> Unit,
) {
    val rid = node.reply.id ?: return
    val likedNow = reactions[rid]?.first == true
    val likeNow = reactions[rid]?.second ?: node.reply.likeCount
    val child = replyToFloor != null
    val (fill, ink) = when (node.floor % 4) {
        1 -> Color(0xFFE5F3EC) to Color(0xFF1F7A54)
        2 -> Color(0xFFFDE8D0) to Color(0xFFB5651D)
        3 -> Color(0xFFEAF2FF) to Color(0xFF2463EB)
        else -> Color(0xFFF3E8FF) to Color(0xFF7C3AED)
    }
    Row(Modifier.fillMaxWidth().padding(start = if (child) 46.dp else 0.dp, top = 10.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(if (child) 28.dp else 36.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            Text("匿", color = ink, fontSize = (if (child) 11f else 14f).sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("匿名用户 · #${node.floor}" + if (child) "  回复 @${replyToFloor}楼" else "",
                color = subColor, fontSize = (12f * uiScale).sp)
            Text(node.reply.body.orEmpty(), color = titleColor, fontSize = ((if (child) 12.5f else 13.5f) * uiScale).sp,
                lineHeight = (20f * uiScale).sp)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(formatPostTime(node.reply.publishedAt), Modifier.weight(1f), color = subColor, fontSize = (10.5f * uiScale).sp)
                Row(Modifier.clickable { onToggleLike(rid) }, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val tint = if (likedNow) likeActive else subColor
                    Icon(painterResource(R.drawable.ic_me_heart), "评论点赞", Modifier.size(15.dp), tint = tint)
                    if (likeNow > 0) Text(likeNow.toString(), color = tint, fontSize = (10.5f * uiScale).sp)
                }
                Text("⋯", Modifier.clickable { onReportComment(rid, node.floor, node.reply.body.orEmpty()) },
                    color = subColor, fontSize = 16.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (isReplyTarget) "正在回复" else "回复", Modifier.clickable { onReplyClick(rid, node.floor) },
                    color = if (isReplyTarget) accent else subColor, fontSize = (11.5f * uiScale).sp)
                if (trailingText != null) Text(trailingText, Modifier.clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = .08f)).clickable(onClick = onTrailingClick)
                    .padding(horizontal = 10.dp, vertical = 7.dp), color = accent, fontSize = (11.5f * uiScale).sp)
            }
        }
    }
}

private data class CommentNode(
    val reply: PostReplyDto,
    val floor: Int,
    val replyToFloor: Int?,
    val children: List<CommentNode>,
)

private fun buildCommentTree(replies: List<PostReplyDto>): List<CommentNode> {
    val floorById = HashMap<Long, Int>(replies.size * 2)
    replies.forEachIndexed { index, r ->
        r.id?.let { floorById[it] = index + 1 }
    }
    val childrenByParent = HashMap<Long, MutableList<PostReplyDto>>()
    val roots = ArrayList<PostReplyDto>()
    replies.forEach { r ->
        val parent = r.parentReplyId
        if (parent != null && parent > 0 && floorById.containsKey(parent)) {
            childrenByParent.getOrPut(parent) { ArrayList() }.add(r)
        } else {
            roots.add(r)
        }
    }
    fun nodeOf(r: PostReplyDto): CommentNode {
        val id = r.id
        val kids = if (id == null) emptyList() else {
            childrenByParent[id].orEmpty().map(::nodeOf)
        }
        return CommentNode(
            reply = r,
            floor = floorById[r.id] ?: 0,
            replyToFloor = r.parentReplyId?.let { floorById[it] },
            children = kids,
        )
    }
    return roots.map(::nodeOf).sortedByDescending {
        it.reply.likeCount
    }
}

private fun flatDescendants(node: CommentNode): List<CommentNode> {
    val out = ArrayList<CommentNode>()
    fun walk(list: List<CommentNode>) {
        list.forEach { child ->
            out.add(child)
            walk(child.children)
        }
    }
    walk(node.children)
    return out
}

private fun postBoardLabel(board: String?): String = when (board) {
    "course_review" -> "课程评价"
    "teacher_review" -> "教师评价"
    "feedback" -> "建议反馈"
    "notice" -> "校园通知"
    "activity" -> "校园活动"
    "sc", "second_class" -> "第二课堂"
    "courtyard" -> "校园广场"
    else -> "校园动态"
}

private fun postDetailFieldLabel(key: String, value: JsonElement): Pair<String, String>? {
    val raw = (value as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val label = when (key) {
        "courseName" -> "课程"
        "teacherName" -> "教师"
        "location" -> "地点"
        "shotAt", "takenAt" -> "拍摄时间"
        "rating" -> "评分"
        else -> key
    }
    return label to if (key == "rating") "$raw 分" else raw
}

private fun formatPostTime(raw: String?): String {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return "时间未知"
    return if (text.length >= 16) text.substring(0, 16).replace('T', ' ') else text
}
