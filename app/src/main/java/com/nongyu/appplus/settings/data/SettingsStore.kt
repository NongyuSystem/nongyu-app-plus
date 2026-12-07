package com.nongyu.appplus.settings.data

import android.content.Context
import android.content.SharedPreferences
import com.nongyu.appplus.settings.logic.SettingsLinkage
import com.nongyu.appplus.settings.model.BrowserUaMode
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.model.TimetableAlertMode

/**
 * 设置项本地持久化存储（`settings/data`）。
 */
class SettingsStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun read(): SettingsSnapshot = SettingsLinkage.normalize(
        SettingsSnapshot(
            dayMode = prefs.getBoolean(KEY_DAY_MODE, false),
            showWeekends = prefs.getBoolean(KEY_SHOW_WEEKENDS, true),
            quietRefresh = prefs.getBoolean(KEY_QUIET_REFRESH, false),
            profileNightMode = prefs.getBoolean(KEY_PROFILE_NIGHT_MODE, false),
            startupTab = prefs.getInt(KEY_STARTUP_TAB, 0),
            autoCompletePastAttendance = prefs.getBoolean(KEY_AUTO_ATTENDANCE, false),
            notifyBeforeEvent = prefs.getBoolean(KEY_NOTIFY_EVENT, false),
            alertMode = TimetableAlertMode.fromIndex(prefs.getInt(KEY_ALERT_MODE, 0)),
            syncToSystemCalendar = prefs.getBoolean(KEY_SYNC_SYSTEM_CALENDAR, false),
            lastTimetableSyncMillis = prefs.getLong(KEY_LAST_SYNC_MILLIS, 0L),
            saveWebVpnCredentials = prefs.getBoolean(KEY_SAVE_WEBVPN_CRED, true),
            clearBrowserOnClose = prefs.getBoolean(KEY_CLEAR_BROWSER_ON_CLOSE, false),
            browserUaMode = BrowserUaMode.fromIndex(prefs.getInt(KEY_BROWSER_UA, 0)),
            alwaysUseWebVpnInBrowser = prefs.getBoolean(KEY_ALWAYS_WEBVPN, false),
            disableWebVpn = prefs.getBoolean(KEY_DISABLE_WEBVPN, false),
            useSystemBrowserForPartialOps = prefs.getBoolean(KEY_USE_SYSTEM_BROWSER, false),
            termStartEpochDay = prefs.getLong(KEY_TERM_START_EPOCH_DAY, 0L),
        ),
    )

    fun write(snapshot: SettingsSnapshot) {
        val clean = SettingsLinkage.normalize(snapshot)
        prefs.edit()
            .putBoolean(KEY_DAY_MODE, clean.dayMode)
            .putBoolean(KEY_SHOW_WEEKENDS, clean.showWeekends)
            .putBoolean(KEY_QUIET_REFRESH, clean.quietRefresh)
            .putBoolean(KEY_PROFILE_NIGHT_MODE, clean.profileNightMode)
            .putInt(KEY_STARTUP_TAB, clean.startupTab)
            .putBoolean(KEY_AUTO_ATTENDANCE, clean.autoCompletePastAttendance)
            .putBoolean(KEY_NOTIFY_EVENT, clean.notifyBeforeEvent)
            .putInt(KEY_ALERT_MODE, clean.alertMode.index)
            .putBoolean(KEY_SYNC_SYSTEM_CALENDAR, clean.syncToSystemCalendar)
            .putLong(KEY_LAST_SYNC_MILLIS, clean.lastTimetableSyncMillis)
            .putBoolean(KEY_SAVE_WEBVPN_CRED, clean.saveWebVpnCredentials)
            .putBoolean(KEY_CLEAR_BROWSER_ON_CLOSE, clean.clearBrowserOnClose)
            .putInt(KEY_BROWSER_UA, clean.browserUaMode.index)
            .putBoolean(KEY_ALWAYS_WEBVPN, clean.alwaysUseWebVpnInBrowser)
            .putBoolean(KEY_DISABLE_WEBVPN, clean.disableWebVpn)
            .putBoolean(KEY_USE_SYSTEM_BROWSER, clean.useSystemBrowserForPartialOps)
            .putLong(KEY_TERM_START_EPOCH_DAY, clean.termStartEpochDay)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        const val PREFS_NAME = "nongyu_settings"
        const val KEY_DAY_MODE = "timetable.dayWeekView"
        const val KEY_SHOW_WEEKENDS = "timetable.showWeekends"
        const val KEY_QUIET_REFRESH = "timetable.quietRefresh"
        const val KEY_PROFILE_NIGHT_MODE = "appearance.profileNightMode"
        const val KEY_STARTUP_TAB = "app.startupTab"
        const val KEY_AUTO_ATTENDANCE = "timetable.autoAttendance"
        const val KEY_NOTIFY_EVENT = "timetable.notifyEvent"
        const val KEY_ALERT_MODE = "timetable.alertMode"
        const val KEY_SYNC_SYSTEM_CALENDAR = "timetable.syncSystemCalendar"
        const val KEY_LAST_SYNC_MILLIS = "timetable.lastSyncMillis"
        const val KEY_SAVE_WEBVPN_CRED = "browser.saveWebVpnCred"
        const val KEY_CLEAR_BROWSER_ON_CLOSE = "browser.clearOnClose"
        const val KEY_BROWSER_UA = "browser.uaMode"
        const val KEY_ALWAYS_WEBVPN = "browser.alwaysWebVpn"
        const val KEY_DISABLE_WEBVPN = "browser.disableWebVpn"
        const val KEY_USE_SYSTEM_BROWSER = "browser.useSystemBrowser"
        const val KEY_TERM_START_EPOCH_DAY = "timetable.termStartEpochDay"
    }
}
