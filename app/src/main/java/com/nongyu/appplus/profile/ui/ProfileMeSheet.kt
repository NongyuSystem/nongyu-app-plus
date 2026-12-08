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
import com.nongyu.appplus.profile.model.ScoreSummary
import com.nongyu.appplus.profile.model.SecondClassCreditSummary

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
                            val s = scores
                            if (s == null || s.items.isEmpty()) {
                                Text("暂无成绩数据", color = subColor, fontSize = (12f * uiScale).sp)
                            } else {
                                val gpa = remember(s) { GpaDeriver.derive(s.items) }
                                // 总体 GPA（大字）+ 课程门数
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = gpa.overallGpa?.let { String.format("%.2f", it) } ?: "--",
                                        color = colors.brand.colorBrand,
                                        fontSize = (26f * uiScale).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "总 GPA · 共 ${gpa.totalCourses} 门",
                                        color = subColor,
                                        fontSize = (11f * uiScale).sp,
                                    )
                                }
                                // 各学期小计（最新在前）
                                gpa.terms.forEach { term ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = term.term.ifBlank { "未分学期" },
                                            color = titleColor,
                                            fontSize = (12f * uiScale).sp,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = term.gpa?.let { String.format("%.2f", it) } ?: "--",
                                            color = colors.brand.colorBrand,
                                            fontSize = (12f * uiScale).sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "${term.courseCount}门",
                                            color = subColor,
                                            fontSize = (11f * uiScale).sp,
                                        )
                                    }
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
