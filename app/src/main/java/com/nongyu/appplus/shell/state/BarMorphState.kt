package com.nongyu.appplus.shell.state

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nongyu.appplus.shell.geometry.BarMetrics
import com.nongyu.appplus.shell.geometry.DetailSnap
import com.nongyu.appplus.shell.geometry.barTargetHeight
import com.nongyu.appplus.shell.geometry.snapDetailStage
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.model.DetailStage

/**
 * 底部导航栏**原地变形**的状态与高度/圆角动画持有者。
 *
 * 从 `MainShell` 抽离解耦，供课表页（课程详情卡 / 添加日程 / 日程明细）与
 * 个人主页（画像字段详情卡）等所有需要「底栏原地变形」的场景复用。
 *
 * ## 收拢在这里的核心不变量（详见 `docs/specs/界面层.md` §8.2 & §8.4）
 * 1. **显式 `Animatable` 双路径**：拖拽期 `snapTo`（零延迟纯跟手），
 *    松手吸附 / 打开 / 退出收拢 `animateTo(spring)`（有弹性过渡），互不吞动画。
 * 2. **`isDragging` 独立于 `dragDp`**：松手同帧两者都变，独立布尔值避免松手那帧被当成拖拽态。
 * 3. **退出先收拢高度、动画跑完再回调清空业务对象**（`isCollapsing`）：
 *    避免 `AnimatedContent` 当帧直接把内容切回导航栏、吞掉收拢动画。
 * 4. **占位高度只在「常态 + 高度已稳定在 `navHeight`」时上报**（[onContainerHeightMeasured]），
 *    防止退出动画途中逐帧推动上层页面造成抖动。
 */
