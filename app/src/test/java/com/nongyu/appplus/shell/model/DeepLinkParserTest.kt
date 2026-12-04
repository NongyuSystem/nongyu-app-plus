package com.nongyu.appplus.shell.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `nongyu://` 深链解析测试：斜杠/冒号两种写法必须等价，且落到与 [PageCodec] 同一套页面。
 */
class DeepLinkParserTest {

    @Test
    fun `斜杠写法与冒号写法等价`() {
        assertEquals(
            Page.ProfileSub.SchoolSite,
            DeepLinkParser.parse("nongyu://page/profile/school_site"),
        )
        assertEquals(
            Page.ProfileSub.SchoolSite,
            DeepLinkParser.parse("nongyu://page/profile:school_site"),
        )
        assertEquals(
            Page.ProfileSub.SchoolSite,
            DeepLinkParser.parse("nongyu://profile/school_site"),
        )
    }

    @Test
    fun `设置分区深链`() {
        assertEquals(
            Page.ProfileSub.SettingBrowser,
            DeepLinkParser.parse("nongyu://page/profile/setting/browser"),
        )
    }

    @Test
    fun `带参数的站点深链`() {
        assertEquals(
            Page.ProfileSub.SchoolSiteChild.Site(7),
            DeepLinkParser.parse("nongyu://page/profile/school_site/site/7"),
        )
        assertEquals(
            Page.ProfileSub.SchoolSiteChild.Settings,
            DeepLinkParser.parse("nongyu://page/profile/school_site/settings"),
        )
    }

    @Test
    fun `根页面深链`() {
        assertEquals(Page.Timetable, DeepLinkParser.parse("nongyu://page/timetable"))
        assertEquals(Page.Profile, DeepLinkParser.parse("nongyu://page/profile"))
        assertEquals(Page.All, DeepLinkParser.parse("nongyu://page/all"))
    }

    @Test
    fun `query 与 fragment 被忽略`() {
        assertEquals(
            Page.ProfileSub.Inbox,
            DeepLinkParser.parse("nongyu://page/profile/inbox?from=push#top"),
        )
    }

    @Test
    fun `非 nongyu scheme 返回 null`() {
        assertNull(DeepLinkParser.parse("https://example.com/profile"))
        assertNull(DeepLinkParser.parse("weixin://dl/business"))
        assertNull(DeepLinkParser.parse(null))
        assertNull(DeepLinkParser.parse(""))
    }

    @Test
    fun `无法识别的页面返回 null 而不是兜底`() {
        assertNull(DeepLinkParser.parse("nongyu://page/not_a_page"))
        assertNull(DeepLinkParser.parse("nongyu://page/profile/nonsense"))
    }

    @Test
    fun `归一化结果可单独观察`() {
        assertEquals(
            "profile:setting:browser",
            DeepLinkParser.toPagePath("nongyu://page/profile/setting/browser"),
        )
        assertEquals(
            "profile:school_site:site:7",
            DeepLinkParser.toPagePath("nongyu://page/profile/school_site/site/7"),
        )
        assertNull(DeepLinkParser.toPagePath("https://x.y/z"))
    }
}
