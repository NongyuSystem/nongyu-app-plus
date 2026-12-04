package com.nongyu.appplus.shell.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 主壳页面推导测试（SSOT 重构后）。
 *
 * 输入改为 [AppPageId.ShellPageInput]，返回结构化 [Page]。
 */
class AppPageIdTest {

    private fun input(
        tab: Int = AppPageId.TAB_PROFILE,
        settingsOpen: Boolean = false,
        settingsSectionName: String? = null,
        orbMode: OrbMode = OrbMode.Idle,
        rulerDragging: Boolean = false,
        locationEditOpen: Boolean = false,
        weekEditOpen: Boolean = false,
        locationNavOpen: Boolean = false,
        addingSchedule: Boolean = false,
        scheduleDetailOpen: Boolean = false,
        courseDetailOpen: Boolean = false,
        profileFieldDetailOpen: Boolean = false,
        profileFieldKey: String? = null,
        profileSubpage: Page? = null,
    ) = AppPageId.ShellPageInput(
        selectedTab = tab,
        orbMode = orbMode,
        settingsOpen = settingsOpen,
        settingsSectionName = settingsSectionName,
        rulerDragging = rulerDragging,
        locationEditOpen = locationEditOpen,
        weekEditOpen = weekEditOpen,
        locationNavOpen = locationNavOpen,
        addingSchedule = addingSchedule,
        scheduleDetailOpen = scheduleDetailOpen,
        courseDetailOpen = courseDetailOpen,
        profileFieldDetailOpen = profileFieldDetailOpen,
        profileFieldKey = profileFieldKey,
        profileSubpage = profileSubpage,
    )

    @Test
    fun `timetable settings resolves to timetable setting`() {
        val page = AppPageId.resolveMainShellPage(
            input(tab = AppPageId.TAB_TIMETABLE, settingsOpen = true, settingsSectionName = "timetable"),
        )
        assertEquals(Page.TimetableSub.Setting, page)
    }

    @Test
    fun `profile field detail resolves to structured page`() {
        val page = AppPageId.resolveMainShellPage(
            input(tab = AppPageId.TAB_PROFILE, profileFieldDetailOpen = true, profileFieldKey = "studentNo"),
        )
        assertEquals(Page.ProfileSub.FieldDetail("studentNo"), page)
        assertEquals("profile:field_detail:studentNo", page.path)
    }

    @Test
    fun `school site subpage wins over roots and reports itself`() {
        val page = AppPageId.resolveMainShellPage(
            input(tab = AppPageId.TAB_PROFILE, profileSubpage = Page.ProfileSub.SchoolSite),
        )
        assertEquals(Page.ProfileSub.SchoolSite, page)
        assertEquals("profile:school_site", page.path)

        val settingsPage = AppPageId.resolveMainShellPage(
            input(
                tab = AppPageId.TAB_PROFILE,
                profileSubpage = Page.ProfileSub.SchoolSiteChild.Settings,
            ),
        )
        assertEquals(Page.ProfileSub.SchoolSiteChild.Settings, settingsPage)
        assertEquals("profile:school_site:settings", settingsPage.path)
    }

    @Test
    fun `cross domain subpage is rejected and falls back to profile`() {
        // 传入非个人页域的 Page（如 Timetable）不该被当成个人页子页
        val page = AppPageId.resolveMainShellPage(
            input(tab = AppPageId.TAB_PROFILE, profileSubpage = Page.Timetable),
        )
        assertEquals(Page.Profile, page)
    }

    @Test
    fun `timetable sub pages`() {
        assertEquals(
            Page.TimetableSub.Ruler,
            AppPageId.resolveMainShellPage(
                input(tab = AppPageId.TAB_TIMETABLE, rulerDragging = true),
            ),
        )
        assertEquals(
            Page.TimetableSub.AddSchedule,
            AppPageId.resolveMainShellPage(
                input(tab = AppPageId.TAB_TIMETABLE, addingSchedule = true),
            ),
        )
        assertEquals(
            Page.TimetableSub.CourseDetail.Location,
            AppPageId.resolveMainShellPage(
                input(tab = AppPageId.TAB_TIMETABLE, locationEditOpen = true),
            ),
        )
    }

