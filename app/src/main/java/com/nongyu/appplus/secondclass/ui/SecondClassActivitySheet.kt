package com.nongyu.appplus.secondclass.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.CardExpandCoordinator
import com.nongyu.appplus.design.CardExpandOrigin
import com.nongyu.appplus.design.CardExpandTransitionContainer
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.rememberCardExpandBounds
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import com.nongyu.appplus.secondclass.data.SecondClassActivityRepository
import com.nongyu.appplus.secondclass.data.SecondClassListFilterStore
import com.nongyu.appplus.secondclass.logic.SecondClassActivityParser
import com.nongyu.appplus.secondclass.logic.SecondClassScheduleLogic
import com.nongyu.appplus.secondclass.model.SecondClassActivityContact
import com.nongyu.appplus.secondclass.model.SecondClassActivityDetail
import com.nongyu.appplus.secondclass.model.SecondClassActivityEval
import com.nongyu.appplus.secondclass.model.SecondClassActivityItem
import com.nongyu.appplus.secondclass.model.SecondClassActivityMember
import com.nongyu.appplus.secondclass.model.SecondClassActivityTrivia
import com.nongyu.appplus.secondclass.ui.SecondClassActivityQqBar
import com.nongyu.appplus.shell.model.ContextualBarSpec
import com.nongyu.appplus.shell.state.ProvideContextualBar

/**
 * 二课活动列表页（根页面 `second_class`）：展示参加过的二课活动卡片、搜索与基础筛选，
 * 点击卡片进入二课活动详情页。
 *
 * 列表与详情都挂在 `second_class` 根页面下，由主壳 [MainShell] 直接渲染；
 * 从探索直达详情时不再经过「个人 → 我的二课」这一跳。
 *
 * @param onOpenDetail 点卡片进详情；由调用方走 `PageNavigator.navigateTo` 入返回栈。
 */
