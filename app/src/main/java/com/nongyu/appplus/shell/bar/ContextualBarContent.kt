package com.nongyu.appplus.shell.bar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.shell.geometry.scaledDp
import com.nongyu.appplus.shell.state.ActiveContextualBar

/**
 * 底部条的**上下文操作栏变体**（`BarMode.Contextual` 分支）。
 *
 * - 若 [activeBar] 带 `customContent`（如聊天输入框），直接渲染自定义内容；
 * - 否则渲染标准布局：左侧关键信息 + 右侧主操作按钮 + 右端为缩小星云球预留的插槽。
 */
@Composable
fun ContextualBarContent(
    activeBar: ActiveContextualBar?,
    uiScale: Float,
    orbSlotWidth: Dp = scaledDp(46.dp, uiScale),
) {
    if (activeBar == null) return
    val custom = activeBar.customContent
    if (custom != null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            custom()
        }
        return
    }
    val spec = activeBar.spec ?: return
    val colors = NongyuTheme.colors
    val accent = colors.brand.colorBrand
    val titleColor = colors.surface.colorText
    val subColor = colors.surface.colorTextSecondary

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = scaledDp(16.dp, uiScale),
                end = scaledDp(10.dp, uiScale),
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(scaledDp(10.dp, uiScale)),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(scaledDp(6.dp, uiScale))
                        .clip(CircleShape)
                        .background(if (spec.actionDone) accent.copy(alpha = 0.7f) else accent),
                )
                Text(
                    text = spec.label,
                    color = subColor,
                    fontSize = (10.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = spec.value,
                color = titleColor,
                fontSize = (12.5f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val btnBg = when {
            spec.actionDone -> accent.copy(alpha = 0.14f)
            !spec.actionEnabled -> accent.copy(alpha = 0.45f)
            else -> accent
        }
        val btnText = if (spec.actionDone) accent else Color.White
        Box(
            modifier = Modifier
                .height(scaledDp(40.dp, uiScale))
                .clip(RoundedCornerShape(scaledDp(14.dp, uiScale)))
                .background(btnBg)
                .clickable(enabled = spec.actionEnabled && !spec.actionDone, onClick = spec.onAction)
                .padding(horizontal = scaledDp(14.dp, uiScale)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = spec.actionLabel,
                color = btnText,
                fontSize = (12.5f * uiScale).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }

        // 右侧预留给缩小的星云球 AI（由 OrbHost 统一飞入渲染，保持同一颗球不断裂）
        if (activeBar.showOrb) {
            Spacer(modifier = Modifier.width(orbSlotWidth))
        }
    }
}
