package com.nongyu.appplus.shell.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.nongyu.appplus.shell.state.CourseDetailState
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.ui.classDaysOf

/**
 * 课程详情卡引出的三个子窗体（地点编辑 / 周次编辑 / 地点导航）的**开关编排**。
 *
 * 从 `MainShell` 原样搬出，行为一行未改。三个窗体的参数布线住在
 * [CourseLocationEditDialog] / [CourseWeekEditDialog] / [CourseLocationNavDialog]，
 * 地点回落链只在这里算一次（`locDay ?: locGeneral ?: course.room`）。
 *
 * @param course 当前详情课程；null 时三个窗体都不画
 * @param showLocationEdit / showLocationNav / showWeekEdit 三个开关
 * @param onDismissX 各自的关闭回调
 */
@Composable
fun CourseDialogHost(
    course: CourseEntry?,
    detailState: CourseDetailState,
    uiScale: Float,
    showLocationEdit: Boolean,
    showWeekEdit: Boolean,
    showLocationNav: Boolean,
    onDismissLocationEdit: () -> Unit,
    onDismissWeekEdit: () -> Unit,
    onDismissLocationNav: () -> Unit,
) {
    if (course == null) return

    // 地点回落链：今日覆盖 → 通用覆盖 → 课程自带教室
    val location = currentLocationOf(detailState.locDay, detailState.locGeneral, course)
    val classDays = remember(course.id) { classDaysOf(course) }

    if (showLocationEdit) {
        CourseLocationEditDialog(
            course = course,
            currentLocation = location,
            uiScale = uiScale,
            classDays = classDays,
            onConfirm = { newLocation, days -> detailState.onLocationConfirm(newLocation, days) },
            onDismiss = onDismissLocationEdit,
        )
    }
    if (showWeekEdit) {
        CourseWeekEditDialog(
            course = course,
            uiScale = uiScale,
            classDays = classDays,
            initialExceptions = detailState.exceptionIsoDays.mapNotNull {
                runCatching { java.time.LocalDate.parse(it) }.getOrNull()
            }.toSet(),
            onConfirm = { days -> detailState.onWeekConfirm(days) },
            onDismiss = onDismissWeekEdit,
        )
    }
    if (showLocationNav) {
        CourseLocationNavDialog(
            course = course,
            location = location,
            uiScale = uiScale,
            onDismiss = onDismissLocationNav,
        )
    }
}