@Composable
fun SecondClassActivityListSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    onOpenDetail: (String) -> Unit = {},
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
    val settings = remember(visible) {
        com.nongyu.appplus.settings.data.SettingsStore(context).read()
    }
    val filterStore = remember(context) { SecondClassListFilterStore(context) }
    val restoredFilter = remember(visible, settings.activityRememberFilter) {
        if (settings.activityRememberFilter) {
            filterStore.load()
        } else {
            SecondClassListFilterStore.SavedFilter()
        }
    }
    var searchQuery by remember(visible, settings.activityRememberFilter) {
        mutableStateOf(restoredFilter.query)
    }
    var showFilterBar by remember(visible, settings.activityRememberFilter) {
        mutableStateOf(restoredFilter.selectedType != null)
    }
    var selectedType by remember(visible, settings.activityRememberFilter) {
        mutableStateOf(restoredFilter.selectedType)
    }

    LaunchedEffect(visible, searchQuery, selectedType, settings.activityRememberFilter) {
        if (!visible) return@LaunchedEffect
        if (settings.activityRememberFilter) {
            filterStore.save(searchQuery, selectedType)
        } else {
            filterStore.clear()
        }
    }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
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
    val filtered = remember(activities, searchQuery, selectedType, settings.activityDefaultSort) {
        SecondClassActivityParser.sortActivities(
            SecondClassActivityParser.filterActivities(activities, searchQuery, selectedType),
            settings.activityDefaultSort,
        )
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

                val filterSelected = showFilterBar || selectedType != null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (filterSelected) colors.brand.colorBrandMuted else panelBg,
                        )
                        .border(
                            1.dp,
                            if (filterSelected) colors.brand.colorBrand.copy(alpha = 0.48f) else panelBorder,
                            RoundedCornerShape(14.dp),
                        )
                        .clickable { showFilterBar = !showFilterBar }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(
                        text = selectedType ?: "筛选",
                        color = if (filterSelected) colors.brand.colorBrand else titleColor,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = if (filterSelected) FontWeight.Bold else FontWeight.Medium,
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
                                onClick = { onOpenDetail(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── 二课活动详情页（完整版）──────────────────────────────────────
//
// 对照 prototype/secondclass-act-detail.html：
//   横幅 → 活动信息 → 参与方式 → 参与情况 → 我的参与记录 → 简介
//   → 成员/评价/花絮分段 → 底部常驻「复制活动群号并跳转 QQ 报名」（无群号整条隐藏）

/**
 * 二课活动详情页（完整版），作为独立根页面 `second_class:detail:<actId>` 渲染。
 *
 * 详情页自己按 [actId] 拉全量数据与联系方式（无群号是正常态），
 * 列表条目只作为可选的首屏占位数据（[item] 可为 null）。
 */
@Composable
fun SecondClassActivityDetailSheet(
    actId: String,
    item: SecondClassActivityItem? = null,
    isNight: Boolean = false,
    uiScale: Float = 1f,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val repo = remember(context) { SecondClassActivityRepository.from(context) }
    val activitySettings = remember(context) {
        com.nongyu.appplus.settings.data.SettingsStore(context).read()
    }
    val colors = NongyuTheme.colors
    val panelBg = if (isNight) Color(0xFF232A25) else Color(0xFFF4F8F6)
    val panelBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val brandColor = colors.brand.colorBrand
    // 由 actId 合成一个最小条目顶替（列表里没有这条也没关系：详情自己按 id 拉全量）
    val placeholder = item ?: SecondClassActivityItem(id = actId, title = "")

    var loading by remember(actId) { mutableStateOf(false) }
    var detail by remember(actId) { mutableStateOf<SecondClassActivityDetail?>(null) }
    var errorMsg by remember(actId) { mutableStateOf<String?>(null) }
    var contact by remember(actId) { mutableStateOf(SecondClassActivityContact()) }
    var tab by remember(actId) { mutableStateOf(ActivityDetailTab.Member) }
    var members by remember(actId) { mutableStateOf<List<SecondClassActivityMember>>(emptyList()) }
    var evals by remember(actId) { mutableStateOf<List<SecondClassActivityEval>>(emptyList()) }
    var trivias by remember(actId) { mutableStateOf<List<SecondClassActivityTrivia>>(emptyList()) }
    var listLoading by remember(actId) { mutableStateOf(false) }
    // 添加到日程：报名时间临近弹窗 + 添加日程弹窗
    var showNearbyDialog by remember(actId) { mutableStateOf(false) }
    var showScheduleDialog by remember(actId) { mutableStateOf(false) }
    var scheduleAdded by remember(actId) { mutableStateOf(false) }
    var nearbySignupStart by remember(actId) { mutableStateOf<String?>(null) }

    val triggerAddSchedule: () -> Unit = {
        val signupStart = detail?.signupStartTime ?: placeholder.signUpTime
        if (signupStart.isNullOrBlank()) {
            showTextToast(context, "该活动暂无报名时间，无法添加日程", uiScale)
        } else if (SecondClassScheduleLogic.isSignupNearby(
                signupStartTime = signupStart,
                now = java.time.LocalDateTime.now(),
                windowMinutes = activitySettings.activityNearbyWindowMinutes,
            )
        ) {
            nearbySignupStart = signupStart
            showNearbyDialog = true
        } else {
            showScheduleDialog = true
        }
    }

    val barSignupStart = detail?.signupStartTime ?: placeholder.signUpTime
    val barSignupEnd = detail?.signupEndTime ?: placeholder.signOutTime
    val barSignupDisplay = listOfNotNull(
        barSignupStart?.takeIf { it.isNotBlank() },
        barSignupEnd?.takeIf { it.isNotBlank() },
    ).joinToString(" ~ ").ifBlank {
        if (loading) "正在读取报名时间…" else "暂无报名时间"
    }
    ProvideContextualBar(
        ContextualBarSpec(
            id = "second_class:detail:$actId",
            label = "报名时间",
            value = barSignupDisplay,
            actionLabel = if (scheduleAdded) "已加到日程 ✓" else "添加到日程",
            actionEnabled = !barSignupStart.isNullOrBlank(),
            actionDone = scheduleAdded,
            onAction = triggerAddSchedule,
        ),
    )

    // 详情 + 联系方式一起拉：联系方式失败不影响详情（无群号是正常态）
    LaunchedEffect(actId) {
        loading = true
        errorMsg = null
        detail = null
        contact = SecondClassActivityContact()
        when (val res = repo.activityDetail(actId)) {
            is SecondClassActivityRepository.DetailResult.Ok -> {
                detail = res.detail
                // 已收藏的活动也纳入报名提醒；取消收藏后移除收藏来源的关注
                val watchStore = com.nongyu.appplus.secondclass.data.SecondClassActivityReminderStore(context)
                when (res.detail.collectFlag) {
                    "1" -> {
                        watchStore.upsert(
                            com.nongyu.appplus.secondclass.data.WatchedSecondClassActivity(
                                actId = actId,
                                title = res.detail.title,
                                signupStartTime = res.detail.signupStartTime,
                                signupEndTime = res.detail.signupEndTime,
                                fromCollect = true,
                            ),
                        )
                        com.nongyu.appplus.secondclass.data.SecondClassActivityReminderScheduler.reschedule(
                            context,
                            com.nongyu.appplus.settings.data.SettingsStore(context).read(),
                        )
                    }
                    null -> Unit
                    else -> {
                        watchStore.removeSource(
                            actId,
                            com.nongyu.appplus.secondclass.data.SecondClassActivityReminderStore.WatchSource.COLLECT,
                        )
                        com.nongyu.appplus.secondclass.data.SecondClassActivityReminderScheduler.reschedule(
                            context,
                            com.nongyu.appplus.settings.data.SettingsStore(context).read(),
                        )
                    }
                }
            }
            is SecondClassActivityRepository.DetailResult.Error -> errorMsg = res.message
        }
        contact = repo.activityContact(actId)
        loading = false
    }

    // 切到某个分段时按需拉该列表
    LaunchedEffect(actId, tab) {
        listLoading = true
        when (tab) {
            ActivityDetailTab.Member -> {
                if (members.isEmpty()) members = repo.activityMembers(actId)
            }
            ActivityDetailTab.Eval -> {
                if (evals.isEmpty()) evals = repo.activityEvals(actId)
            }
            ActivityDetailTab.Trivia -> {
                if (trivias.isEmpty()) trivias = repo.activityTrivias(actId)
            }
        }
        listLoading = false
    }

    val heroTargetGradient = if (isNight) {
        listOf(Color(0xFF173126), Color(0xFF1D3B2D), Color(0xFF24452E))
    } else {
        listOf(
            colors.brand.colorBrandMuted,
            Color(0xFFEAF6EF),
            colors.brand.colorBrandFresh.copy(alpha = 0.24f),
        )
    }
    val sheetSurfaceBg = if (isNight) Color(0xFF141916) else colors.surface.colorBackground

    CardExpandTransitionContainer(
        transitionKey = actId,
        startTopColor = brandColor,
        endHeroGradientColors = heroTargetGradient,
        surfaceColor = sheetSurfaceBg,
    ) {
        ProfileSubpageScaffold(
            visible = true,
            title = "二课详情",
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = onDismiss,
        ) {
        val item = placeholder

        Column(modifier = Modifier.fillMaxWidth()) {
            // ── 可滚动内容区 ──────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 横幅
                SecondClassDetailHero(
                    detail = detail, item = item, uiScale = uiScale,
                    isNight = isNight, brandColor = brandColor,
                    onAddSchedule = triggerAddSchedule,
                )

                if (loading) {
                    Text("正在加载活动详情…", color = subColor, fontSize = (12f * uiScale).sp)
                } else if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = subColor, fontSize = (12f * uiScale).sp)
                }

                // 活动信息
                SecondClassDetailCard("活动信息", titleColor, panelBg, panelBorder, uiScale) {
                    DetailInfoLine("活动 ID", detail?.id ?: item.id, titleColor, subColor, uiScale)
                    detail?.groupName?.let {
                        DetailInfoLine("主办组织", it, titleColor, subColor, uiScale)
                    }
                    detail?.schoolName?.let {
                        DetailInfoLine("所属学校", it, titleColor, subColor, uiScale)
                    }
                    detail?.typeName?.let {
                        DetailInfoLine("活动类型", it, titleColor, subColor, uiScale)
                    }
                    detail?.levelName?.let {
                        DetailInfoLine("活动级别", it, titleColor, subColor, uiScale)
                    }
                    (detail?.addr ?: item.addr)?.let {
                        DetailInfoLine("活动地点", it, titleColor, subColor, uiScale)
                    }
                    val scope = listOf(
                        detail?.allowClassNames?.joinToString("、"),
                        detail?.allowCollegeNames?.joinToString("、"),
                    ).filterNot { it.isNullOrBlank() }.joinToString(" · ")
                    if (scope.isNotBlank()) {
                        DetailInfoLine("参与范围", scope, titleColor, subColor, uiScale)
                    }
                    val timeRange = listOfNotNull(
                        detail?.startTime ?: item.startTime,
                        detail?.endTime ?: item.endTime,
                    ).joinToString(" ~ ")
                    if (timeRange.isNotBlank()) {
                        DetailInfoLine("活动时间", timeRange, titleColor, subColor, uiScale)
                    }
                    val signupRange = listOfNotNull(detail?.signupStartTime, detail?.signupEndTime)
                        .joinToString(" ~ ")
                    if (signupRange.isNotBlank()) {
                        DetailInfoLine("报名时间", signupRange, titleColor, subColor, uiScale)
                    }
                    (detail?.realPeriod ?: item.period)?.let {
                        DetailInfoLine("学时", "$it 学时", titleColor, subColor, uiScale)
                    }
                    detail?.signUpType?.let {
                        SecondClassActivityParser.signUpTypeLabel(it)?.let { label ->
                            DetailInfoLine("报名方式", label, titleColor, subColor, uiScale)
                        }
                    }
                    detail?.signWay?.let {
                        SecondClassActivityParser.signWayLabel(it)?.let { label ->
                            DetailInfoLine("签到方式", label, titleColor, subColor, uiScale)
                        }
                    }
                }

                // 参与方式（来自 feed payload）
                if (!contact.isEmpty) {
                    SecondClassDetailCard("参与方式", titleColor, panelBg, panelBorder, uiScale) {
                        contact.groupNos.takeIf { it.isNotEmpty() }?.let {
                            DetailInfoLine("活动群号", it.joinToString("、"), titleColor, subColor, uiScale)
                        }
                        contact.qqs.takeIf { it.isNotEmpty() }?.let {
                            DetailInfoLine("个人 QQ", it.joinToString("、"), titleColor, subColor, uiScale)
                        }
                        contact.phones.takeIf { it.isNotEmpty() }?.let {
                            DetailInfoLine("手机号", it.joinToString("、"), titleColor, subColor, uiScale)
                        }
                        contact.contactNames.takeIf { it.isNotEmpty() }?.let {
                            DetailInfoLine("联系人", it.joinToString("、"), titleColor, subColor, uiScale)
                        }
                        contact.scoreText?.let {
                            DetailInfoLine("赋分说明", it, titleColor, subColor, uiScale)
                        }
                    }
                }

                // 参与情况
                if (detail?.activityMemberCounts != null || detail?.allowUserCount != null) {
                    SecondClassDetailCard("参与情况", titleColor, panelBg, panelBorder, uiScale) {
                        val count = detail?.activityMemberCounts?.toString() ?: "--"
                        val limit = detail?.allowUserCount?.toString() ?: "不限"
                        val ratio = detail?.activityMemberCounts?.let { c ->
                            detail?.allowUserCount?.takeIf { it > 0 }?.let { l ->
                                (c.toFloat() / l * 100).toInt().coerceIn(0, 100)
                            }
                        }
                        Text(
                            text = "已报名 $count / 上限 $limit" + (ratio?.let { " · $it%" } ?: ""),
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                        )
                        if (ratio != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(panelBorder),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio / 100f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(brandColor),
                                )
                            }
                        }
                    }
                }

                // 我的参与记录
                detail?.let { d ->
                    val hasUserState = d.signInTime != null || d.signBackTime != null ||
                        d.evaluationScore != null || d.canJoin != null || d.collectFlag != null
                    if (hasUserState) {
                        SecondClassDetailCard("我的参与记录", titleColor, panelBg, panelBorder, uiScale) {
                            d.currentUserIdentity?.let { raw ->
                                SecondClassActivityParser.userIdentityLabel(raw)?.let { label ->
                                    DetailInfoLine("我的身份", label, titleColor, subColor, uiScale)
                                }
                            }
                            d.collectFlag?.let { DetailInfoLine("收藏", if (it == "1") "已收藏" else "未收藏", titleColor, subColor, uiScale) }
                            d.signInTime?.let { DetailInfoLine("签到时间", it, titleColor, subColor, uiScale) }
                            d.signBackTime?.let { DetailInfoLine("签退时间", it, titleColor, subColor, uiScale) }
                            d.evaluationScore?.let { DetailInfoLine("活动评分", "$it 分", titleColor, subColor, uiScale) }
                        }
                    }
                }

                // 简介
                detail?.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    SecondClassDetailCard(
                        title = "活动简介",
                        titleColor = titleColor,
                        panelBg = panelBg,
                        panelBorder = panelBorder,
                        uiScale = uiScale,
                        action = {
                            CopyTextChip(
                                text = "复制",
                                onClick = { copyToClipboard(context, "活动简介", desc) },
                                subColor = subColor,
                                panelBorder = panelBorder,
                                uiScale = uiScale,
                            )
                        },
                    ) {
                        Text(desc, color = subColor, fontSize = (12f * uiScale).sp, lineHeight = (18f * uiScale).sp)
                    }
                }

                // 成员 / 评价 / 花絮
                ActivityDetailTabRow(tab, titleColor, subColor, panelBg, panelBorder, uiScale) { tab = it }
                when (tab) {
                    ActivityDetailTab.Member -> ActivityMemberList(members, listLoading, titleColor, subColor, uiScale)
                    ActivityDetailTab.Eval -> ActivityEvalList(evals, listLoading, titleColor, subColor, uiScale)
                    ActivityDetailTab.Trivia -> ActivityTriviaList(trivias, listLoading, titleColor, subColor, uiScale)
                }
            }

            // ── 底部常驻：复制群号并跳转 QQ 报名（无群号整条不出现）──
            if (contact.primaryGroupNo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .height(1.dp)
                        .background(panelBorder),
                )
                Box(modifier = Modifier.padding(top = 8.dp)) {
                    SecondClassActivityQqBar(
                        contact = contact,
                        isNight = isNight,
                        uiScale = uiScale,
                        panelBg = Color.Transparent,
                        panelBorder = panelBorder,
                        titleColor = titleColor,
                        subColor = subColor,
                        brandColor = brandColor,
                    )
                }
            }
        }
        }
    }

    // 报名时间临近提示（点头部按钮时判断：距报名开始 0~20 分钟）
    if (showNearbyDialog && nearbySignupStart != null) {
        SecondClassSignupNearbyDialog(
            signupStartTime = nearbySignupStart.orEmpty(),
            groupNo = contact.primaryGroupNo,
            uiScale = uiScale,
            onContinue = {
                showNearbyDialog = false
                showScheduleDialog = true
            },
            onDismiss = {
                showNearbyDialog = false
                nearbySignupStart = null
            },
        )
    }

    // 添加到课表日程弹窗
    if (showScheduleDialog) {
        SecondClassAddScheduleDialog(
            actId = actId,
            title = detail?.title ?: placeholder.title,
            address = detail?.addr ?: placeholder.addr,
            signupStartTime = detail?.signupStartTime ?: placeholder.signUpTime,
            signupEndTime = detail?.signupEndTime ?: placeholder.signOutTime,
            uiScale = uiScale,
            onDismiss = { showScheduleDialog = false },
            onSaved = {
                showScheduleDialog = false
                showNearbyDialog = false
                scheduleAdded = true
            },
            activityEndTime = detail?.endTime,
        )
    }
}

