package com.nongyu.appplus.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.profile.data.MeSummaryRepository
import com.nongyu.appplus.profile.logic.MeHeaderCollapseLogic
import com.nongyu.appplus.profile.logic.ProfileFields
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.profile.model.ScoreSummary
import com.nongyu.appplus.profile.model.SecondClassCreditSummary

/** 头像初始直径。 */
private val AvatarSize = 72.dp
/** 昵称初始字号（sp）。 */
private val NameFontSize = 16f

/**
 * 「我」页面。
 *
 * ## 当前进度（逐步实现）
 * 第 1~4 步：圆角方框 → 顶部下移 10 → 上部 1/4 背景区 → 头像/昵称布局。
 * 第 5 步：头像上移 10dp；上滑时头像/昵称随分割线上移并缩小；
 *   到顶时头像 **2/5 露在卡片外且可见**、昵称顶到卡片顶边。
 *
 * 关键结构：头像与昵称画在**卡片外层**的 Box 中（不受卡片的 clip 影响），
 * 这样头像露出卡片的部分不会被裁掉。位置计算在 [MeHeaderCollapseLogic]。
 */
@Composable
fun ProfileMeSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** 昵称；后续接真实画像，现在由调用方给默认值。 */
    displayName: String = "农屿用户",
    /** 用户画像；下方字段列表由它生成（经 ProfileFields.of 过滤空值）。 */
    profileSnapshot: ProfileSnapshot? = null,
) {
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val headerBg = if (isNight) Color(0xFF171B18) else colors.brand.colorBrand.copy(alpha = 0.08f)
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary

    var collapse by remember { mutableStateOf(0f) }
    var boxWidthPx by remember { mutableStateOf(0) }
    var boxHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current

    // 成绩 / 二课分：进入页面时各读一次缓存（未命中显示「暂无数据」，不当错误）。
    var scores by remember { mutableStateOf<ScoreSummary?>(null) }
    var credit by remember { mutableStateOf<SecondClassCreditSummary?>(null) }
    var summariesLoaded by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember(context) { MeSummaryRepository.from(context) }
    LaunchedEffect(visible, summariesLoaded) {
        // 用布尔闸门保证同一可见周期只加载一次，避免重组导致重复请求。
        if (!visible || summariesLoaded) return@LaunchedEffect
        summariesLoaded = true
        scores = repo.scores()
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
                // 与状态栏之间留出 30dp（20 + 维护者追加的 10）。
                .padding(top = 30.dp),
        ) {
            // 外层 Box **不 clip**：头像露出卡片的部分才能显示。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged {
                        boxWidthPx = it.width
                        boxHeightPx = it.height
                    }
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            collapse = (collapse - dragAmount / boxHeightPx).coerceIn(0f, 1f)
                        }
                    },
            ) {
                val layout = MeHeaderCollapseLogic.compute(
                    boxWidthPx = boxWidthPx.toFloat(),
                    boxHeightPx = boxHeightPx.toFloat(),
                    baseAvatarDiameterPx = with(density) { AvatarSize.toPx() },
                    baseNameFontSizeSp = NameFontSize * uiScale,
                    density = density.density,
                    progress = collapse,
                )

                // ── 卡片本体（clip 只作用于它自己）─────────────────
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(20.dp)),
                ) {
                    // 背景区：高度随分割线上移
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { layout.dividerY.toDp() })
                            .background(headerBg),
                    )
                    // 下部内容区：可滚动；顺序为 用户信息 → 成绩 → 二课分。
                    // 整体顶部留 24.dp 空白，避免贴着头像/分割线。
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val fields = remember(profileSnapshot) { ProfileFields.of(profileSnapshot) }
                        // 信息栏（与下面两个控件同宽：都 fillMaxWidth 且共用外层 padding）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (fields.isEmpty()) {
                                Text(
                                    text = "暂无个人信息",
                                    color = subColor,
                                    fontSize = (13f * uiScale).sp,
                                )
                            } else {
                                // 两列摆放：奇数项在左、偶数项在右。
                                val rows = fields.chunked(2)
                                rows.forEach { pair ->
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
                    }

                    // ── 组件 1：成绩（预览前 3 条 + 总数）─────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "成绩",
                            color = titleColor,
                            fontSize = (15f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        val s = scores
                        if (s == null || s.items.isEmpty()) {
                            Text("暂无成绩数据", color = subColor, fontSize = (12f * uiScale).sp)
                        } else {
                            Text(
                                text = "共 ${s.total} 条",
                                color = subColor,
                                fontSize = (11f * uiScale).sp,
                            )
                            s.items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = item.courseName,
                                        color = titleColor,
                                        fontSize = (12f * uiScale).sp,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.score,
                                        color = colors.brand.colorBrand,
                                        fontSize = (13f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    // ── 组件 2：二课分（总学时 / 本学期 / 分类）────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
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
                            Text("暂无二课数据", color = subColor, fontSize = (12f * uiScale).sp)
                        } else {
                            listOfNotNull(
                                c.totalTitle?.let { "$it：${c.totalHours.orEmpty()}" },
                                c.thisTermTitle?.let { "$it：${c.thisTermHours.orEmpty()}" },
                            ).forEach { line ->
                                Text(line, color = titleColor, fontSize = (12f * uiScale).sp)
                            }
                            c.ratios.forEach { r ->
                                Text(
                                    text = "${r.parentTypeName} ${r.scale}",
                                    color = subColor,
                                    fontSize = (11f * uiScale).sp,
                                )
                            }
                        }
                    }
                }

                // ── 头像：在卡片外层绘制，露出部分可见 ────────────
                val avatarSize = with(density) { layout.avatarDiameterPx.toDp() }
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
                )

                // ── 昵称：卡片外层绘制，到顶时顶在卡片顶边 ─────────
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
            }
        }
    }
}
