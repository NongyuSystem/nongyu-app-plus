package com.nongyu.appplus.shell.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 页面 SSOT 的往返一致性测试。
 *
 * 核心不变式：**对任意静态页面 p，parse(toPath(p)) == p**。
 * 这条不成立时，日志/深链回读就会静默错位。
 */
class PageCodecTest {

    @Test
    fun `静态页 path 与旧实现完全一致`() {
        // 这些字符串是与旧 AppPageId 对齐的硬契约，改动会破坏已有跳转与日志
        assertEquals("all", Page.All.path)
        assertEquals("timetable", Page.Timetable.path)
        assertEquals("explore", Page.Explore.path)
        assertEquals("profile", Page.Profile.path)
        assertEquals("login:campus:password", Page.Login.CampusPassword.path)
        assertEquals("timetable:setting", Page.TimetableSub.Setting.path)
        assertEquals("timetable:course_detail:location", Page.TimetableSub.CourseDetail.Location.path)
        assertEquals("profile:inbox", Page.ProfileSub.Inbox.path)
        assertEquals("profile:school_site", Page.ProfileSub.SchoolSite.path)
        assertEquals("profile:school_site:settings", Page.ProfileSub.SchoolSiteChild.Settings.path)
        assertEquals("profile:setting:browser", Page.ProfileSub.SettingBrowser.path)
        assertEquals("profile:about:intro", Page.ProfileSub.AboutIntro.path)
    }

    @Test
    fun `每个静态页都能往返解析`() {
        PageCodec.ALL.forEach { page ->
            val path = PageCodec.toPath(page)
            val back = PageCodec.parse(path)
            assertEquals("往返失败：$path", page, back)
        }
    }

    @Test
    fun `ALL 不是手写清单-与各页 path 一一对应`() {
        assertEquals(PageCodec.ALL.size, PageCodec.ALL_PATHS.size)
        PageCodec.ALL.forEach { assertTrue(PageCodec.ALL_PATHS.contains(it.path)) }
    }

    @Test
    fun `动态子页可解析`() {
        assertEquals(
            Page.ProfileSub.FieldDetail("studentNo"),
            PageCodec.parse("profile:field_detail:studentNo"),
        )
        assertEquals(
            Page.ProfileSub.SchoolSiteChild.Site(7),
            PageCodec.parse("profile:school_site:site:7"),
        )
        assertEquals(
            Page.ProfileSub.SchoolSiteChild.Site(0),
            PageCodec.parse("profile:school_site:site:manual"),
        )
        assertEquals(
            Page.ProfileSub.AboutAgreement("privacy"),
            PageCodec.parse("profile:about:agreement:privacy"),
        )
        assertEquals(
            Page.ProfileSub.SettingUser,
            PageCodec.parse("profile:setting:user"),
        )
    }

    @Test
    fun `无法识别返回 null 而不是兜底成某一页`() {
        assertNull(PageCodec.parse(null))
        assertNull(PageCodec.parse(""))
        assertNull(PageCodec.parse("not-a-page"))
        assertNull(PageCodec.parse("timetable:nonsense"))
        assertNull(PageCodec.parse("profile:nonsense_that_is_not_a_page"))
    }

    @Test
    fun `弹窗叠加可拆分`() {
        val composed = PageCodec.withDialog(Page.ProfileSub.SettingUser, GlobalDialog.Logout)
        assertEquals("profile:setting:user@dialog:logout", composed)

        val (base, dialog) = PageCodec.splitDialog(composed)
        assertEquals("profile:setting:user", base)
        assertEquals("dialog:logout", dialog)
        assertEquals(Page.ProfileSub.SettingUser, PageCodec.parseBase(composed))
        assertEquals(GlobalDialog.Logout, PageCodec.parseDialog(composed))
    }

    @Test
    fun `管理台根与内部子页能往返解析`() {
        // 管理台根（B 方案：main 只知道「进了管理台」）
        assertEquals("profile:admin", Page.ProfileSub.AdminRoot.path)
        assertEquals(Page.ProfileSub.AdminRoot, PageCodec.parse("profile:admin"))

        // 内部子页：main 不认识取值，只原样携带（由 admin 源集决定语义）
        assertEquals(
            Page.ProfileSub.AdminPage("users"),
            PageCodec.parse("profile:admin:users"),
        )
        assertEquals(
            Page.ProfileSub.AdminPage("about/honors"),
            PageCodec.parse("profile:admin:about/honors"),
        )
        // 往返一致
        listOf("users", "ops/audit", "jiaowu/maps").forEach { sub ->
            val p = Page.ProfileSub.AdminPage(sub)
            assertEquals(p, PageCodec.parse(PageCodec.toPath(p)))
        }
    }

    @Test
    fun `管理台页面属于个人页子页`() {
        // 让「跨域子页回落」那类判断能把管理台认成个人页子页
        assertTrue(Page.ProfileSub.AdminRoot is Page.ProfileSub)
        assertTrue(Page.ProfileSub.AdminPage("users") is Page.ProfileSub)
    }

    @Test
    fun `无弹窗时 splitDialog 的 dialog 为 null`() {
        val (base, dialog) = PageCodec.splitDialog("profile:inbox")
        assertEquals("profile:inbox", base)
        assertNull(dialog)
        assertNull(PageCodec.parseDialog("profile:inbox"))
    }
}