/** 详情页分段 tab。 */
private enum class ActivityDetailTab { Member, Eval, Trivia }

@Composable
private fun ActivityDetailTabRow(
    selected: ActivityDetailTab,
    titleColor: Color,
    subColor: Color,
    panelBg: Color,
    panelBorder: Color,
    uiScale: Float,
    onSelect: (ActivityDetailTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(panelBg)
            .border(1.dp, panelBorder, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            ActivityDetailTab.Member to "成员",
            ActivityDetailTab.Eval to "评价",
            ActivityDetailTab.Trivia to "花絮",
        ).forEach { (t, label) ->
            val active = t == selected
            val brandColor = NongyuTheme.colors.brand.colorBrand
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .then(
                        if (active) {
                            Modifier
                                .background(NongyuTheme.colors.brand.colorBrandMuted)
                                .border(1.dp, brandColor.copy(alpha = 0.38f), RoundedCornerShape(999.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(t) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (active) brandColor else subColor,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun ActivityMemberList(
    members: List<SecondClassActivityMember>,
    loading: Boolean,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    if (loading) {
        Text("正在加载成员…", color = subColor, fontSize = (12f * uiScale).sp)
        return
    }
    if (members.isEmpty()) {
        Text("暂无成员", color = subColor, fontSize = (12f * uiScale).sp)
        return
    }
    members.forEach { m ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(NongyuTheme.colors.brand.colorBrandMuted),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = (m.realName ?: "?").take(1),
                    color = NongyuTheme.colors.brand.colorBrand,
                    fontSize = (12f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(m.realName ?: "未知", color = titleColor, fontSize = (12.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                val sub = listOfNotNull(m.schoolName, m.userType).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(sub, color = subColor, fontSize = (10.5f * uiScale).sp)
                }
            }
        }
    }
}

@Composable
private fun ActivityEvalList(
    evals: List<SecondClassActivityEval>,
    loading: Boolean,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    if (loading) {
        Text("正在加载评价…", color = subColor, fontSize = (12f * uiScale).sp)
        return
    }
    if (evals.isEmpty()) {
        Text("暂无评价", color = subColor, fontSize = (12f * uiScale).sp)
        return
    }
    evals.forEach { e ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x0F0A7C59))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                e.score?.let {
                    val full = it.toInt().coerceIn(0, 5)
                    Text("★".repeat(full) + "☆".repeat(5 - full), color = Color(0xFFC76A0B), fontSize = (11f * uiScale).sp)
                }
                Text(e.realName ?: "匿名", color = titleColor, fontSize = (12f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                e.createDate?.let {
                    Text(it.take(10), color = subColor, fontSize = (10f * uiScale).sp)
                }
            }
            e.content?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = subColor, fontSize = (12f * uiScale).sp)
            }
        }
    }
}

@Composable
private fun ActivityTriviaList(
    trivias: List<SecondClassActivityTrivia>,
    loading: Boolean,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    if (loading) {
        Text("正在加载花絮…", color = subColor, fontSize = (12f * uiScale).sp)
        return
    }
    if (trivias.isEmpty()) {
        Text("暂无花絮", color = subColor, fontSize = (12f * uiScale).sp)
        return
    }
    trivias.forEach { t ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x0F0A7C59))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t.realName ?: "匿名", color = titleColor, fontSize = (12f * uiScale).sp, fontWeight = FontWeight.SemiBold)
                t.createDate?.let { Text(it.take(10), color = subColor, fontSize = (10f * uiScale).sp) }
            }
            t.content?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = subColor, fontSize = (12f * uiScale).sp)
            }
        }
    }
}

