package com.nongyu.appplus.explore.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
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
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.logic.ContactEntry
import com.nongyu.appplus.explore.logic.ContactKind
import com.nongyu.appplus.explore.logic.ExploreFriendsSortLogic
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.FriendRequestDto
import com.nongyu.appplus.net.model.GroupSearchItemDto
import com.nongyu.appplus.net.model.JoinGroupBody
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SendFriendRequestBody
import com.nongyu.appplus.net.model.UserSearchItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ExploreMeFriendsSheet(
    uiScale: Float,
    isNight: Boolean,
    unreadMessageCount: Int,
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
    onSwitchToMessages: () -> Unit,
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
    val purpleColor = if (isNight) Color(0xFFA78BFA) else Color(0xFF7C3AED)
    val dangerColor = if (isNight) Color(0xFFF87171) else Color(0xFFDC2626)

    var searchQuery by remember { mutableStateOf("") }
    var searchUsers by remember { mutableStateOf<List<UserSearchItemDto>>(emptyList()) }
    var searchGroups by remember { mutableStateOf<List<GroupSearchItemDto>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var showAddMenu by remember { mutableStateOf(false) }
    var groupQrTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var incomingRequests by remember { mutableStateOf<List<FriendRequestDto>>(emptyList()) }
    var outgoingRequests by remember { mutableStateOf<List<FriendRequestDto>>(emptyList()) }
    var rawContacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var activeDragLetter by remember { mutableStateOf<Char?>(null) }
    var indexBarHeightPx by remember { mutableIntStateOf(1) }

    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            searchUsers = emptyList()
            searchGroups = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(260)
        withContext(Dispatchers.IO) {
            val social = NetHolder.social(context)
            val uResp = runCatching { social.searchUsers(q) }.getOrNull()
            val gResp = runCatching { social.searchGroups(q) }.getOrNull()
            val uItems = if (uResp?.isSuccessful == true) uResp.body()?.items.orEmpty() else emptyList()
            val gItems = if (gResp?.isSuccessful == true) gResp.body()?.items.orEmpty() else emptyList()
            withContext(Dispatchers.Main) {
                searchUsers = uItems
                searchGroups = gItems
                isSearching = false
            }
        }
    }

    LaunchedEffect(reloadKey) {
        withContext(Dispatchers.IO) {
            val social = NetHolder.social(context)
            val friendsResp = runCatching { social.listFriends() }.getOrNull()
            val convResp = runCatching { social.listConversations() }.getOrNull()
            val inReqResp = runCatching { social.listFriendRequests(direction = "incoming") }.getOrNull()
            val outReqResp = runCatching { social.listFriendRequests(direction = "outgoing") }.getOrNull()

            val friends = if (friendsResp?.isSuccessful == true) {
                friendsResp.body()?.items.orEmpty().map { f ->
                    ContactEntry(
                        id = f.userId,
                        kind = ContactKind.FRIEND,
                        displayName = "用户 ${f.userId}",
                        subtitle = "ID ${f.userId}",
                    )
                }
            } else {
                emptyList()
            }

            val groups = if (convResp?.isSuccessful == true) {
                convResp.body()?.items.orEmpty()
                    .filter { it.type == "group" }
                    .map { g ->
                        ContactEntry(
                            id = g.id,
                            kind = ContactKind.GROUP,
                            displayName = g.title.ifBlank { "群聊 ${g.id}" },
                            subtitle = g.lastMessage?.body?.takeIf { it.isNotBlank() } ?: "群聊会话 · ID ${g.id}",
                            unreadCount = g.unread,
                        )
                    }
            } else {
                emptyList()
            }

            val inReqs = if (inReqResp?.isSuccessful == true) inReqResp.body()?.items.orEmpty() else emptyList()
            val outReqs = if (outReqResp?.isSuccessful == true) outReqResp.body()?.items.orEmpty() else emptyList()

            withContext(Dispatchers.Main) {
                rawContacts = friends + groups
                incomingRequests = inReqs
                outgoingRequests = outReqs
                isLoading = false
            }
        }
    }

    val sections = remember(rawContacts, searchQuery) {
        ExploreFriendsSortLogic.filterAndGroup(rawContacts, searchQuery)
    }
    val pendingIncomingCount = remember(incomingRequests) {
        incomingRequests.count { it.status == "pending" }
    }

    // 计算每个字母在 LazyColumn 中对应的 item index
    val sectionStartIndices = remember(sections) {
        val map = HashMap<Char, Int>()
        var cursor = 0
        sections.forEach { sec ->
            map[sec.letter] = cursor
            cursor += 1 + sec.items.size
        }
        map
    }
    val listState = rememberLazyListState()

    fun jumpToLetter(letter: Char) {
        activeDragLetter = letter
        val targetIndex = sectionStartIndices[letter] ?: return
        scope.launch {
            listState.scrollToItem(targetIndex)
        }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部栏：左侧返回 + 当前页标题「朋友」，右侧单按钮（XML 矢量图标「信息」+ 红点）快速切换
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

                Text(
                    text = "朋友",
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )

                // 右侧单按钮切换：当前为「朋友」，显示 XML 矢量图「信息」按钮（带未读红点）
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onSwitchToMessages),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_me_message),
                        contentDescription = "切换到信息",
                        tint = titleColor,
                        modifier = Modifier.size(17.dp),
                    )
                    if (unreadMessageCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dangerColor),
                        )
                    }
                }
            }

            // 父盒子 1：搜索
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardSoftBg)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_me_friends),
                            contentDescription = null,
                            tint = subColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "搜索好友 / 群聊（支持名称或 ID）",
                                    color = subColor,
                                    fontSize = (12.5f * uiScale).sp,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = titleColor,
                                    fontSize = (13f * uiScale).sp,
                                ),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                painter = painterResource(R.drawable.ic_composer_close),
                                contentDescription = "清空",
                                tint = subColor,
                                modifier = Modifier
                                    .size(15.dp)
                                    .clickable { searchQuery = "" },
                            )
                        }
                    }

                    // 搜索旁「+」按钮与快捷菜单弹窗（扫一扫 / 创建群聊 / 我的二维码）
                    Box {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(cardSoftBg)
                                .border(1.dp, cardBorder, CircleShape)
                                .clickable { showAddMenu = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_toolbar_add),
                                contentDescription = "更多操作",
                                tint = titleColor,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showAddMenu,
                            onDismissRequest = { showAddMenu = false },
                            containerColor = cardBg,
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "扫一扫",
                                        color = titleColor,
                                        fontSize = (13f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_me_scan),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(17.dp),
                                    )
                                },
                                onClick = {
                                    showAddMenu = false
                                    onOpenScan()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "创建群聊",
                                        color = titleColor,
                                        fontSize = (13f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_me_friends),
                                        contentDescription = null,
                                        tint = purpleColor,
                                        modifier = Modifier.size(17.dp),
                                    )
                                },
                                onClick = {
                                    showAddMenu = false
                                    onOpenCreateGroup()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "我的二维码",
                                        color = titleColor,
                                        fontSize = (13f * uiScale).sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_me_qr),
                                        contentDescription = null,
                                        tint = titleColor,
                                        modifier = Modifier.size(17.dp),
                                    )
                                },
                                onClick = {
                                    showAddMenu = false
                                    onOpenQr()
                                },
                            )
                        }
                    }
                }

            }

            if (searchQuery.trim().isNotEmpty()) {
                FriendsSearchResultList(
                    uiScale = uiScale,
                    isSearching = isSearching,
                    users = searchUsers,
                    groups = searchGroups,
                    cardBg = cardBg,
                    cardSoftBg = cardSoftBg,
                    cardBorder = cardBorder,
                    titleColor = titleColor,
                    subColor = subColor,
                    accent = accent,
                    purpleColor = purpleColor,
                    onReload = { reloadKey++ },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                )
            } else {
            // 独立盒子：「新朋友」（点击弹窗；仅在有待处理申请时显示红点数字）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenNewFriends)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "新朋友",
                    color = titleColor,
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (pendingIncomingCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(dangerColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (pendingIncomingCount > 99) "99" else pendingIncomingCount.toString(),
                            color = Color.White,
                            fontSize = (10.5f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Icon(
                    painter = painterResource(R.drawable.ic_me_chevron),
                    contentDescription = null,
                    tint = subColor,
                    modifier = Modifier.size(15.dp),
                )
            }

            // 父盒子 2：列表（按拼音/字母分组的好友与群聊 + 右侧字母滑动索引，紧贴导航栏上方）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 22.dp),
                ) {

                    if (isLoading) {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "加载好友与群聊中...",
                                    color = subColor,
                                    fontSize = (12.5f * uiScale).sp,
                                )
                            }
                        }
                    } else if (sections.isEmpty()) {
                        item(key = "empty") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (searchQuery.isBlank()) "暂无好友或群聊" else "未找到匹配的好友或群聊",
                                    color = subColor,
                                    fontSize = (12.5f * uiScale).sp,
                                )
                            }
                        }
                    } else {
                        sections.forEach { sec ->
                            item(key = "sec_${sec.letter}") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(cardSoftBg)
                                        .padding(horizontal = 14.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = sec.letter.toString(),
                                        color = accent,
                                        fontSize = (11.5f * uiScale).sp,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                }
                            }
                            items(
                                items = sec.items,
                                key = { "${it.kind}_${it.id}" },
                            ) { contact ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showTextToast(
                                                context,
                                                "${if (contact.kind == ContactKind.GROUP) "群聊" else "好友"}：${contact.displayName}（会话详情页待接入）",
                                                uiScale = uiScale,
                                            )
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val isGroup = contact.kind == ContactKind.GROUP
                                    if (isGroup) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(purpleColor.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = contact.displayName.firstOrNull()?.toString() ?: "群",
                                                color = purpleColor,
                                                fontSize = (14f * uiScale).sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    } else {
                                        com.nongyu.appplus.design.UserAvatar(
                                            avatarUrl = null,
                                            userId = contact.id,
                                            clickAble = true,
                                            size = 38.dp,
                                            containerColor = accent.copy(alpha = 0.16f),
                                            contentColor = accent,
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = contact.displayName,
                                                color = titleColor,
                                                fontSize = (13.5f * uiScale).sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = if (isGroup) "群聊" else "好友",
                                                color = if (isGroup) purpleColor else accent,
                                                fontSize = (9.5f * uiScale).sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isGroup) purpleColor.copy(alpha = 0.12f) else accent.copy(alpha = 0.12f),
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                            )
                                        }
                                        if (contact.subtitle.isNotBlank()) {
                                            Text(
                                                text = contact.subtitle,
                                                color = subColor,
                                                fontSize = (11f * uiScale).sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (isGroup) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(cardSoftBg)
                                                .clickable { groupQrTarget = contact.id to contact.displayName },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_me_qr),
                                                contentDescription = "群二维码",
                                                tint = subColor,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                    if (contact.unreadCount > 0L) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(dangerColor)
                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = contact.unreadCount.toString(),
                                                color = Color.White,
                                                fontSize = (10f * uiScale).sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 右侧 A-Z 字母快速滑动索引条（上下留白，不顶边）
                val letters = ExploreFriendsSortLogic.INDEX_LETTERS
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(22.dp)
                        .padding(vertical = 18.dp)
                        .onSizeChanged { indexBarHeightPx = it.height.coerceAtLeast(1) }
                        .pointerInput(sections) {
                            detectTapGestures { offset ->
                                val idx = ((offset.y / indexBarHeightPx) * letters.size)
                                    .toInt()
                                    .coerceIn(0, letters.lastIndex)
                                jumpToLetter(letters[idx])
                                activeDragLetter = null
                            }
                        }
                        .pointerInput(sections) {
                            detectVerticalDragGestures(
                                onDragEnd = { activeDragLetter = null },
                                onDragCancel = { activeDragLetter = null },
                            ) { change, _ ->
                                val idx = ((change.position.y / indexBarHeightPx) * letters.size)
                                    .toInt()
                                    .coerceIn(0, letters.lastIndex)
                                jumpToLetter(letters[idx])
                            }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    letters.forEach { ch ->
                        val hasSection = sectionStartIndices.containsKey(ch)
                        val isActive = activeDragLetter == ch
                        Text(
                            text = ch.toString(),
                            color = when {
                                isActive -> accent
                                hasSection -> titleColor
                                else -> subColor.copy(alpha = 0.45f)
                            },
                            fontSize = (7.5f * uiScale).sp,
                            lineHeight = (8.5f * uiScale).sp,
                            fontWeight = if (isActive || hasSection) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }

                // 滑动时的中央字母浮窗提示
                val dragCh = activeDragLetter
                if (dragCh != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = dragCh.toString(),
                            color = Color.White,
                            fontSize = (24f * uiScale).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
            }
        }

        if (showNewFriendsDialog) {
            NewFriendsDialog(
                uiScale = uiScale,
                cardBg = cardBg,
                cardSoftBg = cardSoftBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                accent = accent,
                incomingRequests = incomingRequests,
                outgoingRequests = outgoingRequests,
                onAcceptIncoming = { reqId ->
                    scope.launch(Dispatchers.IO) {
                        val resp = runCatching {
                            NetHolder.social(context).acceptFriendRequest(reqId)
                        }.getOrNull()
                        val err = if (resp?.isSuccessful == true) null else NetJson.backendErrorMessage(resp)
                        withContext(Dispatchers.Main) {
                            if (resp?.isSuccessful == true) reloadKey++
                            else if (err != null) showTextToast(context, err, uiScale = uiScale)
                        }
                    }
                },
                onRejectIncoming = { reqId ->
                    scope.launch(Dispatchers.IO) {
                        val resp = runCatching {
                            NetHolder.social(context).rejectFriendRequest(reqId)
                        }.getOrNull()
                        val err = if (resp?.isSuccessful == true) null else NetJson.backendErrorMessage(resp)
                        withContext(Dispatchers.Main) {
                            if (resp?.isSuccessful == true) reloadKey++
                            else if (err != null) showTextToast(context, err, uiScale = uiScale)
                        }
                    }
                },
                onCancelOutgoing = { reqId ->
                    scope.launch(Dispatchers.IO) {
                        val resp = runCatching {
                            NetHolder.social(context).cancelFriendRequest(reqId)
                        }.getOrNull()
                        val err = if (resp?.isSuccessful == true) null else NetJson.backendErrorMessage(resp)
                        withContext(Dispatchers.Main) {
                            if (resp?.isSuccessful == true) reloadKey++
                            else if (err != null) showTextToast(context, err, uiScale = uiScale)
                        }
                    }
                },
                onDismiss = onCloseNewFriends,
            )
        }

        if (showQrDialog || groupQrTarget != null) {
            ExploreMeQrDialog(
                uiScale = uiScale,
                isNight = isNight,
                groupId = groupQrTarget?.first,
                groupTitle = groupQrTarget?.second,
                onDismiss = {
                    groupQrTarget = null
                    if (showQrDialog) onCloseQr()
                },
            )
        }

        if (showCreateGroupDialog) {
            ExploreMeCreateGroupDialog(
                uiScale = uiScale,
                isNight = isNight,
                contacts = rawContacts,
                onCreated = { reloadKey++ },
                onDismiss = onCloseCreateGroup,
            )
        }
    }
}

@Composable
private fun NewFriendsDialog(
    uiScale: Float,
    cardBg: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    incomingRequests: List<FriendRequestDto>,
    outgoingRequests: List<FriendRequestDto>,
    onAcceptIncoming: (Long) -> Unit,
    onRejectIncoming: (Long) -> Unit,
    onCancelOutgoing: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "新朋友",
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(cardSoftBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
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
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "其他人申请（好友 / 群聊）",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                if (incomingRequests.isEmpty()) {
                    Text(
                        text = "暂无收到的申请",
                        color = subColor.copy(alpha = 0.75f),
                        fontSize = (12f * uiScale).sp,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    incomingRequests.forEach { req ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardSoftBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "用户 ${req.fromUserId} 申请添加好友",
                                    color = titleColor,
                                    fontSize = (12.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (req.message.isNotBlank()) {
                                    Text(
                                        text = req.message,
                                        color = subColor,
                                        fontSize = (11f * uiScale).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (req.status == "pending") {
                                Text(
                                    text = "同意",
                                    color = Color.White,
                                    fontSize = (11f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accent)
                                        .clickable { onAcceptIncoming(req.id) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                                Text(
                                    text = "拒绝",
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(1.dp, cardBorder, CircleShape)
                                        .clickable { onRejectIncoming(req.id) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            } else {
                                Text(
                                    text = requestStatusLabel(req.status),
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "最近我的申请",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                if (outgoingRequests.isEmpty()) {
                    Text(
                        text = "暂无发出的申请",
                        color = subColor.copy(alpha = 0.75f),
                        fontSize = (12f * uiScale).sp,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                } else {
                    outgoingRequests.forEach { req ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardSoftBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "申请添加 用户 ${req.toUserId}",
                                color = titleColor,
                                fontSize = (12.5f * uiScale).sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = requestStatusLabel(req.status),
                                color = if (req.status == "pending") accent else subColor,
                                fontSize = (11f * uiScale).sp,
                                fontWeight = FontWeight.Medium,
                            )
                            if (req.status == "pending") {
                                Text(
                                    text = "撤回",
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(1.dp, cardBorder, CircleShape)
                                        .clickable { onCancelOutgoing(req.id) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun requestStatusLabel(status: String): String = when (status) {
    "pending" -> "待处理"
    "accepted" -> "已通过"
    "rejected" -> "已拒绝"
    else -> status
}

@Composable
private fun FriendsSearchResultList(
    uiScale: Float,
    isSearching: Boolean,
    users: List<UserSearchItemDto>,
    groups: List<GroupSearchItemDto>,
    cardBg: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    purpleColor: Color,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            when {
                isSearching -> {
                    item(key = "searching") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "搜索中...",
                                color = subColor,
                                fontSize = (12.5f * uiScale).sp,
                            )
                        }
                    }
                }
                users.isEmpty() && groups.isEmpty() -> {
                    item(key = "no_results") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "未找到匹配的用户或群聊",
                                color = subColor,
                                fontSize = (12.5f * uiScale).sp,
                            )
                        }
                    }
                }
                else -> {
                    items(items = users, key = { "u_${it.userId}" }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            UserAvatar(
                                avatarUrl = user.avatarUrl,
                                userId = user.userId,
                                clickAble = true,
                                size = 42.dp,
                                containerColor = accent.copy(alpha = 0.14f),
                                contentColor = accent,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = user.nickname.ifBlank { "用户 ${user.userId}" },
                                    color = titleColor,
                                    fontSize = (14f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "ID ${user.userId}",
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                    maxLines = 1,
                                )
                            }
                            if (user.isFriend) {
                                Text(
                                    text = "已是好友",
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                )
                            } else {
                                Text(
                                    text = "添加",
                                    color = Color.White,
                                    fontSize = (11.5f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accent)
                                        .clickable {
                                            scope.launch {
                                                val (ok, msg) = withContext(Dispatchers.IO) {
                                                    val resp = runCatching {
                                                        NetHolder.social(context).sendFriendRequest(
                                                            SendFriendRequestBody(
                                                                toUserId = user.userId,
                                                                message = "你好，请求添加好友",
                                                            ),
                                                        )
                                                    }.getOrNull()
                                                    if (resp?.isSuccessful == true) {
                                                        true to "已向 ${user.nickname.ifBlank { "用户 ${user.userId}" }} 发送好友申请"
                                                    } else {
                                                        false to NetJson.backendErrorMessage(resp)
                                                    }
                                                }
                                                msg?.let { showTextToast(context, it, uiScale = uiScale) }
                                                if (ok) onReload()
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    items(items = groups, key = { "g_${it.groupId}" }) { group ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(purpleColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = group.title.firstOrNull()?.toString() ?: "群",
                                    color = purpleColor,
                                    fontSize = (15f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = group.title.ifBlank { "群聊 ${group.groupId}" },
                                    color = titleColor,
                                    fontSize = (14f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "群 ID ${group.groupId} · ${group.memberCount} 人",
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                    maxLines = 1,
                                )
                            }
                            if (group.isMember) {
                                Text(
                                    text = "已加入",
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                )
                            } else {
                                Text(
                                    text = "加入",
                                    color = Color.White,
                                    fontSize = (11.5f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(purpleColor)
                                        .clickable {
                                            scope.launch {
                                                val (ok, msg) = withContext(Dispatchers.IO) {
                                                    val resp = runCatching {
                                                        NetHolder.social(context).joinGroup(
                                                            group.groupId,
                                                            JoinGroupBody(message = "搜索申请加入"),
                                                        )
                                                    }.getOrNull()
                                                    if (resp?.isSuccessful == true) {
                                                        val label = if (resp.body()?.Status == "joined") "已加入群聊" else "已提交入群申请"
                                                        true to label
                                                    } else {
                                                        false to NetJson.backendErrorMessage(resp)
                                                    }
                                                }
                                                msg?.let { showTextToast(context, it, uiScale = uiScale) }
                                                if (ok) onReload()
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
