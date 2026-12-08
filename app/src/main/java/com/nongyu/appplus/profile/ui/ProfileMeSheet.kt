package com.nongyu.appplus.profile.ui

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.profile.data.MeSummaryRepository
import com.nongyu.appplus.profile.logic.GpaDeriver
import com.nongyu.appplus.profile.logic.MeHeaderCollapseLogic
import com.nongyu.appplus.profile.logic.ProfileFields
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.profile.model.ReportCardSummary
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
    /** 点 GPA 卡片进入成绩子窗体。 */
    onOpenScore: () -> Unit = {},
    /** 首次读到成绩时回传给 ProfileHome（用于深链直达成绩子窗体时也有数据）。 */
    onScoresLoaded: (ScoreSummary?) -> Unit = {},
    /** 综测成绩单（由 ProfileHome 持有；成绩卡显示的是它的 totalScore）。 */
    reportCard: ReportCardSummary? = null,
    /** 首次读到综测时回传。 */
    onReportCardLoaded: (ReportCardSummary?) -> Unit = {},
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
        onScoresLoaded(repo.scores())
        credit = repo.secondClassCredit()
        onReportCardLoaded(repo.reportCard())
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

                // ── 卡片本体 ────────────────────────────────────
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

                        // ① 个人信息（两列）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(panelBg)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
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

                        // ② 成绩（整卡可点 → 成绩子窗体）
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
                            Text(
                                text = "成绩",
                                color = titleColor,
                                fontSize = (15f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            // 综测分数（二课 myReportCard 的 totalPerScore）——不是课程 GPA
                            val rc = reportCard
                            if (rc?.totalPerScore == null) {
                                Text("暂无综测数据", color = subColor, fontSize = (12f * uiScale).sp)
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = formatScore(rc.totalPerScore),
                                        color = colors.brand.colorBrand,
                                        fontSize = (26f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "综测分数",
                                        color = subColor,
                                        fontSize = (11f * uiScale).sp,
                                    )
                                }
                            }
                        }

                        // ③ 二课分
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(panelBg)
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
                                Text("暂无二课数据（需登录 i川农 PU 账号）", color = subColor, fontSize = (12f * uiScale).sp)
                            } else {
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
                                            value = c.totalHours,
                                            titleColor = titleColor,
                                            subColor = subColor,
                                            uiScale = uiScale,
                                        )
                                        CreditHourLine(
                                            label = "本季二课学时",
                                            value = c.thisTermHours,
                                            titleColor = titleColor,
                                            subColor = subColor,
                                            uiScale = uiScale,
                                        )
                                    }
                                    // 扇形图：各育占比
                                    if (c.ratios.isNotEmpty()) {
                                        CreditDonut(
                                            ratios = c.ratios,
                                            uiScale = uiScale,
                                            subColor = subColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 头像：卡片外层绘制，露出部分可见 ────────────────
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
            }
        }
    }
}

/** 分数格式化：整数不带小数点，否则保留一位。 */
private fun formatScore(v: Double?): String {
    if (v == null) return "--"
    return if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(chartDp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ── 左图例 ────────────────────────────────────────
        LegendColumn(
            indices = slices.filter { !it.right }.map { it.idx },
            items = items,
            width = legendW,
            height = chartDp,
            uiScale = uiScale,
            subColor = subColor,
            alignEnd = true,
        )

        // ── 中间圆图 + 引线 ───────────────────────────────
        Box(modifier = Modifier.weight(1f).height(chartDp)) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val outerR = minOf(size.width * 0.34f, size.height * 0.42f)
                val stroke = outerR * 0.62f

                // 扇环
                slices.forEach { s ->
                    drawArc(
                        color = DonutColors[s.idx % DonutColors.size],
                        startAngle = s.from,
                        sweepAngle = s.sweep,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(cx - outerR, cy - outerR),
                        size = androidx.compose.ui.geometry.Size(outerR * 2, outerR * 2),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
                    )
                }

                // 引线：弧中点 → 外延 → 水平到本侧边缘
                val leftRows = slices.filter { !it.right }
                val rightRows = slices.filter { it.right }
                val w = 1.1f * density

                fun rowY(rows: List<Slice>, s: Slice): Float {
                    val n = rows.size.coerceAtLeast(1)
                    val i = rows.indexOf(s).coerceAtLeast(0)
                    val rowH = size.height / n
                    return rowH * i + rowH / 2f
                }

                slices.forEach { s ->
                    val rad = Math.toRadians(s.mid.toDouble())
                    val ux = kotlin.math.cos(rad).toFloat()
                    val uy = kotlin.math.sin(rad).toFloat()

                    val p0 = androidx.compose.ui.geometry.Offset(
                        cx + ux * (outerR + stroke * 0.06f),
                        cy + uy * (outerR + stroke * 0.06f),
                    )
                    val p1 = androidx.compose.ui.geometry.Offset(
                        cx + ux * (outerR + stroke * 0.50f),
                        cy + uy * (outerR + stroke * 0.50f),
                    )
                    val targetY = if (s.right) rowY(rightRows, s) else rowY(leftRows, s)
                    val edgeX = if (s.right) size.width else 0f
                    val p2 = androidx.compose.ui.geometry.Offset(edgeX, targetY)
                    val color = DonutColors[s.idx % DonutColors.size]

                    drawLine(color, p0, p1, strokeWidth = w)
                    drawLine(
                        color,
                        p1,
                        androidx.compose.ui.geometry.Offset(p1.x, targetY),
                        strokeWidth = w,
                    )
                    drawLine(
                        color,
                        androidx.compose.ui.geometry.Offset(p1.x, targetY),
                        p2,
                        strokeWidth = w,
                    )
                }
            }
        }

        // ── 右图例 ────────────────────────────────────────
        LegendColumn(
            indices = slices.filter { it.right }.map { it.idx },
            items = items,
            width = legendW,
            height = chartDp,
            uiScale = uiScale,
            subColor = subColor,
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
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        indices.forEach { idx ->
            val r = items.getOrNull(idx) ?: return@forEach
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
