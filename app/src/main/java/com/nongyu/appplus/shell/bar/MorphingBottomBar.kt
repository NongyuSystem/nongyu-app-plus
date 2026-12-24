package com.nongyu.appplus.shell.bar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.state.BarMorphState
/**
 * 底部导航栏**原地变形容器**。
 *
 * 从 `MainShell` 抽离，负责承载五种 [BarMode] 的共用外壳：
 * - 输入态下的 `imePadding()` 键盘顶起；
 * - 羽化边 `featheredEdge` + 动态圆角裁剪 + 底栏容器背景色；
 * - 卡片形态下的容器级点击消费（防止点卡片留白处穿透到底层退出遮罩，见 `界面层.md` §8.1 C）；
 * - 常态且高度稳定时的底栏占位高度实测上报（见 `界面层.md` §8.4 B/C）；
 * - `AnimatedContent` 形态切换过渡动画。
 */
@Composable
fun MorphingBottomBar(
    barMode: BarMode,
    morphState: BarMorphState,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    imeAware: Boolean = barMode == BarMode.Input,
    barAlpha: Float = 1f,
    modifier: Modifier = Modifier,
    content: @Composable (BarMode) -> Unit,
) {
    val colors = NongyuTheme.colors
    val barHeight = morphState.barHeight
    val barCorner = morphState.barCorner

    Box(
        modifier = modifier
            .navigationBarsPadding()
            // 输入态/聊天底栏才让键盘顶起底栏；其它形态不跟随（整页不动，只输入条上移）。
            .then(if (imeAware) Modifier.imePadding() else Modifier)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
            .fillMaxWidth()
            .height(barHeight)
            .graphicsLayer {
                alpha = barAlpha.coerceIn(0f, 1f)
                translationY = (1f - barAlpha.coerceIn(0f, 1f)) * size.height * 0.65f
            }
            // 详见 docs/specs/界面层.md §8.4 A 不能用 .alpha(navAlpha) 作用于整个容器
            .featheredEdge(colors.navBar.colorItem, barCorner)
            .clip(RoundedCornerShape(barCorner))
            .background(colors.navBar.colorContainer)
            // 详见 docs/specs/界面层.md §8.1 C 底栏容器自己消费点击（卡片外退出层不能接管）
            .then(
                if (barMode != BarMode.Normal && barMode != BarMode.Input && barMode != BarMode.Contextual) {
                    Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) { /* 只消费，不动作 */ }
                } else {
                    Modifier
                },
            )
            // 详见 docs/specs/界面层.md §8.4 B/C 上报底栏自身高度，只在常态 + 高度动画稳定时上报
            .onGloballyPositioned { coords ->
                morphState.onContainerHeightMeasured(barMode, coords.size.height.toFloat())
            },
    ) {
        AnimatedContent(
            targetState = barMode,
            transitionSpec = {
                (fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.96f))
                    .togetherWith(fadeOut(tween(120)))
            },
            label = "navMorph",
        ) { showing ->
            content(showing)
        }
    }
}
