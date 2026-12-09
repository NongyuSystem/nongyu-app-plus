package com.nongyu.appplus.profile.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.net.model.CacheDataType
import com.nongyu.appplus.profile.data.AvatarImageLoader
import com.nongyu.appplus.profile.data.MeSummaryRepository
import com.nongyu.appplus.profile.logic.EnterAnimation
import com.nongyu.appplus.profile.logic.MeHeaderCollapseLogic
import com.nongyu.appplus.profile.logic.ProfileFields
import com.nongyu.appplus.profile.logic.ProfileLogic
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.profile.model.ScoreRank
import com.nongyu.appplus.profile.model.ScoreSummary
import com.nongyu.appplus.profile.model.SecondClassCreditSummary
import com.nongyu.appplus.profile.model.CreditRatio

/** 头像初始直径。 */
private val AvatarSize = 72.dp
/** 昵称初始字号（sp）。 */
private val NameFontSize = 16f

/**
 * 「我」页面。
 *
 * 圆角方框 → 顶部留白 → 上部 1/4 背景区 → 头像/昵称折叠 →
 * 下部信息栏/成绩/二课分三个**等宽**圆角控件（共用同一滚动区与 20dp 边距）。
 *
 * 头像与昵称画在卡片**外层**不 clip 的 Box 中，露出卡片的部分可见。
 * 位置计算在 [MeHeaderCollapseLogic]，有纯函数单测。
 */
