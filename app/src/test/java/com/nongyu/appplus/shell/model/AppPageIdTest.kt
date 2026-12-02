package com.nongyu.appplus.shell.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppPageIdTest {

    @Test
    fun `timetable settings resolves to timetable setting`() {
        val page = AppPageId.resolveMainShellPage(
            selectedTab = 1,
            orbMode = OrbMode.Idle,
            settingsOpen = true,
            settingsSectionName = "timetable",
            rulerDragging = false,
            locationEditOpen = false,
            weekEditOpen = false,
            locationNavOpen = false,
            addingSchedule = false,
            scheduleDetailOpen = false,
            courseDetailOpen = false,
            profileFieldDetailOpen = false,
            profileSubpage = null,
        )
        assertEquals(AppPageId.TIMETABLE_SETTING, page)
    }

    @Test
    fun `4th level agreement and 3rd level profile field detail resolve cleanly`() {
        assertEquals(
            "profile:about:agreement:privacy",
            AppPageId.aboutAgreementDetail("privacy"),
        )
        val fieldPage = AppPageId.resolveMainShellPage(
            selectedTab = 3,
            orbMode = OrbMode.Idle,
            settingsOpen = false,
            settingsSectionName = null,
            rulerDragging = false,
            locationEditOpen = false,
            weekEditOpen = false,
            locationNavOpen = false,
            addingSchedule = false,
            scheduleDetailOpen = false,
            courseDetailOpen = false,
            profileFieldDetailOpen = true,
            profileFieldKey = "studentNo",
            profileSubpage = null,
        )
        assertEquals("profile:field_detail:studentNo", fieldPage)
    }

    @Test
    fun `root dialogs include underlying page context`() {
        assertEquals(
            "timetable:setting@dialog:webvpn",
            AppPageId.resolveRootPage(
                isLoginScreen = false,
                webVpnDialogOpen = true,
                updateDialogOpen = false,
                logoutDialogOpen = false,
                shellPage = AppPageId.TIMETABLE_SETTING,
            ),
        )
        assertEquals(
            "profile:about:agreement:user_terms@dialog:update",
            AppPageId.resolveRootPage(
                isLoginScreen = false,
                webVpnDialogOpen = false,
                updateDialogOpen = true,
                logoutDialogOpen = false,
                shellPage = AppPageId.aboutAgreementDetail("user_terms"),
            ),
        )
        assertEquals(
            "profile:setting:account@dialog:logout",
            AppPageId.resolveRootPage(
                isLoginScreen = false,
                webVpnDialogOpen = false,
                updateDialogOpen = false,
                logoutDialogOpen = true,
                shellPage = AppPageId.PROFILE_SETTING_ACCOUNT,
            ),
        )
        assertEquals(
            "login:campus:password@dialog:update",
            AppPageId.resolveRootPage(
                isLoginScreen = true,
                loginSubpage = AppPageId.LOGIN_CAMPUS_PASSWORD,
                webVpnDialogOpen = false,
                updateDialogOpen = true,
                logoutDialogOpen = false,
                shellPage = AppPageId.TIMETABLE,
            ),
        )
    }
}
