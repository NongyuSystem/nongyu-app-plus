package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.IssuedCookieDto
import com.nongyu.appplus.net.model.SchoolSiteDto
import com.nongyu.appplus.net.model.SiteCookieResponseDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 校内网站清单与 cookie 解析单测（对齐后端 `internal/school/sites/contract.go`）。
 */
class SchoolSiteCatalogTest {

    @Test
    fun `清单映射四个字段`() {
        val sites = SchoolSiteCatalog.parse(
            listOf(
                SchoolSiteDto(
                    id = 7,
                    name = "教务系统",
                    url = "https://jiaowu.sicau.edu.cn",
                    description = "课表成绩",
                ),
            ),
        )
        assertEquals(1, sites.size)
        val s = sites[0]
        assertEquals(7L, s.id)
        assertEquals("教务系统", s.name)
        assertEquals("https://jiaowu.sicau.edu.cn", s.url)
        assertEquals("课表成绩", s.description)
        assertTrue(s.hasCookieSource)
    }

    @Test
    fun `缺 name 或 url 的站点被丢弃`() {
        val sites = SchoolSiteCatalog.parse(
            listOf(
                SchoolSiteDto(id = 1, name = "无地址"),
                SchoolSiteDto(id = 2, url = "https://only-url.example.com"),
                SchoolSiteDto(id = 3, name = "完整", url = "https://ok.example.com"),
            ),
        )
        assertEquals(1, sites.size)
        assertEquals("完整", sites[0].name)
        assertEquals("", sites[0].description)
    }

    @Test
    fun `空清单返回空列表`() {
        assertTrue(SchoolSiteCatalog.parse(null).isEmpty())
        assertTrue(SchoolSiteCatalog.parse(emptyList()).isEmpty())
    }

    @Test
    fun `id 为 0 时没有 cookie 来源`() {
        val sites = SchoolSiteCatalog.parse(
            listOf(SchoolSiteDto(id = 0, name = "旧数据", url = "https://a.example.com")),
        )
        assertFalse(sites[0].hasCookieSource)
    }

    @Test
    fun `cookie 响应正常映射`() {
        val c = SchoolSiteCatalog.parseCookies(
            SiteCookieResponseDto(
                siteId = 7,
                mode = "direct",
                available = true,
                cookies = listOf(IssuedCookieDto("JSESSIONID", "abc")),
            ),
        )
        assertEquals(7L, c.siteId)
        assertEquals("direct", c.mode)
        assertTrue(c.available)
        assertEquals(1, c.cookies.size)
        assertEquals("JSESSIONID", c.cookies[0].name)
        assertEquals("abc", c.cookies[0].value)
    }

    @Test
    fun `available 为 false 是正常态-空 cookie 列表`() {
        val c = SchoolSiteCatalog.parseCookies(
            SiteCookieResponseDto(siteId = 7, mode = "vpn", available = false, cookies = emptyList()),
        )
        assertFalse(c.available)
        assertTrue(c.cookies.isEmpty())
    }

    @Test
    fun `cookie 缺 name 或 value 的条目被丢弃`() {
        val c = SchoolSiteCatalog.parseCookies(
            SiteCookieResponseDto(
                siteId = 1,
                mode = "direct",
                available = true,
                cookies = listOf(
                    IssuedCookieDto(name = null, value = "v1"),
                    IssuedCookieDto(name = "k", value = null),
                    IssuedCookieDto(name = "ok", value = "v"),
                ),
            ),
        )
        assertEquals(1, c.cookies.size)
        assertEquals("ok", c.cookies[0].name)
    }

    @Test
    fun `分组把全部站点放进单一组`() {
        val sites = SchoolSiteCatalog.parse(
            listOf(SchoolSiteDto(id = 1, name = "A", url = "https://a.example.com")),
        )
        val groups = SchoolSiteCatalog.groupAll(sites)
        assertEquals(1, groups.size)
        assertEquals("校内网站", groups[0].title)
        assertEquals(1, groups[0].sites.size)
        assertTrue(SchoolSiteCatalog.groupAll(emptyList()).isEmpty())
    }
}
