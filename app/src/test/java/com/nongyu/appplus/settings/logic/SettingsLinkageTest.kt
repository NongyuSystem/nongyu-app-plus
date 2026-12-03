package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.SettingsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsLinkageTest {

    @Test
    fun `startup timetable switch stays in sync with startupTab and is idempotent`() {
        val base = SettingsSnapshot()
        val on = SettingsLinkage.setTimetableAsStartup(base, true)
        assertEquals(SettingsLinkage.TAB_TIMETABLE, on.startupTab)
        assertEquals(on, SettingsLinkage.setTimetableAsStartup(on, true))

        val off = SettingsLinkage.setTimetableAsStartup(on, false)
        assertEquals(SettingsLinkage.TAB_ALL, off.startupTab)
        assertEquals(off, SettingsLinkage.setTimetableAsStartup(off, false))

        // 如果用户选了“个人”页，关掉“启动时为课程表”不应覆盖“个人”页
        val profileStart = SettingsLinkage.setStartupTab(base, SettingsLinkage.TAB_PROFILE)
        assertEquals(
            SettingsLinkage.TAB_PROFILE,
            SettingsLinkage.setTimetableAsStartup(profileStart, false).startupTab,
        )
    }

    @Test
    fun `disabling webvpn forces alwaysUseWebVpn false and blocks enabling it`() {
        val base = SettingsSnapshot(alwaysUseWebVpnInBrowser = true)
        val disabled = SettingsLinkage.setDisableWebVpn(base, true)
        assertTrue(disabled.disableWebVpn)
        assertFalse(disabled.alwaysUseWebVpnInBrowser)

        val attemptEnable = SettingsLinkage.setAlwaysUseWebVpnInBrowser(disabled, true)
        assertFalse(attemptEnable.alwaysUseWebVpnInBrowser)
        assertEquals(disabled, attemptEnable)
    }
}
