package com.nongyu.appplus.school.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 校内网站清单解析单测（school 第 1 步）。
 * 用 JUnit4，与仓库现有测试风格一致。
 */
class SchoolSiteCatalogTest {

    @Test
    fun `英文 key 正常解析四个字段`() {
        val raw = listOf(
            mapOf(
                "name" to "教务系统",
                "url" to "https://jiaowu.sicau.edu.cn",
                "cookieJar" to "jiaowu",
                "description" to "课表成绩",
            )
        )
        val sites = SchoolSiteCatalog.parse(raw)
        assertEquals(1, sites.size)
        assertEquals("教务系统", sites[0].name)
        assertEquals("https://jiaowu.sicau.edu.cn", sites[0].url)
        assertEquals("jiaowu", sites[0].cookieJar)
        assertEquals("课表成绩", sites[0].description)
    }

    @Test
    fun `中文概念 key 也能解析`() {
        val raw = listOf(
            mapOf(
                "网站名" to "图书馆",
                "网站url" to "https://lib.sicau.edu.cn",
                "cookie罐" to "lib",
                "解释" to "图书检索",
            )
        )
        val sites = SchoolSiteCatalog.parse(raw)
        assertEquals(1, sites.size)
        assertEquals("图书馆", sites[0].name)
        assertEquals("lib", sites[0].cookieJar)
        assertEquals("图书检索", sites[0].description)
    }

    @Test
    fun `缺 name 或 url 的站点被丢弃`() {
        val raw = listOf(
            mapOf("name" to "无地址", "cookieJar" to "x"),
            mapOf("url" to "https://only-url.example.com", "description" to "无名字"),
            mapOf("name" to "完整", "url" to "https://ok.example.com"),
        )
        val sites = SchoolSiteCatalog.parse(raw)
        assertEquals(1, sites.size)
        assertEquals("完整", sites[0].name)
        assertEquals("", sites[0].cookieJar)
        assertEquals("", sites[0].description)
    }

    @Test
    fun `null 或空清单返回空列表`() {
        assertTrue(SchoolSiteCatalog.parse(null).isEmpty())
        assertTrue(SchoolSiteCatalog.parse(emptyList()).isEmpty())
    }

    @Test
    fun `key 大小写不敏感`() {
        val raw = listOf(
            mapOf("NAME" to "门户", "URL" to "https://portal.sicau.edu.cn")
        )
        val sites = SchoolSiteCatalog.parse(raw)
        assertEquals(1, sites.size)
        assertEquals("门户", sites[0].name)
    }

    @Test
    fun `分组把全部站点放进单一组，空列表不分组`() {
        val sites = SchoolSiteCatalog.parse(
            listOf(mapOf("name" to "A", "url" to "https://a.example.com"))
        )
        val groups = SchoolSiteCatalog.groupAll(sites)
        assertEquals(1, groups.size)
        assertEquals("校内网站", groups[0].title)
        assertEquals(1, groups[0].sites.size)
        assertTrue(SchoolSiteCatalog.groupAll(emptyList()).isEmpty())
    }
}
