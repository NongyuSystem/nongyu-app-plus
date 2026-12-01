package com.nongyu.appplus.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.profile.logic.ProfileFields
import com.nongyu.appplus.profile.logic.ProfileLogic
import com.nongyu.appplus.profile.logic.StemGrowth
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.model.ProfileFieldKey
import com.nongyu.appplus.profile.model.ProfileSnapshot

/**
 * 个人主页底栏「画像字段详情卡」（票 #113 / 规格 #111）。
 *
 * 复用既有底栏 [com.nongyu.appplus.shell.BarMode.Detail] 的原地变形容器与退出语义：
 * - **简介态**（`expandProgress ≈ 0`）：顶部拖拽横杠 + 字段标题 + 完整字段值 + 右侧「复制」胶囊按钮；
 *   上滑横杠可拉高到详情态，下滑或点卡片外部收拢回常态导航栏；
 * - **详情态**（`expandProgress → 1`）：展开完整学籍档案（昵称、姓名、学号、学院、专业、班级、年级、登录剩余期），
 *   每行右侧均可一键单独复制对应字段。
 */
@Composable
fun ProfileFieldDetailContent(
    field: ProfileFieldItem,
    profile: ProfileSnapshot?,
    uiScale: Float,
    expandProgress: Float,
    collapsing: Boolean,
    nowEpochSeconds: Long,
    onCopyField: (ProfileFieldItem) -> Unit,
    onHandleDrag: (deltaDp: Float) -> Unit,
    onHandleDragEnd: () -> Unit,
    onMeasureHeights: (briefDp: Dp?, fullDp: Dp?) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val colors = NongyuTheme.colors
    val density = LocalDensity.current
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    fun t(size: Float): TextUnit = (size * uiScale).sp

    var headerHeightPx by remember(field.key) { mutableIntStateOf(0) }
    var briefRowHeightPx by remember(field.key) { mutableIntStateOf(0) }
    var fullContentHeightPx by remember(field.key) { mutableIntStateOf(0) }
    LaunchedEffect(headerHeightPx, briefRowHeightPx, fullContentHeightPx, uiScale) {
        if (headerHeightPx <= 0) return@LaunchedEffect
        val outerVerticalPadDp = 14f * uiScale // top 4dp + bottom 10dp
        val briefDp = if (briefRowHeightPx > 0) {
            with(density) { (headerHeightPx + briefRowHeightPx).toDp() } + outerVerticalPadDp.dp
        } else {
            null
        }
        val fullDp = if (fullContentHeightPx > 0) {
            with(density) { (headerHeightPx + fullContentHeightPx).toDp() } + (outerVerticalPadDp + 6f * uiScale).dp
        } else {
            null
        }
        onMeasureHeights(briefDp, fullDp)
    }

    val exitFade = if (collapsing) 0f else 1f
    val briefProgress = ((1f - expandProgress) * exitFade).coerceIn(0f, 1f)
    val detailProgress = (expandProgress * exitFade).coerceIn(0f, 1f)

    val title = remember(field) { ProfileFields.detailTitleOf(field) }
    val nickname = remember(profile) { StemGrowth.nicknameOf(profile) }
    val allFields = remember(profile) { ProfileFields.of(profile) }
    val remainingLabel = remember(profile?.expiresAtUnixSeconds, nowEpochSeconds) {
        val exp = profile?.expiresAtUnixSeconds
        if (exp != null) {
            ProfileFields.remainingLabelOf(ProfileLogic.remaining(exp, nowEpochSeconds))
        } else {
            null
        }
    }

    // 注意：不要在此处再挂消费点击的 clickable（底栏容器 MorphingBottomBar 已经消费点击，
    // 见 docs/specs/界面层.md §8.1 C / §8.3 D）。
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = s(18.dp), end = s(18.dp), top = s(4.dp), bottom = s(10.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
                    )
                    if (headerHeightPx != placeable.height) {
                        headerHeightPx = placeable.height
                    }
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- 顶部可拖拽横杠（命中区 56×18，视觉 40×4，使用 root 坐标防止卡片跟随移动引发抖动） ----
            var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
            Box(
                modifier = Modifier
                    .width(s(56.dp))
                    .height(s(18.dp))
                    .onGloballyPositioned { handleCoords = it }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var lastRootY = handleCoords?.localToRoot(down.position)?.y ?: down.position.y
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    onHandleDragEnd()
                                    break
                                }
                                val curRootY = handleCoords?.localToRoot(change.position)?.y ?: change.position.y
                                val dy = curRootY - lastRootY
                                lastRootY = curRootY
                                if (kotlin.math.abs(dy) > 0.1f) {
                                    change.consume()
                                    onHandleDrag(-dy / density.density)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(s(40.dp))
                        .height(s(4.dp))
                        .clip(RoundedCornerShape(s(2.dp)))
                        .background(colors.surface.colorOutline.copy(alpha = 0.55f)),
                )
            }

            Spacer(Modifier.height(s(2.dp)))

            // ---- 标题行（如「学号详情」「专业详情」「姓名详情」）+ 副标（昵称 / 学院 · 年级） ----
            Text(
                text = title,
                color = colors.surface.colorText,
                fontSize = t(15f),
                lineHeight = t(18f),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(s(2.dp)))
            val subLine = remember(field.key, profile, nickname, remainingLabel) {
                buildList {
                    if (field.key == ProfileFieldKey.NAME) {
                        add("昵称：$nickname")
                    }
                    profile?.college?.takeIf { it.isNotBlank() }?.let { add(it) }
                    profile?.grade?.takeIf { it.isNotBlank() }?.let { add("${it}级") }
                    remainingLabel?.let { add(it) }
                }.joinToString(" · ").ifEmpty { "上滑查看完整学籍档案 · 下拉收起" }
            }
            Text(
                text = subLine,
                color = colors.brand.colorBrand,
                fontSize = t(9.5f),
                lineHeight = t(12f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(s(8.dp)))
        }

        // ---- 简介态：当前点击字段完整值 + 一键复制胶囊按钮 ----
        if (briefProgress > 0.01f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity),
                        )
                        if (briefRowHeightPx != placeable.height) {
                            briefRowHeightPx = placeable.height
                        }
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .graphicsLayer {
                        alpha = briefProgress
                        translationY = -(1f - briefProgress) * 12f * density.density
                    }
                    .clip(RoundedCornerShape(s(14.dp)))
                    .background(colors.surface.colorCard)
                    .border(
                        width = 1.dp,
                        color = colors.surface.colorOutline.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(s(14.dp)),
                    )
                    .padding(horizontal = s(14.dp), vertical = s(8.dp)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = field.label,
                        color = colors.brand.colorBrand.copy(alpha = 0.82f),
                        fontSize = t(10f),
                        lineHeight = t(12f),
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(s(2.dp)))
                    Text(
                        text = field.value,
                        color = colors.surface.colorText,
                        fontSize = t(16f),
                        lineHeight = t(20f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (ProfileFields.isCopyable(field)) {
                    Spacer(Modifier.width(s(12.dp)))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(s(999.dp)))
                            .background(colors.brand.colorBrand)
                            .clickable { onCopyField(field) }
                            .padding(horizontal = s(14.dp), vertical = s(7.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "复制${field.label}",
                            color = Color.White,
                            fontSize = t(11.5f),
                            lineHeight = t(14f),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // ---- 详情态（上滑横杠展开）：完整学籍档案 K-V 列表，每项可单独复制 ----
        if (detailProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .graphicsLayer {
                        alpha = detailProgress
                        translationY = (1f - detailProgress) * 16f * density.density
                    }
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { fullContentHeightPx = it.height }
                        .padding(bottom = s(6.dp)),
                    verticalArrangement = Arrangement.spacedBy(s(6.dp)),
                ) {
                    allFields.forEach { item ->
                        val isSelected = item.key == field.key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(s(12.dp)))
                                .background(
                                    if (isSelected) {
                                        colors.brand.colorBrandMuted.copy(alpha = 0.55f)
                                    } else {
                                        colors.surface.colorCard
                                    },
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        colors.brand.colorBrandFresh.copy(alpha = 0.85f)
                                    } else {
                                        colors.surface.colorOutline.copy(alpha = 0.7f)
                                    },
                                    shape = RoundedCornerShape(s(12.dp)),
                                )
                                .padding(horizontal = s(12.dp), vertical = s(8.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = item.label,
                                color = colors.brand.colorBrand,
                                fontSize = t(11.5f),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(s(48.dp)),
                            )
                            Text(
                                text = item.value,
                                color = colors.surface.colorText,
                                fontSize = t(13.5f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = s(8.dp)),
                            )
                            if (ProfileFields.isCopyable(item)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(s(999.dp)))
                                        .background(
                                            if (isSelected) {
                                                colors.brand.colorBrand
                                            } else {
                                                colors.brand.colorBrandMuted
                                            },
                                        )
                                        .clickable { onCopyField(item) }
                                        .padding(horizontal = s(10.dp), vertical = s(4.dp)),
                                ) {
                                    Text(
                                        text = "复制",
                                        color = if (isSelected) Color.White else colors.brand.colorBrand,
                                        fontSize = t(10.5f),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
