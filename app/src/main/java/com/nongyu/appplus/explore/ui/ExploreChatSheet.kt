package com.nongyu.appplus.explore.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.UserAvatar
import com.nongyu.appplus.design.responsiveBubbleMaxWidthDp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.data.ChatHistoryCacheStore
import com.nongyu.appplus.explore.data.ChatWsEvent
import com.nongyu.appplus.explore.data.ChatWsState
import com.nongyu.appplus.explore.data.ExploreChatWsHolder
import com.nongyu.appplus.explore.logic.ChatImageSizing
import com.nongyu.appplus.explore.logic.ExploreChatMessageReducer
import com.nongyu.appplus.explore.model.ChatUiMessage
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.ChatConversationDetailDto
import com.nongyu.appplus.net.model.ChatMemberIdsBody
import com.nongyu.appplus.net.model.ChatMessageDto
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.shell.state.ProvideCustomBottomBar
import com.nongyu.appplus.net.model.OpenDirectBody
import com.nongyu.appplus.net.model.PatchGroupInfoBody
import com.nongyu.appplus.net.model.PublicProfileDto
import com.nongyu.appplus.profile.data.AvatarImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

internal data class ChatLaunchTarget(
    val conversationId: Long? = null,
    val peerUserId: Long? = null,
    val initialTitle: String = "",
    val isGroup: Boolean = false,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExploreChatSheet(
    target: ChatLaunchTarget,
    uiScale: Float,
    isNight: Boolean,
    onConversationResolved: (Long) -> Unit,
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
    val onBrand = colors.brand.colorOnBrand
    val purpleColor = if (isNight) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    val amberColor = if (isNight) Color(0xFFFB923C) else Color(0xFFC76A0B)
    val amberSoft = if (isNight) Color(0x29FB923C) else Color(0x1FC76A0B)
    val dangerColor = if (isNight) Color(0xFFF87171) else Color(0xFFDC2626)

    val wsClient = remember(context) { ExploreChatWsHolder.get(context) }
    val wsState by wsClient.state.collectAsState()

    var myUserId by remember { mutableLongStateOf(0L) }
    var myAvatarUrl by remember { mutableStateOf<String?>(null) }
    var userProfiles by remember { mutableStateOf<Map<Long, PublicProfileDto>>(emptyMap()) }
    var conversationId by remember(target) { mutableLongStateOf(target.conversationId ?: 0L) }
    var detail by remember(target) { mutableStateOf<ChatConversationDetailDto?>(null) }
    var peerName by remember(target) { mutableStateOf(target.initialTitle) }
    var messages by remember(target) { mutableStateOf<List<ChatUiMessage>>(emptyList()) }
    var isLoading by remember(target) { mutableStateOf(true) }
    var errorMessage by remember(target) { mutableStateOf<String?>(null) }
    var isUploadingImage by remember { mutableStateOf(false) }
    var loadingOlder by remember(target) { mutableStateOf(false) }
    var historyNoMore by remember(target) { mutableStateOf(false) }
    var historyInitialized by remember(target) { mutableStateOf(false) }
    val historyCache = remember(context) { ChatHistoryCacheStore(context) }

    // Step 2: 设置/群聊信息抽屉、子弹窗状态
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showGroupQrDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var profileUserId by remember { mutableStateOf<Long?>(null) }
    var editingNotice by remember { mutableStateOf(false) }
    var noticeDraft by remember { mutableStateOf("") }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        val cid = conversationId
        if (uri == null || cid <= 0L) return@rememberLauncherForActivityResult
        isUploadingImage = true
        scope.launch(Dispatchers.IO) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                withContext(Dispatchers.Main) {
                    isUploadingImage = false
                    showTextToast(context, "无法读取所选图片", uiScale = uiScale)
                }
                return@launch
            }
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val ext = if (mime.contains("png")) "png" else if (mime.contains("webp")) "webp" else "jpg"
            val part = MultipartBody.Part.createFormData(
                "file",
                "chat_img.$ext",
                bytes.toRequestBody(mime.toMediaTypeOrNull()),
            )
            val resp = runCatching { NetHolder.social(context).uploadChatAttachment(part) }.getOrNull()
            withContext(Dispatchers.Main) {
                isUploadingImage = false
                if (resp?.isSuccessful == true && resp.body() != null) {
                    val att = resp.body()!!
                    val clientId = UUID.randomUUID().toString()
                    val sent = wsClient.sendImage(cid, att.key, clientId)
                    messages = ExploreChatMessageReducer.appendPending(
                        messages,
                        ChatUiMessage(
                            key = "pending_$clientId",
                            id = 0L,
                            seq = (messages.maxOfOrNull { it.seq } ?: 0L) + 1L,
                            senderId = myUserId,
                            kind = "image",
                            body = "",
                            attachmentUrl = att.url,
                            recalled = false,
                            createdAt = "",
                            clientMsgId = clientId,
                            pending = sent,
                            failed = !sent,
                        ),
                    )
                    if (!sent) {
                        showTextToast(context, "实时通道未连接，图片未发送", uiScale = uiScale)
                    }
                } else if (resp?.code() != 413) {
                    val errMsg = NetJson.backendErrorMessage(resp).orEmpty()
                    showTextToast(context, errMsg.ifBlank { "图片上传失败" }, uiScale = uiScale)
                }
            }
        }
    }

    DisposableEffect(wsClient) {
        wsClient.ensureConnected()
        onDispose { }
    }

    // 1. 解析会话 ID 并拉取会话详情 + 历史消息（先展示本地缓存，再合并服务端最新一页）
    LaunchedEffect(target) {
        isLoading = true
        errorMessage = null
        withContext(Dispatchers.IO) {
            val profile = NetHolder.profileStore(context).read()
            var uid = profile?.userId ?: 0L
            var selfAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
            if (uid <= 0L || selfAvatar == null) {
                val meOutcome = runCatching { NetHolder.api(context).meNongyu() }.getOrNull()
                val meDto = (meOutcome as? com.nongyu.appplus.net.core.ApiCall.Outcome.Success)?.value
                if (meDto != null) {
                    if (meDto.userId > 0L) uid = meDto.userId
                    if (meDto.avatarUrl.isNotBlank()) selfAvatar = meDto.avatarUrl
                }
            }
            val social = NetHolder.social(context)

            var cid = target.conversationId ?: 0L
            if (cid <= 0L && (target.peerUserId ?: 0L) > 0L) {
                val openResp = runCatching {
                    social.openDirectConversation(OpenDirectBody(peerId = target.peerUserId!!))
                }.getOrNull()
                if (openResp?.isSuccessful == true) {
                    cid = openResp.body()?.id ?: 0L
                } else {
                    val msg = NetJson.backendErrorMessage(openResp).orEmpty()
                    withContext(Dispatchers.Main) {
                        myUserId = uid
                        myAvatarUrl = selfAvatar
                        errorMessage = msg.ifBlank { "暂时无法打开会话" }
                        isLoading = false
                    }
                    return@withContext
                }
            }

            if (cid <= 0L) {
                withContext(Dispatchers.Main) {
                    myUserId = uid
                    myAvatarUrl = selfAvatar
                    errorMessage = "缺少有效的会话 ID"
                    isLoading = false
                }
                return@withContext
            }

            // 先读本地缓存并立即展示，随后请求服务端最新一页合并更新
            val cachedMsgs = historyCache.load(uid, cid)
                .sortedBy { it.seq }
                .map { it.toUiMessage() }
                .let { ExploreChatMessageReducer.normalize(it) }
            if (cachedMsgs.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    myUserId = uid
                    myAvatarUrl = selfAvatar
                    conversationId = cid
                    messages = cachedMsgs
                    isLoading = false
                }
            }

            val detailResp = runCatching { social.getConversation(cid) }.getOrNull()
            val msgResp = runCatching {
                social.listConversationMessages(cid, limit = CHAT_PAGE_SIZE)
            }.getOrNull()

            val detailBody = if (detailResp?.isSuccessful == true) detailResp.body() else null
            var resolvedPeerName = target.initialTitle
            if (detailBody != null) {
                if (detailBody.type == "group") {
                    resolvedPeerName = detailBody.title.ifBlank { resolvedPeerName }
                } else if (resolvedPeerName.isBlank() && detailBody.peerId > 0L) {
                    val pResp = runCatching { social.getUserPublicProfile(detailBody.peerId) }.getOrNull()
                    val nick = pResp?.body()?.nickname?.trim().orEmpty()
                    resolvedPeerName = nick.ifBlank { "用户 ${detailBody.peerId}" }
                }
            }

            val serverItems = if (msgResp?.isSuccessful == true) {
                msgResp.body()?.items.orEmpty()
            } else {
                null
            }
            val serverMsgs = serverItems.orEmpty()
                .sortedBy { it.seq }
                .map { it.toUiMessage() }
            val mergedMsgs = ExploreChatMessageReducer.mergeHistory(cachedMsgs, serverMsgs)
            // 服务端最新一页不足一页 → 说明没有更早的消息了；请求失败不置 noMore，允许下次上滑重试
            val noMore = serverItems != null && serverItems.size < CHAT_PAGE_SIZE

            withContext(Dispatchers.Main) {
                myUserId = uid
                myAvatarUrl = selfAvatar
                conversationId = cid
                detail = detailBody
                noticeDraft = detailBody?.notice.orEmpty()
                peerName = resolvedPeerName.ifBlank { if (target.isGroup) "群聊" else "会话" }
                messages = mergedMsgs
                historyNoMore = noMore
                historyInitialized = true
                isLoading = false
                onConversationResolved(cid)
            }

            val latestSeq = mergedMsgs.filter { it.id > 0L }.maxOfOrNull { it.seq } ?: 0L
            if (latestSeq > 0L) {
                wsClient.sendRead(cid, latestSeq)
            }
        }
    }

    // 1.1 把已确认消息写入本地缓存（pending/失败条目不落盘）
    LaunchedEffect(messages, myUserId, conversationId) {
        if (myUserId <= 0L || conversationId <= 0L) return@LaunchedEffect
        val dtos = messages
            .filter { it.id > 0L && !it.pending && !it.failed }
            .map { it.toDto(conversationId) }
        if (dtos.isNotEmpty()) {
            historyCache.save(myUserId, conversationId, dtos)
        }
    }

    // 2. WS 重连成功时自动补发（sync）
    LaunchedEffect(wsState, conversationId) {
        if (wsState == ChatWsState.CONNECTED && conversationId > 0L) {
            val latestSeq = messages.filter { !it.pending }.maxOfOrNull { it.seq } ?: 0L
            wsClient.sendSync(conversationId, sinceSeq = latestSeq, limit = 100)
        }
    }

    // 3. 监听 WS 事件流
    LaunchedEffect(wsClient, conversationId) {
        wsClient.events.collect { ev ->
            when (ev) {
                is ChatWsEvent.Message -> if (ev.conversationId == conversationId) {
                    val incoming = ev.message.toUiMessage()
                    messages = ExploreChatMessageReducer.applyMessage(messages, incoming)
                    if (incoming.seq > 0L) {
                        wsClient.sendRead(conversationId, incoming.seq)
                    }
                }
                is ChatWsEvent.Ack -> if (ev.message.conversationId == conversationId) {
                    messages = ExploreChatMessageReducer.applyAck(
                        current = messages,
                        clientMsgId = ev.clientMsgId,
                        confirmed = ev.message.toUiMessage(),
                    )
                }
                is ChatWsEvent.Sync -> if (ev.conversationId == conversationId && ev.messages.isNotEmpty()) {
                    val synced = ExploreChatMessageReducer.applySync(
                        current = messages,
                        incoming = ev.messages.map { it.toUiMessage() },
                    )
                    messages = synced
                    val maxSeq = ev.messages.maxOfOrNull { it.seq } ?: 0L
                    if (maxSeq > 0L) wsClient.sendRead(conversationId, maxSeq)
                }
                is ChatWsEvent.Recall -> if (ev.conversationId == conversationId) {
                    messages = ExploreChatMessageReducer.applyRecall(messages, ev.message.id)
                }
                is ChatWsEvent.Error -> {
                    messages = ExploreChatMessageReducer.applyError(messages, ev.clientMsgId)
                    if (ev.message.isNotBlank()) {
                        showTextToast(context, ev.message, uiScale = uiScale)
                    }
                }
                is ChatWsEvent.ConversationChanged -> if (ev.conversationId == conversationId) {
                    withContext(Dispatchers.IO) {
                        val refreshed = runCatching {
                            NetHolder.social(context).getConversation(conversationId)
                        }.getOrNull()?.body()
                        if (refreshed != null) {
                            withContext(Dispatchers.Main) {
                                detail = refreshed
                                if (refreshed.type == "group" && refreshed.title.isNotBlank()) {
                                    peerName = refreshed.title
                                }
                            }
                        }
                    }
                }
                is ChatWsEvent.Read -> Unit
            }
        }
    }

    // 4. 新消息自动滚到底部（仅最新一条变化时；上滑加载旧消息不触发）
    val latestMessageKey = messages.lastOrNull()?.key
    LaunchedEffect(latestMessageKey) {
        if (messages.isNotEmpty()) {
            // LazyColumn 顶部有固定的 history_header item（下标 0），最后一条消息的下标是 messages.size
            listState.animateScrollToItem(messages.size)
        }
    }

    // 4.1 上滑到顶加载更早一页；后端返回空/不足一页后标记 noMore，后续不再请求
    LaunchedEffect(listState, conversationId) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .drop(1)
            .collect { (index, offset) ->
                if (index != 0 || offset != 0) return@collect
                if (!historyInitialized || conversationId <= 0L || historyNoMore || loadingOlder) return@collect
                val oldestSeq = ExploreChatMessageReducer.oldestConfirmedSeq(messages) ?: return@collect
                if (oldestSeq <= 1L) {
                    historyNoMore = true
                    return@collect
                }
                loadingOlder = true
                try {
                    val resp = withContext(Dispatchers.IO) {
                        runCatching {
                            NetHolder.social(context).listConversationMessages(
                                conversationId,
                                beforeSeq = oldestSeq,
                                limit = CHAT_PAGE_SIZE,
                            )
                        }.getOrNull()
                    }
                    if (resp?.isSuccessful == true) {
                        val olderItems = resp.body()?.items.orEmpty()
                        if (olderItems.isNotEmpty()) {
                            messages = ExploreChatMessageReducer.prependOlder(
                                messages,
                                olderItems.sortedBy { it.seq }.map { it.toUiMessage() },
                            )
                        }
                        if (olderItems.size < CHAT_PAGE_SIZE) {
                            historyNoMore = true
                        }
                    }
                } finally {
                    loadingOlder = false
                }
            }
    }

    // 5. 拉取消息发送者头像与昵称（确保左侧用户头像正常显示）
    LaunchedEffect(messages, detail) {
        val neededIds = buildSet {
            detail?.peerId?.takeIf { it > 0L }?.let { add(it) }
            messages.forEach { if (it.senderId > 0L && it.senderId != myUserId) add(it.senderId) }
        }.filter { it !in userProfiles }
        if (neededIds.isEmpty()) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val social = NetHolder.social(context)
            val fetched = mutableMapOf<Long, PublicProfileDto>()
            neededIds.forEach { uid ->
                val resp = runCatching { social.getUserPublicProfile(uid) }.getOrNull()
                if (resp?.isSuccessful == true && resp.body() != null) {
                    fetched[uid] = resp.body()!!
                }
            }
            if (fetched.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    userProfiles = userProfiles + fetched
                }
            }
        }
    }

    BackHandler(
        enabled = true,
        onBack = {
            when {
                profileUserId != null -> profileUserId = null
                showSettingsSheet -> showSettingsSheet = false
                else -> onDismiss()
            }
        },
    )

    val isGroup = (detail?.type == "group") || target.isGroup
    val subtitle = when {
        detail != null && isGroup -> "${detail!!.members.size} 人 · 群聊"
        detail != null && detail!!.peerId > 0L -> "ID ${detail!!.peerId}"
        isGroup -> "群聊"
        else -> ""
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bg)
                .imePadding(),
        ) {
            // 顶部栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBg)
                    .border(1.dp, cardBorder)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = peerName.ifBlank { "聊天" },
                        color = titleColor,
                        fontSize = (15.5f * uiScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = subColor,
                            fontSize = (11f * uiScale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(enabled = conversationId > 0L) {
                            if (!isGroup) {
                                val pid = detail?.peerId ?: target.peerUserId
                                if (pid != null && pid > 0L) {
                                    profileUserId = pid
                                }
                            } else {
                                editingNotice = false
                                noticeDraft = detail?.notice.orEmpty()
                                showSettingsSheet = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(3.5.dp)
                                    .clip(CircleShape)
                                    .background(titleColor),
                            )
                        }
                    }
                }
            }

            // 群公告条
            val notice = detail?.notice?.trim().orEmpty()
            if (isGroup && notice.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .clickable { showSettingsSheet = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "群公告：$notice",
                        color = accent,
                        fontSize = (12f * uiScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // WS 连接状态条
            if (wsState != ChatWsState.CONNECTED && conversationId > 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(amberSoft)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (wsState == ChatWsState.CONNECTING) {
                            "实时通道连接中…"
                        } else {
                            "实时通道已断开，正在重连…"
                        },
                        color = amberColor,
                        fontSize = (12f * uiScale).sp,
                    )
                }
            }

            // 消息列表（底部预留自定义输入底栏高度，避免滚动内容穿到悬浮底栏下方）
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = (76f * uiScale).dp),
            ) {
                val bubbleMaxWidth = responsiveBubbleMaxWidthDp(maxWidth.value).dp
                when {
                    isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "加载会话中…",
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    errorMessage != null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = dangerColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    messages.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "暂无消息，打个招呼吧",
                                color = subColor,
                                fontSize = (13f * uiScale).sp,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 10.dp,
                                bottom = 12.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item(key = "history_header") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val headerText = when {
                                        loadingOlder -> "正在加载更早的消息…"
                                        historyNoMore -> "没有更多消息了"
                                        else -> ""
                                    }
                                    if (headerText.isNotEmpty()) {
                                        Text(
                                            text = headerText,
                                            color = subColor,
                                            fontSize = (11f * uiScale).sp,
                                        )
                                    }
                                }
                            }
                            items(items = messages, key = { it.key }) { msg ->
                                if (msg.recalled) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (msg.senderId == myUserId) "你撤回了一条消息" else "对方撤回了一条消息",
                                            color = subColor,
                                            fontSize = (11f * uiScale).sp,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(cardSoftBg)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                } else {
                                    val isOut = myUserId > 0L && msg.senderId == myUserId
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isOut) Arrangement.End else Arrangement.Start,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        if (!isOut) {
                                            val senderProfile = userProfiles[msg.senderId]
                                            UserAvatar(
                                                avatarUrl = senderProfile?.avatarUrl?.takeIf { it.isNotBlank() },
                                                userId = msg.senderId,
                                                clickAble = true,
                                                size = 34.dp,
                                                containerColor = accent.copy(alpha = 0.16f),
                                                contentColor = accent,
                                                onClick = {
                                                    if (msg.senderId > 0L) {
                                                        profileUserId = msg.senderId
                                                    }
                                                },
                                            )
                                            Spacer(modifier = Modifier.size(8.dp))
                                        }

                                        Column(
                                            horizontalAlignment = if (isOut) Alignment.End else Alignment.Start,
                                            modifier = Modifier.widthIn(max = bubbleMaxWidth),
                                        ) {
                                            if (!isOut && isGroup) {
                                                val senderNick = userProfiles[msg.senderId]?.nickname?.trim().orEmpty()
                                                Text(
                                                    text = senderNick.ifBlank { "成员 ${msg.senderId}" },
                                                    color = subColor,
                                                    fontSize = (11f * uiScale).sp,
                                                    modifier = Modifier.padding(start = 2.dp, bottom = 3.dp),
                                                )
                                            }

                                            val bubbleShape = RoundedCornerShape(
                                                topStart = if (isOut) 16.dp else 5.dp,
                                                topEnd = if (isOut) 5.dp else 16.dp,
                                                bottomStart = 16.dp,
                                                bottomEnd = 16.dp,
                                            )

                                            if (msg.kind == "image") {
                                                val imageUrl = msg.attachmentUrl
                                                var imgBitmap by remember(imageUrl) { mutableStateOf<ImageBitmap?>(null) }
                                                LaunchedEffect(imageUrl) {
                                                    if (imageUrl.isNotBlank()) {
                                                        withContext(Dispatchers.IO) {
                                                            AvatarImageLoader.load(
                                                                context,
                                                                imageUrl,
                                                                maxPx = AvatarImageLoader.CHAT_THUMB_MAX_PX,
                                                            )?.asImageBitmap()
                                                        }?.let { imgBitmap = it }
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(bubbleShape)
                                                        .background(cardBg)
                                                        .border(1.dp, cardBorder, bubbleShape)
                                                        .clickable(enabled = imageUrl.isNotBlank()) {
                                                            previewImageUrl = imageUrl
                                                        }
                                                        .padding(4.dp),
                                                ) {
                                                    val bitmap = imgBitmap
                                                    if (bitmap != null) {
                                                        val density = LocalDensity.current.density
                                                        val maxWidthDp = (bubbleMaxWidth - 8.dp).value.coerceAtLeast(80f)
                                                        val size = ChatImageSizing.fit(
                                                            imageWidthPx = bitmap.width,
                                                            imageHeightPx = bitmap.height,
                                                            density = density,
                                                            maxWidthDp = maxWidthDp,
                                                            maxHeightDp = CHAT_IMAGE_MAX_HEIGHT_DP,
                                                        )
                                                        Image(
                                                            bitmap = bitmap,
                                                            contentDescription = "图片消息",
                                                            contentScale = ContentScale.Fit,
                                                            modifier = Modifier
                                                                .size(
                                                                    width = size.widthDp.dp,
                                                                    height = size.heightDp.dp,
                                                                )
                                                                .clip(RoundedCornerShape(12.dp)),
                                                        )
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(width = 184.dp, height = 120.dp)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .background(cardSoftBg),
                                                            contentAlignment = Alignment.Center,
                                                        ) {
                                                            Text(
                                                                text = "[图片]",
                                                                color = subColor,
                                                                fontSize = (12f * uiScale).sp,
                                                            )
                                                        }
                                                    }
                                                }
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(bubbleShape)
                                                        .background(if (isOut) accent else cardBg)
                                                        .then(
                                                            if (isOut) {
                                                                Modifier
                                                            } else {
                                                                Modifier.border(1.dp, cardBorder, bubbleShape)
                                                            },
                                                        )
                                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                                ) {
                                                    Text(
                                                        text = msg.body,
                                                        color = if (isOut) onBrand else titleColor,
                                                        fontSize = (13.5f * uiScale).sp,
                                                        lineHeight = (19.5f * uiScale).sp,
                                                    )
                                                }
                                            }

                                            if (isOut) {
                                                val statusText = when {
                                                    msg.failed -> "发送失败"
                                                    msg.pending -> "发送中…"
                                                    else -> "已发送"
                                                }
                                                Text(
                                                    text = statusText,
                                                    color = if (msg.failed) dangerColor else subColor,
                                                    fontSize = (10f * uiScale).sp,
                                                    modifier = Modifier.padding(top = 2.dp, end = 2.dp),
                                                )
                                            }
                                        }

                                        if (isOut) {
                                            Spacer(modifier = Modifier.size(8.dp))
                                            UserAvatar(
                                                avatarUrl = myAvatarUrl,
                                                userId = myUserId,
                                                clickAble = false,
                                                size = 34.dp,
                                                containerColor = accent,
                                                contentColor = onBrand,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 底部输入栏：原地替换底部导航栏，输入状态收进独立 composable 避免每次按键重组整页消息列表
            ProvideCustomBottomBar(
                id = "explore:chat:$conversationId",
                imeAware = true,
                showOrb = false,
                heightDp = 50f,
            ) {
                ChatComposer(
                    inBottomBar = true,
                    uiScale = uiScale,
                    cardBg = cardBg,
                    cardSoftBg = cardSoftBg,
                    cardBorder = cardBorder,
                    titleColor = titleColor,
                    subColor = subColor,
                    accent = accent,
                    onBrand = onBrand,
                    canAttach = conversationId > 0L,
                    isUploadingImage = isUploadingImage,
                    canSendConversation = conversationId > 0L,
                    onPickImage = { imagePicker.launch("image/*") },
                    onSendText = { text ->
                        val cid = conversationId
                        if (cid > 0L) {
                            val clientId = UUID.randomUUID().toString()
                            // 先插入 pending 再发 WS 帧：避免本地低延迟后端 message/ack 先到，随后 appendPending 把状态覆盖回发送中
                            messages = ExploreChatMessageReducer.appendPending(
                                messages,
                                ChatUiMessage(
                                    key = "pending_$clientId",
                                    id = 0L,
                                    seq = (messages.maxOfOrNull { it.seq } ?: 0L) + 1L,
                                    senderId = myUserId,
                                    kind = "text",
                                    body = text,
                                    recalled = false,
                                    createdAt = "",
                                    clientMsgId = clientId,
                                    pending = true,
                                    failed = false,
                                ),
                            )
                            val sent = wsClient.sendText(cid, text, clientId)
                            if (!sent) {
                                messages = ExploreChatMessageReducer.applyError(messages, clientId)
                                showTextToast(context, "实时通道未连接，请稍后重试", uiScale = uiScale)
                            }
                        }
                    },
                )
            }
        }

        // ── 聊天设置 / 群聊信息底部抽屉 ──
        if (showSettingsSheet) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showSettingsSheet = false },
                    ),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                        .background(cardBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    // 顶部抓手与标题
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(cardBorder),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isGroup) "群聊信息" else "聊天设置",
                            color = titleColor,
                            fontSize = (16f * uiScale).sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(cardSoftBg)
                                .clickable { showSettingsSheet = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_composer_close),
                                contentDescription = "关闭",
                                tint = subColor,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!isGroup) {
                            val peerId = detail?.peerId ?: target.peerUserId ?: 0L
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                UserAvatar(
                                    avatarUrl = null,
                                    userId = peerId,
                                    clickAble = false,
                                    size = 46.dp,
                                    containerColor = accent.copy(alpha = 0.16f),
                                    contentColor = accent,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peerName.ifBlank { "用户 $peerId" },
                                        color = titleColor,
                                        fontSize = (15.5f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (peerId > 0L) {
                                        Text(
                                            text = "ID $peerId",
                                            color = subColor,
                                            fontSize = (12f * uiScale).sp,
                                        )
                                    }
                                }
                            }

                            if (peerId > 0L) {
                                SheetActionRow(
                                    label = "查看 Ta 的主页",
                                    titleColor = titleColor,
                                    subColor = subColor,
                                    cardBorder = cardBorder,
                                    onClick = {
                                        showSettingsSheet = false
                                        profileUserId = peerId
                                    },
                                )
                                SheetActionRow(
                                    label = "拉黑该用户",
                                    titleColor = dangerColor,
                                    subColor = subColor,
                                    cardBorder = cardBorder,
                                    showChevron = false,
                                    onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            val resp = runCatching {
                                                NetHolder.social(context).blockUser(peerId)
                                            }.getOrNull()
                                            withContext(Dispatchers.Main) {
                                                if (resp?.isSuccessful == true) {
                                                    showSettingsSheet = false
                                                    showTextToast(context, "已拉黑该用户", uiScale = uiScale)
                                                } else {
                                                    val msg = NetJson.backendErrorMessage(resp).orEmpty()
                                                    showTextToast(context, msg.ifBlank { "操作失败" }, uiScale = uiScale)
                                                }
                                            }
                                        }
                                    },
                                )
                            }

                            SheetActionRow(
                                label = "清空当前消息展示",
                                titleColor = dangerColor,
                                subColor = subColor,
                                cardBorder = cardBorder,
                                showChevron = false,
                                onClick = {
                                    messages = emptyList()
                                    showSettingsSheet = false
                                    showTextToast(context, "已清空当前消息展示", uiScale = uiScale)
                                },
                            )
                        } else {
                            val d = detail
                            val members = d?.members.orEmpty()
                            val myRole = members.firstOrNull { it.userId == myUserId }?.role.orEmpty()
                            val isOwner = d?.ownerId == myUserId || myRole == "owner"
                            val canManage = isOwner || myRole == "admin"

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(purpleColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = peerName.firstOrNull()?.toString() ?: "群",
                                        color = purpleColor,
                                        fontSize = (18f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peerName,
                                        color = titleColor,
                                        fontSize = (15.5f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "${members.size} 名成员 · 群号 $conversationId",
                                        color = subColor,
                                        fontSize = (12f * uiScale).sp,
                                    )
                                }
                            }

                            // 群公告
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardSoftBg)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "群公告",
                                        color = titleColor,
                                        fontSize = (12.5f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (canManage) {
                                        Text(
                                            text = if (editingNotice) "保存" else "编辑",
                                            color = accent,
                                            fontSize = (12f * uiScale).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                if (!editingNotice) {
                                                    editingNotice = true
                                                } else {
                                                    val next = noticeDraft.trim()
                                                    scope.launch(Dispatchers.IO) {
                                                        val resp = runCatching {
                                                            NetHolder.social(context).patchGroupInfo(
                                                                conversationId,
                                                                PatchGroupInfoBody(notice = next),
                                                            )
                                                        }.getOrNull()
                                                        withContext(Dispatchers.Main) {
                                                            if (resp?.isSuccessful == true) {
                                                                detail = detail?.copy(notice = next)
                                                                editingNotice = false
                                                                showTextToast(context, "群公告已更新", uiScale = uiScale)
                                                            } else {
                                                                val msg = NetJson.backendErrorMessage(resp).orEmpty()
                                                                showTextToast(context, msg.ifBlank { "更新失败" }, uiScale = uiScale)
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                                if (editingNotice) {
                                    BasicTextField(
                                        value = noticeDraft,
                                        onValueChange = { noticeDraft = it },
                                        textStyle = TextStyle(color = titleColor, fontSize = (12.5f * uiScale).sp),
                                        cursorBrush = SolidColor(accent),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(cardBg)
                                            .padding(8.dp),
                                    )
                                } else {
                                    Text(
                                        text = d?.notice?.ifBlank { "暂无公告" } ?: "暂无公告",
                                        color = subColor,
                                        fontSize = (12.5f * uiScale).sp,
                                        lineHeight = (18f * uiScale).sp,
                                    )
                                }
                            }

                            // 群成员网格
                            Text(
                                text = "群成员",
                                color = subColor,
                                fontSize = (12f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                maxItemsInEachRow = 4,
                            ) {
                                members.forEach { m ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(68.dp)
                                            .clickable {
                                                showSettingsSheet = false
                                                profileUserId = m.userId
                                            },
                                    ) {
                                        Box {
                                            UserAvatar(
                                                avatarUrl = null,
                                                userId = m.userId,
                                                clickAble = false,
                                                size = 40.dp,
                                                containerColor = accent.copy(alpha = 0.16f),
                                                contentColor = accent,
                                            )
                                            if (m.userId == d?.ownerId || m.role == "owner" || m.role == "admin") {
                                                Text(
                                                    text = if (m.userId == d?.ownerId || m.role == "owner") "群主" else "管理",
                                                    color = Color.White,
                                                    fontSize = (9f * uiScale).sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .clip(CircleShape)
                                                        .background(amberColor)
                                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "ID ${m.userId}",
                                            color = titleColor,
                                            fontSize = (10.5f * uiScale).sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable { showInviteDialog = true },
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(cardSoftBg)
                                            .border(1.dp, cardBorder, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_toolbar_add),
                                            contentDescription = "邀请成员",
                                            tint = subColor,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "邀请",
                                        color = subColor,
                                        fontSize = (10.5f * uiScale).sp,
                                    )
                                }
                            }

                            SheetActionRow(
                                label = "群二维码",
                                titleColor = titleColor,
                                subColor = subColor,
                                cardBorder = cardBorder,
                                onClick = { showGroupQrDialog = true },
                            )

                            SheetActionRow(
                                label = if (isOwner) "解散群聊" else "退出群聊",
                                titleColor = dangerColor,
                                subColor = subColor,
                                cardBorder = cardBorder,
                                showChevron = false,
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        val social = NetHolder.social(context)
                                        val ok = if (isOwner) {
                                            runCatching { social.disbandGroup(conversationId).isSuccessful }.getOrDefault(false)
                                        } else {
                                            runCatching {
                                                social.removeGroupMember(conversationId, myUserId).isSuccessful
                                            }.getOrDefault(false)
                                        }
                                        withContext(Dispatchers.Main) {
                                            if (ok) {
                                                showSettingsSheet = false
                                                showTextToast(
                                                    context,
                                                    if (isOwner) "已解散群聊" else "已退出群聊",
                                                    uiScale = uiScale,
                                                )
                                                onDismiss()
                                            } else {
                                                showTextToast(context, "操作失败", uiScale = uiScale)
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        if (showGroupQrDialog && conversationId > 0L) {
            ExploreMeQrDialog(
                uiScale = uiScale,
                isNight = isNight,
                groupId = conversationId,
                groupTitle = peerName,
                onDismiss = { showGroupQrDialog = false },
            )
        }

        if (showInviteDialog && conversationId > 0L) {
            InviteGroupMembersDialog(
                conversationId = conversationId,
                existingMemberIds = detail?.members?.map { it.userId }?.toSet().orEmpty(),
                uiScale = uiScale,
                isNight = isNight,
                onInvited = { updated ->
                    detail = updated
                    showInviteDialog = false
                },
                onDismiss = { showInviteDialog = false },
            )
        }

        if (profileUserId != null) {
            ExploreUserDetailSheet(
                userId = profileUserId!!,
                initialAvatarUrl = null,
                uiScale = uiScale,
                isNight = isNight,
                onDismiss = { profileUserId = null },
            )
        }

        previewImageUrl?.let { url ->
            ChatImagePreviewDialog(
                url = url,
                uiScale = uiScale,
                onDismiss = { previewImageUrl = null },
            )
        }
    }
}

@Composable
private fun ChatImagePreviewDialog(
    url: String,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = withContext(Dispatchers.IO) {
            AvatarImageLoader.load(
                context,
                url,
                maxPx = AvatarImageLoader.FULL_PREVIEW_MAX_PX,
            )?.asImageBitmap()
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            val image = bitmap
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "查看图片",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            } else {
                Text(
                    text = "图片加载中…",
                    color = Color.White,
                    fontSize = (13f * uiScale).sp,
                )
            }
        }
    }
}

@Composable
private fun ChatComposer(
    inBottomBar: Boolean = false,
    uiScale: Float,
    cardBg: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    onBrand: Color,
    canAttach: Boolean,
    isUploadingImage: Boolean,
    canSendConversation: Boolean,
    onPickImage: () -> Unit,
    onSendText: (String) -> Unit,
) {
    var inputText by remember { mutableStateOf("") }
    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(
        modifier = Modifier
            .then(if (inBottomBar) Modifier.fillMaxSize() else Modifier.fillMaxWidth().background(cardBg)),
        verticalArrangement = if (inBottomBar) Arrangement.Center else Arrangement.Top,
    ) {
        if (!inBottomBar) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(cardBorder),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (inBottomBar) 10.dp else 12.dp,
                    end = if (inBottomBar) 10.dp else 12.dp,
                    top = if (inBottomBar) 0.dp else 10.dp,
                    bottom = if (inBottomBar) 0.dp else if (imeOpen) 10.dp else (104f * uiScale).dp,
                ),
            verticalAlignment = if (inBottomBar) Alignment.CenterVertically else Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(cardSoftBg)
                    .border(1.dp, cardBorder, CircleShape)
                    .clickable(enabled = canAttach && !isUploadingImage, onClick = onPickImage),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_toolbar_add),
                    contentDescription = "发送图片",
                    tint = subColor,
                    modifier = Modifier.size(17.dp),
                )
            }

            val inputStyle = TextStyle(
                color = titleColor,
                fontSize = (13.5f * uiScale).sp,
                lineHeight = (19f * uiScale).sp,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardSoftBg)
                    .heightIn(min = 38.dp)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    textStyle = inputStyle,
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 80.dp),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (inputText.isEmpty()) {
                                BasicText(
                                    text = if (isUploadingImage) "图片上传中…" else "发消息…",
                                    style = inputStyle.copy(color = subColor),
                                    maxLines = 1,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }

            val canSend = inputText.trim().isNotEmpty() && canSendConversation
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (canSend) accent else cardSoftBg)
                    .clickable(enabled = canSend) {
                        val text = inputText.trim()
                        if (text.isNotEmpty() && canSendConversation) {
                            onSendText(text)
                            inputText = ""
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_composer_send),
                    contentDescription = "发送",
                    tint = if (canSend) onBrand else subColor,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    label: String,
    titleColor: Color,
    subColor: Color,
    cardBorder: Color,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = titleColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (showChevron) {
            Icon(
                painter = painterResource(R.drawable.ic_me_chevron),
                contentDescription = null,
                tint = subColor,
                modifier = Modifier.size(15.dp),
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.8.dp)
            .background(cardBorder.copy(alpha = 0.6f)),
    )
}

@Composable
private fun InviteGroupMembersDialog(
    conversationId: Long,
    existingMemberIds: Set<Long>,
    uiScale: Float,
    isNight: Boolean,
    onInvited: (ChatConversationDetailDto) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var friendIds by remember { mutableStateOf<List<Long>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val resp = runCatching { NetHolder.social(context).listFriends() }.getOrNull()
            val ids = resp?.body()?.items.orEmpty()
                .map { it.userId }
                .filterNot { it in existingMemberIds }
            withContext(Dispatchers.Main) {
                friendIds = ids
                isLoading = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "邀请好友入群",
                color = titleColor,
                fontSize = (16f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
            when {
                isLoading -> Text(text = "加载好友列表中…", color = subColor, fontSize = (13f * uiScale).sp)
                friendIds.isEmpty() -> Text(text = "暂无可邀请的好友", color = subColor, fontSize = (13f * uiScale).sp)
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        friendIds.forEach { uid ->
                            val picked = uid in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (picked) accent.copy(alpha = 0.12f) else cardSoftBg)
                                    .clickable {
                                        selected = if (picked) selected - uid else selected + uid
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                UserAvatar(
                                    avatarUrl = null,
                                    userId = uid,
                                    clickAble = false,
                                    size = 32.dp,
                                    containerColor = accent.copy(alpha = 0.16f),
                                    contentColor = accent,
                                )
                                Text(
                                    text = "用户 $uid",
                                    color = titleColor,
                                    fontSize = (13.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (picked) "已选" else "选择",
                                    color = if (picked) accent else subColor,
                                    fontSize = (12f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "取消",
                    color = subColor,
                    fontSize = (13.5f * uiScale).sp,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected.isNotEmpty()) accent else cardSoftBg)
                        .clickable(enabled = selected.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                val resp = runCatching {
                                    NetHolder.social(context).addGroupMembers(
                                        conversationId,
                                        ChatMemberIdsBody(userIds = selected.toList()),
                                    )
                                }.getOrNull()
                                withContext(Dispatchers.Main) {
                                    if (resp?.isSuccessful == true && resp.body() != null) {
                                        showTextToast(context, "已邀请入群", uiScale = uiScale)
                                        onInvited(resp.body()!!)
                                    } else {
                                        showTextToast(context, "邀请失败", uiScale = uiScale)
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "确认邀请",
                        color = if (selected.isNotEmpty()) Color.White else subColor,
                        fontSize = (13.5f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private fun ChatMessageDto.toUiMessage(): ChatUiMessage = ChatUiMessage(
    key = "msg_${id}_$seq",
    id = id,
    seq = seq,
    senderId = senderId,
    kind = kind,
    body = body,
    attachmentUrl = attachmentUrl.orEmpty(),
    recalled = recalled,
    createdAt = createdAt,
    clientMsgId = clientMsgId,
)

private fun ChatUiMessage.toDto(conversationId: Long): ChatMessageDto = ChatMessageDto(
    id = id,
    conversationId = conversationId,
    seq = seq,
    senderId = senderId,
    kind = kind,
    body = body,
    attachmentUrl = attachmentUrl.takeIf { it.isNotBlank() },
    recalled = recalled,
    createdAt = createdAt,
    clientMsgId = clientMsgId,
)

private const val CHAT_PAGE_SIZE = 50
private const val CHAT_IMAGE_MAX_HEIGHT_DP = 280f
