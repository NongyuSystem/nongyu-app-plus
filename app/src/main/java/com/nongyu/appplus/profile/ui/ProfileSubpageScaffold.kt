package com.nongyu.appplus.profile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme

/**
 * 个人主页二级子页面统一弹出容器（供「关于农屿」「设置」「我」「信息」「学校网站」等复用）。
 *
 * 采用纯实底、无半透明淡入的水平推入/推出动效（240ms FastOutSlowInEasing），
 * 并向上延伸绘制纯色背景以完全遮盖状态栏处的绿茎/山丘。
 */
@Composable
fun ProfileSubpageScaffold(
    visible: Boolean,
    title: String,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** 是否显示默认的返回键+标题行；学校网站页改为自己渲染窗口标签行时传 false。 */
    showHeader: Boolean = true,
    /** 是否去掉左右 20dp 内边距（贴屏）；学校网站页传 true。 */
    edgeToEdge: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.fillMaxSize(),
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            initialOffsetX = { it },
        ),
        exit = slideOutHorizontally(
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            targetOffsetX = { it },
        ),
    ) {
        BackHandler(onBack = onDismiss)
        val colors = NongyuTheme.colors
        val bgColor = if (isNight) Color(0xFF141815) else Color.White
        val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
        val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
        val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText

        Column(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val bleed = 200.dp.toPx()
                    drawRect(
                        color = bgColor,
                        topLeft = Offset(0f, -bleed),
                        size = Size(size.width, size.height + bleed * 2f),
                    )
                }
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = if (edgeToEdge) 0.dp else 20.dp),
        ) {
            if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(16.dp)) {
                        val w = size.width
                        val h = size.height
                        val p = Path().apply {
                            moveTo(w * 0.65f, h * 0.18f)
                            lineTo(w * 0.25f, h * 0.50f)
                            lineTo(w * 0.65f, h * 0.82f)
                        }
                        drawPath(
                            path = p,
                            color = titleColor,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                }
                Text(
                    text = title,
                    color = titleColor,
                    fontSize = (18f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            }

            content()
        }
    }
}
