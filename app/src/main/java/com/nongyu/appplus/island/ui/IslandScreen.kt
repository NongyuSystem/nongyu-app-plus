package com.nongyu.appplus.island.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.shell.state.ProvideCustomBottomBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import com.nongyu.appplus.island.logic.IslandSceneMath
import com.nongyu.appplus.island.model.IslandCameraMode
import com.nongyu.appplus.island.model.IslandPoi
import com.nongyu.appplus.island.model.IslandPoiCatalog
import java.nio.ByteBuffer

/**
 * 农屿迷你生态星球（Google Filament 1.71.6 原生 3D 框架，路线 A：glTF/GLB）。
 *
 * - 使用包内预埋的 `filament-android` + `filament-utils-android` + `gltfio-android` 原生渲染。
 * - 自动扫描 `assets/island/` 下的 `.glb` 模型资产（如 `island.glb`）并通过 `AssetLoader` 加载；
 *   未放置模型文件前仍可稳定运行 Filament 3D 场景与 Compose HUD。
 */
@Composable
fun IslandScreen(
    visible: Boolean,
    uiScale: Float,
    isTabRoot: Boolean = false,
    onDismiss: () -> Unit,
    onNavigateTo: (String) -> Unit,
    onOpenSearch: (() -> Unit)? = null,
    hideSearchBar: Boolean = false,
) {
    // 覆盖页模式（非 Tab 根）不可见时直接退出；Tab 根模式保持挂载，切走仅冻结渲染。
    if (!visible && !isTabRoot) return

    val context = LocalContext.current
    var cameraMode by remember { mutableStateOf(IslandCameraMode.GOD_VIEW) }
    var godYaw by remember { mutableFloatStateOf(0.42f) }
    val fixedPitch = 0.24f
    val enterProgress by animateFloatAsState(
        targetValue = if (cameraMode == IslandCameraMode.THIRD_PERSON) 1f else 0f,
        animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing),
        label = "islandEnterDive",
    )
    // 第 1 段（0.00~0.42）：四周云层向上下退场 + 外部 UI 淡出
    val cloudExitT = IslandSceneMath.smoothStep((enterProgress / 0.42f).coerceIn(0f, 1f))
    val godUiAlpha = (1f - enterProgress / 0.28f).coerceIn(0f, 1f)
    // 第 2~3 段（0.52~0.92）：地面与白膜小人平滑显现，中间配柔和云雾过渡
    val groundAlpha = IslandSceneMath.smoothStep(((enterProgress - 0.52f) / 0.34f).coerceIn(0f, 1f))
    val mascotScale = 0.65f + 0.35f * IslandSceneMath.smoothStep(((enterProgress - 0.56f) / 0.34f).coerceIn(0f, 1f))
    val mistAlpha = (kotlin.math.sin(((enterProgress - 0.25f) / 0.55f).coerceIn(0f, 1f) * Math.PI).toFloat().coerceIn(0f, 1f)) * 0.58f
    // 第 4 段（0.76~1.00）：四周按键（左上返回 / 右上更多 / 底部聊天框）显现
    val hudAlpha = IslandSceneMath.smoothStep(((enterProgress - 0.76f) / 0.24f).coerceIn(0f, 1f))

    var islandChatText by remember { mutableStateOf("") }
    if (visible && cameraMode == IslandCameraMode.THIRD_PERSON) {
        ProvideCustomBottomBar(
            id = "island:chat",
            imeAware = true,
            showOrb = false,
            heightDp = 50f,
        ) {
            IslandChatBottomBar(
                text = islandChatText,
                uiScale = uiScale,
                onTextChange = { islandChatText = it },
                onSend = {
                    val msg = islandChatText.trim()
                    if (msg.isNotEmpty()) {
                        showTextToast(context, "已发送：$msg", uiScale = uiScale)
                        islandChatText = ""
                    }
                },
            )
        }
    }

    BackHandler(enabled = visible && cameraMode == IslandCameraMode.THIRD_PERSON) {
        cameraMode = IslandCameraMode.GOD_VIEW
    }
    BackHandler(enabled = visible && !isTabRoot && cameraMode == IslandCameraMode.GOD_VIEW, onBack = onDismiss)

    val host = remember {
        Utils.init()
        FilamentIslandHost()
    }

    // 2D 灰白云层动画时钟（启动时固定左/右移动方向；切走 Tab 时暂停，零后台开销）
    val cloud2dDir = remember { if (kotlin.random.Random.nextBoolean()) 1f else -1f }
    var cloud2dTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    cloud2dTimeSec += (now - lastNanos) * 1e-9f
                }
                lastNanos = now
            }
        }
    }

    // 仅在首次挂载时加载 GLB，退出整个宿主（离开 Tab 根组合）时才销毁引擎
    DisposableEffect(Unit) {
        val assetFiles = runCatching { context.assets.list("island").orEmpty() }.getOrDefault(emptyArray())
        val firstGlb = assetFiles.firstOrNull { it.endsWith(".glb", ignoreCase = true) }
        if (firstGlb != null) {
            runCatching {
                val bytes = context.assets.open("island/$firstGlb").use { it.readBytes() }
                val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
                    put(bytes)
                    rewind()
                }
                host.loadGlb(buffer)
            }
        }
        if (visible) {
            host.start()
        }
        onDispose {
            host.destroy()
        }
    }

    // 切走 Tab 时暂停 Choreographer 渲染循环（冻结在内存中，零持续 GPU/CPU 渲染开销）
    DisposableEffect(visible) {
        if (visible) {
            host.start()
        } else {
            host.pause()
        }
        onDispose {}
    }

    // 把最新相机参数同步给 Filament 渲染循环（对齐原型：仅允许水平环绕，进入岛屿时俯冲拉近）
    host.updateCameraParams(
        mode = cameraMode,
        yaw = godYaw,
        pitch = fixedPitch,
        enterProgress = enterProgress,
    )

    // 统一进入岛屿入口：进入前检查网络，断网则弹窗提示且不播放进场动画
    val tryEnterIsland: () -> Unit = {
        if (cameraMode == IslandCameraMode.GOD_VIEW) {
            if (isNetworkConnected(context)) {
                cameraMode = IslandCameraMode.THIRD_PERSON
            } else {
                showTextToast(context, "网络不可用请稍后重试", uiScale = uiScale)
            }
        }
    }

    val dragModifier = if (visible) {
        Modifier
            .pointerInput(Unit) {
                detectDragGestures { _, dragAmount ->
                    // 仅允许水平方向环绕转动（同 prototype/nongyu-island.html）
                    godYaw -= dragAmount.x * 0.005f
                }
            }
            .pointerInput(cameraMode) {
                detectTapGestures { offset ->
                    if (cameraMode == IslandCameraMode.GOD_VIEW) {
                        val nx = offset.x / size.width.toFloat().coerceAtLeast(1f)
                        val ny = offset.y / size.height.toFloat().coerceAtLeast(1f)
                        if (nx in 0.16f..0.84f && ny in 0.22f..0.72f) {
                            tryEnterIsland()
                        }
                    }
                }
            }
    } else {
        Modifier
    }

    val skyBrush = remember {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFA8CFE9), // 顶部：略微加深的柔和天蓝（避免过白发灰）
                0.50f to Color(0xFFDCECF4), // 中段：淡青雾白过渡（与远景雾色一致）
                1.0f to Color(0xFFF4EFE4), // 底部：淡暖白
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (visible) 1f else 0f)
            // 柔和天蓝 → 淡暖白渐变背景（Filament TextureView 透明合成在其上方）
            .then(if (visible) Modifier.background(skyBrush) else Modifier)
            .then(dragModifier),
    ) {
        if (visible) {
            // 天空氛围层（位于 3D 浮岛后方）：左上柔和日轮光晕 + 边角极细半透明曲线风带 + 2D 灰白移动云层
            Canvas(modifier = Modifier.fillMaxSize()) {
                val sunCenter = Offset(size.width * 0.19f, size.height * 0.22f)
                // 外层大范围柔和暖光晕
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x52FFF5DF),
                            0.42f to Color(0x28FCEFD4),
                            1.0f to Color(0x00FCEFD4),
                        ),
                        center = sunCenter,
                        radius = size.minDimension * 0.34f,
                    ),
                    radius = size.minDimension * 0.34f,
                    center = sunCenter,
                )
                // 内核低饱和淡暖日轮
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xB8FFF9EC),
                            0.65f to Color(0x66FFF2D6),
                            1.0f to Color(0x00FFF2D6),
                        ),
                        center = sunCenter,
                        radius = size.minDimension * 0.095f,
                    ),
                    radius = size.minDimension * 0.095f,
                    center = sunCenter,
                )

                // 4 条极细半透明白色曲线风带（边角克制点缀，保持呼吸感）
                val w = size.width
                val h = size.height
                val ribbons = listOf(
                    Triple(Offset(w * 0.04f, h * 0.28f), Offset(w * 0.18f, h * 0.24f), Offset(w * 0.30f, h * 0.27f)),
                    Triple(Offset(w * 0.68f, h * 0.22f), Offset(w * 0.82f, h * 0.19f), Offset(w * 0.96f, h * 0.22f)),
                    Triple(Offset(w * 0.06f, h * 0.64f), Offset(w * 0.20f, h * 0.60f), Offset(w * 0.34f, h * 0.63f)),
                    Triple(Offset(w * 0.66f, h * 0.70f), Offset(w * 0.82f, h * 0.67f), Offset(w * 0.95f, h * 0.71f)),
                )
                ribbons.forEachIndexed { idx, (p0, ctrl, p1) ->
                    val path = Path().apply {
                        moveTo(p0.x, p0.y)
                        quadraticTo(ctrl.x, ctrl.y, p1.x, p1.y)
                    }
                    drawPath(
                        path = path,
                        color = Color(if (idx % 2 == 0) 0x3DFFFFFF else 0x2EFFFFFF),
                        style = Stroke(width = 1.6f * uiScale.coerceAtLeast(1f), cap = StrokeCap.Round),
                    )
                }

                // 远景 2D 雾化迷你浮岛（绘制在移动云后方，使云飘在远景小岛前面不被遮挡）
                draw2dDistantIslet(
                    cx = w * 0.84f,
                    topY = h * 0.31f,
                    radius = w * 0.068f,
                    depth = w * 0.145f,
                    twin = true,
                )
                draw2dDistantIslet(
                    cx = w * 0.14f,
                    topY = h * 0.32f,
                    radius = w * 0.044f,
                    depth = w * 0.105f,
                    twin = false,
                )
                draw2dDistantIslet(
                    cx = w * 0.11f,
                    topY = h * 0.44f,
                    radius = w * 0.048f,
                    depth = w * 0.108f,
                    twin = false,
                )

                // 5 朵 2D 灰白插画移动云（纯灰白两色、无蓝色；沿固定左/右方向循环漂移，屏幕始终 ≥4 朵）
                val loopSpan = w * 1.50f
                val driftPx = cloud2dTimeSec * (w * 0.036f) * cloud2dDir
                val cloudSpecs = listOf(
                    // (baseXFrac, yFrac, scale) —— 下移避开顶部加厚的云朵标题区，均匀错落避免两朵重叠
                    Triple(0.06f, 0.30f, 0.86f),
                    Triple(0.26f, 0.23f, 1.00f),
                    Triple(0.46f, 0.32f, 0.80f),
                    Triple(0.66f, 0.25f, 0.94f),
                    Triple(0.86f, 0.29f, 0.88f),
                )
                val cloudLineColor = Color(0xFFC4C9CF)
                val cloudShadowFill = Color(0xFFE6E9EC)
                val cloudLightFill = Color(0xFFFAFBFB)
                val strokeW = 2.4f * uiScale.coerceAtLeast(1f)
                val midCloudAlpha = 1f - cloudExitT
                if (midCloudAlpha > 0.01f) {
                    cloudSpecs.forEach { (bx, by, sc) ->
                        val rawX = bx * loopSpan + driftPx
                        val cx = ((rawX % loopSpan) + loopSpan) % loopSpan - w * 0.19f
                        // 点击后 2D 飘云也轻微向上下退散
                        val awayDir = if (by < 0.28f) -1f else 1f
                        val cy = by * h + awayDir * cloudExitT * (h * 0.16f)
                        val rBase = w * 0.052f * sc
                        drawGrayWhitePuffCluster(
                            cx = cx,
                            cy = cy,
                            rBase = rBase,
                            lightFill = cloudLightFill.copy(alpha = midCloudAlpha),
                            shadowFill = cloudShadowFill.copy(alpha = midCloudAlpha),
                            lineColor = cloudLineColor.copy(alpha = midCloudAlpha),
                            strokeW = strokeW,
                        )
                    }
                }

                // 顶部与底部 2D 灰白波浪卷云边框（点击进入时向上下退场）
                val edgeShiftTop = kotlin.math.sin(cloud2dTimeSec * 0.24f) * (w * 0.025f)
                val edgeShiftBot = kotlin.math.sin(cloud2dTimeSec * 0.20f + 1.8f) * (w * 0.03f)
                val topBandDepth = h * 0.150f
                val botBandDepth = h * 0.265f
                if (cloudExitT < 0.99f) {
                    drawScallopedGrayWhiteCloudEdge(
                        canvasWidth = w,
                        edgeY = -topBandDepth * 1.45f * cloudExitT,
                        isTop = true,
                        shiftX = edgeShiftTop,
                        bandDepth = topBandDepth,
                        strokeW = strokeW * 1.15f,
                    )
                    drawScallopedGrayWhiteCloudEdge(
                        canvasWidth = w,
                        edgeY = h + botBandDepth * 1.45f * cloudExitT,
                        isTop = false,
                        shiftX = edgeShiftBot,
                        bandDepth = botBandDepth,
                        strokeW = strokeW * 1.2f,
                    )
                }
            }
        }

        // 使用 TextureView：遵守 Compose 图层顺序，且切走冻结时保留上一帧纹理，切回无黑屏闪烁
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    host.attachTextureView(tv)
                }
            },
            update = { tv ->
                val targetVisibility = if (visible) android.view.View.VISIBLE else android.view.View.INVISIBLE
                if (tv.visibility != targetVisibility) {
                    tv.visibility = targetVisibility
                }
            },
        )

        if (visible) {
            // 极淡径向暗角（约 0.11），自然压住四角并把视觉重心收回到中央主岛
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.5f, size.height * 0.46f)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x001B3242),
                            0.62f to Color(0x001B3242),
                            1.0f to Color(0x1C1B3242),
                        ),
                        center = center,
                        radius = size.maxDimension * 0.72f,
                    ),
                )
            }

            // 主岛底部尖端下方的呼吸感纯文字提示（无背景、无边框）
            if (godUiAlpha > 0.01f) {
                val breathPhase = kotlin.math.sin(cloud2dTimeSec * 2.2f)
                val breathAlpha = (0.58f + 0.42f * breathPhase) * godUiAlpha
                val breathScale = 0.97f + 0.03f * breathPhase
                Text(
                    text = "点击中心岛屿进入",
                    color = Color(0xFF2A654B),
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 182.dp)
                        .scale(breathScale)
                        .alpha(breathAlpha)
                        .clickable(enabled = cameraMode == IslandCameraMode.GOD_VIEW) {
                            tryEnterIsland()
                        },
                )
            }

            // 进入岛屿后的简单地面场景 + 中央白膜小人
            if (groundAlpha > 0.01f) {
                SimpleIslandGroundLayer(
                    alpha = groundAlpha,
                    yaw = godYaw,
                    mascotScale = mascotScale,
                    breathTimeSec = cloud2dTimeSec,
                    uiScale = uiScale,
                )
            }

            // 穿越云雾时的柔和淡青白过渡层（衔接外部浮岛 3D 俯冲与内部地面）
            if (mistAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(mistAlpha)
                        .background(Color(0xFFEAF4F8)),
                )
            }
        }

        if (visible && hudAlpha > 0.01f) {
            // 左上角：返回浮岛
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = 12.dp)
                    .alpha(hudAlpha)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE8FFFDF7))
                    .border(1.dp, Color(0x281E6B4B), RoundedCornerShape(999.dp))
                    .clickable { cameraMode = IslandCameraMode.GOD_VIEW }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = "‹",
                    color = Color(0xFF1E6B4B),
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "返回",
                    color = Color(0xFF1C3126),
                    fontSize = (13f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // 右上角：更多（•••）按钮
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 16.dp, top = 12.dp)
                    .alpha(hudAlpha)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xE8FFFDF7))
                    .border(1.dp, Color(0x281E6B4B), CircleShape)
                    .clickable {
                        showTextToast(context, "岛屿更多功能开发中", uiScale = uiScale)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .size(3.5.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1C3126)),
                        )
                    }
                }
            }
        }

        if (visible && isTabRoot && onOpenSearch != null && !hideSearchBar && godUiAlpha > 0.01f) {
            // 顶部灰白云区内的全局搜索入口栏（点击后整页至暗进入 `all:search` 子页面）
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 12.dp)
                    .alpha(godUiAlpha)
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(Color(0xF5FFFFFF))
                    .border(1.dp, Color(0x289AA3AC), RoundedCornerShape(21.dp))
                    .clickable(enabled = cameraMode == IslandCameraMode.GOD_VIEW, onClick = onOpenSearch)
                    .padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchMagnifierIcon(
                    color = Color(0xFF6B7882),
                    modifier = Modifier.size(16.dp),
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.size(9.dp))
                Text(
                    text = "搜索页面、二课、学务、设置...",
                    color = Color(0xFF839099),
                    fontSize = (13.5f * uiScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!isTabRoot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 14.dp, top = 12.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xD9FFFDF7))
                    .border(1.dp, Color(0x281E6B4B), CircleShape)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "‹",
                    color = Color(0xFF1C3126),
                    fontSize = (20f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private fun isNetworkConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * 封装 Google Filament 1.71.6 引擎、glTF 加载器与 Choreographer 渲染循环。
 */
private class FilamentIslandHost : Choreographer.FrameCallback {
    private val engine: Engine = Engine.create()
    private val renderer: Renderer = engine.createRenderer()
    private val scene: Scene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity: Int = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val sunEntity: Int = EntityManager.get().create()
    private val indirectLight: IndirectLight

    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)
    private var loadedAsset: FilamentAsset? = null
    private var islandAssemblyEntity: Int = 0
    private var streaksEntity: Int = 0
    private var foamEntity: Int = 0
    private var waterEntity: Int = 0
    private var bladesEntity: Int = 0
    private val floatingRockEntities = IntArray(3)
    private val floatingRockBases = Array(3) { FloatArray(16) }
    private var atmosphereGroupEntity: Int = 0
    private val baseAtmosphereGroupMatrix = FloatArray(16)
    private val skyBirdEntities = IntArray(6)
    private val skyBirdBases = Array(6) { FloatArray(16) }
    private val skyBirdWingLEntities = IntArray(6)
    private val skyBirdWingREntities = IntArray(6)
    private val driftingLeafEntities = IntArray(8)
    private val driftingLeafBases = Array(8) { FloatArray(16) }
    private val baseIslandMatrix = FloatArray(16)
    private val baseStreaksMatrix = FloatArray(16)
    private val baseFoamMatrix = FloatArray(16)
    private val baseWaterMatrix = FloatArray(16)
    private val baseBladesMatrix = FloatArray(16)
    private val rotMatrix = FloatArray(16)
    private val tmpMatrix = FloatArray(16)
    private var animStartNanos: Long = 0L

    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null
    private var hasViewport = false
    private val choreographer = Choreographer.getInstance()
    private var running = false

    private var cameraMode = IslandCameraMode.GOD_VIEW
    private var yaw = 0.45f
    private var pitch = 0.32f
    private var enterProgress = 0f

    init {
        view.scene = scene
        view.camera = camera
        // 透明合成为 Compose 天蓝→暖白渐变背景
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.setShadowingEnabled(true)
        // 克制的距离雾：起始距离远于主岛后沿（dist=26），让远景迷你浮岛自然呈现低对比度雾化剪影
        view.fogOptions = View.FogOptions().apply {
            enabled = true
            distance = 34.5f
            maximumOpacity = 0.68f
            height = 0.0f
            heightFalloff = 0.0f
            color = floatArrayOf(0.863f, 0.925f, 0.957f) // #DCECF4，与天幕中段过渡色一致
            density = 0.032f
            inScatteringStart = 0.0f
            inScatteringSize = -1.0f
            fogColorFromIbl = false
        }
        scene.skybox = null
        renderer.clearOptions = Renderer.ClearOptions().apply {
            clear = true
            clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
        }

        // 双色光影 - 主光：偏暖淡黄平行光，侧上方约 45° 照射并开启柔和阴影
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.93f, 0.78f)
            .intensity(98_000.0f)
            .direction(-0.62f, -0.71f, -0.34f)
            .castShadows(true)
            .shadowOptions(
                LightManager.ShadowOptions().apply {
                    mapSize = 2048
                    shadowFar = 38.0f
                    constantBias = 0.008f
                    normalBias = 2.8f
                    stable = true
                },
            )
            .build(engine, sunEntity)
        scene.addEntity(sunEntity)

        // 双色光影 - 环境半球光：偏冷淡蓝天光（+Y）+ 暖灰地面反射光（-Y）
        // L0 = (sky + ground)/2, L1y = (sky - ground)/2 → 背光面呈通透冷蓝灰而非死黑
        val sh = floatArrayOf(
            // band 0 (ambient mean)
            0.46f, 0.52f, 0.58f,
            // band 1: y (cool sky top vs warm gray ground bounce)
            0.03f, 0.13f, 0.25f,
            // band 1: z, x
            0.00f, 0.00f, 0.00f,
            0.00f, 0.00f, 0.00f,
            // band 2 (subtle fill)
            0.02f, 0.03f, 0.04f,
            0.00f, 0.00f, 0.00f,
            0.03f, 0.03f, 0.03f,
            0.00f, 0.00f, 0.00f,
            0.01f, 0.01f, 0.02f,
        )
        indirectLight = IndirectLight.Builder()
            .irradiance(3, sh)
            .intensity(30_000.0f)
            .build(engine)
        scene.indirectLight = indirectLight

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
            }

            override fun onDetachedFromSurface() {
                hasViewport = false
                swapChain?.let {
                    engine.destroySwapChain(it)
                    swapChain = null
                }
            }

            override fun onResized(width: Int, height: Int) {
                if (width <= 0 || height <= 0) {
                    hasViewport = false
                    return
                }
                view.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / height.toDouble()
                camera.setProjection(44.0, aspect, 0.1, 200.0, Camera.Fov.VERTICAL)
                hasViewport = true
            }
        }
    }

    fun attachTextureView(textureView: TextureView) {
        textureView.isOpaque = false
        uiHelper.isOpaque = false
        uiHelper.attachTo(textureView)
    }

    fun loadGlb(buffer: ByteBuffer): Boolean {
        val asset = assetLoader.createAsset(buffer) ?: return false
        resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        scene.addEntities(asset.entities)
        loadedAsset = asset

        val tm = engine.transformManager
        val rm = engine.renderableManager

        fun disableShadows(entity: Int) {
            if (entity != 0 && rm.hasComponent(entity)) {
                val inst = rm.getInstance(entity)
                rm.setCastShadows(inst, false)
                rm.setReceiveShadows(inst, false)
            }
        }

        waterEntity = asset.getFirstEntityByName("water_continuous")
        disableShadows(waterEntity)
        if (waterEntity != 0 && tm.hasComponent(waterEntity)) {
            tm.getTransform(tm.getInstance(waterEntity), baseWaterMatrix)
        }

        streaksEntity = asset.getFirstEntityByName("waterfall_streaks")
        disableShadows(streaksEntity)
        if (streaksEntity != 0 && tm.hasComponent(streaksEntity)) {
            tm.getTransform(tm.getInstance(streaksEntity), baseStreaksMatrix)
        }

        foamEntity = asset.getFirstEntityByName("foam")
        disableShadows(foamEntity)
        if (foamEntity != 0 && tm.hasComponent(foamEntity)) {
            tm.getTransform(tm.getInstance(foamEntity), baseFoamMatrix)
        }

        bladesEntity = asset.getFirstEntityByName("windmill_blades")
        if (bladesEntity != 0 && tm.hasComponent(bladesEntity)) {
            tm.getTransform(tm.getInstance(bladesEntity), baseBladesMatrix)
        }

        islandAssemblyEntity = asset.getFirstEntityByName("IslandAssembly")
        if (islandAssemblyEntity != 0 && tm.hasComponent(islandAssemblyEntity)) {
            tm.getTransform(tm.getInstance(islandAssemblyEntity), baseIslandMatrix)
        }

        for (i in floatingRockEntities.indices) {
            val e = asset.getFirstEntityByName("FloatingRock_0${i + 1}")
            floatingRockEntities[i] = e
            if (e != 0 && tm.hasComponent(e)) {
                tm.getTransform(tm.getInstance(e), floatingRockBases[i])
            }
        }

        // 远景氛围幕布（完全独立于主岛，不投射/接收阴影，不随岛屿旋转；云层与远景小岛已改为 2D）
        atmosphereGroupEntity = asset.getFirstEntityByName("AtmosphereBackdrop")
        if (atmosphereGroupEntity != 0 && tm.hasComponent(atmosphereGroupEntity)) {
            tm.getTransform(tm.getInstance(atmosphereGroupEntity), baseAtmosphereGroupMatrix)
        }
        for (i in skyBirdEntities.indices) {
            val bird = asset.getFirstEntityByName("SkyBird_0${i + 1}")
            skyBirdEntities[i] = bird
            if (bird != 0 && tm.hasComponent(bird)) {
                tm.getTransform(tm.getInstance(bird), skyBirdBases[i])
            }
            val wl = asset.getFirstEntityByName("SkyBird_0${i + 1}_WingL")
            val wr = asset.getFirstEntityByName("SkyBird_0${i + 1}_WingR")
            skyBirdWingLEntities[i] = wl
            skyBirdWingREntities[i] = wr
            disableShadows(wl)
            disableShadows(wr)
        }
        for (i in driftingLeafEntities.indices) {
            val leaf = asset.getFirstEntityByName("DriftingLeaf_0${i + 1}")
            driftingLeafEntities[i] = leaf
            disableShadows(leaf)
            if (leaf != 0 && tm.hasComponent(leaf)) {
                tm.getTransform(tm.getInstance(leaf), driftingLeafBases[i])
            }
        }
        return true
    }

    fun updateCameraParams(
        mode: IslandCameraMode,
        yaw: Float,
        pitch: Float,
        enterProgress: Float = 0f,
    ) {
        this.cameraMode = mode
        this.yaw = yaw
        this.pitch = pitch
        this.enterProgress = enterProgress
    }

    fun start() {
        if (running) return
        running = true
        choreographer.postFrameCallback(this)
    }

    fun pause() {
        if (!running) return
        running = false
        choreographer.removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        choreographer.postFrameCallback(this)

        // 拉远相机使浮岛整体占屏约 67%；进入岛屿时沿原型曲线平滑俯冲拉近至地面
        val diveCam = IslandSceneMath.computeDiveCamera(
            yawRad = yaw,
            godPitchRad = pitch,
            enterProgress = enterProgress,
        )
        camera.lookAt(
            diveCam[0].toDouble(), diveCam[1].toDouble(), diveCam[2].toDouble(),
            diveCam[3].toDouble(), diveCam[4].toDouble(), diveCam[5].toDouble(),
            0.0, 1.0, 0.0,
        )

        // 动态水流循环动画（切走 Tab 暂停 Choreographer 后自动冻结，零后台开销）
        if (animStartNanos == 0L) animStartNanos = frameTimeNanos
        val elapsedSec = (frameTimeNanos - animStartNanos) * 1e-9f
        val tm = engine.transformManager
        if (streaksEntity != 0 && tm.hasComponent(streaksEntity)) {
            val cycle = (elapsedSec * 0.85f) % 1.0f
            System.arraycopy(baseStreaksMatrix, 0, tmpMatrix, 0, 16)
            // 沿瀑布方向循环向下移动，强化坠落流速感
            tmpMatrix[13] = baseStreaksMatrix[13] - cycle * 0.85f
            tm.setTransform(tm.getInstance(streaksEntity), tmpMatrix)
        }
        if (foamEntity != 0 && tm.hasComponent(foamEntity)) {
            System.arraycopy(baseFoamMatrix, 0, tmpMatrix, 0, 16)
            // 翻涌水花轻微上下跳动与呼吸
            tmpMatrix[13] = baseFoamMatrix[13] + kotlin.math.sin(elapsedSec * 4.2f) * 0.022f
            tm.setTransform(tm.getInstance(foamEntity), tmpMatrix)
        }
        if (waterEntity != 0 && tm.hasComponent(waterEntity)) {
            System.arraycopy(baseWaterMatrix, 0, tmpMatrix, 0, 16)
            tmpMatrix[13] = baseWaterMatrix[13] + kotlin.math.sin(elapsedSec * 2.2f) * 0.005f
            tm.setTransform(tm.getInstance(waterEntity), tmpMatrix)
        }
        if (bladesEntity != 0 && tm.hasComponent(bladesEntity)) {
            // 川西木构风车帆叶绕局部 Z 轴慢速平稳旋转
            android.opengl.Matrix.setRotateM(rotMatrix, 0, elapsedSec * 28.0f, 0f, 0f, 1f)
            android.opengl.Matrix.multiplyMM(tmpMatrix, 0, baseBladesMatrix, 0, rotMatrix, 0)
            tm.setTransform(tm.getInstance(bladesEntity), tmpMatrix)
        }
        if (islandAssemblyEntity != 0 && tm.hasComponent(islandAssemblyEntity)) {
            // 主岛极其轻微地呼吸式上下浮动
            System.arraycopy(baseIslandMatrix, 0, tmpMatrix, 0, 16)
            tmpMatrix[13] = baseIslandMatrix[13] + kotlin.math.sin(elapsedSec * 0.85f) * 0.085f
            tm.setTransform(tm.getInstance(islandAssemblyEntity), tmpMatrix)
        }
        for (i in floatingRockEntities.indices) {
            val e = floatingRockEntities[i]
            if (e != 0 && tm.hasComponent(e)) {
                val base = floatingRockBases[i]
                System.arraycopy(base, 0, tmpMatrix, 0, 16)
                val phase = i * 2.15f
                tmpMatrix[13] = base[13] + kotlin.math.sin(elapsedSec * (1.05f + i * 0.18f) + phase) * 0.14f
                tm.setTransform(tm.getInstance(e), tmpMatrix)
            }
        }
        if (atmosphereGroupEntity != 0 && tm.hasComponent(atmosphereGroupEntity)) {
            // 远景氛围幕布（远景小岛/飞鸟/飘叶）同步锁定相机水平 yaw
            val yawDeg = Math.toDegrees(yaw.toDouble()).toFloat()
            android.opengl.Matrix.setRotateM(rotMatrix, 0, yawDeg, 0f, 1f, 0f)
            android.opengl.Matrix.multiplyMM(tmpMatrix, 0, rotMatrix, 0, baseAtmosphereGroupMatrix, 0)
            tm.setTransform(tm.getInstance(atmosphereGroupEntity), tmpMatrix)
        }
        for (i in skyBirdEntities.indices) {
            val bird = skyBirdEntities[i]
            if (bird != 0 && tm.hasComponent(bird)) {
                val base = skyBirdBases[i]
                System.arraycopy(base, 0, tmpMatrix, 0, 16)
                val phase = i * 1.15f
                tmpMatrix[12] = base[12] + kotlin.math.sin(elapsedSec * 0.32f + phase) * 0.95f
                tmpMatrix[13] = base[13] + kotlin.math.cos(elapsedSec * 0.48f + phase) * 0.34f
                tm.setTransform(tm.getInstance(bird), tmpMatrix)
            }
            val flapDeg = kotlin.math.sin(elapsedSec * 5.2f + i * 1.4f) * 24.0f
            val wl = skyBirdWingLEntities[i]
            if (wl != 0 && tm.hasComponent(wl)) {
                android.opengl.Matrix.setRotateM(rotMatrix, 0, flapDeg, 0f, 0f, 1f)
                tm.setTransform(tm.getInstance(wl), rotMatrix)
            }
            val wr = skyBirdWingREntities[i]
            if (wr != 0 && tm.hasComponent(wr)) {
                android.opengl.Matrix.setRotateM(rotMatrix, 0, -flapDeg, 0f, 0f, 1f)
                tm.setTransform(tm.getInstance(wr), rotMatrix)
            }
        }
        for (i in driftingLeafEntities.indices) {
            val leaf = driftingLeafEntities[i]
            if (leaf != 0 && tm.hasComponent(leaf)) {
                val base = driftingLeafBases[i]
                val cycle = ((elapsedSec * (0.14f + (i % 3) * 0.03f) + i * 0.19f) % 1.0f)
                android.opengl.Matrix.setRotateM(rotMatrix, 0, elapsedSec * (35f + i * 8f), 0.6f, 1f, 0.3f)
                android.opengl.Matrix.multiplyMM(tmpMatrix, 0, base, 0, rotMatrix, 0)
                // 随风斜飘（向右下方柔和循环漂落）
                tmpMatrix[12] = base[12] + (cycle - 0.5f) * 1.45f
                tmpMatrix[13] = base[13] - (cycle - 0.5f) * 1.85f
                tm.setTransform(tm.getInstance(leaf), tmpMatrix)
            }
        }

        val sc = swapChain ?: return
        if (!hasViewport) return
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    fun destroy() {
        running = false
        choreographer.removeFrameCallback(this)
        uiHelper.detach()
        loadedAsset?.let { asset ->
            scene.removeEntities(asset.entities)
            assetLoader.destroyAsset(asset)
            loadedAsset = null
        }
        resourceLoader.destroy()
        assetLoader.destroy()
        materialProvider.destroyMaterials()
        materialProvider.destroy()
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroyEntity(sunEntity)
        EntityManager.get().destroy(sunEntity)
        engine.destroyIndirectLight(indirectLight)
        engine.destroy()
    }
}

