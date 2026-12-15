package com.nongyu.appplus.explore.ui

import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ExploreMeQrDialog(
    uiScale: Float,
    isNight: Boolean,
    groupId: Long? = null,
    groupTitle: String? = null,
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

    var qrBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var expiresAt by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var forceRefreshNext by remember { mutableStateOf(false) }

    LaunchedEffect(groupId, refreshNonce) {
        isLoading = true
        errorMsg = null
        val doForce = forceRefreshNext
        forceRefreshNext = false
        withContext(Dispatchers.IO) {
            val social = NetHolder.social(context)
            val resp = runCatching {
                if (groupId != null) {
                    social.getGroupQr(groupId, refresh = doForce)
                } else {
                    if (doForce) social.revokeMyQr()
                    social.getMyQr()
                }
            }.getOrNull()

            val body = if (resp?.isSuccessful == true) resp.body() else null
            val bmp = body?.code?.takeIf { it.isNotBlank() }?.let {
                ExploreQrCodeUtils.generateQrBitmap(it, sizePx = 680)
            }
            val formattedErr = if (bmp != null) null else NetJson.backendErrorMessage(resp)
            withContext(Dispatchers.Main) {
                if (bmp != null && body != null) {
                    qrBitmap = bmp
                    expiresAt = body.expiresAt
                } else {
                    errorMsg = formattedErr
                }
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
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (groupId != null) "群聊二维码" else "我的二维码",
                    color = titleColor,
                    fontSize = (15.5f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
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
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (groupTitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = groupTitle,
                    color = subColor,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .size(256.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = qrBitmap
                when {
                    isLoading -> Text(
                        text = "生成中...",
                        color = Color(0xFF6B7280),
                        fontSize = (12.5f * uiScale).sp,
                    )
                    bmp != null -> Image(
                        bitmap = bmp,
                        contentDescription = "二维码",
                        modifier = Modifier.size(240.dp),
                    )
                    else -> Text(
                        text = errorMsg ?: "暂不可用",
                        color = Color(0xFFDC2626),
                        fontSize = (12f * uiScale).sp,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (groupId != null) "扫一扫二维码，加入群聊" else "扫一扫上面的二维码，加我好友",
                color = subColor,
                fontSize = (11.5f * uiScale).sp,
            )
            if (expiresAt.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "有效期至 ${expiresAt.take(10)}",
                    color = subColor.copy(alpha = 0.75f),
                    fontSize = (10.5f * uiScale).sp,
                )
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .clickable(enabled = !isLoading) {
                        scope.launch {
                            forceRefreshNext = true
                            refreshNonce++
                            showTextToast(context, "正在刷新二维码", uiScale = uiScale)
                        }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "刷新二维码",
                    color = accent,
                    fontSize = (12.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
