package com.nongyu.appplus.explore.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.JoinGroupBody
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.QrResolveBody
import com.nongyu.appplus.net.model.QrResolveDto
import com.nongyu.appplus.net.model.SendFriendRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@Composable
internal fun ExploreMeScanSheet(
    uiScale: Float,
    isNight: Boolean,
    onCompleted: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors

    val cardBg = if (isNight) Color(0xFF19221D) else colors.surface.colorCard
    val cardSoftBg = if (isNight) Color(0xFF212D27) else Color(0xFFEEF4F0)
    val cardBorder = if (isNight) Color(0xFF2A3730) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFEEF4F0) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFF9EB0A5) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var isResolving by remember { mutableStateOf(false) }
    var resolvedTarget by remember { mutableStateOf<QrResolveDto?>(null) }
    var showMyQrDialog by remember { mutableStateOf(false) }

    fun handleQrString(rawCode: String) {
        if (isResolving || resolvedTarget != null) return
        val code = rawCode.trim()
        if (code.isEmpty()) return
        isResolving = true
        scope.launch(Dispatchers.IO) {
            val resp = runCatching {
                NetHolder.social(context).resolveQr(QrResolveBody(code))
            }.getOrNull()
            val body = if (resp?.isSuccessful == true) resp.body() else null
            val err = if (body != null) null else NetJson.backendErrorMessage(resp)
            withContext(Dispatchers.Main) {
                isResolving = false
                if (body != null) {
                    resolvedTarget = body
                } else if (err != null) {
                    showTextToast(context, err, uiScale = uiScale)
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val decoded = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.let { bmp ->
                            ExploreQrCodeUtils.decodeQrFromBitmap(bmp)
                        }
                    }
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (decoded != null) {
                        handleQrString(decoded)
                    } else {
                        showTextToast(context, "未在图片中识别到二维码", uiScale = uiScale)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (hasCameraPermission) {
            val executor = remember { Executors.newSingleThreadExecutor() }
            DisposableEffect(Unit) {
                onDispose { executor.shutdown() }
            }
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener(
                        {
                            val provider = runCatching { cameraProviderFuture.get() }.getOrNull()
                                ?: return@addListener
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { ia ->
                                    ia.setAnalyzer(executor) { imageProxy ->
                                        try {
                                            if (!isResolving && resolvedTarget == null) {
                                                val yPlane = imageProxy.planes.firstOrNull()
                                                if (yPlane != null) {
                                                    val buffer = yPlane.buffer
                                                    val bytes = ByteArray(buffer.remaining())
                                                    buffer.get(bytes)
                                                    val text = ExploreQrCodeUtils.decodeQrFromYuv(
                                                        bytes,
                                                        imageProxy.width,
                                                        imageProxy.height,
                                                    )
                                                    if (!text.isNullOrBlank()) {
                                                        previewView.post { handleQrString(text) }
                                                    }
                                                }
                                            }
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }
                                }
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                            }
                        },
                        ContextCompat.getMainExecutor(ctx),
                    )
                    previewView
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "需要相机权限以扫描二维码",
                    color = Color.White,
                    fontSize = (14f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "点击授权相机",
                    color = Color.White,
                    fontSize = (13f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent)
                        .clickable { permissionLauncher.launch(Manifest.permission.CAMERA) }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                )
            }
        }

        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_me_back),
                    contentDescription = "返回",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = "扫一扫",
                color = Color.White,
                fontSize = (16f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "相册",
                color = Color.White,
                fontSize = (13f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { galleryLauncher.launch("image/*") }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }

        // 中央扫描框提示
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(220.dp)
                .border(2.dp, accent.copy(alpha = 0.9f), RoundedCornerShape(18.dp)),
        )
        Text(
            text = if (isResolving) "正在解析二维码..." else "将好友或群聊二维码放入框内",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = (12.5f * uiScale).sp,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 268.dp),
        )

        // 下方中间圆形「我的二维码」按钮（XML 矢量图 + 文字，水波纹限制在圆形按钮内）
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                    .clickable { showMyQrDialog = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_me_qr),
                    contentDescription = "我的二维码",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = "我的二维码",
                color = Color.White,
                fontSize = (11.5f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
        }

        if (showMyQrDialog) {
            ExploreMeQrDialog(
                uiScale = uiScale,
                isNight = isNight,
                onDismiss = { showMyQrDialog = false },
            )
        }

        val target = resolvedTarget
        if (target != null) {
            ScanResolveConfirmDialog(
                uiScale = uiScale,
                target = target,
                cardBg = cardBg,
                cardSoftBg = cardSoftBg,
                cardBorder = cardBorder,
                titleColor = titleColor,
                subColor = subColor,
                accent = accent,
                onActionDone = {
                    resolvedTarget = null
                    onCompleted()
                    onDismiss()
                },
                onDismiss = { resolvedTarget = null },
            )
        }
    }
}

@Composable
private fun ScanResolveConfirmDialog(
    uiScale: Float,
    target: QrResolveDto,
    cardBg: Color,
    cardSoftBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    onActionDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSubmitting by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (target.kind == "group") "群聊邀请" else "用户名片",
                color = subColor,
                fontSize = (12f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = target.title.ifBlank {
                    if (target.kind == "group") "群聊 ${target.targetId}" else "用户 ${target.targetId}"
                },
                color = titleColor,
                fontSize = (17f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = if (target.kind == "group") {
                    "群 ID ${target.targetId} · ${target.memberCount} 名成员"
                } else {
                    "用户 ID ${target.targetId}"
                },
                color = subColor,
                fontSize = (12f * uiScale).sp,
            )

            Spacer(Modifier.height(4.dp))

            val alreadyDone = (target.kind == "user" && target.isFriend) ||
                (target.kind == "group" && target.alreadyJoined)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardSoftBg)
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "取消",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (alreadyDone || isSubmitting) accent.copy(alpha = 0.4f) else accent)
                        .clickable(enabled = !alreadyDone && !isSubmitting) {
                            isSubmitting = true
                            scope.launch(Dispatchers.IO) {
                                val social = NetHolder.social(context)
                                val msg: String? = if (target.kind == "group") {
                                    val resp = runCatching {
                                        social.joinGroup(target.targetId, JoinGroupBody(message = "扫码申请加入"))
                                    }.getOrNull()
                                    if (resp?.isSuccessful == true) {
                                        if (resp.body()?.Status == "joined") "已加入群聊" else "已提交入群申请"
                                    } else {
                                        NetJson.backendErrorMessage(resp)
                                    }
                                } else {
                                    val resp = runCatching {
                                        social.sendFriendRequest(
                                            SendFriendRequestBody(
                                                toUserId = target.targetId,
                                                message = "通过扫码添加好友",
                                            ),
                                        )
                                    }.getOrNull()
                                    if (resp?.isSuccessful == true) {
                                        "好友申请已发送"
                                    } else {
                                        NetJson.backendErrorMessage(resp)
                                    }
                                }
                                withContext(Dispatchers.Main) {
                                    isSubmitting = false
                                    if (msg != null) showTextToast(context, msg, uiScale = uiScale)
                                    onActionDone()
                                }
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = when {
                            alreadyDone && target.kind == "group" -> "已在群内"
                            alreadyDone -> "已是好友"
                            isSubmitting -> "处理中..."
                            target.kind == "group" -> "加入群聊"
                            else -> "添加好友"
                        },
                        color = Color.White,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
