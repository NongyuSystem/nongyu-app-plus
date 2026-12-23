package com.nongyu.appplus.shell.content

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import com.nongyu.appplus.shell.intent.ClickIntent
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.model.DismissTarget
import com.nongyu.appplus.shell.model.dismissTargetOf
import com.nongyu.appplus.shell.model.isTimetableCardExpanded
import com.nongyu.appplus.shell.overlay.RulerState
import com.nongyu.appplus.shell.state.BarMorphState
import com.nongyu.appplus.shell.state.CourseDetailState
import com.nongyu.appplus.shell.state.ScheduleFormState
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.timetable.model.CourseEntry

/**
 * 内容区：课表 / 个人两个页面 + 卡片外退出层 + 输入态覆盖层。
 *
 * 从 `MainShell` 原样搬出，行为一行未改。搬出的只是**内容区这一个 `Box`** 的四个孩子；
 * 它们在壳里的位置（底栏之前）由调用方保证，见 `界面层.md` §8.1 B。
 *
 * ⚠️ 孩子顺序不能换：
 * 1. [CardDismissLayer] 全屏但必须声明在任何页面之前（先声明 = 后命中）
 * 2. 页面本体
 * 3. 输入态覆盖层必须盖在页面**之上**（连课程盒子一起覆盖，点哪都退出）
 */
@Composable
fun ShellContentArea(
    selectedTab: Int,
    barMode: BarMode,
    rulerState: RulerState,
    detailCourse: CourseEntry?,
    detailState: CourseDetailState,
    scheduleForm: ScheduleFormState,
    barMorph: BarMorphState,
    settingsState: SettingsPanelState,
    reloadSignal: Int,
    gearRotation: Float,
    onDismissMorphedBar: () -> Unit,
    onSettings: () -> Unit,
    onGearCenterChange: (Offset?) -> Unit,
    onUpdateSchedule: () -> Unit,
    onOpenFromToolbar: (week: Int, day: Int) -> Unit,
    onToggleScheduleDetail: (id: String) -> Unit,
    onPeriodColumnBounds: (top: Float, height: Float) -> Unit,
    onIntent: (ClickIntent) -> Unit,
    onExitInputMode: () -> Unit,
    /** 全部 Tab（Tab 0）：农屿迷你生态星球首页。 */
    allTab: @Composable () -> Unit = {},
    explore: @Composable () -> Unit = {},
    profile: @Composable () -> Unit,
    /** 二课活动根页面（全屏覆盖，独立于 Tab）；null = 不覆盖。 */
    secondClass: @Composable () -> Unit = {},
    /** 课程学习平台根页面（全屏覆盖，独立于 Tab，仅深链进入）。 */
    learningPlatform: @Composable () -> Unit = {},
    /** 农屿迷你生态星球根页面（全屏覆盖，独立于 Tab）。 */
    island: @Composable () -> Unit = {},
    /** 学务工作台根页面（全屏覆盖，独立于 Tab）。 */
    academic: @Composable () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // 量出本 Box 在整窗里的纵向偏移（= 全局 systemBars 避让吃掉的顶部高度）。
            .onGloballyPositioned { coords ->
                rulerState.onRootOffset(coords.localToRoot(Offset.Zero).y)
            },
    ) {
        // 详见 §8.1 B：卡片外退出层必须是「全屏 + 声明在底栏之前」
        CardDismissLayer(
            onDismiss = when (dismissTargetOf(barMode)) {
                DismissTarget.Detail,
                DismissTarget.ScheduleDetail,
                DismissTarget.AddSchedule -> onDismissMorphedBar
                DismissTarget.None -> null
            },
        )

        // allTab 常驻槽位：由调用方控制懒挂载与冻结显隐（切走不销毁 Filament 引擎与模型，避免切回黑屏闪烁）
        allTab()

        if (selectedTab == 1) {
            TimetableTab(
                barMorph = barMorph,
                settingsState = settingsState,
                detailState = detailState,
                scheduleForm = scheduleForm,
                hasDetailCourse = detailCourse != null,
                isBarMorphed = barMode.isTimetableCardExpanded(),
                reloadSignal = reloadSignal,
                gearRotation = gearRotation,
                onDismissMorphedBar = onDismissMorphedBar,
                onSettings = onSettings,
                onGearCenterChange = onGearCenterChange,
                onUpdateSchedule = onUpdateSchedule,
                onOpenFromToolbar = onOpenFromToolbar,
                onToggleScheduleDetail = onToggleScheduleDetail,
                onRulerDragStateChange = { rulerState.dragging = it },
                onPeriodColumnBounds = onPeriodColumnBounds,
                onGridScrollOffsetChange = { rulerState.gridScrollOffsetPx = it },
                onRulerFocusChange = { rulerState.focus = it },
                onIntent = onIntent,
            )
        }

        if (selectedTab == 2) {
            explore()
        }

        if (selectedTab == 3) {
            profile()
        }

        // 二课活动根页面：全屏覆盖在 Tab 内容之上（有自己的返回栈页面码）
        secondClass()

        // 课程学习平台根页面：全屏覆盖在 Tab 内容之上（当前仅深链进入）
        learningPlatform()

        // 农屿迷你生态星球根页面：全屏覆盖在 Tab 内容之上
        island()

        // 学务工作台根页面：全屏覆盖在 Tab 内容之上
        academic()

        // 【输入态】除输入框外所有区域都是空白：盖在课表之上，点哪都退出。
        if (barMode == BarMode.Input) {
            InputScrim(onDismiss = onExitInputMode)
        }
    }
}
