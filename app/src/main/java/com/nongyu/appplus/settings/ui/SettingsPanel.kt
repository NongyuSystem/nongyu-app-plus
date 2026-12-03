package com.nongyu.appplus.settings.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.settings.logic.GearHandoff
import com.nongyu.appplus.settings.model.SettingsContent
import com.nongyu.appplus.settings.model.SettingsEntryKey
import com.nongyu.appplus.settings.model.SettingsSectionKey

/**
 * 全局设置面板（课表工具条的齿轮入口）。
 *
 * ## 动效（维护者 2026-11-16 定稿）
 *
 * 1. **点齿轮**：齿轮旋转，面板从**右侧滑入**；
 * 2. **停位**：面板**贴屏幕右边缘**，宽占 90%，露出的是左侧 10% 空白
 *    （维护者 2026-11-17 纠正：空位在左，不在右）；
 * 3. **齿轮跟随**：面板滑到「完全包含齿轮」之后，齿轮**克隆一份到顶层**随面板移动，
 *    最终落在面板标题行左端；工具条原按钮留着不动（此时已被面板盖住）；
 * 4. **遮板**：面板之外的区域压暗；**点遮板按反向动画退回**；
 * 5. **关闭**：右上角 X 或点遮板，都走反向动画。
 *
 * ## 为什么齿轮要克隆
 *
 * 齿轮原本在工具条 `Row` 里，位置由布局决定、被父容器裁剪。要它在面板移动中
 * 保持可见并跟着走，只能画在最上层并手动定位——直接移动原按钮会破坏工具条布局。
 *
 * ## 扩展位
 *
 * 面板只消费 [SettingsContent]，不关心分区来自哪个模块。
 * 新增设置改 `settings/logic/SettingsBuilders.kt` 即可，本文件不用动。
 *
 * @param progress 滑入进度 0..1（0=完全在屏幕外，1=到位），由外部动画驱动
 * @param gearCenterPx 齿轮中心相对**屏幕**左上角的像素坐标；null = 降级为不做跟随
 * @param gearRotation 齿轮旋转角度（度）
 */
