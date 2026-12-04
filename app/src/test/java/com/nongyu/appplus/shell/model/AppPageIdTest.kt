package com.nongyu.appplus.shell.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `school site subpage wins over roots and reports itself`() {
        // 浏览器页打开时，profileSubpage 上报的就是 profile:school_site
        val page = AppPageId.resolveMainShellPage(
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
            profileFieldDetailOpen = false,
            profileSubpage = AppPageId.PROFILE_SCHOOL_SITE,
        )
        assertEquals(AppPageId.PROFILE_SCHOOL_SITE, page)
        // 专属设置子窗体
        assertEquals(
            AppPageId.PROFILE_SCHOOL_SITE_SETTINGS,
            AppPageId.resolveMainShellPage(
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
                profileFieldDetailOpen = false,
                profileSubpage = AppPageId.PROFILE_SCHOOL_SITE_SETTINGS,
            ),
        )
    }

    @Test
    fun `school site detail id is dynamic and manual fallback`() {
        assertEquals("profile:school_site:site:7", AppPageId.schoolSiteDetail(7))
        assertEquals("profile:school_site:site:manual", AppPageId.schoolSiteDetail(0))
    }

    @Test
    fun `school site ids are known and parse to profile page`() {
        assertTrue(AppPageId.ALL_KNOWN.contains(AppPageId.PROFILE_SCHOOL_SITE))
        assertTrue(AppPageId.ALL_KNOWN.contains(AppPageId.PROFILE_SCHOOL_SITE_SETTINGS))
        val parsed = PageNavigationParser.parse(AppPageId.PROFILE_SCHOOL_SITE)
        assertTrue(parsed is ParsedPageTarget.ProfilePage)
        assertEquals(
            AppPageId.PROFILE_SCHOOL_SITE,
            (parsed as ParsedPageTarget.ProfilePage).fullPageId,
        )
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
            "profile:setting:user@dialog:logout",
            AppPageId.resolveRootPage(
                isLoginScreen = false,
                webVpnDialogOpen = false,
                updateDialogOpen = false,
                logoutDialogOpen = true,
                shellPage = AppPageId.PROFILE_SETTING_USER,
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
