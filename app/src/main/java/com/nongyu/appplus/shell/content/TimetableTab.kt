package com.nongyu.appplus.shell.content

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.nongyu.appplus.shell.intent.ClickIntent
import com.nongyu.appplus.shell.intent.currentOpenCard
import com.nongyu.appplus.shell.intent.resolveBlankSlotClick
import com.nongyu.appplus.shell.intent.resolveCourseClick
import com.nongyu.appplus.shell.state.BarMorphState
import com.nongyu.appplus.shell.state.CourseDetailState
import com.nongyu.appplus.shell.state.ScheduleFormState
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.timetable.ui.TimetableScreen

/**
 * 课表页（Tab 1）的内容与点击意图接线。
 *
 * 从 `MainShell` 原样搬出，行为一行未改。搬出的只是**接线**：
 * 规则住在 `shell/intent/CardIntent.kt`（有单测），页面本体住在 `timetable/ui/`。
 *
 * ⚠️ 两个入口语义**不同**，不要合并：
 * - 点课程盒子：课程卡开着 → 直接切卡（不要求点两次）
 * - 点空白格：课程卡开着 → 直接清空（立即，不走收拢动画）
 *
 * @param barMorph 底栏变形状态（提供常态占位高度，供课表底部避让）
 * @param settingsState 设置面板状态（齿轮旋转 / 接管 / 打开）
 * @param detailState 课程详情状态（读已删除课程集合）
 * @param scheduleForm 日程表单状态
 * @param hasDetailCourse 课程详情卡是否开着（决定「第一下点击只负责退出」）
 * @param reloadSignal 更新课表后的重载触发键
 */
@Composable
fun TimetableTab(
    barMorph: BarMorphState,
    settingsState: SettingsPanelState,
    detailState: CourseDetailState,
    scheduleForm: ScheduleFormState,
    hasDetailCourse: Boolean,
    reloadSignal: Int,
    gearRotation: Float,
    onSettings: () -> Unit,
    onGearCenterChange: (androidx.compose.ui.geometry.Offset?) -> Unit,
    onUpdateSchedule: () -> Unit,
    onOpenFromToolbar: (week: Int, day: Int) -> Unit,
    onToggleScheduleDetail: (id: String) -> Unit,
    onRulerDragStateChange: (Boolean) -> Unit,
    onPeriodColumnBounds: (top: Float, height: Float) -> Unit,
    onRulerFocusChange: (Float?) -> Unit,
    onIntent: (ClickIntent) -> Unit,
) {
    val openCard = currentOpenCard(
        addingSchedule = scheduleForm.adding,
        scheduleDetailId = scheduleForm.detailId,
        hasDetailCourse = hasDetailCourse,
    )

    TimetableScreen(
        navOccupiedPx = barMorph.navOccupiedHeightPx,
        reloadSignal = reloadSignal,
        deletedIds = detailState.deletedIds,
        schedules = scheduleForm.addedSchedules,
        onCourseClick = { course ->
            onIntent(resolveCourseClick(openCard, course))
        },
        onBlankSlotAdd = { day, period, week ->
            onIntent(resolveBlankSlotClick(openCard, day, period, week))
        },
        onSettings = onSettings,
        gearRotation = gearRotation,
        gearTakenOver = settingsState.takenOver,
        onGearCenterChange = onGearCenterChange,
        externalDayMode = settingsState.dayMode,
        onExternalDayModeChange = { settingsState.dayMode = it },
        onUpdateSchedule = onUpdateSchedule,
        onAddScheduleFromToolbar = onOpenFromToolbar,
        // 日程卡只有开/关两态（维护者：「只有开关两态，拉下去就是关了这个卡片」）：
        // 点卡或下拉横杠都是 toggle。
        onScheduleClick = { sc -> onToggleScheduleDetail(sc.id) },
        onRulerDragStateChange = onRulerDragStateChange,
        onPeriodColumnBounds = onPeriodColumnBounds,
        onRulerFocusChange = onRulerFocusChange,
    )
}

/**
 * 输入态的全屏「点哪都退出」覆盖层。
 *
 * 【输入态】维护者定义「除输入框外所有区域都是空白」。
 * 所以这层必须盖在课表**之上**，连课程盒子一起覆盖 —— 点哪都退出。
 * 输入框在底栏里、声明更靠后，它自己的 BasicTextField 会消费点击，不受影响。
 */
@Composable
fun InputScrim(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x14000000))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { onDismiss() },
    )
}

/**
 * 卡片外退出层（全屏 + **声明在底栏之前**）。
 *
 * 详见 `docs/specs/界面层.md` §8.1 B。实现依赖 Compose「后声明的先命中」：
 * 这层全屏但声明在底栏之前，而卡片本体住在底栏里，于是
 * - 落在卡片上 → 底栏先命中 → 这层收不到 → 卡片内部不退出 ✅
 * - 落在其余区域 → 只有这层能接 → 退出 ✅
 *
 * **前两版都不对**：放整屏最顶（底栏之后）会连卡片内部一起吃掉；
 * 干脆不放则卡片外无处接收点击（点了没反应）。
 *
 * @param onDismiss null 表示当前形态不需要这层（Normal / Input）
 */
@Composable
fun CardDismissLayer(onDismiss: (() -> Unit)?) {
    if (onDismiss != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) { onDismiss() },
        )
    }
}
