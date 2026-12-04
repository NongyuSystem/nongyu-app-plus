package com.nongyu.appplus.school.logic

import com.nongyu.appplus.school.model.BrowserTab
import com.nongyu.appplus.school.model.SchoolSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 浏览器窗口管理纯逻辑单测。 */
class BrowserTabsTest {

    private var siteId = 1L
    private fun site(name: String, url: String) =
        SchoolSite(id = siteId++, name = name, url = url, description = "")
    private var idCounter = 1L
    private fun allocateId() = idCounter++

    @Test
    fun `初始状态是一个新建标签页`() {
        val (tabs, active) = BrowserTabs.initial(allocateId())
        assertEquals(1, tabs.size)
        assertTrue(tabs[0].isNewTab)
        assertEquals(tabs[0].id, active)
    }

    @Test
    fun `点站点在新建标签页就地加载不新增窗口`() {
        val (tabs0, active) = BrowserTabs.initial(allocateId())
        val (tabs, newActive) = BrowserTabs.openOrFocus(tabs0, active, site("教务", "https://jw.example.com"), ::allocateId)
        assertEquals(1, tabs.size)
        assertEquals(active, newActive)
        assertEquals("教务", tabs[0].title)
        assertEquals("https://jw.example.com", tabs[0].url)
        assertTrue(!tabs[0].isNewTab)
    }

    @Test
    fun `非新建标签页点新站点会新开窗口`() {
        val (tabs0, active) = BrowserTabs.initial(allocateId())
        val (tabs1, a1) = BrowserTabs.openOrFocus(tabs0, active, site("A", "https://a.example.com"), ::allocateId)
        val (tabs2, a2) = BrowserTabs.openOrFocus(tabs1, a1, site("B", "https://b.example.com"), ::allocateId)
        assertEquals(2, tabs2.size)
        assertEquals(tabs2[1].id, a2)
    }

    @Test
    fun `重复点同站点只聚焦已有窗口`() {
        val (tabs0, active) = BrowserTabs.initial(allocateId())
        val (tabs1, a1) = BrowserTabs.openOrFocus(tabs0, active, site("A", "https://a.example.com"), ::allocateId)
        val (tabs2, a2) = BrowserTabs.openOrFocus(tabs1, a1, site("A", "https://a.example.com"), ::allocateId)
        assertEquals(1, tabs2.size)
        assertEquals(a1, a2)
    }

    @Test
    fun `新增空白标签页并聚焦`() {
        val (tabs0, _) = BrowserTabs.initial(allocateId())
        val (tabs, active) = BrowserTabs.addNewTab(tabs0, ::allocateId)
        assertEquals(2, tabs.size)
        assertTrue(tabs[1].isNewTab)
        assertEquals(tabs[1].id, active)
    }

    @Test
    fun `关闭活跃窗口落到相邻`() {
        val (tabs0, a0) = BrowserTabs.initial(allocateId())
        val (tabs1, a1) = BrowserTabs.addNewTab(tabs0, ::allocateId)
        val (remaining, newActive) = BrowserTabs.close(tabs1, a1, a1, ::allocateId)
        assertEquals(1, remaining.size)
        assertEquals(a0, newActive)
    }

    @Test
    fun `关闭最后一个窗口会自动补新建标签页`() {
        val (tabs, active) = BrowserTabs.initial(allocateId())
        val (remaining, newActive) = BrowserTabs.close(tabs, active, active, ::allocateId)
        assertEquals(1, remaining.size)
        assertTrue(remaining[0].isNewTab)
        assertEquals(remaining[0].id, newActive)
    }

    @Test
    fun `更新标题用页面 title-空标题不改`() {
        val (tabs0, a0) = BrowserTabs.initial(allocateId())
        val (tabs1, _) = BrowserTabs.addNewTab(tabs0, ::allocateId)
        val updated = BrowserTabs.updateTitle(tabs1, a0, "教务系统 - 四川农业大学")
        assertEquals("教务系统 - 四川农业大学", updated[0].title)
        val unchanged = BrowserTabs.updateTitle(updated, a0, "")
        assertEquals("教务系统 - 四川农业大学", unchanged[0].title)
    }

    @Test
    fun `更新 url 只改指定窗口`() {
        val (tabs0, a0) = BrowserTabs.initial(allocateId())
        val (tabs1, a1) = BrowserTabs.addNewTab(tabs0, ::allocateId)
        val updated = BrowserTabs.updateUrl(tabs1, a0, "https://a.example.com/score")
        assertEquals("https://a.example.com/score", updated[0].url)
        assertEquals("", updated[1].url)
    }
}