@Composable
fun ProfileMeSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    displayName: String = "农屿用户",
    profileSnapshot: ProfileSnapshot? = null,
    /** 成绩数据（由 ProfileHome 持有，供「我」页与成绩子窗体共享同一份）。 */
    scores: ScoreSummary? = null,
    /** 点成绩卡片进入成绩子窗体。 */
    onOpenScore: () -> Unit = {},
    /** 点二课分卡片进入二课子窗体。 */
    onOpenSecondClass: () -> Unit = {},
    /** 点底部「个人设置」进入设置页用户栏目。 */
    onOpenPersonalSettings: () -> Unit = {},
    /** 首次读到成绩时回传给 ProfileHome（用于深链直达成绩子窗体时也有数据）。 */
    onScoresLoaded: (ScoreSummary?) -> Unit = {},
    /** 全部成绩加权排名（RANK_ALL）。 */
    rankAll: ScoreRank? = null,
    onRankAllLoaded: (ScoreRank?) -> Unit = {},
    /** 有效必修加权排名（RANK）。 */
    rankRequired: ScoreRank? = null,
    onRankRequiredLoaded: (ScoreRank?) -> Unit = {},
    /** 当前切换项：0 = 全部成绩加权，1 = 有效必修。 */
    selectedRankTab: Int = 0,
    onSelectRankTab: (Int) -> Unit = {},
) {
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val headerBg = if (isNight) Color(0xFF171B18) else colors.brand.colorBrand.copy(alpha = 0.08f)
    // 三个内部控件的底色：与外层卡片区分一档，让左右边距可见（不再"贴边"）。
    val panelBg = if (isNight) Color(0xFF232A25) else Color(0xFFF4F8F6)
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary

    var collapse by remember { mutableStateOf(0f) }
    var boxWidthPx by remember { mutableStateOf(0) }
    var boxHeightPx by remember { mutableStateOf(0) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var flippedToNongyu by remember { mutableStateOf(false) }
    val flipRotation by animateFloatAsState(
        targetValue = if (flippedToNongyu) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f),
        label = "profileCard3dFlip",
    )
    val density = LocalDensity.current

    // 成绩 / 二课分：进入页面时各读一次缓存（未命中显示「暂无数据」，不当错误）。
    // 成绩由 ProfileHome 统一持有；这里没有就抓一次并回传，有则直接用。
    var credit by remember { mutableStateOf<SecondClassCreditSummary?>(null) }
    var summariesLoaded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val repo = remember(context) { MeSummaryRepository.from(context) }
    // 注意：summariesLoaded 不能放进 LaunchedEffect 的 key！
    // 否则设为 true 的瞬间 key 变化会取消正在挂起的协程，请求被取消、永远没有响应。
    LaunchedEffect(visible) {
        if (!visible || summariesLoaded) return@LaunchedEffect
        summariesLoaded = true
        // 先用本地缓存秒显，再联网刷新（失败时仓库内部自动回落本地缓存）
        if (scores == null) repo.cachedScores()?.let(onScoresLoaded)
        if (rankAll == null) repo.cachedRank(CacheDataType.RANK_ALL)?.let(onRankAllLoaded)
        if (rankRequired == null) repo.cachedRank(CacheDataType.RANK)?.let(onRankRequiredLoaded)
        if (credit == null) credit = repo.cachedSecondClassCredit()

        onScoresLoaded(repo.scores())
        onRankAllLoaded(repo.rank(CacheDataType.RANK_ALL))
        onRankRequiredLoaded(repo.rank(CacheDataType.RANK))
        credit = repo.secondClassCredit()
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "我",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        modifier = modifier,
        showHeader = false,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 30.dp),
        ) {
            // 外层 Box 不 clip：头像露出卡片的部分才可见。
            val nestedScrollConnection = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        val range = boxHeightPx * MeHeaderCollapseLogic.INITIAL_DIVIDER_FRACTION
                        if (range <= 0f || available.y >= 0f || collapse >= 1f) return Offset.Zero
                        val old = collapse
                        val next = (old - available.y / range).coerceIn(0f, 1f)
                        collapse = next
                        return Offset(0f, -(next - old) * range)
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        val range = boxHeightPx * MeHeaderCollapseLogic.INITIAL_DIVIDER_FRACTION
                        if (range <= 0f || available.y <= 0f || collapse <= 0f) return Offset.Zero
                        val old = collapse
                        val next = (old - available.y / range).coerceIn(0f, 1f)
                        collapse = next
                        return Offset(0f, -(next - old) * range)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged {
                        boxWidthPx = it.width
                        boxHeightPx = it.height
                    }
                    .nestedScroll(nestedScrollConnection),
            ) {
                val layout = MeHeaderCollapseLogic.compute(
                    boxWidthPx = boxWidthPx.toFloat(),
                    boxHeightPx = boxHeightPx.toFloat(),
                    baseAvatarDiameterPx = with(density) { AvatarSize.toPx() },
                    baseNameFontSizeSp = NameFontSize * uiScale,
                    density = density.density,
                    progress = collapse,
                )

                // ── 卡片本体 ────────────────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(20.dp)),
                ) {
                    // 背景区：高度随分割线上移（支持直接在头部上下拖动）
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { layout.dividerY.toDp() })
                            .background(headerBg)
                            .pointerInput(boxHeightPx) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    val range = boxHeightPx * MeHeaderCollapseLogic.INITIAL_DIVIDER_FRACTION
                                    if (range > 0f) {
                                        collapse = (collapse - dragAmount / range).coerceIn(0f, 1f)
                                    }
                                }
                            },
                    )

                    // 下部滚动区：三个等宽控件（信息栏 / 成绩 / 二课分）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val fields = remember(profileSnapshot) { ProfileFields.of(profileSnapshot) }
                        val nongyuFields = remember(profileSnapshot, displayName) {
                            val nowSec = System.currentTimeMillis() / 1000L
                            val remaining = profileSnapshot?.expiresAtUnixSeconds?.let { exp ->
                                val rem = ProfileLogic.remaining(exp, nowSec)
                                when {
                                    rem.isExpired -> "已过期"
                                    rem.isUnderDay -> "剩余 ${rem.totalMinutes / 60} 小时"
                                    else -> "剩余 ${rem.totalMinutes / 1440} 天 ${(rem.totalMinutes % 1440) / 60} 小时"
                                }
                            } ?: "未知"
                            listOf(
                                "农屿昵称" to (profileSnapshot?.nickname?.takeIf { it.isNotBlank() } ?: displayName),
                                "绑定 QQ" to (profileSnapshot?.qq?.takeIf { it.isNotBlank() } ?: "未绑定"),
                                "凭证有效期" to remaining,
                                "资料状态" to if (profileSnapshot?.hasMeResponse == true) "已同步农屿资料" else "仅本地快照",
                                "关联学号" to (profileSnapshot?.studentNo?.takeIf { it.isNotBlank() } ?: "未绑定"),
                                "客户端版本" to "v${BuildConfig.VERSION_NAME}",
                            )
                        }
                        val midFlip = 1f - (kotlin.math.abs(flipRotation - 90f) / 90f).coerceIn(0f, 1f)
                        val showBackFace = flipRotation > 90f

                        // ① 个人信息 3D 翻转卡片（正面：学校信息 / 背面：农屿信息）
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    rotationY = flipRotation
                                    cameraDistance = 14f * density.density
                                    val scale = 1f - 0.045f * midFlip
                                    scaleX = scale
                                    scaleY = scale
                                },
                        ) {
                            if (!showBackFace) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(panelBg)
                                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "学校信息",
                                            color = colors.brand.colorBrand,
                                            fontSize = (11.5f * uiScale).sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "点击左上角「反转」查看农屿信息",
                                            color = subColor.copy(alpha = 0.75f),
                                            fontSize = (10.5f * uiScale).sp,
                                        )
                                    }
                                    if (fields.isEmpty()) {
                                        Text("暂无个人信息", color = subColor, fontSize = (13f * uiScale).sp)
                                    } else {
                                        fields.chunked(2).forEach { pair ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            ) {
                                                pair.forEach { field ->
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = field.label,
                                                            color = subColor,
                                                            fontSize = (11f * uiScale).sp,
                                                        )
                                                        Text(
                                                            text = field.value,
                                                            color = titleColor,
                                                            fontSize = (13f * uiScale).sp,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer { rotationY = 180f }
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (isNight) Color(0xFF1A2921)
                                            else colors.brand.colorBrand.copy(alpha = 0.08f),
                                        )
                                        .border(
                                            1.2.dp,
                                            colors.brand.colorBrand.copy(alpha = 0.35f),
                                            RoundedCornerShape(16.dp),
                                        )
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "农屿信息",
                                            color = colors.brand.colorBrand,
                                            fontSize = (11.5f * uiScale).sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "Nongyu 平台档案",
                                            color = subColor.copy(alpha = 0.8f),
                                            fontSize = (10.5f * uiScale).sp,
                                        )
                                    }
                                    nongyuFields.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        ) {
                                            pair.forEach { (label, value) ->
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = label,
                                                        color = subColor,
                                                        fontSize = (11f * uiScale).sp,
                                                    )
                                                    Text(
                                                        text = value,
                                                        color = titleColor,
                                                        fontSize = (13f * uiScale).sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ② 成绩（整卡可点 → 成绩子窗体；右上角可切换 全部加权 / 有效必修）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(panelBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenScore)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "成绩",
                                    color = titleColor,
                                    fontSize = (15f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                ScoreRankToggle(
                                    selectedTab = selectedRankTab,
                                    onSelect = onSelectRankTab,
                                    isNight = isNight,
                                    uiScale = uiScale,
                                    titleColor = titleColor,
                                    subColor = subColor,
                                    cardBorder = cardBorder,
                                )
                            }
                            val activeRank = if (selectedRankTab == 0) rankAll else rankRequired
                            val activeLabel = if (selectedRankTab == 0) "全部成绩加权" else "有效必修"
                            val scoreValue = activeRank?.weightedScore?.trim()?.toDoubleOrNull()
                            if (activeRank == null || scoreValue == null) {
                                Text("暂无${activeLabel}数据", color = subColor, fontSize = (12f * uiScale).sp)
                            } else {
                                val animFactor = remember { androidx.compose.animation.core.Animatable(0f) }
                                LaunchedEffect(visible, selectedRankTab, scoreValue) {
                                    if (visible) {
                                        animFactor.snapTo(0f)
                                        animFactor.animateTo(
                                            targetValue = 1f,
                                            animationSpec = androidx.compose.animation.core.tween(
                                                durationMillis = 750,
                                                easing = androidx.compose.animation.core.FastOutSlowInEasing,
                                            ),
                                        )
                                    } else {
                                        animFactor.snapTo(0f)
                                    }
                                }
                                val targetProgress = (scoreValue / 100.0).toFloat().coerceIn(0f, 1f)
                                val progress = targetProgress * animFactor.value
                                val displayScore = if (animFactor.value >= 1f) scoreValue else scoreValue * animFactor.value
                                val trackBg = if (isNight) {
                                    colors.brand.colorBrand.copy(alpha = 0.22f)
                                } else {
                                    colors.brand.colorBrand.copy(alpha = 0.14f)
                                }
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = formatScore(displayScore),
                                                color = colors.brand.colorBrand,
                                                fontSize = (26f * uiScale).sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Column {
                                                Text(
                                                    text = activeLabel,
                                                    color = subColor,
                                                    fontSize = (11f * uiScale).sp,
                                                )
                                                activeRank.majorRank?.takeIf { it.isNotBlank() }?.let { r ->
                                                    Text(
                                                        text = "专业第 $r 名",
                                                        color = subColor,
                                                        fontSize = (10f * uiScale).sp,
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${activeRank.weightedScore ?: formatScore(scoreValue)} / 100",
                                            color = subColor,
                                            fontSize = (11f * uiScale).sp,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(trackBg),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(progress)
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(colors.brand.colorBrand),
                                        )
                                    }
                                }
                            }
                        }

                        // ③ 二课分（整卡可点 → 二课子窗体）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(panelBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenSecondClass)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "二课分",
                                color = titleColor,
                                fontSize = (15f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            val c = credit
                            if (c == null) {
                                Text("暂无二课数据（需登录 i川农 PU 账号）", color = subColor, fontSize = (12f * uiScale).sp)
                            } else {
                                val creditAnim = remember { androidx.compose.animation.core.Animatable(0f) }
                                LaunchedEffect(visible, c) {
                                    if (visible) {
                                        creditAnim.snapTo(0f)
                                        creditAnim.animateTo(
                                            targetValue = 1f,
                                            animationSpec = androidx.compose.animation.core.tween(
                                                durationMillis = 850,
                                                easing = androidx.compose.animation.core.FastOutSlowInEasing,
                                            ),
                                        )
                                    } else {
                                        creditAnim.snapTo(0f)
                                    }
                                }
                                // 左侧学时列（固定宽度，不被图表挤占）；右侧扇形图 + 左右图例
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy((8f * uiScale).dp),
                                ) {
                                    Column(
                                        modifier = Modifier.width((112f * uiScale).dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CreditHourLine(
                                            label = "累计二课学时",
                                            value = animateHourText(c.totalHours, creditAnim.value),
                                            titleColor = titleColor,
                                            subColor = subColor,
                                            uiScale = uiScale,
                                        )
                                        CreditHourLine(
                                            label = "本季二课学时",
                                            value = animateHourText(c.thisTermHours, creditAnim.value),
                                            titleColor = titleColor,
                                            subColor = subColor,
                                            uiScale = uiScale,
                                        )
                                    }
                                    // 扇形图：各育占比（顺时针展开动画）
                                    if (c.ratios.isNotEmpty()) {
                                        CreditDonut(
                                            ratios = c.ratios,
                                            uiScale = uiScale,
                                            subColor = subColor,
                                            animProgress = creditAnim.value,
                                        )
                                    }
                                }
                            }
                        }

                        // ④ 个人设置与退出登录（位于滚动区底部，仅上滑滚动可见）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(panelBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenPersonalSettings)
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "个人设置",
                                    color = titleColor,
                                    fontSize = (14f * uiScale).sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = ">",
                                    color = subColor,
                                    fontSize = (14f * uiScale).sp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(cardBorder),
                            )
                            val dangerColor = if (isNight) Color(0xFFE06C75) else Color(0xFFC94A4A)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showLogoutConfirm = true }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "退出登录",
                                    color = dangerColor,
                                    fontSize = (14f * uiScale).sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // ── 头像：卡片外层绘制，露出部分可见 ────────────────
                val avatarSize = with(density) { layout.avatarDiameterPx.toDp() }
                var avatarBitmap by remember(profileSnapshot?.avatarUrl) {
                    mutableStateOf<ImageBitmap?>(null)
                }
                LaunchedEffect(profileSnapshot?.avatarUrl) {
                    avatarBitmap = AvatarImageLoader.load(context, profileSnapshot?.avatarUrl)
                        ?.asImageBitmap()
                }
                Box(
                    modifier = Modifier
                        .offset(
                            x = with(density) { layout.avatarCenterX.toDp() } - avatarSize / 2,
                            y = with(density) { layout.avatarCenterY.toDp() } - avatarSize / 2,
                        )
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(headerBg)
                        .border(2.dp, cardBg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = avatarBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "个人头像",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = EnterAnimation.avatarInitial(displayName),
                            color = colors.brand.colorBrand,
                            fontSize = (layout.avatarDiameterPx / density.density * 0.38f).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // ── 昵称 ────────────────────────────────────────
                Text(
                    text = displayName,
                    color = titleColor,
                    fontSize = layout.nameFontSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .offset(
                            x = with(density) { layout.nameLeftPx.toDp() },
                            y = with(density) { layout.nameCenterY.toDp() } -
                                (layout.nameFontSizeSp * density.density / 2).dp,
                        ),
                )

                // ── 左上角反转按钮 ──────────────────────────────
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 12.dp, start = 12.dp)
                        .clip(CircleShape)
                        .background(
                            if (flippedToNongyu) colors.brand.colorBrand.copy(alpha = 0.14f)
                            else cardBg.copy(alpha = 0.88f),
                        )
                        .border(
                            1.dp,
                            if (flippedToNongyu) colors.brand.colorBrand.copy(alpha = 0.45f)
                            else cardBorder,
                            CircleShape,
                        )
                        .clickable { flippedToNongyu = !flippedToNongyu }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.size(13.dp)) {
                        val w = size.width
                        val h = size.height
                        val strokeW = 1.6.dp.toPx()
                        val tint = if (flippedToNongyu) colors.brand.colorBrand else titleColor
                        drawArc(
                            color = tint,
                            startAngle = -150f,
                            sweepAngle = 140f,
                            useCenter = false,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = strokeW,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            ),
                        )
                        drawArc(
                            color = tint,
                            startAngle = 30f,
                            sweepAngle = 140f,
                            useCenter = false,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = strokeW,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            ),
                        )
                        drawLine(
                            color = tint,
                            start = Offset(w * 0.82f, h * 0.22f),
                            end = Offset(w * 0.94f, h * 0.44f),
                            strokeWidth = strokeW,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                        drawLine(
                            color = tint,
                            start = Offset(w * 0.18f, h * 0.78f),
                            end = Offset(w * 0.06f, h * 0.56f),
                            strokeWidth = strokeW,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                    }
                    Text(
                        text = if (flippedToNongyu) "翻回" else "反转",
                        color = if (flippedToNongyu) colors.brand.colorBrand else titleColor,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                // ── 右上角关闭按钮 ──────────────────────────────
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 12.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(cardBg.copy(alpha = 0.88f))
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.size(13.dp)) {
                        val strokeW = 1.8.dp.toPx()
                        drawLine(
                            color = titleColor,
                            start = androidx.compose.ui.geometry.Offset(0f, 0f),
                            end = androidx.compose.ui.geometry.Offset(size.width, size.height),
                            strokeWidth = strokeW,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                        drawLine(
                            color = titleColor,
                            start = androidx.compose.ui.geometry.Offset(size.width, 0f),
                            end = androidx.compose.ui.geometry.Offset(0f, size.height),
                            strokeWidth = strokeW,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                    }
                }
            }
        }
    }

    if (showLogoutConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = cardBg,
            titleContentColor = titleColor,
            textContentColor = subColor,
            title = {
                Text(
                    text = "退出登录",
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "确定要退出当前账号吗？",
                    fontSize = (13f * uiScale).sp,
                )
            },
            confirmButton = {
                val dangerColor = if (isNight) Color(0xFFE06C75) else Color(0xFFC94A4A)
                Text(
                    text = "退出",
                    color = dangerColor,
                    fontSize = (13f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable {
                            showLogoutConfirm = false
                            com.nongyu.appplus.profile.data.MeLocalCacheStore(context).clear()
                            com.nongyu.appplus.net.NetHolder.profileStore(context).clear()
                            com.nongyu.appplus.net.NetHolder.sessionInvalidListener(context).onSessionInvalid()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            },
            dismissButton = {
                Text(
                    text = "取消",
                    color = subColor,
                    fontSize = (13f * uiScale).sp,
                    modifier = Modifier
                        .clickable { showLogoutConfirm = false }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            },
        )
    }
}

/** 全部成绩加权 / 有效必修 切换胶囊按钮。 */
@Composable
internal fun ScoreRankToggle(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    isNight: Boolean,
    uiScale: Float,
    titleColor: Color,
    subColor: Color,
    cardBorder: Color,
) {
    val colors = NongyuTheme.colors
    val containerBg = if (isNight) Color(0xFF1A201C) else Color(0xFFE9F0EC)
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(containerBg)
            .border(1.dp, cardBorder, CircleShape)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("全部加权", "有效必修").forEachIndexed { idx, label ->
            val selected = selectedTab == idx
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) colors.brand.colorBrand else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) Color.White else subColor,
                    fontSize = (10f * uiScale).sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/** 分数格式化：整数不带小数点，否则保留一位。 */
private fun formatScore(v: Double?): String {
    if (v == null) return "--"
    return if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)
}

/** 学时计数动画格式化：动画未完成时按原小数位数插值，结束时返回原字符串。 */
private fun animateHourText(raw: String?, factor: Float): String? {
    if (raw.isNullOrBlank()) return raw
    if (factor >= 1f) return raw
    val target = raw.trim().toDoubleOrNull() ?: return raw
    val decimals = raw.trim().substringAfter('.', "").length.coerceIn(0, 2)
    return String.format("%.${decimals}f", target * factor)
}

/** 一行学时：`标签: 值`。 */
@Composable
private fun CreditHourLine(
    label: String,
    value: String?,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, color = subColor, fontSize = (11f * uiScale).sp)
        Text(
            text = value?.takeIf { it.isNotBlank() } ?: "--",
            color = titleColor,
            fontSize = (13f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 扇形图配色（按序循环）。 */
private val DonutColors = listOf(
    Color(0xFF3E9B6B),
    Color(0xFF6FB98F),
    Color(0xFF9ACBAE),
    Color(0xFFC7E3D3),
    Color(0xFF2F7A54),
    Color(0xFFB5D9C4),
)

/**
 * 二课各育学时占比的**扇形图**（环形）+ 图例。
 *
 * ## 数据来源
 * `CreditRatio.scale` 是百分比字符串（如 `"25%"`），`parentValidCredit` 是数值。
 * 扇区角度优先用 `parentValidCredit`（更精确），缺失时回落解析 `scale` 的百分数。
 *
 * ## 为什么手绘而不是引图表库
 * 项目硬约束零新依赖；这里只需按比例画扇形，Canvas 足够。
 */
/**
 * 二课各育学时占比的**扇形图 + 引线图例**。
 *
 * ## 布局
 * 左侧环形图；右侧图例。每个扇区从弧上中点引出一条**折线**
 * （弧中点 → 水平短段 → 图例左侧），把扇区和图例连起来。
 *
 * ## 引线怎么画
 * 图例按扇区顺序竖直排列，每条引线的水平段落在对应图例行的**竖直中点**；
 * 折线的第一段沿扇区角度向外延伸，第二段水平接入图例。
 * 引线颜色 = 扇区颜色，因此不需要额外的色块。
 *
 * ## 数据
 * 权重优先 `parentValidCredit`（数值），缺失时解析 `scale` 的百分数。
 */
@Composable
private fun CreditDonut(
    ratios: List<CreditRatio>,
    uiScale: Float,
    subColor: Color,
    animProgress: Float = 1f,
) {
    // 过滤掉 0 权重的项（实测上游会带一项「其他 0.00%」，没有展示价值）
    val items = ratios.filter { r ->
        val w = r.parentValidCredit?.takeIf { it > 0 }
            ?: r.scale.removeSuffix("%").trim().toDoubleOrNull()
            ?: 0.0
        w > 0
    }
    if (items.isEmpty()) return

    val weights = items.map { r ->
        r.parentValidCredit?.takeIf { it > 0 }
            ?: r.scale.removeSuffix("%").trim().toDoubleOrNull()?.takeIf { it > 0 }
            ?: 0.0
    }
    val total = weights.sum()
    if (total <= 0) return

    // 三段宽度：左图例 / 圆图 / 右图例
    val legendW = (58f * uiScale).dp
    val chartDp = (96f * uiScale).dp

    // 先算每个扇区的起止角与弧中点，据此把图例分到左右两侧
    var acc = -90f
    data class Slice(val idx: Int, val from: Float, val sweep: Float, val mid: Float, val right: Boolean)
    val slices = weights.mapIndexed { i, w ->
        val sweep = (w / total * 360.0).toFloat()
        val from = acc
        acc += sweep
        // 归一化到 (-180,180]：cos>0 在右半、<0 在左半
        var mid = from + sweep / 2f
        while (mid <= -180f) mid += 360f
        while (mid > 180f) mid -= 360f
        Slice(i, from, sweep, mid, kotlin.math.cos(Math.toRadians(mid.toDouble())) >= 0.0)
    }

    // 按弧中点的纵坐标 sin(mid) 从上到下排列左右图例，避免左侧图例顺序颠倒导致引线交叉或穿过圆心
    val leftSlices = slices
        .filter { !it.right }
        .sortedBy { kotlin.math.sin(Math.toRadians(it.mid.toDouble())) }
    val rightSlices = slices
        .filter { it.right }
        .sortedBy { kotlin.math.sin(Math.toRadians(it.mid.toDouble())) }

    val labelAlpha = ((animProgress - 0.3f) / 0.7f).coerceIn(0f, 1f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(chartDp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ── 左图例 ────────────────────────────────────────
        LegendColumn(
            indices = leftSlices.map { it.idx },
            items = items,
            width = legendW,
            height = chartDp,
            uiScale = uiScale,
            subColor = subColor.copy(alpha = subColor.alpha * labelAlpha),
            alignEnd = true,
        )

        // ── 中间圆图 + 引线 ───────────────────────────────
        Box(modifier = Modifier.weight(1f).height(chartDp)) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val outerR = minOf(size.width * 0.28f, size.height * 0.32f)
                val stroke = outerR * 0.58f
                val ringOuter = outerR + stroke * 0.5f
                val maxSweep = 360f * animProgress.coerceIn(0f, 1f)

                // 扇环（顺时针展开）
                slices.forEach { s ->
                    val relStart = s.from + 90f
                    val drawnSweep = (maxSweep - relStart).coerceIn(0f, s.sweep)
                    if (drawnSweep > 0f) {
                        drawArc(
                            color = DonutColors[s.idx % DonutColors.size],
                            startAngle = s.from,
                            sweepAngle = drawnSweep,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(cx - outerR, cy - outerR),
                            size = androidx.compose.ui.geometry.Size(outerR * 2, outerR * 2),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
                        )
                    }
                }

                // 引线：仅用水平/竖直线（不画斜线），折点 < 3（0 折直连或 2 折 H→V→H）；
                // 起点可在扇区中点上下 15% 范围内选择，优先贴近图例行中点 targetY。
                val w = 1.1f * density
                val railGapPx = 6f * density

                fun rowY(rows: List<Slice>, s: Slice): Float {
                    val n = rows.size.coerceAtLeast(1)
                    val i = rows.indexOf(s).coerceAtLeast(0)
                    val rowH = size.height / n
                    return rowH * i + rowH / 2f
                }

                if (labelAlpha > 0.01f) {
                    slices.forEach { s ->
                        val targetY = if (s.right) rowY(rightSlices, s) else rowY(leftSlices, s)
                        val edgeX = if (s.right) size.width else 0f

                        // 在 [mid - 0.15*sweep, mid + 0.15*sweep] 内找 y 最接近 targetY 的起点角度
                        val delta = s.sweep * 0.15f
                        var bestAngle = s.mid
                        var bestDy = Float.MAX_VALUE
                        val steps = 12
                        for (k in 0..steps) {
                            val candidate = s.mid - delta + (2f * delta * k / steps)
                            val cyCand = cy + kotlin.math.sin(Math.toRadians(candidate.toDouble())).toFloat() * ringOuter
                            val dy = kotlin.math.abs(cyCand - targetY)
                            if (dy < bestDy) {
                                bestDy = dy
                                bestAngle = candidate
                            }
                        }

                        val rad = Math.toRadians(bestAngle.toDouble())
                        val ux = kotlin.math.cos(rad).toFloat()
                        val uy = kotlin.math.sin(rad).toFloat()
                        val p0 = androidx.compose.ui.geometry.Offset(
                            cx + ux * ringOuter,
                            cy + uy * ringOuter,
                        )
                        val color = DonutColors[s.idx % DonutColors.size].copy(alpha = labelAlpha)

                        if (kotlin.math.abs(p0.y - targetY) <= 1.5f * density) {
                            // 0 折：直接水平接入图例
                            drawLine(
                                color,
                                p0,
                                androidx.compose.ui.geometry.Offset(edgeX, p0.y),
                                strokeWidth = w,
                            )
                        } else {
                            // 2 折（H → V → H）：先水平离开圆环外缘，再竖直对齐 targetY，最后水平接入图例
                            val railX = if (s.right) {
                                maxOf(p0.x + railGapPx, cx + ringOuter + railGapPx)
                            } else {
                                minOf(p0.x - railGapPx, cx - ringOuter - railGapPx)
                            }
                            val corner1 = androidx.compose.ui.geometry.Offset(railX, p0.y)
                            val corner2 = androidx.compose.ui.geometry.Offset(railX, targetY)
                            val end = androidx.compose.ui.geometry.Offset(edgeX, targetY)
                            drawLine(color, p0, corner1, strokeWidth = w)
                            drawLine(color, corner1, corner2, strokeWidth = w)
                            drawLine(color, corner2, end, strokeWidth = w)
                        }
                    }
                }
            }
        }

        // ── 右图例 ────────────────────────────────────────
        LegendColumn(
            indices = rightSlices.map { it.idx },
            items = items,
            width = legendW,
            height = chartDp,
            uiScale = uiScale,
            subColor = subColor.copy(alpha = subColor.alpha * labelAlpha),
            alignEnd = false,
        )
    }
}

/** 一侧图例列：按传入的下标顺序竖直均分，与引线终点公式一致。 */
@Composable
private fun LegendColumn(
    indices: List<Int>,
    items: List<CreditRatio>,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    uiScale: Float,
    subColor: Color,
    alignEnd: Boolean,
) {
    if (indices.isEmpty()) {
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(width))
        return
    }
    Column(
        modifier = Modifier.width(width).height(height),
    ) {
        indices.forEach { idx ->
            val r = items.getOrNull(idx) ?: return@forEach
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Text(
                    text = "${r.parentTypeName} ${r.scale}",
                    color = subColor,
                    fontSize = (9f * uiScale).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
