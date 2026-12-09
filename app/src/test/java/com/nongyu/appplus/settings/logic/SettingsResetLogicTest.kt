package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.AlarmRingtoneOption
import com.nongyu.appplus.settings.model.BrowserUaMode
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.model.TimetableAlertMode
import com.nongyu.appplus.settings.model.VibrationFrequency
import com.nongyu.appplus.settings.model.VibrationIntensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsResetLogicTest {

    private fun customizedSnapshot(): SettingsSnapshot = SettingsSnapshot(
        dayMode = true,
        showWeekends = false,
        quietRefresh = true,
        profileNightMode = true,
        startupTab = 2,
        autoCompletePastAttendance = true,
        notifyBeforeEvent = true,
        alertMode = TimetableAlertMode.ALARM,
        reminderLeadMinutes = 30,
        vibrationFrequency = VibrationFrequency.CONTINUOUS,
        vibrationIntensity = VibrationIntensity.STRONG,
        ringtoneOption = AlarmRingtoneOption.SYSTEM_NOTIFICATION,
        customRingtoneUri = "content://test/ringtone",
        ringtoneVolumePercent = 40,
        ringtoneGradualIncrease = false,
        mutedCourseNames = setOf("高等数学"),
        syncToSystemCalendar = true,
        lastTimetableSyncMillis = 123456789L,
        saveWebVpnCredentials = false,
        clearBrowserOnClose = true,
        browserUaMode = BrowserUaMode.DESKTOP,
        alwaysUseWebVpnInBrowser = true,
        disableWebVpn = false,
        useSystemBrowserForPartialOps = true,
        termStartEpochDay = 20000L,
    )

    @Test
    fun `resetAll restores defaults while preserving lastTimetableSyncMillis`() {
        val custom = customizedSnapshot()
        val reset = SettingsLinkage.resetAll(custom)
        assertEquals(SettingsSnapshot(lastTimetableSyncMillis = 123456789L), reset)
    }

    @Test
    fun `resetScopes resets only selected scopes and leaves others intact`() {
        val custom = customizedSnapshot()
        val partial = SettingsLinkage.resetScopes(
            snapshot = custom,
            scopes = setOf(SettingsLinkage.ResetScope.TIMETABLE_REMINDER),
        )
        // 提醒相关恢复默认
        assertEquals(TimetableAlertMode.NONE, partial.alertMode)
        assertEquals(15, partial.reminderLeadMinutes)
        assertTrue(partial.mutedCourseNames.isEmpty())
        assertFalse(partial.syncToSystemCalendar)
        // 其他分类保持原值
        assertTrue(partial.dayMode)
        assertFalse(partial.showWeekends)
        assertEquals(BrowserUaMode.DESKTOP, partial.browserUaMode)
        assertEquals(2, partial.startupTab)
    }
}
