package com.nongyu.appplus.explore.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.logic.ContactEntry
import com.nongyu.appplus.explore.logic.ContactKind
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.CreateGroupBody
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ExploreMeCreateGroupDialog(
    uiScale: Float,
    isNight: Boolean,
    contacts: List<ContactEntry>,
    onCreated: () -> Unit,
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

    val friends = remember(contacts) {
        contacts.filter { it.kind == ContactKind.FRIEND }
    }
    var groupTitle by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var isSubmitting by remember { mutableStateOf(false) }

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
                    text = "创建群聊",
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardSoftBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (groupTitle.isEmpty()) {
                    Text(
                        text = "输入群聊名称（1~50字）",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                    )
                }
                BasicTextField(
                    value = groupTitle,
                    onValueChange = { if (it.length <= 50) groupTitle = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = titleColor,
                        fontSize = (13.5f * uiScale).sp,
                    ),
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = "选择初始群成员（已选 ${selectedIds.size} 人）",
                color = subColor,
                fontSize = (12f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (friends.isEmpty()) {
                    Text(
                        text = "暂无好友，请先添加好友后再创建群聊",
                        color = subColor.copy(alpha = 0.75f),
                        fontSize = (12f * uiScale).sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    friends.forEach { friend ->
                        val checked = friend.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (checked) accent.copy(alpha = 0.14f) else cardSoftBg)
                                .border(
                                    1.dp,
                                    if (checked) accent else Color.Transparent,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable {
                                    selectedIds = if (checked) {
                                        selectedIds - friend.id
                                    } else {
                                        selectedIds + friend.id
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = friend.displayName,
                                    color = titleColor,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = friend.subtitle,
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(if (checked) accent else Color.Transparent)
                                    .border(1.5.dp, if (checked) accent else subColor.copy(alpha = 0.5f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (checked) {
                                    Text(
                                        text = "✓",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            val canCreate = groupTitle.trim().isNotEmpty() && selectedIds.isNotEmpty() && !isSubmitting
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (canCreate) accent else accent.copy(alpha = 0.35f))
                    .clickable(enabled = canCreate) {
                        isSubmitting = true
                        val title = groupTitle.trim()
                        val members = selectedIds.toList()
                        scope.launch(Dispatchers.IO) {
                            val resp = runCatching {
                                NetHolder.social(context).createGroup(
                                    CreateGroupBody(title = title, memberIds = members),
                                )
                            }.getOrNull()
                            val ok = resp?.isSuccessful == true
                            val err = if (ok) null else NetJson.backendErrorMessage(resp)
                            withContext(Dispatchers.Main) {
                                isSubmitting = false
                                if (ok) {
                                    showTextToast(context, "群聊「$title」已创建", uiScale = uiScale)
                                    onCreated()
                                    onDismiss()
                                } else if (err != null) {
                                    showTextToast(context, err, uiScale = uiScale)
                                }
                            }
                        }
                    }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isSubmitting) "创建中..." else "立即创建",
                    color = Color.White,
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
