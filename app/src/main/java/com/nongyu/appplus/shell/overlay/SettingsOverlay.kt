package com.nongyu.appplus.shell.overlay

import com.nongyu.appplus.shell.geometry.shellDp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.settings.logic.SettingsBuilders
import com.nongyu.appplus.settings.logic.TimetableSettings
import com.nongyu.appplus.settings.ui.SETTINGS_GEAR_DEGREES
import com.nongyu.appplus.settings.ui.SettingsPanel
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
import com.nongyu.appplus.webvpn.model.WebVpnTrigger

/**
 * 全局设置面板（**层级最高**：盖住星云球、时间条与一切页面元素）。
 *
 * 从 `MainShell` 原样搬出，行为一行未改。
 *
 * ⚠️ **调用方必须把它放在 OrbHost / ModalScrim 之后**：Compose 同层 Box 里后声明者在上，
 * 维护者 2026-11-17 要求「设置高于星云球」，所以它是整个壳的最后一个浮层。
 *
 * 打开：齿轮旋转 + 面板贴右边缘滑入，左侧留 10% 空白；面板滑到包含齿轮后，
 * 齿轮克隆体随面板飞到标题行；点遮板或右上角 X 都走反向动画退回。
 *
 * @param onUpdateSchedule 复用工具条「更新课表」的同一套逻辑
 */
@Composable
fun SettingsOverlay(
    settingsState: SettingsPanelState,
    uiScale: Float,
    onUpdateSchedule: () -> Unit,
) {
    if (!settingsState.open && settingsState.progress.value <= 0f) return

    SettingsPanel(
        content = SettingsBuilders.buildContent(
            dayMode = settingsState.dayMode,
            showWeekends = settingsState.showWeekends,
            quietRefresh = settingsState.quietRefresh,
        ),
        uiScale = uiScale,
        gearSize = shellDp(16.dp),
        gearCenterPx = settingsState.gearCenterPx,
        gearRotation = settingsState.progress.value * SETTINGS_GEAR_DEGREES,
        progress = settingsState.progress.value,
        onGearTakenOverChange = { settingsState.takenOver = it },
        onDismiss = { settingsState.open = false },
        onEntryClick = { key ->
            when (key) {
                TimetableSettings.Keys.UpdateSchedule -> {
                    // 复用工具条「更新课表」的同一套逻辑：先关面板再刷新
                    settingsState.open = false
                    onUpdateSchedule()
                }

                TimetableSettings.Keys.WebVpnLogin -> {
                    // 手动调度 WebVPN 登录弹窗：先收起设置面板（弹窗在根节点最顶层，
                    // 面板动画期间同时显示会打架），再投递 MANUAL 触发源。
                    // MANUAL 是显式操作，绕过「不同意」的抑制。
                    settingsState.open = false
                    WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
                }

                else -> Unit
            }
        },
        onChoiceSelected = { key, index ->
            if (key == TimetableSettings.Keys.DayWeekView) {
                settingsState.dayMode = index == 1
            }
        },
    )
}

/**
 * 占位按钮的轻提示（设置 / 更新课表）：不接任何真实逻辑，只显示一句话。
 *
 * 自动消失由壳里的 effect 负责（2.2s），这里只负责画。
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
