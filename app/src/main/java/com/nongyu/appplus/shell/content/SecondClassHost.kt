package com.nongyu.appplus.shell.content

import androidx.compose.runtime.Composable
import com.nongyu.appplus.secondclass.ui.SecondClassActionsScreen
import com.nongyu.appplus.secondclass.ui.SecondClassActivityDetailSheet
import com.nongyu.appplus.secondclass.ui.SecondClassActivityListSheet
import com.nongyu.appplus.secondclass.ui.SecondClassCollectScreen
import com.nongyu.appplus.secondclass.ui.SecondClassCreditsScreen
import com.nongyu.appplus.secondclass.ui.SecondClassHomeScreen
import com.nongyu.appplus.secondclass.ui.SecondClassHonestyScreen
import com.nongyu.appplus.secondclass.ui.SecondClassOverviewScreen
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.Page
import com.nongyu.appplus.shell.state.PageNavigator

/**
 * 二课独立根页面路由宿主（从 `MainShell` 拆出，纯分发无额外状态）。
 */
@Composable
fun SecondClassHost(
    page: Page?,
    isNight: Boolean,
    uiScale: Float,
) {
    when (page) {
        is Page.SecondClassSub.Overview -> SecondClassOverviewScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenDetail = { actId ->
                PageNavigator.navigateTo(AppPageId.secondClassActivityDetail(actId))
            },
        )
        is Page.SecondClassSub.MyActivities -> SecondClassActivityListSheet(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenDetail = { actId ->
                PageNavigator.navigateTo(AppPageId.secondClassActivityDetail(actId))
            },
        )
        is Page.SecondClassSub.Credits -> SecondClassCreditsScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.SecondClassSub.Collect -> SecondClassCollectScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenDetail = { actId ->
                PageNavigator.navigateTo(AppPageId.secondClassActivityDetail(actId))
            },
        )
        is Page.SecondClassSub.Honesty -> SecondClassHonestyScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.SecondClassSub.Actions -> SecondClassActionsScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.SecondClassSub.Detail -> SecondClassActivityDetailSheet(
            actId = page.actId.orEmpty(),
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
        )
        is Page.SecondClass -> SecondClassHomeScreen(
            visible = true,
            isNight = isNight,
            uiScale = uiScale,
            onDismiss = { PageNavigator.goBack() },
            onOpenPage = { pageId -> PageNavigator.navigateTo(pageId) },
            onOpenDetail = { actId ->
                PageNavigator.navigateTo(AppPageId.secondClassActivityDetail(actId))
            },
        )
        else -> Unit
    }
}
