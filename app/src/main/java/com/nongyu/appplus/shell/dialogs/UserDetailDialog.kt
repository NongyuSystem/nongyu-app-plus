package com.nongyu.appplus.shell.dialogs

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.UserAvatar
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SendFriendRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun UserDetailDialog(
    userId: Long,
    avatarUrl: String?,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    var isSending by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.colorCard)
                .border(1.dp, colors.surface.colorOutline, RoundedCornerShape(20.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "用户详情",
                    color = colors.surface.colorText,
                    fontSize = (15.5f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.surface.colorOutline.copy(alpha = 0.25f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_composer_close),
                        contentDescription = "关闭",
                        tint = colors.surface.colorTextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            UserAvatar(
                avatarUrl = avatarUrl,
                userId = userId,
                clickAble = false,
                size = 68.dp,
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "用户 $userId",
                color = colors.surface.colorText,
                fontSize = (16f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "ID $userId",
                color = colors.surface.colorTextSecondary,
                fontSize = (12f * uiScale).sp,
            )

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isSending) colors.brand.colorBrand.copy(alpha = 0.45f)
                        else colors.brand.colorBrand,
                    )
                    .clickable(enabled = !isSending) {
                        isSending = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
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
                            isSending = false
                            result.second?.let { showTextToast(context, it, uiScale = uiScale) }
                            if (result.first) onDismiss()
                        }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isSending) "发送中..." else "添加好友",
                    color = Color.White,
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
