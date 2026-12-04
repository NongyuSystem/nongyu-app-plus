package com.nongyu.appplus.school.logic

import com.nongyu.appplus.school.model.BrowserTab
import com.nongyu.appplus.school.model.SchoolSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 浏览器窗口管理纯逻辑单测。 */
class BrowserTabsTest {

    private fun site(name: String, url: String) = SchoolSite(name, url, "", "")
    private var idCounter = 1L
    private fun allocateId() = idCounter++

    @Test
    fun `新站点开新窗口并成为活跃`() {
        val (tabs, active) = BrowserTabs.openOrFocus(emptyList(), site("教务", "https://jw.example.com"), ::allocateId)
        assertEquals(1, tabs.size)
        assertEquals(tabs[0].id, active)
        assertEquals("https://jw.example.com", tabs[0].url)
    }

    @Test
    fun `重复点同站点只切到已有窗口不新开`() {
        val (tabs1, a1) = BrowserTabs.openOrFocus(emptyList(), site("教务", "https://jw.example.com"), ::allocateId)
        val (tabs2, a2) = BrowserTabs.openOrFocus(tabs1, site("教务", "https://jw.example.com"), ::allocateId)
        assertEquals(1, tabs2.size)
        assertEquals(a1, a2)
    }

    @Test
    fun `关闭活跃窗口落到相邻窗口`() {
        val (tabs, active) = BrowserTabs.openOrFocus(emptyList(), site("A", "https://a.example.com"), ::allocateId)
            .let { BrowserTabs.openOrFocus(it.first, site("B", "https://b.example.com"), ::allocateId) }
        val bId = tabs[1].id
        val (remaining, newActive) = BrowserTabs.close(tabs, active, bId)
        assertEquals(1, remaining.size)
        assertEquals(tabs[0].id, newActive)
    }

    @Test
    fun `关闭最后一个窗口后无活跃窗口`() {
        val (tabs, active) = BrowserTabs.openOrFocus(emptyList(), site("A", "https://a.example.com"), ::allocateId)
        val (remaining, newActive) = BrowserTabs.close(tabs, active, active)
        assertNull(remaining.firstOrNull())
        assertEquals(-1L, newActive)
    }

    @Test
    fun `更新 url 只改指定窗口`() {
        val (tabs, _) = BrowserTabs.openOrFocus(emptyList(), site("A", "https://a.example.com"), ::allocateId)
            .let { BrowserTabs.openOrFocus(it.first, site("B", "https://b.example.com"), ::allocateId) }
        val updated = BrowserTabs.updateUrl(tabs, tabs[0].id, "https://a.example.com/score")
        assertEquals("https://a.example.com/score", updated[0].url)
        assertEquals("https://b.example.com", updated[1].url)
    }
}
