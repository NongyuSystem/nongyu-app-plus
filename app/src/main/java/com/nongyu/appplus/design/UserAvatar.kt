package com.nongyu.appplus.design

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nongyu.appplus.R

/**
 * 由壳层注入的头像位图加载器（保持 `design` 包不反向依赖 `profile`/`net`）。
 */
val LocalAvatarBitmapLoader = staticCompositionLocalOf<suspend (Context, String?) -> Bitmap?> {
    { _, _ -> null }
}

/**
 * 由壳层注入的「打开用户详情弹窗」回调。
 */
val LocalUserDetailOpener = staticCompositionLocalOf<((userId: Long, avatarUrl: String?) -> Unit)?> {
    null
}

/**
 * 通用圆形头像组件，供帖子、我的、用户详情、搜索简介、聊天等页面复用。
 *
 * @param avatarUrl 头像地址（支持相对路径或完整 URL，可空）。
 * @param userId 用户 ID（可空）；当 [clickAble] 为 true 且未传自定义 [onClick] 时，点击将弹出用户详情。
 * @param clickAble 是否允许点击弹出用户详情。
 * @param size 圆形直径。
 * @param preloadedBitmap 调用方已持有的位图（可选，避免重复加载闪烁）。
 */
@Composable
fun UserAvatar(
    avatarUrl: String?,
    userId: Long? = null,
    clickAble: Boolean = false,
    size: Dp = 40.dp,
    borderColor: Color = Color.Transparent,
    borderWidth: Dp = 0.dp,
    containerColor: Color = NongyuTheme.colors.brand.colorBrand.copy(alpha = 0.14f),
    contentColor: Color = NongyuTheme.colors.brand.colorBrand,
    preloadedBitmap: ImageBitmap? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val loader = LocalAvatarBitmapLoader.current
    val opener = LocalUserDetailOpener.current

    var loadedBitmap by remember(avatarUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(avatarUrl, preloadedBitmap) {
        if (preloadedBitmap != null) {
            loadedBitmap = preloadedBitmap
            return@LaunchedEffect
        }
        val url = avatarUrl?.trim().orEmpty()
        if (url.isEmpty()) {
            loadedBitmap = null
            return@LaunchedEffect
        }
        loadedBitmap = loader(context, url)?.asImageBitmap()
    }

    val effectiveBitmap = preloadedBitmap ?: loadedBitmap
    val canClick = clickAble && (onClick != null || (userId != null && opener != null))

    val baseModifier = modifier
        .size(size)
        .clip(CircleShape)
        .background(containerColor)
        .then(
            if (borderWidth > 0.dp && borderColor != Color.Transparent) {
                Modifier.border(borderWidth, borderColor, CircleShape)
            } else {
                Modifier
            },
        )
        .then(
            if (canClick) {
                Modifier.clickable {
                    when {
                        onClick != null -> onClick()
                        userId != null -> opener?.invoke(userId, avatarUrl)
                    }
                }
            } else {
                Modifier
            },
        )

    Box(
        modifier = baseModifier,
        contentAlignment = Alignment.Center,
    ) {
        if (effectiveBitmap != null) {
            Image(
                bitmap = effectiveBitmap,
                contentDescription = "用户头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_nav_person),
                contentDescription = "默认头像",
                tint = contentColor,
                modifier = Modifier.size(size * 0.56f),
            )
        }
    }
}
