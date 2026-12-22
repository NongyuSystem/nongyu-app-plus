package com.nongyu.appplus.island.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.responsiveBottomBarClearanceDp
import com.nongyu.appplus.island.logic.AllPageSearchCatalog
import com.nongyu.appplus.island.logic.SearchablePageItem
import com.nongyu.appplus.shell.data.UsageHabitStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 「全部搜索」全屏子页面（SSOT: `Page.AllSearch` / `nongyu://page/all:search`）。
 *
 * 动画与层级：
 * - 放置在 `ShellBottomBar` 与星云球之前，确保底部导航栏始终在顶层且不被遮挡；
 * - 至暗蒙版从顶部向下流动逐渐变暗（带柔和羽化前沿）；
 * - 新搜索栏在原搜索栏位置出现后平滑向左收窄并滑出右侧「取消」按钮；
 * - 下方页面卡片随后依次从下向上滑入淡现。
 */
@Composable
fun AllSearchOverlay(
    visible: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onSelectPage: (String) -> Unit,
) {
    if (!visible) return

    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val results = remember(query) { AllPageSearchCatalog.filter(query) }
    val frequentStats by UsageHabitStore.topFourPages
    val frequentItems = remember(frequentStats) {
        val byId = AllPageSearchCatalog.items.associateBy { it.pageId }
        frequentStats.mapNotNull { byId[it.pageId] }.take(4)
    }
    val density = LocalDensity.current

    // 1. 蒙版从上向下流动进度（0 → 1）
    val scrimFlow = remember { Animatable(0f) }
    // 2. 搜索栏向左收窄 + 「取消」滑入进度（0 → 1）
    val barMorph = remember { Animatable(0f) }
    // 3. 标题与卡片入场基准时钟
    val cardsEnter = remember { Animatable(0f) }

    BackHandler(enabled = true, onBack = onDismiss)

    LaunchedEffect(Unit) {
        launch {
            // 新搜索栏先在原位置出现，再向左收窄并展开「取消」
            delay(30)
            barMorph.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            )
        }
        launch {
            scrimFlow.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            )
        }
        launch {
            // 等待蒙版流动过半后再驱动卡片依次向上流动出现
            delay(160)
            cardsEnter.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            )
        }
        delay(220)
        runCatching { focusRequester.requestFocus() }
    }

    val bottomClearance = responsiveBottomBarClearanceDp(uiScale).dp
    val slideDistancePx = with(density) { 44.dp.toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 从上向下流动的柔和羽化至暗蒙版（不遮挡上层底栏）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = scrimFlow.value
            if (p > 0.001f) {
                val feather = 0.28f
                val lead = p * (1f + feather)
                val darkTop = Color(0xFF0E171D).copy(alpha = 0.72f * (0.35f + 0.65f * p))
                val darkMid = Color(0xFF0E171D).copy(alpha = 0.72f * p)
                val edgeStart = (lead - feather).coerceIn(0f, 1f)
                val edgeEnd = lead.coerceIn(0.001f, 1f)
                val brush = Brush.verticalGradient(
                    0.0f to darkTop,
                    edgeStart to darkMid,
                    edgeEnd to Color.Transparent,
                    1.0f to Color.Transparent,
                )
                drawRect(brush = brush)
            }
        }

        // 点击空白蒙版区域退出搜索
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = bottomClearance),
        ) {
            // 2. 新搜索栏：初始与父页面搜索栏同宽同位，随后向左收缩腾出右侧「取消」
            val morph = barMorph.value
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(Color(0xF8FFFFFF))
                        .border(1.dp, Color(0x289AA3AC), RoundedCornerShape(21.dp))
                        .padding(horizontal = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SearchMagnifierIcon(
                        color = Color(0xFF566B75),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "搜索页面、二课、学务、设置...",
                                color = Color(0xFF839099),
                                fontSize = (13.5f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color(0xFF1A2830),
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            cursorBrush = SolidColor(Color(0xFF1E6B4B)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0x1F1A2830))
                                .clickable { query = "" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "×",
                                color = Color(0xFF42525C),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (morph > 0.01f) {
                    Box(
                        modifier = Modifier
                            .width((52f * morph).dp)
                            .graphicsLayer {
                                alpha = morph
                                translationX = (1f - morph) * 18.dp.toPx()
                            },
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(
                            text = "取消",
                            color = Color(0xF2FFFFFF),
                            fontSize = (14.5f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 匹配统计提示（随卡片动画首拍淡入）
            val headerAlpha = (cardsEnter.value * 2.2f).coerceIn(0f, 1f)
            if (query.isBlank() && frequentItems.isNotEmpty()) {
                Text(
                    text = "常用页面",
                    color = Color(0xC2FFFFFF),
                    fontSize = (12f * uiScale).sp,
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .alpha(headerAlpha),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(headerAlpha),
                ) {
                    frequentItems.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { item ->
                                FrequentPageChip(
                                    item = item,
                                    uiScale = uiScale,
                                    onClick = { onSelectPage(item.pageId) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            Text(
                text = if (query.isBlank()) "全部页面 (${results.size})" else "找到 ${results.size} 个相关页面",
                color = Color(0xC2FFFFFF),
                fontSize = (12f * uiScale).sp,
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .alpha(headerAlpha),
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 56.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "未找到匹配的页面，换个关键词试试",
                        color = Color(0xB8FFFFFF),
                        fontSize = (14f * uiScale).sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                ) {
                    itemsIndexed(results, key = { _, item -> item.pageId }) { index, item ->
                        // 3. 页面卡片依次从下向上流动出现（前 10 张交错进场，滚动后续卡片即时可见）
                        val staggerStart = (index.coerceAtMost(10) * 0.065f)
                        val staggerSpan = 0.36f
                        val rawP = ((cardsEnter.value - staggerStart) / staggerSpan).coerceIn(0f, 1f)
                        val easedP = FastOutSlowInEasing.transform(rawP)
                        SearchPageCard(
                            item = item,
                            uiScale = uiScale,
                            onClick = { onSelectPage(item.pageId) },
                            modifier = Modifier.graphicsLayer {
                                alpha = easedP
                                translationY = (1f - easedP) * slideDistancePx
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FrequentPageChip(
    item: SearchablePageItem,
    uiScale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xF5FBFDFC))
            .border(1.dp, Color(0x221E6B4B), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Color(0xFF1E6B4B)),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = item.title,
            color = Color(0xFF1A2830),
            fontSize = (13.5f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SearchPageCard(
    item: SearchablePageItem,
    uiScale: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF5FBFDFC))
            .border(1.dp, Color(0x161E6B4B), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x1A1E6B4B))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = item.category,
                color = Color(0xFF1E6B4B),
                fontSize = (11f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = Color(0xFF1A2830),
                fontSize = (15f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.subtitle,
                color = Color(0xFF63737D),
                fontSize = (12f * uiScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "›",
            color = Color(0xFF8B9AA2),
            fontSize = (18f * uiScale).sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** 轻量矢量放大镜图标，无额外依赖。 */
@Composable
fun SearchMagnifierIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val r = size.minDimension * 0.34f
        val cx = size.width * 0.43f
        val cy = size.height * 0.43f
        val sw = size.minDimension * 0.12f
        drawCircle(
            color = color,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = sw),
        )
        drawLine(
            color = color,
            start = Offset(cx + r * 0.72f, cy + r * 0.72f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = sw,
            cap = StrokeCap.Round,
        )
    }
}
