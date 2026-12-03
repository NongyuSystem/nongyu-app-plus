package com.nongyu.appplus.shell.state

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.ui.settingsTween

/**
 * 全局设置面板的开关、齿轮动画与持久化偏好状态。
 */
class SettingsPanelState(
    initial: SettingsSnapshot = SettingsSnapshot(),
) {
    var open by mutableStateOf(false)

    val progress = Animatable(0f)

    var gearCenterPx by mutableStateOf<Offset?>(null)

    var takenOver by mutableStateOf(false)

    var dayMode by mutableStateOf(initial.dayMode)

    var showWeekends by mutableStateOf(initial.showWeekends)

    var quietRefresh by mutableStateOf(initial.quietRefresh)

    var profileNightMode by mutableStateOf(initial.profileNightMode)

    var sectionKey by mutableStateOf(SettingsSectionKey.Timetable)

    fun toSnapshot(): SettingsSnapshot = SettingsSnapshot(
        dayMode = dayMode,
        showWeekends = showWeekends,
        quietRefresh = quietRefresh,
        profileNightMode = profileNightMode,
    )
}

/**
 * [SettingsPanelState] 的 Compose 工厂：启动时从 [SettingsStore] 恢复，变更时自动落盘。
 */
@Composable
fun rememberSettingsPanelState(): SettingsPanelState {
    val context = LocalContext.current
    val store = remember(context) { SettingsStore(context) }
    val state = remember(store) { SettingsPanelState(initial = store.read()) }

    LaunchedEffect(state.open) {
        if (state.open) {
            state.progress.animateTo(1f, settingsTween())
        } else {
            state.progress.animateTo(0f, settingsTween())
        }
    }

    val snapshot = state.toSnapshot()
    LaunchedEffect(snapshot) {
        store.write(snapshot)
    }

    return state
}