/**
 * 绘制纯灰白两色（无蓝色）的 2D 蓬松插画云团（参考用户提供样式）：
 * 底层淡灰阴影衬底 + 灰弧线勾边 + 上层纯白主云团。
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGrayWhitePuffCluster(
    cx: Float,
    cy: Float,
    rBase: Float,
    lightFill: Color,
    shadowFill: Color,
    lineColor: Color,
    strokeW: Float,
) {
    // 相对坐标：(dx, dy, r)
    val puffs = listOf(
        Triple(-1.02f, 0.24f, 0.72f),
        Triple(1.06f, 0.26f, 0.68f),
        Triple(-0.42f, -0.22f, 0.88f),
        Triple(0.46f, -0.10f, 0.80f),
        Triple(0.00f, 0.24f, 0.82f),
    )
    // 1. 底层灰描边轮廓
    puffs.forEach { (dx, dy, rr) ->
        drawCircle(
            color = lineColor,
            radius = rBase * rr + strokeW,
            center = Offset(cx + dx * rBase, cy + dy * rBase + strokeW * 0.6f),
        )
    }
    // 2. 底部淡灰阴影体
    puffs.forEach { (dx, dy, rr) ->
        drawCircle(
            color = shadowFill,
            radius = rBase * rr,
            center = Offset(cx + dx * rBase, cy + dy * rBase + strokeW * 0.35f),
        )
    }
    // 3. 上偏纯白受光面，形成干净利落的插画月牙灰影
    puffs.forEach { (dx, dy, rr) ->
        drawCircle(
            color = lightFill,
            radius = rBase * rr * 0.90f,
            center = Offset(cx + dx * rBase - rBase * 0.04f, cy + dy * rBase - rBase * 0.10f),
        )
    }
}

/**
 * 绘制 2D 雾化远景浮空尖峰小岛（低对比度、不随主岛旋转、零光照变化）。
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.draw2dDistantIslet(
    cx: Float,
    topY: Float,
    radius: Float,
    depth: Float,
    twin: Boolean,
) {
    fun drawSpire(ox: Float, oy: Float, r: Float, d: Float) {
        val rockLeft = Color(0xFFD2DBE0)
        val rockRight = Color(0xFFC2CFD6)
        val grassTop = Color(0xFFCBDBDE)
        val tipX = ox + r * 0.04f
        val tipY = oy + d
        val rimY = oy + d * 0.17f

        // 左侧岩面
        val leftPath = Path().apply {
            moveTo(ox - r, rimY)
            lineTo(ox + r * 0.06f, rimY + d * 0.04f)
            lineTo(tipX, tipY)
            close()
        }
        drawPath(leftPath, color = rockLeft)

        // 右侧暗岩面
        val rightPath = Path().apply {
            moveTo(ox + r * 0.06f, rimY + d * 0.04f)
            lineTo(ox + r, rimY)
            lineTo(tipX, tipY)
            close()
        }
        drawPath(rightPath, color = rockRight)

        // 顶面草盖
        val capPath = Path().apply {
            moveTo(ox - r * 1.04f, oy + d * 0.04f)
            lineTo(ox, oy)
            lineTo(ox + r * 1.04f, oy + d * 0.04f)
            lineTo(ox + r, rimY)
            lineTo(ox + r * 0.06f, rimY + d * 0.04f)
            lineTo(ox - r, rimY)
            close()
        }
        drawPath(capPath, color = grassTop)
    }

    drawSpire(cx, topY, radius, depth)
    if (twin) {
        drawSpire(cx + radius * 0.92f, topY + radius * 0.34f, radius * 0.62f, depth * 0.72f)
    }
}

/**
 * 绘制顶部或底部屏幕边缘的 2D 灰白卷云边框（纯云边框、无平直底条、自然超出屏幕边界）：
 * - 仅使用柔和浅灰与柔白，无蓝色；
 * - 两层错落大云球向外延伸超过屏幕边界，只留饱满的云朵内弧边界。
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawScallopedGrayWhiteCloudEdge(
    canvasWidth: Float,
    edgeY: Float,
    isTop: Boolean,
    shiftX: Float,
    bandDepth: Float,
    strokeW: Float,
) {
    val dir = if (isTop) 1f else -1f
    val outerLine = Color(0xFFB4BAC1)
    val midShadow = Color(0xFFDCE0E4)
    val innerLight = Color(0xFFF0F2F4)
    val frontLight = Color(0xFFF5F6F7)

    // 大半径错落波浪云球，让云体自然充满并超出屏幕上下边界（无需 drawRect 实底条）
    val backPuffs = listOf(
        Triple(-0.08f, 0.56f, 0.24f),
        Triple(0.12f, 0.72f, 0.26f),
        Triple(0.32f, 0.60f, 0.22f),
        Triple(0.50f, 0.78f, 0.27f),
        Triple(0.70f, 0.62f, 0.23f),
        Triple(0.89f, 0.74f, 0.26f),
        Triple(1.08f, 0.58f, 0.24f),
    )
    val frontPuffs = listOf(
        Triple(-0.02f, 0.36f, 0.22f),
        Triple(0.19f, 0.46f, 0.23f),
        Triple(0.38f, 0.38f, 0.21f),
        Triple(0.58f, 0.48f, 0.24f),
        Triple(0.78f, 0.40f, 0.22f),
        Triple(0.98f, 0.44f, 0.23f),
    )

    fun drawLayer(
        puffs: List<Triple<Float, Float, Float>>,
        lineCol: Color,
        shadowCol: Color,
        lightCol: Color,
        shiftFactor: Float,
    ) {
        val sx = shiftX * shiftFactor
        puffs.forEach { (xf, df, rf) ->
            val x = xf * canvasWidth + sx
            val r = canvasWidth * rf
            val y = edgeY + dir * (bandDepth * df - r * 0.58f)
            drawCircle(color = lineCol, radius = r + strokeW, center = Offset(x, y))
        }
        puffs.forEach { (xf, df, rf) ->
            val x = xf * canvasWidth + sx
            val r = canvasWidth * rf
            val y = edgeY + dir * (bandDepth * df - r * 0.58f)
            drawCircle(color = shadowCol, radius = r, center = Offset(x, y))
        }
        puffs.forEach { (xf, df, rf) ->
            val x = xf * canvasWidth + sx
            val r = canvasWidth * rf
            val y = edgeY + dir * (bandDepth * df - r * 0.58f)
            drawCircle(
                color = lightCol,
                radius = r * 0.90f,
                center = Offset(x - r * 0.02f, y - dir * r * 0.09f),
            )
        }
    }

    drawLayer(backPuffs, outerLine, midShadow, innerLight, shiftFactor = 0.65f)
    drawLayer(frontPuffs, outerLine, Color(0xFFE1E5E9), frontLight, shiftFactor = 1.0f)
}

/**
 * 进入岛屿后的简单地面层 + 中央白膜小人。
 */
