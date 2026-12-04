package com.nongyu.appplus.school.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.school.data.SchoolSiteRepository
import com.nongyu.appplus.school.logic.BrowserTabs
import com.nongyu.appplus.school.model.BrowserTab
import com.nongyu.appplus.school.model.SchoolSite

/**
 * 校内网站浏览器（school 能力域）。
 *
 * 布局（维护者 2026-12-04 定）：
 * - 顶部两行：① 活跃窗口标签（可切换/关闭）；② 当前 URL + 回退键 + 跳系统浏览器（XML 矢量图标）。
 * - 左侧：后端返回的站点列表（导航栏），右侧有 `<` 收起/展开按钮。
 * - 中间：内嵌 WebView 渲染网页（与 WebVPN 弹窗同一技术，AndroidView + WebView）。
 *
 * 站点清单走 [SchoolSiteRepository]（信封只认 data），后端未通时回退示例站点。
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

    var sites by remember { mutableStateOf<List<SchoolSite>>(emptyList()) }
    var fromPlaceholder by remember { mutableStateOf(false) }
    var tabs by remember { mutableStateOf<List<BrowserTab>>(emptyList()) }
    var activeId by remember { mutableLongStateOf(-1L) }
    var nextId by remember { mutableLongStateOf(1L) }
    var navVisible by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf("") }
    var backRequest by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible) {
        if (visible) {
            when (val res = repo.load()) {
                is SchoolSiteRepository.Result.Success -> {
                    sites = res.sites
                    fromPlaceholder = res.fromPlaceholder
                }
                is SchoolSiteRepository.Result.Failure -> {
                    sites = emptyList()
                }
            }
        }
    }

    val activeTab = BrowserTabs.active(tabs, activeId)

    // 活跃窗口变化时同步地址栏
    LaunchedEffect(activeTab?.id, activeTab?.url) {
        currentUrl = activeTab?.url ?: ""
    }

    // 返回键：优先关页面，页面内 WebView 由下面的 BackHandler 处理
    BackHandler(enabled = visible) {
        onDismiss()
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "学校网站",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        // ===== 第 1 行：活跃窗口 =====
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height((36f * uiScale).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "窗口",
                color = subColor,
                fontSize = (11f * uiScale).sp,
                modifier = Modifier.padding(end = 6.dp),
            )
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(tabs, key = { it.id }) { tab ->
                    TabChip(
                        tab = tab,
                        selected = tab.id == activeId,
                        isNight = isNight,
                        uiScale = uiScale,
                        accent = accent,
                        onClick = { activeId = tab.id },
                        onClose = {
                            BrowserTabs.close(tabs, activeId, tab.id).let { (newTabs, newActive) ->
                                tabs = newTabs
                                activeId = newActive
                            }
                        },
                    )
                }
            }
        }

        // ===== 第 2 行：URL + 回退 + 跳系统浏览器 =====
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoundIconButton(
                icon = R.drawable.ic_web_back,
                tint = if (activeTab != null) titleColor else cardBorder,
                uiScale = uiScale,
                cardBg = cardBg,
                cardBorder = cardBorder,
                desc = "返回",
                onClick = { backRequest++ },
            )
            Text(
                text = currentUrl.ifBlank { "未打开页面" },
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
            RoundIconButton(
                icon = R.drawable.ic_web_external,
                tint = titleColor,
                uiScale = uiScale,
                cardBg = cardBg,
                cardBorder = cardBorder,
                desc = "在系统浏览器打开",
                onClick = {
                    val url = currentUrl
                    if (url.isNotBlank()) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                },
            )
        }

        if (fromPlaceholder) {
            Text(
                text = "示例数据（后端清单接口尚未提供）",
                color = accent,
                fontSize = (11f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
        }

        // ===== 主体：左侧导航 + 中间 WebView =====
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 12.dp),
        ) {
            // 左侧导航栏
            AnimatedVisibility(
                visible = navVisible,
                enter = slideInHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetX = { -it },
                ),
                exit = slideOutHorizontally(
                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                    targetOffsetX = { -it },
                ),
            ) {
                Column(
                    modifier = Modifier
                        .width((132f * uiScale).dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "校内站点",
                            color = titleColor,
                            fontSize = (12f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        // 导航栏右侧 < 收起按钮
                        Image(
                            painter = painterResource(R.drawable.ic_web_collapse),
                            contentDescription = "收起导航栏",
                            colorFilter = ColorFilter.tint(subColor),
                            modifier = Modifier
                                .size((18f * uiScale).dp)
                                .clickable { navVisible = false },
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(sites, key = { it.url }) { site ->
                            val selected = activeTab?.site?.url == site.url
                            Text(
                                text = site.name,
                                color = if (selected) accent else titleColor,
                                fontSize = (13f * uiScale).sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable {
                                        BrowserTabs.openOrFocus(tabs, site) { nextId++ }
                                            .let { (newTabs, newActive) ->
                                                tabs = newTabs
                                                activeId = newActive
                                            }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }

            // 收起后显示的 > 展开按钮
            if (!navVisible) {
                Box(
                    modifier = Modifier
                        .width((28f * uiScale).dp)
                        .fillMaxHeight()
                        .clickable { navVisible = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_web_back),
                        contentDescription = "展开导航栏",
                        colorFilter = ColorFilter.tint(subColor),
                        modifier = Modifier.size((18f * uiScale).dp),
                    )
                }
            }

            // 中间 WebView 内容区
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp)),
            ) {
                val tab = activeTab
                if (tab == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "从左侧选择一个校内站点开始浏览",
                            color = subColor,
                            fontSize = (14f * uiScale).sp,
                        )
                    }
                } else {
                    // key 用 tab.id：切换窗口时重建 WebView，加载对应站点，状态不串。
                    androidx.compose.runtime.key(tab.id) {
                        SchoolWebView(
                            tab = tab,
                            backRequest = backRequest,
                            modifier = Modifier.fillMaxSize(),
                            onUrlChanged = { url ->
                                currentUrl = url
                                tabs = BrowserTabs.updateUrl(tabs, tab.id, url)
                            },
                        )
                    }
                }
            }
        }
    }
}

/**
 * 内嵌 WebView 渲染一个窗口。
 * *每个标签独立一个 WebView*——key 用 tab.id，切换标签会重建并丢失滚动位置，
 * 但换来实现简单、状态不串；第 2 步若要保留进度可改为缓存 WebView 实例。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SchoolWebView(
    tab: BrowserTab,
    backRequest: Int,
    modifier: Modifier = Modifier,
    onUrlChanged: (String) -> Unit,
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

/** 圆形图标按钮（全部用 XML 矢量图标）。 */
@Composable
private fun RoundIconButton(
    icon: Int,
    tint: Color,
    uiScale: Float,
    cardBg: Color,
    cardBorder: Color,
    desc: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size((34f * uiScale).dp)
            .clip(RoundedCornerShape(10.dp))
            .background(cardBg)
            .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = desc,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size((18f * uiScale).dp),
            contentScale = ContentScale.Fit,
        )
    }
}

/** 活跃窗口标签：文字 + 关闭叉。 */
@Composable
private fun TabChip(
    tab: BrowserTab,
    selected: Boolean,
    isNight: Boolean,
    uiScale: Float,
    accent: Color,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val cardBg = if (isNight) Color(0xFF1E2420) else Color.White
    val border = if (selected) accent else Color(0xFFC8D0C9)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.12f) else cardBg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = tab.title,
            color = if (selected) accent else Color(0xFF4A5550),
            fontSize = (11f * uiScale).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width((64f * uiScale).dp),
        )
        Text(
            text = "×",
            color = Color(0xFF8A938D),
            fontSize = (13f * uiScale).sp,
            modifier = Modifier.clickable(onClick = onClose),
        )
    }
}
