package com.nongyu.appplus.shell.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.settings.ui.SETTINGS_GEAR_DEGREES
import com.nongyu.appplus.settings.ui.SettingsPanel
import com.nongyu.appplus.settings.ui.rememberUnifiedSettingsController
import com.nongyu.appplus.shell.geometry.shellDp
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.state.PageNavigator
import com.nongyu.appplus.shell.state.SettingsPanelState

/**
 * 课程表全局设置面板（**层级最高**：盖住星云球、时间条与一切页面元素）。
 *
 * 保持原有右侧滑入 + 齿轮克隆动画不变；左侧不显示导航栏，内容与个人主页「设置」共用同一套控制器与组件。
 */
@Composable
fun SettingsOverlay(
    settingsState: SettingsPanelState,
    uiScale: Float,
    onUpdateSchedule: () -> Unit,
    profileSnapshot: ProfileSnapshot? = null,
) {
    val active = settingsState.open || settingsState.progress.value > 0f
    val controller = rememberUnifiedSettingsController(
        active = active,
        settingsState = settingsState,
        profileSnapshot = profileSnapshot,
        uiScale = uiScale,
        onUpdateSchedule = onUpdateSchedule,
        onDismissHost = { settingsState.open = false },
    )

    if (!active) return

    SettingsPanel(
        content = controller.content,
        sectionKey = settingsState.sectionKey,
        uiScale = uiScale,
        gearSize = shellDp(16.dp),
        gearCenterPx = settingsState.gearCenterPx,
        gearRotation = settingsState.progress.value * SETTINGS_GEAR_DEGREES,
        progress = settingsState.progress.value,
        onGearTakenOverChange = { settingsState.takenOver = it },
        onDismiss = { settingsState.open = false },
        onOpenFullSettings = {
            PageNavigator.navigateTo("${AppPageId.PROFILE_SETTING}:${settingsState.sectionKey.name}")
        },
        onEntryClick = controller.onEntryClick,
        onChoiceSelected = controller.onChoiceSelected,
        activeSubpage = controller.activeSubpage,
        settingsState = settingsState,
        onDismissSubpage = controller.onDismissSubpage,
    )
}

/**
 * 占位按钮的轻提示（设置 / 更新课表）：不接任何真实逻辑，只显示一句话。
 */
@Composable
fun PlaceholderHint(hint: String, uiScale: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(bottom = shellDp(120.dp))
            .clip(RoundedCornerShape(shellDp(10.dp)))
            .background(Color(0xE60A140F))
            .padding(horizontal = shellDp(14.dp), vertical = shellDp(8.dp)),
    ) {
        Text(
            text = hint,
            color = Color.White,
            fontSize = (9f * uiScale).sp,
            lineHeight = (12f * uiScale).sp,
        )
    }
}