    @Test
    fun `settings section maps to structured page`() {
        assertEquals(
            Page.ProfileSub.SettingBrowser,
            AppPageId.resolveMainShellPage(
                input(tab = AppPageId.TAB_PROFILE, settingsOpen = true, settingsSectionName = "browser"),
            ),
        )
        // 未知分区回落到课程表设置
        assertEquals(
            Page.ProfileSub.SettingTimetable,
            AppPageId.resolveMainShellPage(
                input(tab = AppPageId.TAB_PROFILE, settingsOpen = true, settingsSectionName = "nonsense"),
            ),
        )
        assertEquals(Page.ProfileSub.SettingUser, AppPageId.settingPageOf("user"))
        assertNull(AppPageId.settingPageOf("nonsense"))
        assertNull(AppPageId.settingPageOf(null))
    }

    @Test
    fun `root tabs`() {
        assertEquals(Page.All, AppPageId.resolveMainShellPage(input(tab = AppPageId.TAB_ALL)))
        assertEquals(Page.Timetable, AppPageId.resolveMainShellPage(input(tab = AppPageId.TAB_TIMETABLE)))
        assertEquals(Page.Explore, AppPageId.resolveMainShellPage(input(tab = AppPageId.TAB_EXPLORE)))
        assertEquals(Page.Profile, AppPageId.resolveMainShellPage(input(tab = AppPageId.TAB_PROFILE)))
    }

    @Test
    fun `resolveMainShellPagePath 与结构化结果一致`() {
        val i = input(tab = AppPageId.TAB_PROFILE, profileSubpage = Page.ProfileSub.Inbox)
        assertEquals(
            AppPageId.resolveMainShellPage(i).path,
            AppPageId.resolveMainShellPagePath(i),
        )
    }

    @Test
    fun `school site detail id is dynamic and manual fallback`() {
        assertEquals("profile:school_site:site:7", PageCodec.toPath(Page.ProfileSub.SchoolSiteChild.Site(7)))
        assertEquals(
            "profile:school_site:site:manual",
            PageCodec.toPath(Page.ProfileSub.SchoolSiteChild.Site(0)),
        )
    }

    @Test
    fun `school site ids are known and parse to profile page`() {
        assertTrue(PageCodec.ALL_PATHS.contains(Page.ProfileSub.SchoolSite.path))
        assertTrue(PageCodec.ALL_PATHS.contains(Page.ProfileSub.SchoolSiteChild.Settings.path))
        val parsed = PageCodec.parse(Page.ProfileSub.SchoolSite.path)
        assertTrue(parsed is Page.ProfileSub)
        assertEquals(Page.ProfileSub.SchoolSite, parsed)
    }

    @Test
    fun `active dialog picks by fixed priority`() {
        assertEquals(
            GlobalDialog.WebVpn,
            AppPageId.activeDialog(webVpnDialogOpen = true, updateDialogOpen = true, logoutDialogOpen = true),
        )
        assertEquals(
            GlobalDialog.Update,
            AppPageId.activeDialog(webVpnDialogOpen = false, updateDialogOpen = true, logoutDialogOpen = true),
        )
        assertEquals(
            GlobalDialog.Logout,
            AppPageId.activeDialog(webVpnDialogOpen = false, updateDialogOpen = false, logoutDialogOpen = true),
        )
        assertNull(AppPageId.activeDialog(false, false, false))
    }

    @Test
    fun `dialog suffix keeps underlying page`() {
        assertEquals(
            "timetable:setting@dialog:webvpn",
            PageCodec.withDialog(Page.TimetableSub.Setting, GlobalDialog.WebVpn),
        )
        assertEquals(
            "profile:about:agreement:user_terms@dialog:update",
            PageCodec.withDialog(
                Page.ProfileSub.AboutAgreement("user_terms"),
                GlobalDialog.Update,
            ),
        )
        assertEquals(
            "profile:setting:user@dialog:logout",
            PageCodec.withDialog(Page.ProfileSub.SettingUser, GlobalDialog.Logout),
        )
        assertEquals(
            "login:campus:password@dialog:update",
            PageCodec.withDialog(Page.Login.CampusPassword, GlobalDialog.Update),
        )
    }
}
