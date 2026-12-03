package com.nongyu.appplus.profile.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.settings.ui.UnifiedSettingsContent
import com.nongyu.appplus.settings.ui.rememberUnifiedSettingsController
import com.nongyu.appplus.shell.state.SettingsPanelState

/**
 * 第 13 步：个人主页「设置」二级子页面。
 *
 * 层级与「关于农屿」一致（复用 ProfileSubpageScaffold，位于底部导航栏之下），
 * 左侧竖排导航栏 + 右侧内容区，底层数据与操作与课程表设置共用 UnifiedSettingsContent。
 */
@Composable
fun ProfileSettingsSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    settingsState: SettingsPanelState,
    profileSnapshot: ProfileSnapshot?,
    onUpdateSchedule: () -> Unit,
    onDismiss: () -> Unit,
    requestedSectionName: String? = null,
    onSubpageChange: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val controller = rememberUnifiedSettingsController(
        active = visible,
        settingsState = settingsState,
        profileSnapshot = profileSnapshot,
        uiScale = uiScale,
        onUpdateSchedule = onUpdateSchedule,
        onDismissHost = onDismiss,
    )

    ProfileSubpageScaffold(
        visible = visible,
        title = "设置",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        UnifiedSettingsContent(
            content = controller.content,
            showNavigationRail = true,
            uiScale = uiScale,
            isNight = isNight,
            requestedSectionName = requestedSectionName,
            onEntryClick = controller.onEntryClick,
            onChoiceSelected = controller.onChoiceSelected,
            onSectionChange = onSubpageChange,
            activeSubpage = controller.activeSubpage,
            settingsState = settingsState,
            onDismissSubpage = controller.onDismissSubpage,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )
    }
}