/** 详情页的通用卡片容器。 */
@Composable
private fun SecondClassDetailCard(
    title: String,
    titleColor: Color,
    panelBg: Color,
    panelBorder: Color,
    uiScale: Float,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(panelBg)
            .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(13.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    NongyuTheme.colors.brand.colorBrand,
                                    NongyuTheme.colors.brand.colorBrandFresh,
                                ),
                            ),
                        ),
                )
                Text(title, color = titleColor, fontSize = (14f * uiScale).sp, fontWeight = FontWeight.Bold)
            }
            action?.invoke()
        }
        content()
    }
}

/** 卡片标题栏右侧的小动作按钮（如「复制」）。 */
@Composable
private fun CopyTextChip(
    text: String,
    onClick: () -> Unit,
    subColor: Color,
    panelBorder: Color,
    uiScale: Float,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, panelBorder, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, color = subColor, fontSize = (11f * uiScale).sp)
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "已复制活动简介", Toast.LENGTH_SHORT).show()
}

/** 详情页顶部横幅（右侧放大白色按钮：添加到课表日程）。 */
@Composable
private fun SecondClassDetailHero(
    detail: SecondClassActivityDetail?,
    item: SecondClassActivityItem,
    uiScale: Float,
    isNight: Boolean,
    brandColor: Color,
    onAddSchedule: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val heroBg = if (isNight) {
        Brush.linearGradient(
            listOf(
                Color(0xFF173126),
                Color(0xFF1D3B2D),
                Color(0xFF24452E),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                colors.brand.colorBrandMuted,
                Color(0xFFEAF6EF),
                colors.brand.colorBrandFresh.copy(alpha = 0.24f),
            ),
        )
    }
    val heroBorder = if (isNight) Color(0xFF2E5442) else brandColor.copy(alpha = 0.20f)
    val heroTitleColor = if (isNight) Color(0xFFF0F5F2) else colors.surface.colorText
    val heroSubColor = if (isNight) Color(0xFFB5C7BE) else colors.surface.colorTextSecondary
    val tagBg = if (isNight) Color(0x28FFFFFF) else Color.White.copy(alpha = 0.82f)
    val tagBorder = if (isNight) Color(0x38FFFFFF) else brandColor.copy(alpha = 0.22f)
    val tagTextColor = if (isNight) colors.brand.colorBrandMuted else brandColor

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(heroBg)
            .border(1.dp, heroBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOfNotNull(
                    detail?.typeName ?: item.typeName,
                    detail?.levelName,
                    detail?.statusName ?: item.statusName,
                ).filter { it.isNotBlank() }.forEach { tag ->
                    Text(
                        text = tag,
                        color = tagTextColor,
                        fontSize = (10f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(tagBg)
                            .border(1.dp, tagBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            // 标题：有真实标题才显示（深链直达时标题为空，不写假占位）
            (detail?.title ?: item.title).takeIf { it.isNotBlank() }?.let { titleText ->
                Text(
                    text = titleText,
                    color = heroTitleColor,
                    fontSize = (17f * uiScale).sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            val timeRange = listOfNotNull(
                detail?.startTime ?: item.startTime,
                detail?.endTime ?: item.endTime,
            ).joinToString(" ~ ")
            if (timeRange.isNotBlank()) {
                Text(timeRange, color = heroSubColor, fontSize = (11f * uiScale).sp)
            }
        }

        // 右侧白色按钮（放大至 50dp）：报名时间添加到课表日程
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = 0.96f))
                .border(1.dp, brandColor.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .clickable(onClick = onAddSchedule),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_secondclass_schedule),
                contentDescription = "添加到日程",
                tint = brandColor,
                modifier = Modifier.size(26.dp),
            )
        }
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
    val colors = NongyuTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.brand.colorBrandMuted else panelBg)
            .border(
                1.dp,
                if (selected) brandColor.copy(alpha = 0.50f) else panelBorder,
                CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = if (selected) brandColor else titleColor,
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
    var cardBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .rememberCardExpandBounds { cardBounds = it }
            .clip(RoundedCornerShape(16.dp))
            .background(panelBg)
            .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
            .clickable {
                cardBounds?.let { rect ->
                    CardExpandCoordinator.capture(
                        CardExpandOrigin(boundsInRoot = rect, cornerDp = 16.dp),
                    )
                }
                onClick()
            },
    ) {
        // 卡片顶部品牌绿细条：点击放大时由此绿条过渡为详情页顶部绿色渐变
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(brandColor.copy(alpha = 0.85f)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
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