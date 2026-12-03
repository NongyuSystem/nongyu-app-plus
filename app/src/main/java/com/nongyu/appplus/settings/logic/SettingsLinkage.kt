package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.SettingsSnapshot

/**
 * 设置项联动与幂等性纯逻辑（无 Android / Compose 依赖，可纯 JVM 单测）。
 *
 * 负责维护跨分区设置的同步与互斥约束：
 * 1. 「启动时页面为课程表」与「软件设置 → 启动时的页面」双向同步；
 * 2. 「完全禁止 WebVPN」开启时自动关闭「始终使用 WebVPN」，并禁用相关 WebVPN 联动项。
 */
object SettingsLinkage {

    const val TAB_ALL = 0
    const val TAB_TIMETABLE = 1
    const val TAB_EXPLORE = 2
    const val TAB_PROFILE = 3

    fun setStartupTab(snapshot: SettingsSnapshot, tabIndex: Int): SettingsSnapshot {
        val clamped = tabIndex.coerceIn(TAB_ALL, TAB_PROFILE)
        if (snapshot.startupTab == clamped) return snapshot
        return snapshot.copy(startupTab = clamped)
    }

    fun setTimetableAsStartup(snapshot: SettingsSnapshot, enabled: Boolean): SettingsSnapshot {
        val target = if (enabled) TAB_TIMETABLE else if (snapshot.startupTab == TAB_TIMETABLE) TAB_ALL else snapshot.startupTab
        return setStartupTab(snapshot, target)
    }

    fun setDisableWebVpn(snapshot: SettingsSnapshot, disabled: Boolean): SettingsSnapshot {
        val normalized = if (disabled) {
            snapshot.copy(
                disableWebVpn = true,
                alwaysUseWebVpnInBrowser = false,
            )
        } else {
            snapshot.copy(disableWebVpn = false)
        }
        return normalized
    }

    fun setAlwaysUseWebVpnInBrowser(snapshot: SettingsSnapshot, always: Boolean): SettingsSnapshot {
        if (snapshot.disableWebVpn) {
            // 禁止 WebVPN 时不允许开启始终使用 WebVPN，保持幂等
            return snapshot.copy(alwaysUseWebVpnInBrowser = false)
        }
        return snapshot.copy(alwaysUseWebVpnInBrowser = always)
    }

    fun setSaveWebVpnCredentials(snapshot: SettingsSnapshot, save: Boolean): SettingsSnapshot {
        if (snapshot.disableWebVpn) return snapshot
        return snapshot.copy(saveWebVpnCredentials = save)
    }

    fun normalize(snapshot: SettingsSnapshot): SettingsSnapshot {
        val tab = snapshot.startupTab.coerceIn(TAB_ALL, TAB_PROFILE)
        val alwaysVpn = if (snapshot.disableWebVpn) false else snapshot.alwaysUseWebVpnInBrowser
        return snapshot.copy(
            startupTab = tab,
            alwaysUseWebVpnInBrowser = alwaysVpn,
        )
    }
}
