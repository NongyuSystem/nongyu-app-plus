package com.nongyu.appplus.shell.content

import androidx.compose.runtime.Composable
import com.nongyu.appplus.academic.ui.AcademicCourseListScreen
import com.nongyu.appplus.academic.ui.AcademicCourseSelectionScreen
import com.nongyu.appplus.academic.ui.AcademicEvaluationFormScreen
import com.nongyu.appplus.academic.ui.AcademicEvaluationScreen
import com.nongyu.appplus.academic.ui.AcademicHomeScreen
import com.nongyu.appplus.school.ui.DayBoarderApplyScreen
import com.nongyu.appplus.school.ui.DayBoarderDetailScreen
import com.nongyu.appplus.school.ui.DayBoarderListScreen
import com.nongyu.appplus.school.ui.FileQueryDetailScreen
import com.nongyu.appplus.school.ui.FileQueryListScreen
import com.nongyu.appplus.school.ui.LeaveApplyScreen
import com.nongyu.appplus.school.ui.LeaveDetailScreen
import com.nongyu.appplus.school.ui.LeaveListScreen
import com.nongyu.appplus.school.ui.ReturnCheckinDetailScreen
import com.nongyu.appplus.school.ui.ReturnCheckinListScreen
import com.nongyu.appplus.shell.model.Page
import com.nongyu.appplus.shell.state.PageNavigator

/**
 * 学务工作台独立根页面路由宿主（从 `MainShell` 拆出，纯分发无额外状态）。
 */
@Composable
fun AcademicHost(
    page: Page?,
    isNight: Boolean,
    uiScale: Float,
) {
    when (page) {
        is Page.Academic -> AcademicHomeScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.Courses -> AcademicCourseListScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.AcademicSub.CourseSelection -> AcademicCourseSelectionScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.Evaluation -> AcademicEvaluationScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.EvaluationForm -> AcademicEvaluationFormScreen(
            bh = page.bh,
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.AcademicSub.ReturnCheckin -> ReturnCheckinListScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.ReturnCheckinDetail -> ReturnCheckinDetailScreen(
            uuid = page.uuid,
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.AcademicSub.FileQuery -> FileQueryListScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.FileQueryDetail -> FileQueryDetailScreen(
            uuid = page.uuid,
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.Leave -> LeaveListScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.LeaveApply -> LeaveApplyScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.AcademicSub.LeaveDetail -> LeaveDetailScreen(
            uuid = page.uuid,
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.AcademicSub.DayBoarder -> DayBoarderListScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
        )
        is Page.AcademicSub.DayBoarderApply -> DayBoarderApplyScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.AcademicSub.DayBoarderDetail -> DayBoarderDetailScreen(
            uuid = page.uuid,
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        else -> Unit
    }
}