@Stable
class BarMorphState internal constructor(
    val barMetrics: BarMetrics,
    val navHeight: Dp,
) {
    /** 详情卡档位（简介 / 详情 / 详情+删除）。每次新打开详情卡时复位为 [DetailStage.Brief]。 */
    var detailStage by mutableStateOf(DetailStage.Brief)
        internal set

    /** 拖拽横杠时的实时高度偏移（dp，正值 = 往上拉高）。松手后清零，由弹簧动画接管。 */
    var detailDragDp by mutableFloatStateOf(0f)
        internal set

    /** 是否正在拖拽横杠（独立于 [detailDragDp]）。 */
    var isDragging by mutableStateOf(false)
        internal set

    /** 是否处于退出收拢动画途中（目标高度回落到 [navHeight]，动画走完后清空详情数据）。 */
    var isCollapsing by mutableStateOf(false)
        internal set

    /** 常态下实测的底栏自身占位高度（px），供内容区底部避让。 */
    var navOccupiedHeightPx by mutableStateOf<Float?>(null)
        internal set

    /** 当前帧底栏的实时高度（Dp）。 */
    var barHeight by mutableStateOf(navHeight)
        internal set

    /** 当前帧底栏的实时圆角（Dp）。 */
    var barCorner by mutableStateOf(navHeight)
        internal set

    /** 动态实测的简介态目标高度（null 时回落 [barMetrics.brief]）。 */
    var dynamicBriefHeight by mutableStateOf<Dp?>(null)
        internal set

    /** 动态实测的详情态目标高度（null 时回落 [barMetrics.full]）。 */
    var dynamicFullHeight by mutableStateOf<Dp?>(null)
        internal set

    /** 动态实测的添加日程表单高度（null 时回落 [barMetrics.addSchedule]）。 */
    var dynamicAddScheduleHeight by mutableStateOf<Dp?>(null)
        internal set

    /** 动态实测的日程明细卡高度（null 时回落 [barMetrics.scheduleDetail]）。 */
    var dynamicScheduleDetailHeight by mutableStateOf<Dp?>(null)
        internal set

    /** 允许卡片上升的最大高度（由壳按屏幕可用高度注入）。 */
    var maxCardHeight by mutableStateOf(560.dp)
        internal set

    /**
     * 简介态 → 详情态的归一化展开进度（`0f..1f`）。
     * 内容层据此驱动「简介胶囊淡出 + 详情 K-V 滑入」的分帧插值。
     */
    var expandProgress by mutableFloatStateOf(0f)
        internal set

    /** 打开新的详情目标时复位到简介态。 */
    fun resetToBrief() {
        detailStage = DetailStage.Brief
        detailDragDp = 0f
        isDragging = false
        isCollapsing = false
        dynamicBriefHeight = null
        dynamicFullHeight = null
    }

    /** 由详情卡内容实测后上报简介态/详情态自然高度；拖拽中冻结，避免拖动期高度变化导致横杠抖动。 */
    fun updateDynamicHeights(briefDp: Dp?, fullDp: Dp?) {
        if (isDragging || isCollapsing) return
        if (briefDp != null && dynamicBriefHeight == null) {
            val clampedBrief = briefDp.value.coerceIn(navHeight.value, maxCardHeight.value).dp
            dynamicBriefHeight = clampedBrief
        }
        if (fullDp != null && dynamicFullHeight == null) {
            val minFull = (dynamicBriefHeight ?: barMetrics.brief).value
            val maxFull = maxCardHeight.value.coerceAtLeast(minFull)
            val clampedFull = fullDp.value.coerceIn(minFull, maxFull).dp
            dynamicFullHeight = clampedFull
        }
    }

    /** 由添加日程表单实测自然高度后上报（允许随模式切换动态伸缩，上限 maxCardHeight）。 */
    fun updateAddScheduleHeight(heightDp: Dp) {
        if (isCollapsing) return
        val clamped = heightDp.value.coerceIn(navHeight.value, maxCardHeight.value).dp
        dynamicAddScheduleHeight = clamped
    }

    /** 由日程明细卡实测自然高度后上报（允许随模式切换/编辑动态伸缩，上限 maxCardHeight）。 */
    fun updateScheduleDetailHeight(heightDp: Dp) {
        if (isCollapsing) return
        val clamped = heightDp.value.coerceIn(navHeight.value, maxCardHeight.value).dp
        dynamicScheduleDetailHeight = clamped
    }

    /** 当前生效的各档高度（优先使用已锁定的动态实测高度，否则回落 [barMetrics]）。 */
    internal fun effectiveMetrics(): BarMetrics {
        val effectiveBrief = dynamicBriefHeight ?: barMetrics.brief
        val effectiveFull = dynamicFullHeight ?: barMetrics.full
        val effectiveFullDelete = if (dynamicFullHeight != null) {
            (effectiveFull.value + 44f).coerceAtMost(maxCardHeight.value.coerceAtLeast(effectiveFull.value)).dp
        } else {
            barMetrics.fullDelete
        }
        return barMetrics.copy(
            brief = effectiveBrief,
            full = effectiveFull,
            fullDelete = effectiveFullDelete,
            addSchedule = dynamicAddScheduleHeight ?: barMetrics.addSchedule,
            scheduleDetail = dynamicScheduleDetailHeight ?: barMetrics.scheduleDetail,
        )
    }

    /** 触发统一的退出收拢动画（点空白、拖到底、返回键均调用此方法）。 */
    fun requestCollapse(hasActiveDetail: Boolean) {
        if (hasActiveDetail && !isCollapsing) {
            isCollapsing = true
        }
    }

    /** 横杠开始拖拽。 */
    fun onDragStart() {
        isDragging = true
    }

    /** 横杠拖拽增量（dp，正值 = 向上拉高）。 */
    fun onDragDelta(deltaDp: Float) {
        detailDragDp += deltaDp
    }

    /**
     * 横杠松手吸附。
     *
     * @param allowDeleteStage 是否允许进入第三档 [DetailStage.FullDelete]
     *   （课表课程详情为 `true`，个人主页画像字段详情等两档卡片为 `false`）。
     */
    fun onDragEnd(allowDeleteStage: Boolean = true) {
        when (val snap = snapDetailStage(detailStage, detailDragDp, effectiveMetrics())) {
            DetailSnap.Collapse -> isCollapsing = true
            is DetailSnap.To -> {
                detailStage = if (!allowDeleteStage && snap.stage == DetailStage.FullDelete) {
                    DetailStage.Full
                } else {
                    snap.stage
                }
            }
        }
        detailDragDp = 0f
        isDragging = false
    }

    /**
     * 底栏容器 `onGloballyPositioned` 上报：仅在常态且高度动画已稳定到 [navHeight] 时更新占位高度。
     */
    fun onContainerHeightMeasured(barMode: BarMode, measuredHeightPx: Float) {
        if (barMode == BarMode.Normal && barHeight == navHeight) {
            if (measuredHeightPx > 0f && measuredHeightPx != navOccupiedHeightPx) {
                navOccupiedHeightPx = measuredHeightPx
            }
        }
    }
}

