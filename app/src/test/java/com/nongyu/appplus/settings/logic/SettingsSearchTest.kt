package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.SettingsSnapshot
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {

    @Test
    fun `search matches entry title, subtitle, and section`() {
        val content = SettingsBuilders.buildContent(snapshot = SettingsSnapshot())
        assertTrue(SettingsSearch.search(content, "   ").isEmpty())

        val vpnHits = SettingsSearch.search(content, "webvpn")
        assertTrue(vpnHits.any { it.entry.key == BrowserSettings.Keys.DisableWebVpn })
        assertTrue(vpnHits.any { it.entry.key == UserSettings.Keys.WebVpnLogin })

        val widgetHits = SettingsSearch.search(content, "小组件")
        assertTrue(widgetHits.any { it.entry.key == TimetableSettings.Keys.AddDesktopWidget })
    }
}
