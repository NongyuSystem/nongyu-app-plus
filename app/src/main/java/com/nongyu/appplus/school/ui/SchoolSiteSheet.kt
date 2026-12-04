package com.nongyu.appplus.school.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.school.data.SchoolSiteRepository
import com.nongyu.appplus.school.logic.SchoolSiteCatalog
import com.nongyu.appplus.school.model.SchoolSite

private sealed interface SiteUiState {
    data object Loading : SiteUiState
    data class Loaded(val sites: List<SchoolSite>, val fromPlaceholder: Boolean) : SiteUiState
}

/**
 * 校内网站列表页（school 能力域第 1 步 UI）。
 *
 * 复用 [ProfileSubpageScaffold] 的形态（与「信息」页一致），
 * 数据走 [SchoolSiteRepository]，后端未通时显示占位清单。
 * 点击站点卡片本步只弹 toast —— 真实跳转（WebView / 后端代取）是第 2 步。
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
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var state by remember { mutableStateOf<SiteUiState>(SiteUiState.Loading) }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(visible, refreshKey) {
        if (visible) {
            state = SiteUiState.Loading
            when (val res = repo.load()) {
                is SchoolSiteRepository.Result.Success -> state = SiteUiState.Loaded(
                    sites = SchoolSiteCatalog.groupAll(res.sites).flatMap { it.sites },
                    fromPlaceholder = res.fromPlaceholder,
                )
                is SchoolSiteRepository.Result.Failure -> state = SiteUiState.Loaded(
                    sites = emptyList(), fromPlaceholder = false,
                )
            }
        }
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "学校网站",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "校内站点入口（第 1 步 · 点击暂未开放）",
                color = subColor,
                fontSize = (13f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = 106.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val cur = state) {
                SiteUiState.Loading -> {
                    Text(
                        text = "正在加载校内站点…",
                        color = subColor,
                        fontSize = (14f * uiScale).sp,
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
                is SiteUiState.Loaded -> {
                    if (cur.fromPlaceholder) {
                        Text(
                            text = "示例数据（后端清单接口尚未提供）",
                            color = accent,
                            fontSize = (12f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (cur.sites.isEmpty()) {
                        Text(
                            text = "暂无校内站点",
                            color = subColor,
                            fontSize = (14f * uiScale).sp,
                            modifier = Modifier.padding(top = 24.dp),
                        )
                    } else {
                        cur.sites.forEach { site ->
                            SchoolSiteCard(
                                site = site,
                                cardBg = cardBg,
                                cardBorder = cardBorder,
                                titleColor = titleColor,
                                subColor = subColor,
                                accent = accent,
                                uiScale = uiScale,
                                onClick = {
                                    showTextToast(
                                        context,
                                        "第 1 步：${site.name} 即将开放",
                                        uiScale = uiScale,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolSiteCard(
    site: SchoolSite,
    cardBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg)
            .border(1.dp, cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 简单的首字图标块，避免依赖具体 drawable 资源。
        Column(
            modifier = Modifier
                .size((40f * uiScale).dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = site.name.take(1),
                color = accent,
                fontSize = (18f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = site.name,
                color = titleColor,
                fontSize = (15f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = site.description.ifBlank { site.url },
                color = subColor,
                fontSize = (12f * uiScale).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