@Composable
fun SettingsPanel(
    content: SettingsContent,
    sectionKey: SettingsSectionKey,
    uiScale: Float,
    gearSize: Dp,
    gearCenterPx: Offset?,
    gearRotation: Float,
    progress: Float,
    onDismiss: () -> Unit,
    onOpenFullSettings: () -> Unit = {},
    /** 齿轮是否已被克隆体接管（回报给工具条决定原图标显隐）。 */
    onGearTakenOverChange: (Boolean) -> Unit = {},
    onEntryClick: (SettingsEntryKey) -> Unit,
    onChoiceSelected: (SettingsEntryKey, Int) -> Unit,
    /** 当前子页（非 null 时右侧内容区换成子页内容，与「关于农屿」分区切换一致）。 */
    activeSubpage: com.nongyu.appplus.settings.ui.SettingsSubpage? = null,
    settingsState: com.nongyu.appplus.shell.state.SettingsPanelState? = null,
    onDismissSubpage: () -> Unit = {},
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp

    if (progress <= 0f) return

    BackHandler(enabled = progress > 0f, onBack = onDismiss)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val screenWPx = constraints.maxWidth.toFloat()

        // 宽度与个人设置页右侧内容区完全一致：左留 20dp+82dp+12dp=114dp，右留 20dp
        val startMarginDp = 114.dp
        val endMarginDp = 20.dp
        val shownLeftPx = with(density) { startMarginDp.toPx() }.coerceAtMost(screenWPx * 0.4f)
        val panelWidthPx = (screenWPx - shownLeftPx).coerceAtLeast(1f)
        val leftPx = shownLeftPx + panelWidthPx * (1f - progress)
        val closeSize = s(22.dp)
        val topGap = 10.dp
        val bottomClearance = 106.dp
        val cardHorizPad = 16.dp
        val cardVertPad = 14.dp
        val cardBg = colors.surface.colorCard
        val cardBorder = colors.surface.colorOutline

        // 挡板：只压暗本层背后的页面内容（因为本浮层位于底栏与星云球之下）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA * progress))
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onDismiss,
                ),
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (leftPx / density.density).dp)
                .width((panelWidthPx / density.density).dp)
                .fillMaxHeight()
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = endMarginDp, bottom = bottomClearance),
            ) {
                Spacer(modifier = Modifier.height(topGap))

                // 头部圆角矩形：齿轮图标 + 文字「设置」+ 关闭 X，宽度与下方内容区对齐
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                        .clickable(enabled = false) {}
                        .padding(horizontal = cardHorizPad, vertical = cardVertPad)
                        .heightIn(min = maxOf(gearSize, closeSize)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(gearSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (gearCenterPx == null) {
                            Icon(
                                painter = painterResource(R.drawable.ic_toolbar_settings),
                                contentDescription = null,
                                tint = colors.brand.colorBrand,
                                modifier = Modifier
                                    .size(gearSize)
                                    .rotate(gearRotation),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(s(10.dp)))
                    Text(
                        text = "设置",
                        color = colors.surface.colorText,
                        fontSize = (18f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(lineHeight = (18f * uiScale).sp),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(s(28.dp))
                            .clip(RoundedCornerShape(s(8.dp)))
                            .clickable(onClick = onOpenFullSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings_expand),
                            contentDescription = "打开完整设置页",
                            tint = colors.surface.colorTextSecondary,
                            modifier = Modifier.size(s(18.dp)),
                        )
                    }
                    Spacer(modifier = Modifier.width(s(8.dp)))
                    CloseCross(
                        size = closeSize,
                        tint = colors.surface.colorTextSecondary,
                        onClick = onDismiss,
                        uiScale = uiScale,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 内容区圆角矩形：与个人页「设置」右侧内容卡片完全一致，高度延伸至底栏上方
                UnifiedSettingsContent(
                    content = content,
                    showNavigationRail = false,
                    onlySectionKey = sectionKey,
                    uiScale = uiScale,
                    onEntryClick = onEntryClick,
                    onChoiceSelected = onChoiceSelected,
                    activeSubpage = activeSubpage,
                    settingsState = settingsState,
                    onDismissSubpage = onDismissSubpage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable(enabled = false) {},
                )
            }
        }

        val startCenter = gearCenterPx
        if (startCenter != null) {
            val topGapPx = topGap.value * density.density
            val cardHorizPx = cardHorizPad.value * density.density
            val cardVertPx = cardVertPad.value * density.density
            val gearPx = gearSize.value * density.density
            val rowHeightPx = maxOf(gearPx, closeSize.value * density.density)
            // 终点：头部圆角矩形内左侧齿轮格的精确中心
            val endCenterX = leftPx + cardHorizPx + gearPx / 2f
            val endCenterY = topGapPx + cardVertPx + rowHeightPx / 2f

            // 交接判定与本文件外的工具条**共用同一个纯函数**（GearHandoff），
            // 因此「这里出现克隆体」与「原图标消失」严格同帧，不会重叠也不会空隙。
            val takenOver = GearHandoff.isTakenOver(leftPx, startCenter.x)
            // 组合期不能写外部状态，放到副作用里；状态没变化时 Compose 不会重复触发
            androidx.compose.runtime.SideEffect {
                onGearTakenOverChange(takenOver)
            }

            if (takenOver) {
                // 接管后从原位平滑移动到标题行；travel 在接管瞬间为 0，故不会跳变
                val travel = GearHandoff.travelProgress(leftPx, startCenter.x, gearPx)
                val cx = startCenter.x + (endCenterX - startCenter.x) * travel
                val cy = startCenter.y + (endCenterY - startCenter.y) * travel

                Box(
                    modifier = Modifier
                        .offset(
                            x = ((cx - gearPx / 2f) / density.density).dp,
                            y = ((cy - gearPx / 2f) / density.density).dp,
                        )
                        .size(gearSize)
                        .rotate(gearRotation),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_toolbar_settings),
                        contentDescription = null,
                        tint = colors.brand.colorBrand,
                        modifier = Modifier.size(gearSize),
                    )
                }
            }
        }
    }
}

/** 遮板不透明度上限（仅压暗背后页面内容，不压暗导航栏）。 */
private const val SCRIM_ALPHA = 0.35f

/** 打开/关闭动画时长（毫秒）。 */
const val SETTINGS_ANIM_MILLIS = 340

/** 齿轮旋转角度（度）。 */
const val SETTINGS_GEAR_DEGREES = 90f

/** 创建面板的开合动画 spec（打开与关闭共用，保证对称）。 */
internal fun settingsTween() = tween<Float>(
    durationMillis = SETTINGS_ANIM_MILLIS,
    easing = FastOutSlowInEasing,
)

/** 右上角关闭 X（自绘，零依赖）。 */
@Composable
internal fun CloseCross(size: Dp, tint: Color, onClick: () -> Unit, uiScale: Float) {
    Canvas(
        modifier = Modifier
            .size(size)
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = onClick,
            ),
    ) {
        val p = this.size.minDimension
        val inset = p * 0.18f
        val sw = p * 0.11f
        drawLine(tint, Offset(inset, inset), Offset(p - inset, p - inset), sw, StrokeCap.Round)
        drawLine(tint, Offset(p - inset, inset), Offset(inset, p - inset), sw, StrokeCap.Round)
    }
}

/** 指向右的小箭头（动作项）。 */
@Composable
private fun ChevronRight(size: Dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.13f
        drawLine(tint, Offset(w * 0.35f, h * 0.2f), Offset(w * 0.68f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.68f, h * 0.5f), Offset(w * 0.35f, h * 0.8f), sw, StrokeCap.Round)
    }
}
