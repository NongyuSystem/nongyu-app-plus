package com.nongyu.appplus.shell.overlay

import com.nongyu.appplus.shell.geometry.shellDp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nongyu.appplus.design.ModalScrim
import com.nongyu.appplus.shell.overlay.RulerState
import com.nongyu.appplus.timetable.data.weekOfTerm
import com.nongyu.appplus.timetable.logic.TimetableGeometry
import com.nongyu.appplus.timetable.ui.TimetableRuler
import com.nongyu.appplus.timetable.ui.rememberWaterTilt
import java.time.LocalDate

/**
 * 时间条与其拖拽遮罩（页面级 overlay）。
 *
 * 从 `MainShell` 原样搬出，行为未改。搬出的理由：定位数据（[RulerState]）、
 * 几何映射（`TimetableGeometry`）与「松手落在第几节」的换算都是自洽的一小块，
 * 与路由、底栏动画、命中层级无关。
 *
 * ⚠️ **声明顺序不能换**：调用方必须把它放在星云球之后、设置面板之前。
 * 遮板要盖住星云球（维护者要求），而时间条本体又要浮在遮板之上不被压暗。
 *
 * @param selectedTab 当前 Tab；只有课表页（索引 1）才渲染
 * @param rulerState 时间条状态（定位 / 拖动 / 遮罩）
 * @param uiScale 屏宽自适应系数
 * @param s 已乘 uiScale 的 dp 换算
 * @param onPickPeriod 松手：把「今天 / 第几节 / 第几周」交给日程表单
 */
@Composable
fun TimetableRulerOverlay(
    selectedTab: Int,
    rulerState: RulerState,
    uiScale: Float,
    onDragStateChange: (Boolean) -> Unit,
    onPickPeriod: (day: Int, period: Int, week: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current

    if (selectedTab == 1) {
        // 详见 docs/specs/界面层.md §8.5 D 位置必须用 TimetableGrid 上报的实测值
        val rulerTop = with(density) { rulerState.periodTopPx.toDp() }
        val rulerHeight = with(density) { rulerState.periodHeightPx.toDp() }
        // 课表几何映射：滑动时间 / 松手节次 / 流水位置全部走它，
        // 于是与右侧课程行严格对齐（密度不均匀：45 分钟一节课 vs 150 分钟午休）。
        val geometry = remember(rulerHeight) {
            TimetableGeometry.build(totalHeightDp = rulerHeight.value)
        }
        TimetableRuler(
            uiScale = uiScale,
            boxWidthRatio = 1f,
            waterFraction = geometry.fractionAtTime(rulerState.nowMinute),
            tiltDegrees = rememberWaterTilt(),
            onRelease = { fraction ->
                val period = geometry.periodAtFraction(fraction)
                val today = LocalDate.now()
                onPickPeriod(today.dayOfWeek.value - 1, period, weekOfTerm(today))
            },
            onDragStateChange = onDragStateChange,
            modifier = modifier
                .padding(top = rulerTop)
                .width(shellDp(8.dp))
                .height(if (rulerHeight.value > 0f) rulerHeight else 1.dp),
        )
    }
}

/**
 * 拖时间条时的全屏遮罩。
 *
 * ⚠️ **位置必须在星云球之后**：维护者要求遮板也要遮住星云球。
 * 时间条仍声明在它之后 → 时间条与时间文字浮在遮罩之上，不被压暗。
 */
@Composable
fun RulerScrim(visible: Boolean) {
    ModalScrim(visible = visible)
}
