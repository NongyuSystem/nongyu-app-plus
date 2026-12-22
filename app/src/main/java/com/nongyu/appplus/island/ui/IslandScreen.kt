package com.nongyu.appplus.island.ui

import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.google.android.filament.Skybox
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
) {
    // 覆盖页模式（非 Tab 根）不可见时直接退出；Tab 根模式保持挂载，切走仅冻结渲染。
    if (!visible && !isTabRoot) return

    val context = LocalContext.current
    var godYaw by remember { mutableFloatStateOf(0.42f) }
    val fixedPitch = 0.24f

    BackHandler(enabled = visible && !isTabRoot, onBack = onDismiss)

    val host = remember {
        Utils.init()
        FilamentIslandHost()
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

    // 把最新相机参数同步给 Filament 渲染循环（对齐原型：仅允许水平环绕，俯仰角固定）
    host.updateCameraParams(
        mode = IslandCameraMode.GOD_VIEW,
        yaw = godYaw,
        pitch = fixedPitch,
    )

    val dragModifier = if (visible) {
        Modifier.pointerInput(Unit) {
            detectDragGestures { _, dragAmount ->
                // 仅允许水平方向环绕转动（同 prototype/nongyu-island.html）
                godYaw -= dragAmount.x * 0.005f
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (visible) 1f else 0f)
            // 与天空盒同色底色，防止冷启动首帧完成前闪黑
            .background(if (visible) Color(0xFFBFE8F2) else Color.Transparent)
            .then(dragModifier),
    ) {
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
    private val skybox: Skybox = Skybox.Builder().color(0.75f, 0.91f, 0.95f, 1.0f).build(engine)
    private val indirectLight: IndirectLight

    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)
    private var loadedAsset: FilamentAsset? = null

    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null
    private val choreographer = Choreographer.getInstance()
    private var running = false

    private var cameraMode = IslandCameraMode.GOD_VIEW
    private var yaw = 0.45f
    private var pitch = 0.32f

    init {
        view.scene = scene
        view.camera = camera
        scene.skybox = skybox

        // 暖色太阳主光
        LightManager.Builder(LightManager.Type.SUN)
            .color(1.0f, 0.96f, 0.90f)
            .intensity(95_000.0f)
            .direction(-0.4f, -0.85f, -0.45f)
            .castShadows(true)
            .build(engine, sunEntity)
        scene.addEntity(sunEntity)

        // 3 阶球谐天空环境光（无需外部 .ktx 即可照亮 glTF 材质）
        val sh = floatArrayOf(
            0.55f, 0.62f, 0.64f,
            0.12f, 0.16f, 0.18f,
            0.00f, 0.00f, 0.00f,
            0.00f, 0.00f, 0.00f,
            0.04f, 0.04f, 0.05f,
            0.00f, 0.00f, 0.00f,
            0.05f, 0.05f, 0.04f,
            0.00f, 0.00f, 0.00f,
            0.02f, 0.02f, 0.02f,
        )
        indirectLight = IndirectLight.Builder()
            .irradiance(3, sh)
            .intensity(32_000.0f)
            .build(engine)
        scene.indirectLight = indirectLight

        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
            }

            override fun onDetachedFromSurface() {
                swapChain?.let {
                    engine.destroySwapChain(it)
                    swapChain = null
                }
            }

            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / height.coerceAtLeast(1).toDouble()
                camera.setProjection(44.0, aspect, 0.1, 200.0, Camera.Fov.VERTICAL)
            }
        }
    }

    fun attachTextureView(textureView: TextureView) {
        uiHelper.isOpaque = true
        uiHelper.attachTo(textureView)
    }

    fun loadGlb(buffer: ByteBuffer): Boolean {
        val asset = assetLoader.createAsset(buffer) ?: return false
        resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        scene.addEntities(asset.entities)
        loadedAsset = asset
        return true
    }

    fun updateCameraParams(mode: IslandCameraMode, yaw: Float, pitch: Float) {
        this.cameraMode = mode
        this.yaw = yaw
        this.pitch = pitch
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

        val dist = if (cameraMode == IslandCameraMode.GOD_VIEW) 17.5f else 7.5f
        val eye = IslandSceneMath.computeGodEye(yaw, pitch, dist, targetY = -0.4f)
        camera.lookAt(
            eye[0].toDouble(), eye[1].toDouble(), eye[2].toDouble(),
            0.0, -0.6, 0.0,
            0.0, 1.0, 0.0,
        )

        val sc = swapChain ?: return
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
        engine.destroySkybox(skybox)
        engine.destroyIndirectLight(indirectLight)
        engine.destroy()
    }
}
