package com.nongyu.appplus.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import com.nongyu.appplus.profile.logic.MeHeaderCollapseLogic

/** 头像初始直径。 */
private val AvatarSize = 72.dp
/** 昵称初始字号（sp）。 */
private val NameFontSize = 16f

/**
 * 「我」页面。
 *
 * ## 当前进度（逐步实现）
 * 第 1 步：圆角矩形方框 → 第 2 步：上边框下放 10 → 第 3 步：上部 1/4 背景区
 * → 第 4 步：背景区左侧头像（跨分割线）+ 右侧分割线之上昵称
 * → 第 5 步（本步）：头像上移 10dp；向上滑动时头像/昵称随分割线上移并缩小，
 *   到顶后头像卡在顶部边线中间、昵称在顶部边线下方。
 *
 * 折叠的全部位置计算在 [MeHeaderCollapseLogic]（纯函数、有单测）。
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
) {
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val headerBg = if (isNight) Color(0xFF171B18) else colors.brand.colorBrand.copy(alpha = 0.08f)
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText

    // 折叠进度：0 = 初始，1 = 完全折叠
    var collapse by remember { mutableStateOf(0f) }
    var boxWidthPx by remember { mutableStateOf(0) }
    var boxHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current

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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(20.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged {
                            boxWidthPx = it.width
                            boxHeightPx = it.height
                        }
                        // 上滑增大折叠进度、下滑减小（拖动手势，纯 UI 动作不走 SSOT）。
                        .pointerInput(Unit) {
                            detectVerticalDragGestures { _, dragAmount ->
                                // dragAmount < 0 表示向上滑 → 折叠增加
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

                    // ── 背景区：高度随分割线上移 ─────────────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { layout.dividerY.toDp() })
                            .background(headerBg),
                    )

                    // ── 头像：中心由 compute 给出（含上移 10dp、缩小、到顶卡住）──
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

                    // ── 昵称：随分割线上移并缩小；到顶后落在头像下方 ──
                    Text(
                        text = displayName,
                        color = titleColor,
                        fontSize = layout.nameFontSizeSp.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .offset(
                                x = with(density) { layout.nameCenterX.toDp() } - 60.dp,
                                y = with(density) { layout.nameCenterY.toDp() } - 10.dp,
                            ),
                    )
                }
            }
        }
    }
}
