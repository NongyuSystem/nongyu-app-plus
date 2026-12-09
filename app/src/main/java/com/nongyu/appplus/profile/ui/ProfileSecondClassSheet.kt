package com.nongyu.appplus.profile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.secondclass.data.SecondClassActivityRepository
import com.nongyu.appplus.secondclass.logic.SecondClassActivityParser
import com.nongyu.appplus.secondclass.model.SecondClassActivityDetail
import com.nongyu.appplus.secondclass.model.SecondClassActivityItem

/**
 * 二课子窗体：展示参加过的二课活动卡片、搜索与基础筛选，点击卡片进入二课详情子窗体。
 */
@Composable
fun ProfileSecondClassSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember(context) { SecondClassActivityRepository.from(context) }
    val colors = NongyuTheme.colors
    val panelBg = if (isNight) Color(0xFF232A25) else Color(0xFFF4F8F6)
    val panelBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary

    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activities by remember { mutableStateOf<List<SecondClassActivityItem>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var showFilterBar by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf<String?>(null) }
    var selectedItem by remember { mutableStateOf<SecondClassActivityItem?>(null) }

    LaunchedEffect(visible) {
        if (!visible) {
            selectedItem = null
            return@LaunchedEffect
        }
        if (activities.isEmpty()) {
            val cached = repo.cachedMyActivities()
            if (cached.isNotEmpty()) activities = cached
        }
        loading = true
        errorMsg = null
        when (val res = repo.myActivities(page = 1)) {
            is SecondClassActivityRepository.ListResult.Ok -> {
                activities = res.items
            }
            is SecondClassActivityRepository.ListResult.EmptyOrError -> {
                if (activities.isEmpty()) errorMsg = res.message
            }
        }
        loading = false
    }

    val typeOptions = remember(activities) {
        activities.mapNotNull { it.typeName?.takeIf { t -> t.isNotBlank() } }.distinct()
    }
    val filtered = remember(activities, searchQuery, selectedType) {
        SecondClassActivityParser.filterActivities(activities, searchQuery, selectedType)
    }

    Box {
        ProfileSubpageScaffold(
            visible = visible,
            title = "二课",
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = onDismiss,
        ) {
            // ── 搜索与筛选栏 ────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(panelBg)
                        .border(1.dp, panelBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "搜索参加过的二课（名称 / 地点 / 类别）",
                                color = subColor,
                                fontSize = (12f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = titleColor,
                                fontSize = (13f * uiScale).sp,
                            ),
                            cursorBrush = SolidColor(colors.brand.colorBrand),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "清空",
                            color = colors.brand.colorBrand,
                            fontSize = (11f * uiScale).sp,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clickable { searchQuery = "" },
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (showFilterBar || selectedType != null) colors.brand.colorBrand else panelBg,
                        )
                        .border(1.dp, panelBorder, RoundedCornerShape(14.dp))
                        .clickable { showFilterBar = !showFilterBar }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = selectedType ?: "筛选",
                        color = if (showFilterBar || selectedType != null) Color.White else titleColor,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            // ── 筛选展开区（完整筛选留给以后二课模块）──────────────
            AnimatedVisibility(visible = showFilterBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipPill(
                            label = "全部",
                            selected = selectedType == null,
                            panelBg = panelBg,
                            panelBorder = panelBorder,
                            titleColor = titleColor,
                            brandColor = colors.brand.colorBrand,
                            uiScale = uiScale,
                            onClick = { selectedType = null },
                        )
                        typeOptions.forEach { t ->
                            FilterChipPill(
                                label = t,
                                selected = selectedType == t,
                                panelBg = panelBg,
                                panelBorder = panelBorder,
                                titleColor = titleColor,
                                brandColor = colors.brand.colorBrand,
                                uiScale = uiScale,
                                onClick = { selectedType = if (selectedType == t) null else t },
                            )
                        }
                    }
                    Text(
                        text = "提示：更多筛选维度将在后续完整二课功能中提供",
                        color = subColor,
                        fontSize = (10f * uiScale).sp,
                    )
                }
            }

            // ── 列表状态 / 参加过的二课卡片 ───────────────────────
            when {
                loading && activities.isEmpty() -> {
                    Text("正在加载参加过的二课…", color = subColor, fontSize = (13f * uiScale).sp)
                }

                errorMsg != null && activities.isEmpty() -> {
                    Text(errorMsg.orEmpty(), color = subColor, fontSize = (13f * uiScale).sp)
                }

                filtered.isEmpty() -> {
                    Text(
                        text = if (activities.isEmpty()) "暂无参加过的二课活动" else "没有匹配的二课活动",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                    )
                }

                else -> {
                    Text(
                        text = "共 ${filtered.size} 项活动",
                        color = subColor,
                        fontSize = (11f * uiScale).sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        filtered.forEach { item ->
                            SecondClassActivityCard(
                                item = item,
                                panelBg = panelBg,
                                panelBorder = panelBorder,
                                titleColor = titleColor,
                                subColor = subColor,
                                brandColor = colors.brand.colorBrand,
                                isNight = isNight,
                                uiScale = uiScale,
                                onClick = { selectedItem = item },
                            )
                        }
                    }
                }
            }
        }

        // ── 二课详情子窗体 ────────────────────────────────────────
        SecondClassActivityDetailSheet(
            item = selectedItem,
            repo = repo,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { selectedItem = null },
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    panelBg: Color,
    panelBorder: Color,
    titleColor: Color,
    brandColor: Color,
    uiScale: Float,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) brandColor else panelBg)
            .border(1.dp, panelBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else titleColor,
            fontSize = (11f * uiScale).sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun SecondClassActivityCard(
    item: SecondClassActivityItem,
    panelBg: Color,
    panelBorder: Color,
    titleColor: Color,
    subColor: Color,
    brandColor: Color,
    isNight: Boolean,
    uiScale: Float,
    onClick: () -> Unit,
) {
    val badgeBg = if (isNight) brandColor.copy(alpha = 0.22f) else brandColor.copy(alpha = 0.12f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(panelBg)
            .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = item.title,
                color = titleColor,
                fontSize = (14f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            item.period?.takeIf { it.isNotBlank() }?.let { p ->
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = if (p.toDoubleOrNull() != null) "${p}学时" else p,
                        color = brandColor,
                        fontSize = (10f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item.typeName?.takeIf { it.isNotBlank() }?.let { type ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, panelBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(type, color = subColor, fontSize = (10f * uiScale).sp)
                }
            }
            item.statusName?.takeIf { it.isNotBlank() }?.let { status ->
                Text(status, color = subColor, fontSize = (11f * uiScale).sp)
            }
        }

        val timeRange = listOfNotNull(item.startTime, item.endTime).joinToString(" ~ ")
        if (timeRange.isNotBlank()) {
            Text(
                text = "时间：$timeRange",
                color = subColor,
                fontSize = (11f * uiScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        item.addr?.takeIf { it.isNotBlank() }?.let { addr ->
            Text(
                text = "地点：$addr",
                color = subColor,
                fontSize = (11f * uiScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SecondClassActivityDetailSheet(
    item: SecondClassActivityItem?,
    repo: SecondClassActivityRepository,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val panelBg = if (isNight) Color(0xFF232A25) else Color(0xFFF4F8F6)
    val panelBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary

    var loading by remember(item?.id) { mutableStateOf(false) }
    var detail by remember(item?.id) { mutableStateOf<SecondClassActivityDetail?>(null) }
    var errorMsg by remember(item?.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(item?.id) {
        val id = item?.id ?: return@LaunchedEffect
        loading = true
        errorMsg = null
        when (val res = repo.activityDetail(id)) {
            is SecondClassActivityRepository.DetailResult.Ok -> detail = res.detail
            is SecondClassActivityRepository.DetailResult.Error -> errorMsg = res.message
        }
        loading = false
    }

    ProfileSubpageScaffold(
        visible = item != null,
        title = "二课详情",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        if (item == null) return@ProfileSubpageScaffold

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部摘要卡片（先用列表项兜底显示，详情接口回来后补全）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(panelBg)
                    .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = detail?.title ?: item.title,
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                val tags = buildList {
                    (detail?.typeName ?: item.typeName)?.let { add(it) }
                    detail?.levelName?.let { add(it) }
                    (detail?.statusName ?: item.statusName)?.let { add(it) }
                    item.period?.takeIf { it.isNotBlank() }?.let { p ->
                        add(if (p.toDoubleOrNull() != null) "${p}学时" else p)
                    }
                }
                if (tags.isNotEmpty()) {
                    Text(
                        text = tags.joinToString(" · "),
                        color = colors.brand.colorBrand,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                detail?.groupName?.let {
                    DetailInfoLine("主办组织", it, titleColor, subColor, uiScale)
                }
                val timeRange = listOfNotNull(
                    detail?.startTime ?: item.startTime,
                    detail?.endTime ?: item.endTime,
                ).joinToString(" ~ ")
                if (timeRange.isNotBlank()) {
                    DetailInfoLine("活动时间", timeRange, titleColor, subColor, uiScale)
                }
                (detail?.addr ?: item.addr)?.let {
                    DetailInfoLine("活动地点", it, titleColor, subColor, uiScale)
                }
                if (detail?.activityMemberCounts != null || detail?.allowUserCount != null) {
                    val count = detail?.activityMemberCounts?.toString() ?: "--"
                    val limit = detail?.allowUserCount?.toString() ?: "不限"
                    DetailInfoLine("参与人数", "$count / $limit", titleColor, subColor, uiScale)
                }
                (detail?.signInTime ?: item.signUpTime)?.let {
                    DetailInfoLine("签到/报名", it, titleColor, subColor, uiScale)
                }
                (detail?.signBackTime ?: item.signOutTime)?.let {
                    DetailInfoLine("签退时间", it, titleColor, subColor, uiScale)
                }
                detail?.evaluationScore?.let {
                    DetailInfoLine("活动评分", it.toString(), titleColor, subColor, uiScale)
                }
            }

            if (loading) {
                Text("正在加载活动详情…", color = subColor, fontSize = (12f * uiScale).sp)
            } else if (errorMsg != null) {
                Text(errorMsg.orEmpty(), color = subColor, fontSize = (12f * uiScale).sp)
            }

            detail?.description?.takeIf { it.isNotBlank() }?.let { desc ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(panelBg)
                        .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "活动简介",
                        color = titleColor,
                        fontSize = (14f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = desc,
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                        lineHeight = (18f * uiScale).sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailInfoLine(
    label: String,
    value: String,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            color = subColor,
            fontSize = (12f * uiScale).sp,
        )
        Text(
            text = value,
            color = titleColor,
            fontSize = (12f * uiScale).sp,
            modifier = Modifier.weight(1f),
        )
    }
}
