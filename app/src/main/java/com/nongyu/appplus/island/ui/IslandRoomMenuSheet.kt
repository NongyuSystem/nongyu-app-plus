package com.nongyu.appplus.island.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.MetaverseRoomViewDto
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.UpdatePersonalRoomRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 岛屿右上角 `•••` 房间菜单弹窗：
 * - 查看并切换公共/个人房间（支持密码房口令输入）
 * - 创建/进入本人个人房间
 * - 当前处于本人个人房间时支持修改标题与可见性（public / friends / private）
 */
@Composable
internal fun IslandRoomMenuDialog(
    currentRoomKey: String,
    selfUserId: Long,
    uiScale: Float,
    onSwitchRoom: (roomKey: String, password: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = Color(0xFF1E6B4B)
    val ink = Color(0xFF1C3126)
    val sub = Color(0xFF60766A)
    val border = Color(0x281E6B4B)
    val cardBg = Color(0xFFF3F8F5)

    var loading by remember { mutableStateOf(false) }
    var acting by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var rooms by remember { mutableStateOf<List<MetaverseRoomViewDto>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var passwordTarget by remember { mutableStateOf<MetaverseRoomViewDto?>(null) }
    var passwordInput by remember { mutableStateOf("") }

    var editRoomKey by remember { mutableStateOf<String?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editVisibility by remember { mutableStateOf("public") }

    LaunchedEffect(refreshTick) {
        loading = true
        errorMsg = null
        val res = withContext(Dispatchers.IO) {
            runCatching { NetHolder.metaverse(context).listRooms() }.getOrNull()
        }
        when {
            res == null -> errorMsg = "获取房间列表失败（网络异常）"
            res.isSuccessful -> rooms = res.body()?.items.orEmpty()
            else -> {
                val err = NetJson.parseErrorEnvelope(res.errorBody())
                errorMsg = err?.message?.takeIf { it.isNotBlank() } ?: "获取房间列表失败（${res.code()}）"
            }
        }
        loading = false
    }

    val currentRoomMeta = rooms.firstOrNull { it.roomKey == currentRoomKey }
    val isCurrentOwner = currentRoomMeta?.roomType == "personal" &&
        selfUserId > 0L && currentRoomMeta.ownerUserId == selfUserId

    AlertDialog(
        onDismissRequest = { if (!acting) onDismiss() },
        containerColor = Color(0xFFFFFDF8),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "岛屿房间",
                    color = ink,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (loading) "刷新中…" else "刷新",
                    color = accent,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !loading) { refreshTick++ }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 我的个人房间入口
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent)
                        .clickable(enabled = !acting) {
                            acting = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching { NetHolder.metaverse(context).ensurePersonalRoom() }.getOrNull()
                                }
                                acting = false
                                if (res?.isSuccessful == true && res.body()?.roomKey?.isNotBlank() == true) {
                                    val rk = res.body()!!.roomKey
                                    onSwitchRoom(rk, "")
                                    onDismiss()
                                } else {
                                    val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                                    showTextToast(
                                        context,
                                        err?.message?.takeIf { it.isNotBlank() } ?: "打开个人房间失败",
                                        uiScale = uiScale,
                                    )
                                }
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (acting) "处理中…" else "进入我的个人房间",
                        color = Color.White,
                        fontSize = (13.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                // 若当前已在自己的个人房间，提供轻量设置入口
                if (isCurrentOwner && currentRoomMeta != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardBg)
                            .border(1.dp, border, RoundedCornerShape(10.dp))
                            .clickable {
                                editRoomKey = currentRoomMeta.roomKey
                                editTitle = currentRoomMeta.title
                                editVisibility = currentRoomMeta.visibility
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "修改当前个人房间设置",
                            color = accent,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                errorMsg?.let { msg ->
                    Text(text = msg, color = Color(0xFFDC2626), fontSize = (12f * uiScale).sp)
                }

                if (!loading && errorMsg == null && rooms.isEmpty()) {
                    Text(text = "暂无其他可用房间", color = sub, fontSize = (12.5f * uiScale).sp)
                }

                rooms.forEach { room ->
                    val isCurrent = room.roomKey == currentRoomKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isCurrent) Color(0xFFE3F3EA) else cardBg)
                            .border(1.dp, if (isCurrent) accent.copy(alpha = 0.5f) else border, RoundedCornerShape(12.dp))
                            .clickable(enabled = !acting && !isCurrent) {
                                if (room.hasPassword) {
                                    passwordTarget = room
                                    passwordInput = ""
                                } else {
                                    onSwitchRoom(room.roomKey, "")
                                    onDismiss()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = room.title.ifBlank { room.roomKey },
                                color = ink,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta = buildList {
                                add(if (room.roomType == "public") "公共" else "个人")
                                add(visibilityLabel(room.visibility))
                                if (room.hasPassword) add("需口令")
                            }.joinToString(" · ")
                            Text(text = meta, color = sub, fontSize = (11f * uiScale).sp)
                        }
                        Text(
                            text = if (isCurrent) "当前" else "${room.onlineCount}/${room.maxPlayers}",
                            color = if (isCurrent) accent else sub,
                            fontSize = (12f * uiScale).sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = accent)
            }
        },
    )

    passwordTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { passwordTarget = null },
            containerColor = Color(0xFFFFFDF8),
            title = { Text("输入房间口令", color = ink, fontSize = (15f * uiScale).sp, fontWeight = FontWeight.Bold) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (passwordInput.isEmpty()) {
                        Text("请输入「${target.title.ifBlank { target.roomKey }}」口令", color = sub, fontSize = (12.5f * uiScale).sp)
                    }
                    BasicTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        singleLine = true,
                        textStyle = TextStyle(color = ink, fontSize = (13f * uiScale).sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pwd = passwordInput
                        passwordTarget = null
                        onSwitchRoom(target.roomKey, pwd)
                        onDismiss()
                    },
                ) {
                    Text("进入", color = accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { passwordTarget = null }) {
                    Text("取消", color = sub)
                }
            },
        )
    }

    editRoomKey?.let { rk ->
        AlertDialog(
            onDismissRequest = { if (!acting) editRoomKey = null },
            containerColor = Color(0xFFFFFDF8),
            title = { Text("个人房间设置", color = ink, fontSize = (15f * uiScale).sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardBg)
                            .border(1.dp, border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (editTitle.isEmpty()) {
                            Text("房间标题", color = sub, fontSize = (12.5f * uiScale).sp)
                        }
                        BasicTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it },
                            singleLine = true,
                            textStyle = TextStyle(color = ink, fontSize = (13f * uiScale).sp),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("public" to "公开", "friends" to "仅好友", "private" to "私密").forEach { (code, label) ->
                            val chosen = editVisibility == code
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (chosen) accent else cardBg)
                                    .border(1.dp, if (chosen) accent else border, RoundedCornerShape(999.dp))
                                    .clickable { editVisibility = code }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(label, color = if (chosen) Color.White else ink, fontSize = (12f * uiScale).sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !acting,
                    onClick = {
                        acting = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching {
                                    NetHolder.metaverse(context).updatePersonalRoom(
                                        roomKey = rk,
                                        body = UpdatePersonalRoomRequest(
                                            title = editTitle.trim().takeIf { it.isNotEmpty() },
                                            visibility = editVisibility,
                                        ),
                                    )
                                }.getOrNull()
                            }
                            acting = false
                            if (res?.isSuccessful == true) {
                                showTextToast(context, "房间设置已更新", uiScale = uiScale)
                                editRoomKey = null
                                refreshTick++
                            } else {
                                val err = res?.let { NetJson.parseErrorEnvelope(it.errorBody()) }
                                showTextToast(
                                    context,
                                    err?.message?.takeIf { it.isNotBlank() } ?: "保存失败",
                                    uiScale = uiScale,
                                )
                            }
                        }
                    },
                ) {
                    Text(if (acting) "保存中…" else "保存", color = accent)
                }
            },
            dismissButton = {
                TextButton(enabled = !acting, onClick = { editRoomKey = null }) {
                    Text("取消", color = sub)
                }
            },
        )
    }
}

private fun visibilityLabel(raw: String): String = when (raw) {
    "public" -> "公开"
    "friends" -> "仅好友"
    "password" -> "口令"
    "private" -> "私密"
    else -> raw
}
