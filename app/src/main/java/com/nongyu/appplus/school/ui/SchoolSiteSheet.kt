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
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
) {
    val context = LocalContext.current
    val repo = remember(context) { SchoolSiteRepository(NetHolder.schoolSites(context)) }
    val colors = NongyuTheme.colors
    val bgColor = if (isNight) Color(0xFF141815) else Color.White
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val boxShape = RoundedCornerShape((16f * uiScale).dp)
    val tabHeight = (38f * uiScale).dp

    var sites by remember { mutableStateOf<List<SchoolSite>>(emptyList()) }
    var fromPlaceholder by remember { mutableStateOf(false) }
    var tabs by remember { mutableStateOf<List<BrowserTab>>(emptyList()) }
    var activeId by remember { mutableLongStateOf(-1L) }
    var nextId by remember { mutableLongStateOf(1L) }
    var initialized by remember { mutableStateOf(false) }
    var navVisible by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("") }
    var backRequest by remember { mutableIntStateOf(0) }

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
                    fromPlaceholder = res.fromPlaceholder
                }
                is SchoolSiteRepository.Result.Failure -> sites = emptyList()
            }
        }
    }

    val activeTab = BrowserTabs.active(tabs, activeId)
    LaunchedEffect(activeTab?.url) { currentUrl = activeTab?.url ?: "" }

    BackHandler(enabled = visible) { onDismiss() }

    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxSize(),
        enter = slideInHorizontally(
            animationSpec = tween(240, easing = FastOutSlowInEasing),
            initialOffsetX = { it },
        ),
        exit = slideOutHorizontally(
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            targetOffsetX = { it },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val bleed = 200.dp.toPx()
                    drawRect(
                        color = bgColor,
                        topLeft = Offset(0f, -bleed),
                        size = Size(size.width, size.height + bleed * 2f),
                    )
                }
                .padding(bottom = (76f * uiScale).dp),
        ) {
            // ===== 第 1 行：圆形 X + 窗口标签 + 圆形 + =====
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((48f * uiScale).dp)
                    .padding(start = 10.dp, end = 10.dp, top = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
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
                    onClick = onDismiss,
                )
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(tabs, key = { it.id }) { tab ->
                        TabChip(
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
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
                    onClick = { showTextToast(context, "浏览器设置（待开放）", uiScale = uiScale) },
                )
            }

            if (fromPlaceholder) {
                Text(
                    text = "示例数据（后端清单接口尚未提供）",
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
                // 左侧导航栏：新建标签页与站点页都常驻，可收起/展开
                if (navVisible) {
                    Box(
                        modifier = Modifier
                            .width((122f * uiScale).dp)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(cardBg),
                        ) {
                            Text(
                                text = "校内站点",
                                color = titleColor,
                                fontSize = (12f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(10.dp),
                            )
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp),
                            ) {
                                items(sites, key = { it.url }) { site ->
                                    val selected = activeTab?.site?.url == site.url
                                    Text(
                                        text = site.name,
                                        color = if (selected) accent else titleColor,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape((10f * uiScale).dp))
                                            .background(if (selected) accent.copy(alpha = 0.14f) else bgColor)
                                            .border(1.dp, if (selected) accent.copy(alpha = 0.5f) else cardBorder, RoundedCornerShape((10f * uiScale).dp))
                                            .clickable {
                                                BrowserTabs.openOrFocus(tabs, activeId, site) { nextId++ }
                                                    .let { (newTabs, newActive) ->
                                                        tabs = newTabs
                                                        activeId = newActive
                                                    }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 11.dp),
                                    )
                                }
                            }
                        }
                        // 收起把手：凸形折角图标，贴在导航右缘中部、向外突出
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(x = (13f * uiScale).dp)
                                .size((30f * uiScale).dp)
                                .clickable { navVisible = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_nav_collapse_tab),
                                contentDescription = "收起导航栏",
                                colorFilter = ColorFilter.tint(if (isNight) Color(0xFFA7B5AC) else Color(0xFF5C6B60)),
                                modifier = Modifier.size((26f * uiScale).dp),
                            )
                        }
                    }
                } else {
                    // 收起状态：盒子左缘保留凸形展开把手
                    Box(
                        modifier = Modifier
                            .width((26f * uiScale).dp)
                            .fillMaxHeight()
                            .background(cardBg)
                            .clickable { navVisible = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.ic_nav_collapse_tab),
                            contentDescription = "展开导航栏",
                            colorFilter = ColorFilter.tint(if (isNight) Color(0xFFA7B5AC) else Color(0xFF5C6B60)),
                            modifier = Modifier.size((24f * uiScale).dp),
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
    modifier: Modifier = Modifier,
    onUrlChanged: (String) -> Unit,
    onTitleChanged: (String) -> Unit,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastHandledBack by remember { mutableIntStateOf(-1) }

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
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        super.onPageFinished(view, url)
                        onUrlChanged(url)
                        view.title?.takeIf { it.isNotBlank() }?.let { onTitleChanged(it) }
                    }
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: android.webkit.WebResourceRequest,
                    ): Boolean = false
                }
                webChromeClient = WebChromeClient()
                loadUrl(tab.url)
            }
        },
        update = { webView ->
            if (backRequest != lastHandledBack && backRequest > 0) {
                lastHandledBack = backRequest
                if (webView.canGoBack()) webView.goBack()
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

/** Chrome 风格窗口标签：圆角矩形、宽度按内容自适应且有上限，文字用页面 title、Ellipsis 不溢出。 */
@Composable
private fun TabChip(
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
        modifier = Modifier
            .height(height)
            .widthIn(min = (80f * uiScale).dp, max = (180f * uiScale).dp)
            .clip(RoundedCornerShape((height / 2)))
            .background(if (selected) accent.copy(alpha = 0.14f) else cardBg)
            .border(1.dp, border, RoundedCornerShape((height / 2)))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = tab.title,
            color = if (selected) accent else textColor,
            fontSize = (12f * uiScale).sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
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
