package com.nongyu.appplus.settings.data

import android.content.Context
import android.content.SharedPreferences
import com.nongyu.appplus.settings.model.SettingsSnapshot

/**
 * 设置项本地持久化存储（`settings/data`）。
 *
 * 使用 `SharedPreferences` 保存轻量布尔偏好，支持直接读写 [SettingsSnapshot]。
 */
class SettingsStore(
    private val prefs: SharedPreferences,
) {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    fun read(): SettingsSnapshot = SettingsSnapshot(
        dayMode = prefs.getBoolean(KEY_DAY_MODE, false),
        showWeekends = prefs.getBoolean(KEY_SHOW_WEEKENDS, true),
        quietRefresh = prefs.getBoolean(KEY_QUIET_REFRESH, false),
        profileNightMode = prefs.getBoolean(KEY_PROFILE_NIGHT_MODE, false),
    )

    fun write(snapshot: SettingsSnapshot) {
        prefs.edit()
            .putBoolean(KEY_DAY_MODE, snapshot.dayMode)
            .putBoolean(KEY_SHOW_WEEKENDS, snapshot.showWeekends)
            .putBoolean(KEY_QUIET_REFRESH, snapshot.quietRefresh)
            .putBoolean(KEY_PROFILE_NIGHT_MODE, snapshot.profileNightMode)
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
    }
}