/**
 * 记住并驱动底部导航栏变形状态 [BarMorphState]。
 *
 * @param barMode 当前底栏形态（由 `deriveBarMode` 推导）
 * @param detailKey 当前正在展示的详情对象唯一键（如 `detailCourse?.id` 或 `detailField?.key`）；
 *   非 null 且变化时自动复位到简介态
 * @param navHeight 常态导航栏高度（已乘 `uiScale`）
 * @param navCorner 常态导航栏圆角（已乘 `uiScale`）
 * @param cardCorner 卡片形态（Detail / AddSchedule / ScheduleDetail）圆角（已乘 `uiScale`）
 * @param barMetrics 各形态基础高度配置
 * @param onCollapseFinished 收拢动画走完后的回调（在此处真正清空 `detailCourse` / `detailField`）
 */
@Composable
fun rememberBarMorphState(
    barMode: BarMode,
    detailKey: Any?,
    navHeight: Dp,
    navCorner: Dp,
    cardCorner: Dp,
    barMetrics: BarMetrics,
    maxCardHeight: Dp = 560.dp,
    contextualHeightOverride: Dp? = null,
    onCollapseFinished: () -> Unit,
): BarMorphState {
    val density = LocalDensity.current
    val state = remember(barMetrics, navHeight) {
        BarMorphState(barMetrics = barMetrics, navHeight = navHeight)
    }
    state.maxCardHeight = maxCardHeight

    // 打开或切换详情目标时自动复位到简介态
    LaunchedEffect(detailKey) {
        if (detailKey != null) {
            state.resetToBrief()
        }
    }

    LaunchedEffect(barMode) {
        if (barMode != BarMode.AddSchedule) state.dynamicAddScheduleHeight = null
        if (barMode != BarMode.ScheduleDetail) state.dynamicScheduleDetailHeight = null
    }

    val effectiveMetrics = state.effectiveMetrics()
    val effectiveBrief = effectiveMetrics.brief
    val effectiveFull = effectiveMetrics.full
    val effectiveAddSchedule = effectiveMetrics.addSchedule
    val effectiveScheduleDetail = effectiveMetrics.scheduleDetail

    val targetDetailHeight = barTargetHeight(
        barMode = barMode,
        isCollapsing = state.isCollapsing,
        detailStage = state.detailStage,
        dragDp = state.detailDragDp,
        metrics = effectiveMetrics,
        navHeight = navHeight,
        contextualOverride = contextualHeightOverride,
    )

    val targetPx = with(density) { targetDetailHeight.toPx() }
    val barHeightPx = remember { Animatable(with(density) { navHeight.toPx() }) }

    // 形态切换 / 吸附 / 退出收拢：走弹簧动画（拖拽中除外；不把 targetPx 放进 key，避免拖动中触发动画回弹）
    LaunchedEffect(
        barMode,
        state.isCollapsing,
        state.detailStage,
        state.isDragging,
        effectiveBrief,
        effectiveFull,
        effectiveAddSchedule,
        effectiveScheduleDetail,
        contextualHeightOverride,
    ) {
        if (!state.isDragging) {
            barHeightPx.animateTo(
                targetValue = targetPx,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            if (state.isCollapsing) {
                onCollapseFinished()
                state.isCollapsing = false
            }
        }
    }

    // 拖拽中零延迟跟手
    LaunchedEffect(targetPx, state.isDragging) {
        if (state.isDragging) {
            barHeightPx.snapTo(targetPx)
        }
    }

    state.barHeight = with(density) { barHeightPx.value.toDp() }
    state.expandProgress = with(density) {
        val briefPx = effectiveBrief.toPx()
        val fullPx = effectiveFull.toPx().coerceAtLeast(briefPx + 1f)
        ((barHeightPx.value - briefPx) / (fullPx - briefPx)).coerceIn(0f, 1f)
    }

    val animatedCorner by animateDpAsState(
        targetValue = when (barMode) {
            BarMode.Detail, BarMode.AddSchedule, BarMode.ScheduleDetail -> cardCorner
            BarMode.Input, BarMode.Normal, BarMode.Contextual -> navCorner
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "barCorner",
    )
    state.barCorner = animatedCorner

    return state
}