@Composable
private fun SimpleIslandGroundLayer(
    alpha: Float,
    yaw: Float,
    mascotScale: Float,
    breathTimeSec: Float,
    uiScale: Float,
) {
    val bobDp = (kotlin.math.sin(breathTimeSec * 2.8f) * 2.5f).dp
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.36f

            // 天空渐变
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFA7D4F0),
                        0.70f to Color(0xFFD9EFF8),
                        1.0f to Color(0xFFEFF7F1),
                    ),
                    startY = 0f,
                    endY = horizonY,
                ),
                size = androidx.compose.ui.geometry.Size(w, horizonY + 4f),
            )

            // 远方柔和山丘轮廓（随水平拖动轻微视差移动）
            val hillShift = ((yaw * 120f) % w + w) % w - w * 0.5f
            val hillPath = Path().apply {
                moveTo(0f, horizonY)
                quadraticTo(w * 0.22f + hillShift * 0.12f, horizonY - h * 0.048f, w * 0.48f, horizonY - h * 0.012f)
                quadraticTo(w * 0.78f + hillShift * 0.10f, horizonY - h * 0.062f, w, horizonY - h * 0.01f)
                lineTo(w, horizonY + 6f)
                lineTo(0f, horizonY + 6f)
                close()
            }
            drawPath(path = hillPath, color = Color(0xFFB5DBC5))

            // 俯视感简单草地地面
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFA9DAA9),
                        0.32f to Color(0xFF8CC991),
                        1.0f to Color(0xFF62A870),
                    ),
                    startY = horizonY,
                    endY = h,
                ),
                topLeft = Offset(0f, horizonY),
                size = androidx.compose.ui.geometry.Size(w, h - horizonY),
            )

            // 极淡透视辅助网格
            val lineColor = Color(0x28FFFFFF)
            val groundH = h - horizonY
            for (i in 1..7) {
                val t = i / 7f
                val y = horizonY + groundH * (t * t)
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.2f * uiScale.coerceAtLeast(1f),
                )
            }
            val vanishX = w * 0.5f
            val rayShift = (yaw * 0.35f) % 1f
            for (i in -5..5) {
                val bottomX = w * (0.5f + (i + rayShift) * 0.24f)
                drawLine(
                    color = lineColor,
                    start = Offset(vanishX, horizonY),
                    end = Offset(bottomX, h),
                    strokeWidth = 1.2f * uiScale.coerceAtLeast(1f),
                )
            }

            // 地平线柔和雾带
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0x00EFF7F1),
                        0.5f to Color(0x88EFF7F1),
                        1.0f to Color(0x00EFF7F1),
                    ),
                    startY = horizonY - h * 0.03f,
                    endY = horizonY + h * 0.035f,
                ),
                topLeft = Offset(0f, horizonY - h * 0.03f),
                size = androidx.compose.ui.geometry.Size(w, h * 0.065f),
            )

            // 中央白膜小人（简洁黏土白膜风格：地面阴影 + 双腿 + 圆润躯干 + 双臂 + 头部）
            val cx = w * 0.5f
            val footY = h * 0.60f
            val s = uiScale.coerceAtLeast(0.85f) * mascotScale
            val bobPx = bobDp.toPx()

            // 地面接触阴影
            drawOval(
                color = Color(0x381B442D),
                topLeft = Offset(cx - 34f * s, footY - 9f * s),
                size = androidx.compose.ui.geometry.Size(68f * s, 18f * s),
            )

            val clayMain = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFFFFFFF),
                    0.65f to Color(0xFFECEFF2),
                    1.0f to Color(0xFFD2D8DF),
                ),
                center = Offset(cx - 10f * s, footY - 68f * s + bobPx),
                radius = 52f * s,
            )
            val clayLimb = Color(0xFFE3E7EC)
            val clayStroke = Color(0x408F9BA8)
            val sw = 1.6f * s

            // 双腿
            drawRoundRect(
                color = clayLimb,
                topLeft = Offset(cx - 17f * s, footY - 30f * s),
                size = androidx.compose.ui.geometry.Size(12f * s, 28f * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f * s, 6f * s),
            )
            drawRoundRect(
                color = clayLimb,
                topLeft = Offset(cx + 5f * s, footY - 30f * s),
                size = androidx.compose.ui.geometry.Size(12f * s, 28f * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f * s, 6f * s),
            )

            // 双臂
            drawRoundRect(
                color = clayLimb,
                topLeft = Offset(cx - 31f * s, footY - 66f * s + bobPx),
                size = androidx.compose.ui.geometry.Size(11f * s, 28f * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.5f * s, 5.5f * s),
            )
            drawRoundRect(
                color = clayLimb,
                topLeft = Offset(cx + 20f * s, footY - 66f * s + bobPx),
                size = androidx.compose.ui.geometry.Size(11f * s, 28f * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.5f * s, 5.5f * s),
            )

            // 圆润躯干
            drawRoundRect(
                brush = clayMain,
                topLeft = Offset(cx - 21f * s, footY - 72f * s + bobPx),
                size = androidx.compose.ui.geometry.Size(42f * s, 46f * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f * s, 16f * s),
            )
            drawRoundRect(
                color = clayStroke,
                topLeft = Offset(cx - 21f * s, footY - 72f * s + bobPx),
                size = androidx.compose.ui.geometry.Size(42f * s, 46f * s),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f * s, 16f * s),
                style = Stroke(width = sw),
            )

            // 圆润白膜头部
            val headCenter = Offset(cx, footY - 96f * s + bobPx)
            val headRadius = 24f * s
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFFFFFF),
                        0.68f to Color(0xFFEDF0F3),
                        1.0f to Color(0xFFD0D7DE),
                    ),
                    center = Offset(headCenter.x - 7f * s, headCenter.y - 8f * s),
                    radius = headRadius * 1.45f,
                ),
                radius = headRadius,
                center = headCenter,
            )
            drawCircle(
                color = clayStroke,
                radius = headRadius,
                center = headCenter,
                style = Stroke(width = sw),
            )
        }
    }
}

/**
 * 岛屿内底部聊天框（复用 `ProvideCustomBottomBar`，原地替换底部导航栏）。
 */
@Composable
private fun IslandChatBottomBar(
    text: String,
    uiScale: Float,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFFEEF3F0))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (text.isEmpty()) {
                Text(
                    text = "和岛上说说…",
                    color = Color(0xFF7B8E83),
                    fontSize = (13.5f * uiScale).sp,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                singleLine = true,
                textStyle = TextStyle(color = Color(0xFF1C3126), fontSize = (13.5f * uiScale).sp),
                cursorBrush = SolidColor(Color(0xFF1E6B4B)),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val canSend = text.trim().isNotEmpty()
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (canSend) Color(0xFF1E6B4B) else Color(0xFFDDE6E0))
                .clickable(enabled = canSend, onClick = onSend)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "发送",
                color = if (canSend) Color.White else Color(0xFF7B8E83),
                fontSize = (13f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
