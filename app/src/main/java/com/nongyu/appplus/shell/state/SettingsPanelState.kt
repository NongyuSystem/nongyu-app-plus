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
import com.nongyu.appplus.settings.data.CourseReminderScheduler
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.settings.logic.SettingsLinkage
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.ui.settingsTween
import com.nongyu.appplus.timetable.data.DEFAULT_TERM_START
import com.nongyu.appplus.timetable.data.TermStartHolder
import java.time.LocalDate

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

    /** 学期首日（开学日期）；写入时同步全局 SSOT 与持久化快照。 */
    var termStart: LocalDate
        get() = if (snapshot.termStartEpochDay == 0L) {
            DEFAULT_TERM_START
        } else {
            LocalDate.ofEpochDay(snapshot.termStartEpochDay)
        }
        set(value) = updateSnapshot {
            copy(termStartEpochDay = TermStartHolder.resolveToMonday(value).toEpochDay())
        }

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
            // 若用户在 WebVPN 弹窗修改了「不再弹出」或「记住账号密码」，打开设置时同步持久化状态
            val latest = store.read()
            if (state.snapshot.disableWebVpn != latest.disableWebVpn ||
                state.snapshot.saveWebVpnCredentials != latest.saveWebVpnCredentials
            ) {
                state.updateSnapshot {
                    val syncedDisable = SettingsLinkage.setDisableWebVpn(this, latest.disableWebVpn)
                    SettingsLinkage.setSaveWebVpnCredentials(syncedDisable, latest.saveWebVpnCredentials)
                }
            }
            state.progress.animateTo(1f, settingsTween())
        } else {
            state.progress.animateTo(0f, settingsTween())
        }
    }

    val currentSnapshot = state.snapshot
    LaunchedEffect(currentSnapshot) {
        store.write(currentSnapshot)
        com.nongyu.appplus.webvpn.data.WebVpnConsentStore.setDisabledBySettings(currentSnapshot.disableWebVpn)
        CourseReminderScheduler.reschedule(context, currentSnapshot)
        // 开学日期写进课表层 SSOT，供周次/日历/考勤全链路消费
        TermStartHolder.initialize(
            if (currentSnapshot.termStartEpochDay == 0L) {
                DEFAULT_TERM_START
            } else {
                LocalDate.ofEpochDay(currentSnapshot.termStartEpochDay)
            },
        )
    }

    LaunchedEffect(currentSnapshot.termStartEpochDay) {
        if (currentSnapshot.syncToSystemCalendar) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.nongyu.appplus.settings.data.SystemCalendarSync.syncIfEnabled(context)
            }
        }
    }

    return state
}
