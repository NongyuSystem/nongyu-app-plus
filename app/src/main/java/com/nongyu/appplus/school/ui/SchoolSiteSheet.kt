package com.nongyu.appplus.school.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.school.data.SchoolSiteRepository
import com.nongyu.appplus.school.logic.BrowserTabs
import com.nongyu.appplus.school.model.BrowserTab
import com.nongyu.appplus.school.model.SchoolSite
import com.nongyu.appplus.webpage.logic.UrlNormalizer
import com.nongyu.appplus.webpage.logic.WebPageAllowlist

/**
 * 校内网站浏览器（school 能力域）。
 *
 * - 顶部：圆形 X（退出）+ Chrome 风格窗口标签（不溢出、显示页面 title）+ 圆形 +（新增，与窗口等高）。
 * - URL 行：回退 / 系统浏览器 / 设置。
 * - 主体：左侧导航栏常驻（含新建标签页），站点为圆角矩形盒子，收起把手为「凸形折角」；右侧 WebView 圆角盒子。
 */
@Composable
fun SchoolSiteSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** 设置面板状态：提供后，设置按钮在页内展开「浏览器」专属设置子页。 */
    settingsState: com.nongyu.appplus.shell.state.SettingsPanelState? = null,
    /** 专属设置面板里点「打开完整设置页」时的跳转动作。 */
    onOpenFullSettings: () -> Unit = {},
    /**
     * 深链要求进入后自动选中的站点 id（`profile:school_site:site:<id>`）。
     * 消费后会通过 [onRequestedSiteConsumed] 清掉，避免重复触发。
     */
    requestedSiteId: Long? = null,
    onRequestedSiteConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val repo = remember(context) { SchoolSiteRepository(NetHolder.schoolSites(context)) }
    val browserSettings = remember(context) {
        com.nongyu.appplus.settings.data.SettingsStore(context).read()
    }
    val handleDismiss: () -> Unit = {
        if (browserSettings.clearBrowserOnClose) {
            com.nongyu.appplus.settings.data.BrowserWebViewConfig.clearWebData()
        }
        onDismiss()
    }
    val colors = NongyuTheme.colors
    val bgColor = if (isNight) Color(0xFF141815) else Color.White
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val boxShape = RoundedCornerShape((16f * uiScale).dp)
    // 标签高度由 38dp 减到 3/4 ≈ 28dp；上边框下拉，底边与圆形 X 对齐
    val tabHeight = (28f * uiScale).dp

    var sites by remember { mutableStateOf<List<SchoolSite>>(emptyList()) }
    // 「校园站点访问策略」实际判定集合：内置校内域 + 后端校内网站清单里已授权的站点域名
    val allowedHosts = remember(sites) {
        WebPageAllowlist.CAMPUS_BUILTIN_HOSTS +
            sites.mapNotNull { UrlNormalizer.hostOf(it.url) }
    }
    var loadError by remember { mutableStateOf<String?>(null) }
    var tabs by remember { mutableStateOf<List<BrowserTab>>(emptyList()) }
    var activeId by remember { mutableLongStateOf(-1L) }
    var nextId by remember { mutableLongStateOf(1L) }
    var initialized by remember { mutableStateOf(false) }
    var navVisible by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("") }
    var backRequest by remember { mutableIntStateOf(0) }
    // URL 栏编辑态与「加载新地址」请求
    var editingUrl by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var navigateTo by remember { mutableStateOf<String?>(null) }
    // 浏览器专属设置：复用抽离出来的单分区滑入面板（与课程表设置同一套布局与动效）
    val sectionSettings = com.nongyu.appplus.settings.ui.rememberSectionSettingsPanelState()

    LaunchedEffect(visible) {
        if (visible && !initialized) {
            BrowserTabs.initial(nextId++).let { (tabs0, active0) ->
                tabs = tabs0
                activeId = active0
            }
            initialized = true
        }
        if (visible) {
            when (val res = repo.load()) {
                is SchoolSiteRepository.Result.Success -> {
                    sites = res.sites
                    loadError = null
                }
                is SchoolSiteRepository.Result.Failure -> {
                    sites = emptyList()
                    loadError = res.message
                }
            }
        }
    }

    val activeTab = BrowserTabs.active(tabs, activeId)
    LaunchedEffect(activeTab?.url) { currentUrl = activeTab?.url ?: "" }

    // 深链指定了站点且清单已就绪：自动打开该站点并聚焦（消费一次后清空请求）
    LaunchedEffect(requestedSiteId, sites) {
        val targetId = requestedSiteId ?: return@LaunchedEffect
        if (sites.isEmpty()) return@LaunchedEffect
        val site = sites.firstOrNull { it.id == targetId }
        if (site == null) {
            // 该 id 不在清单里（可能已下线）：不猜，只消费掉请求
            onRequestedSiteConsumed()
            return@LaunchedEffect
        }
        BrowserTabs.openOrFocus(tabs, activeId, site) { nextId++ }
            .let { (newTabs, newActive) ->
                tabs = newTabs
                activeId = newActive
            }
        onRequestedSiteConsumed()
    }

    // 复用公用二级页容器（自带防事件穿透 + 返回键 + 推入动效），只隐藏标题、贴屏
    com.nongyu.appplus.profile.ui.ProfileSubpageScaffold(
        visible = visible,
        title = "学校网站",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = handleDismiss,
        modifier = modifier,
        showHeader = false,
        edgeToEdge = true,
        // 本页自绘底部工具条，按 uiScale 自行避让；容器不再额外留间距。
        reserveBottomBarInset = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = (76f * uiScale).dp),
        ) {
            // ===== 第 1 行：圆形 X + 窗口标签 + 圆形 + =====
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((48f * uiScale).dp)
                    .padding(start = 10.dp, end = 10.dp, top = 5.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircleIconButton(
                    icon = R.drawable.ic_web_close,
                    tint = titleColor,
                    sizeDp = (40f * uiScale).dp,
                    iconDp = (20f * uiScale).dp,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    desc = "退出学校网站",
                    onClick = handleDismiss,
                )
                // 标签区：可见数量按可用宽度算，放不下的收进 V 展开菜单
                var overflowExpanded by remember { mutableStateOf(false) }
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val minTabWidth = 64.dp   // 单个标签最小宽度（可按数量收缩，放更多窗口）
                    val gap = 6.dp
                    // 若全放得下则全放；否则留一格给「V」按钮
                    val maxFitFull = ((maxWidth + gap) / (minTabWidth + gap)).toInt().coerceAtLeast(1)
                    val allFit = tabs.size <= maxFitFull
                    val visibleCount = if (allFit) tabs.size else (maxFitFull - 1).coerceAtLeast(1)
                    val visibleTabs = tabs.take(visibleCount)
                    val hiddenTabs = tabs.drop(visibleCount)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        visibleTabs.forEach { tab ->
                            TabChip(
                                modifier = Modifier.weight(1f),
                                tab = tab,
                                selected = tab.id == activeId,
                                isNight = isNight,
                                uiScale = uiScale,
                                height = tabHeight,
                                accent = accent,
                                onClick = { activeId = tab.id },
                                onClose = {
                                    BrowserTabs.close(tabs, activeId, tab.id) { nextId++ }
                                        .let { (newTabs, newActive) ->
                                            tabs = newTabs
                                            activeId = newActive
                                        }
                                },
                            )
                        }
                        // 多余窗口：V 展开箭头 + 下拉
                        if (hiddenTabs.isNotEmpty()) {
                            Box {
                                CircleIconButton(
                                    icon = R.drawable.ic_web_expand_down,
                                    tint = titleColor,
                                    sizeDp = tabHeight,
                                    iconDp = (16f * uiScale).dp,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    desc = "更多窗口",
                                    onClick = { overflowExpanded = true },
                                )
                                DropdownMenu(
                                    expanded = overflowExpanded,
                                    onDismissRequest = { overflowExpanded = false },
                                ) {
                                    hiddenTabs.forEach { tab ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = tab.title,
                                                    fontSize = (12f * uiScale).sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            onClick = {
                                                activeId = tab.id
                                                overflowExpanded = false
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                CircleIconButton(
                    icon = R.drawable.ic_web_add,
                    tint = accent,
                    sizeDp = tabHeight,
                    iconDp = (18f * uiScale).dp,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    desc = "新建标签页",
                    onClick = {
                        BrowserTabs.addNewTab(tabs) { nextId++ }.let { (newTabs, newActive) ->
                            tabs = newTabs
                            activeId = newActive
                        }
                    },
                )
            }

            // ===== 第 2 行：URL + 回退 / 系统浏览器 / 设置 =====
            // 提交 URL：规范化后请求 WebView 加载
            fun commitUrl() {
                val raw = urlInput.trim()
                if (raw.isBlank()) {
                    editingUrl = false
                    return
                }
                val withScheme = if (raw.startsWith("http://") || raw.startsWith("https://")) {
                    raw
                } else {
                    "https://$raw"
                }
                if (!WebPageAllowlist.isAllowed(withScheme, allowedHosts)) {
                    editingUrl = false
                    showTextToast(context, "仅支持访问校内及已授权校园服务域名", uiScale = uiScale)
                    return
                }
                editingUrl = false
                // 当前是「新建标签页」时，就地把这个地址填进去（创建真实 WebView 页面）
                val cur = BrowserTabs.active(tabs, activeId)
                if (cur == null || cur.isNewTab) {
                    val host = runCatching { java.net.URI(withScheme).host }.getOrNull()
                    val title = host?.removePrefix("www.") ?: withScheme
                    if (cur == null) {
                        val tab = BrowserTab(
                            id = nextId++,
                            site = null,
                            url = withScheme,
                            title = title,
                        )
                        tabs = tabs + tab
                        activeId = tab.id
                    } else {
                        tabs = tabs.map {
                            if (it.id == cur.id) it.copy(url = withScheme, title = title) else it
                        }
                    }
                } else {
                    tabs = tabs.map {
                        if (it.id == cur.id) it.copy(url = withScheme) else it
                    }
                }
                navigateTo = withScheme
                currentUrl = withScheme
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // URL 栏：点击进入编辑，回车加载
                if (editingUrl) {
                    BasicTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = titleColor,
                            fontSize = (12f * uiScale).sp,
                        ),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Go,
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onGo = { commitUrl() },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cardBg)
                            .border(1.dp, accent, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                } else {
                    Text(
                        text = currentUrl.ifBlank { "新建标签页" },
                        color = if (currentUrl.isBlank()) subColor else titleColor,
                        fontSize = (12f * uiScale).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                urlInput = currentUrl
                                editingUrl = true
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
                CircleIconButton(
                    icon = R.drawable.ic_web_back,
                    tint = if (activeTab?.isNewTab == false) titleColor else cardBorder,
                    sizeDp = (34f * uiScale).dp,
                    iconDp = (17f * uiScale).dp,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    desc = "回退",
                    onClick = { if (activeTab?.isNewTab == false) backRequest++ },
                )
                CircleIconButton(
                    icon = R.drawable.ic_web_external,
                    tint = titleColor,
                    sizeDp = (34f * uiScale).dp,
                    iconDp = (17f * uiScale).dp,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    desc = "在系统浏览器打开",
                    onClick = {
                        val url = currentUrl
                        if (url.isNotBlank()) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } else {
                            showTextToast(context, "当前标签页没有网址", uiScale = uiScale)
                        }
                    },
                )
                CircleIconButton(
                    icon = R.drawable.ic_web_settings,
                    tint = titleColor,
                    sizeDp = (34f * uiScale).dp,
                    iconDp = (17f * uiScale).dp,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    desc = "设置",
                    onClick = {
                        sectionSettings.open(
                            com.nongyu.appplus.settings.model.SettingsSectionKey.Browser,
                        )
                    },
                )
            }

            loadError?.let { err ->
                Text(
                    text = err,
                    color = accent,
                    fontSize = (11f * uiScale).sp,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
            }

            // ===== 主体：左侧导航栏常驻 + 右侧 WebView =====
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .clip(boxShape)
                    .background(bgColor)
                    .border(1.dp, cardBorder, boxShape),
            ) {
                // 第1+2步：导航盒 + 中部右凸卡扣，用一根连贯轮廓线画出（右缘在扣处不隔断导航与扣）
                val railBorder = cardBorder
                val density = LocalDensity.current.density
                // 第4步：收起时导航宽度动画到 0，卡扣保留在原位显示 >
                val navWAnim by animateDpAsState(
                    targetValue = if (navVisible) (61f * uiScale).dp else 0.dp,
                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                    label = "navWidth",
                )
                val navW = navWAnim.value                  // 当前动画宽度 dp
                val claspOut = 15f * uiScale              // 卡扣凸出宽度 dp（原 10，放大 1.5 倍）
                // 卡扣垂直中心位置（占高度比例），长按可拖动
                val claspHalf = 0.045f                     // 卡扣半高占比（总高 9%）
                var claspCenter by remember { mutableFloatStateOf(0.5f) }
                // 注意：整条不加 clickable，只有卡扣那一小块可点（见下方图标区域）
                Box(
                    modifier = Modifier
                        .width((navW + claspOut).dp)
                        .fillMaxHeight(),
                ) {
                androidx.compose.foundation.Canvas(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val h = size.height
                    val d = density
                    val stroke = 1.5f * d
                    val navRight = navW * d - stroke      // 导航盒右缘（px）
                    val claspRight = size.width - stroke  // 卡扣右缘（px）
                    val r = 16f * uiScale * d             // 导航盒上下圆角（px）
                    val ct = h * (claspCenter - claspHalf)   // 卡扣上沿（随拖动位置）
                    val cb = h * (claspCenter + claspHalf)   // 卡扣下沿
                    val cc = 6f * uiScale * d             // 卡扣圆角（px，放大 1.5 倍）
                    // 先填充导航区背景（圆角矩形），再画连贯描边
                    drawRoundRect(
                        color = cardBg,
                        topLeft = androidx.compose.ui.geometry.Offset.Zero,
                        size = androidx.compose.ui.geometry.Size(navRight, h),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                    )
                    val p = androidx.compose.ui.graphics.Path().apply {
                        // 从导航左上角（圆角后）顺时针
                        moveTo(0f, r)
                        quadraticTo(0f, 0f, r, 0f)              // 左上圆角
                        lineTo(navRight - r, 0f)                // 上边线（到右上圆角起点）
                        quadraticTo(navRight, 0f, navRight, r)  // 右上圆角
                        lineTo(navRight, ct - cc)               // 导航右缘上段
                        // 向右凸出成卡扣
                        quadraticTo(navRight, ct, navRight + cc, ct)
                        lineTo(claspRight - cc, ct)
                        quadraticTo(claspRight, ct, claspRight, ct + cc)
                        lineTo(claspRight, cb - cc)
                        quadraticTo(claspRight, cb, claspRight - cc, cb)
                        lineTo(navRight + cc, cb)
                        quadraticTo(navRight, cb, navRight, cb + cc)
                        // 导航右缘下段
                        lineTo(navRight, h - r)
                        quadraticTo(navRight, h, navRight - r, h) // 右下圆角
                        lineTo(r, h)
                        quadraticTo(0f, h, 0f, h - r)           // 左下圆角
                        close()
                    }
                    drawPath(
                        path = p,
                        color = railBorder,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
                    )
                }
                // 第5步：导航栏内容——每个站点「圆角矩形图标(首字) + 下方完整名称」
                LazyColumn(
                    modifier = Modifier
                        .width(navW.dp)
                        .fillMaxHeight()
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(sites, key = { it.url }) { site ->
                        val selected = activeTab?.site?.url == site.url
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape((12f * uiScale).dp))
                                .background(if (selected) accent.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable {
                                    BrowserTabs.openOrFocus(tabs, activeId, site) { nextId++ }
                                        .let { (newTabs, newActive) ->
                                            tabs = newTabs
                                            activeId = newActive
                                        }
                                }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((34f * uiScale).dp)
                                    .clip(RoundedCornerShape((10f * uiScale).dp))
                                    .background(accent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = site.name.take(1),
                                    color = accent,
                                    fontSize = (16f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = site.name,
                                color = titleColor,
                                fontSize = (10f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                // 第3步：卡扣中部放 < 图标（只有卡扣那一小块可点；长按可上下拖动调整位置）
                var railHeightPx by remember { mutableFloatStateOf(0f) }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width((navW + claspOut).dp)
                        .onSizeChanged { railHeightPx = it.height.toFloat() },
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = (navW + claspOut / 2f - 14f).dp,
                            // 卡扣中心相对顶部的位置，减去图标块半高（52dp*uiScale/2）
                            y = if (railHeightPx > 0f)
                                (claspCenter * railHeightPx / density - 18f * uiScale).dp
                            else 0.dp,
                        )
                        .width((28f).dp)
                        .height((36f * uiScale).dp)
                        .pointerInput(railHeightPx, density) {
                            detectDragGesturesAfterLongPress(
                                onDrag = { change, drag ->
                                    change.consume()
                                    if (railHeightPx > 0f) {
                                        val delta = drag.y / railHeightPx
                                        claspCenter = (claspCenter + delta)
                                            .coerceIn(claspHalf + 0.02f, 1f - claspHalf - 0.02f)
                                    }
                                },
                            )
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { navVisible = !navVisible },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(
                            if (navVisible) R.drawable.ic_web_back else R.drawable.ic_web_forward
                        ),
                        contentDescription = if (navVisible) "收起导航栏" else "展开导航栏",
                        colorFilter = ColorFilter.tint(if (isNight) Color(0xFFA7B5AC) else Color(0xFF5C6B60)),
                        modifier = Modifier.size((16f * uiScale).dp),
                    )
                }
                }

                // 右侧内容区：新建标签页显示快捷入口；站点页显示 WebView
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val tab = activeTab
                    if (tab == null || tab.isNewTab) {
                        NewTabContent(
                            sites = sites,
                            isNight = isNight,
                            uiScale = uiScale,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            onPick = { site ->
                                BrowserTabs.openOrFocus(tabs, activeId, site) { nextId++ }
                                    .let { (newTabs, newActive) ->
                                        tabs = newTabs
                                        activeId = newActive
                                    }
                            },
                        )
                    } else {
                        androidx.compose.runtime.key(tab.id) {
                            SchoolWebView(
                                tab = tab,
                                backRequest = backRequest,
                                navigateTo = navigateTo,
                                allowedHosts = allowedHosts,
                                onBlocked = {
                                    showTextToast(
                                        context,
                                        "仅支持访问校内及已授权校园服务域名",
                                        uiScale = uiScale,
                                    )
                                },
                                browserSettings = browserSettings,
                                modifier = Modifier.fillMaxSize(),
                                onUrlChanged = { url ->
                                    if (url != currentUrl) currentUrl = url
                                },
                                onTitleChanged = { title ->
                                    tabs = BrowserTabs.updateTitle(tabs, tab.id, title)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // ===== 浏览器专属设置：抽离的单分区滑入面板（与课程表设置同一套布局与动效）=====
    com.nongyu.appplus.settings.ui.SectionSettingsPanel(
        state = sectionSettings,
        uiScale = uiScale,
        profileSnapshot = null,
        onOpenFullSettings = onOpenFullSettings,
    )
}

/** 新建标签页内容：站点快捷入口。 */
@Composable
private fun NewTabContent(
    sites: List<SchoolSite>,
    isNight: Boolean,
    uiScale: Float,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    cardBg: Color,
    cardBorder: Color,
    onPick: (SchoolSite) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "新建标签页",
            color = titleColor,
            fontSize = (16f * uiScale).sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "选择一个校内站点开始浏览",
            color = subColor,
            fontSize = (12f * uiScale).sp,
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sites, key = { it.url }) { site ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape((10f * uiScale).dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape((10f * uiScale).dp))
                        .clickable { onPick(site) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size((32f * uiScale).dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = site.name.take(1),
                            color = accent,
                            fontSize = (16f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column {
                        Text(text = site.name, color = titleColor, fontSize = (13f * uiScale).sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = site.description.ifBlank { site.url },
                            color = subColor,
                            fontSize = (11f * uiScale).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 内嵌 WebView。 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SchoolWebView(
    tab: BrowserTab,
    backRequest: Int,
    navigateTo: String?,
    allowedHosts: Set<String>,
    onBlocked: () -> Unit,
    browserSettings: com.nongyu.appplus.settings.model.SettingsSnapshot,
    modifier: Modifier = Modifier,
    onUrlChanged: (String) -> Unit,
    onTitleChanged: (String) -> Unit,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastHandledBack by remember { mutableIntStateOf(-1) }
    var lastNavigated by remember { mutableStateOf<String?>(null) }
    // WebViewClient 在 factory 里只建一次，判定集合/提示回调要读最新值
    val latestAllowedHosts by rememberUpdatedState(allowedHosts)
    val latestOnBlocked by rememberUpdatedState(onBlocked)

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                webViewRef = this
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                com.nongyu.appplus.settings.data.BrowserWebViewConfig.applyUserAgent(this, browserSettings)
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        super.onPageFinished(view, url)
                        onUrlChanged(url)
                        view.title?.takeIf { it.isNotBlank() }?.let { onTitleChanged(it) }
                    }
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: android.webkit.WebResourceRequest,
                    ): Boolean {
                        val allowed = WebPageAllowlist.isAllowed(
                            request.url.toString(),
                            latestAllowedHosts,
                        )
                        if (!allowed) latestOnBlocked()
                        return !allowed
                    }
                }
                webChromeClient = WebChromeClient()
                if (WebPageAllowlist.isAllowed(tab.url, latestAllowedHosts)) {
                    loadUrl(tab.url)
                } else {
                    latestOnBlocked()
                }
            }
        },
        update = { webView ->
            if (backRequest != lastHandledBack && backRequest > 0) {
                lastHandledBack = backRequest
                if (webView.canGoBack()) webView.goBack()
            }
            // URL 栏提交的新地址：只执行一次
            if (navigateTo != null && navigateTo != lastNavigated) {
                lastNavigated = navigateTo
                if (WebPageAllowlist.isAllowed(navigateTo, allowedHosts)) {
                    webView.loadUrl(navigateTo)
                } else {
                    onBlocked()
                }
            }
        },
    )
}

/** 圆形图标按钮。 */
@Composable
private fun CircleIconButton(
    icon: Int,
    tint: Color,
    sizeDp: androidx.compose.ui.unit.Dp,
    iconDp: androidx.compose.ui.unit.Dp,
    cardBg: Color,
    cardBorder: Color,
    desc: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(cardBg)
            .border(1.dp, cardBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = desc,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(iconDp),
            contentScale = ContentScale.Fit,
        )
    }
}

/** Chrome 风格窗口标签：按标签数量均分可用宽度，永不溢出；文字用页面 title、Ellipsis 不溢出。 */
@Composable
private fun TabChip(
    modifier: Modifier = Modifier,
    tab: BrowserTab,
    selected: Boolean,
    isNight: Boolean,
    uiScale: Float,
    height: androidx.compose.ui.unit.Dp,
    accent: Color,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val cardBg = if (isNight) Color(0xFF1E2420) else Color.White
    val border = if (selected) accent else Color(0xFFC8D0C9)
    val textColor = if (isNight) Color(0xFFF2F5F3) else Color(0xFF2A332D)
    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape((height / 2)))
            .background(if (selected) accent.copy(alpha = 0.14f) else cardBg)
            .border(1.dp, border, RoundedCornerShape((height / 2)))
            .clickable(onClick = onClick)
            .padding(horizontal = (8f * uiScale).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = tab.title,
            color = if (selected) accent else textColor,
            fontSize = (12f * uiScale).sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size((16f * uiScale).dp)
                .clip(CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_web_close),
                contentDescription = "关闭窗口",
                colorFilter = ColorFilter.tint(Color(0xFF8A938D)),
                modifier = Modifier.size((11f * uiScale).dp),
            )
        }
    }
}
