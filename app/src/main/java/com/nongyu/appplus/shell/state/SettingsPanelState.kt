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
import com.nongyu.appplus.settings.logic.SettingsLinkage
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

    var snapshot by mutableStateOf(SettingsLinkage.normalize(initial))
        private set

    var sectionKey by mutableStateOf(SettingsSectionKey.Timetable)

    var dayMode: Boolean
        get() = snapshot.dayMode
        set(value) = updateSnapshot { copy(dayMode = value) }

    var showWeekends: Boolean
        get() = snapshot.showWeekends
        set(value) = updateSnapshot { copy(showWeekends = value) }

    var quietRefresh: Boolean
        get() = snapshot.quietRefresh
        set(value) = updateSnapshot { copy(quietRefresh = value) }

    var profileNightMode: Boolean
        get() = snapshot.profileNightMode
        set(value) = updateSnapshot { copy(profileNightMode = value) }

    fun updateSnapshot(transform: SettingsSnapshot.() -> SettingsSnapshot) {
        val next = SettingsLinkage.normalize(snapshot.transform())
        if (next != snapshot) {
            snapshot = next
        }
    }

    fun toSnapshot(): SettingsSnapshot = snapshot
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

    val currentSnapshot = state.snapshot
    LaunchedEffect(currentSnapshot) {
        store.write(currentSnapshot)
    }

    return state
}
