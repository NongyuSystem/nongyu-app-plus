package com.nongyu.appplus.school.logic

import com.nongyu.appplus.school.model.BrowserTab
import com.nongyu.appplus.school.model.SchoolSite

/**
 * 浏览器窗口管理纯逻辑（纯 JVM，无 Android/Compose 依赖）。
 *
 * 规则：
 * - 页面首次打开/全部关闭时，始终保留至少一个「新建标签页」（无 url，不加载 WebView）。
 * - 点导航栏站点：当前活跃窗口若是新建标签页，就地加载该站点；否则若已有该站点窗口则聚焦；
 *   否则新开窗口并聚焦。
 * - [addNewTab] 新增一个空白标签页并聚焦。
 * - [close] 关闭窗口，活跃项落到相邻窗口；关到空时自动补一个新建标签页。
 */
object BrowserTabs {

    /** 造一个「新建标签页」窗口（无站点、无 url）。 */
    fun newTab(id: Long): BrowserTab = BrowserTab(id = id, site = null, url = "", title = "新建标签页")

    /** 首次进入时的初始状态：一个新建标签页。 */
    fun initial(id: Long): Pair<List<BrowserTab>, Long> {
        val tab = newTab(id)
        return listOf(tab) to tab.id
    }

    /**
     * 点站点：
     * 1) 活跃窗口是新建标签页 → 就地填入站点（不新增窗口）；
     * 2) 已有同站点窗口 → 聚焦它；
     * 3) 否则新开窗口并聚焦。
     */
    fun openOrFocus(
        tabs: List<BrowserTab>,
        activeId: Long,
        site: SchoolSite,
        nextId: () -> Long,
    ): Pair<List<BrowserTab>, Long> {
        val activeIndex = tabs.indexOfFirst { it.id == activeId }
        if (activeIndex >= 0 && tabs[activeIndex].isNewTab) {
            val filled = tabs[activeIndex].copy(site = site, url = site.url, title = site.name)
            return tabs.toMutableList().also { it[activeIndex] = filled } to activeId
        }
        val existing = tabs.firstOrNull { it.site?.url == site.url }
        if (existing != null) return tabs to existing.id
        val tab = BrowserTab(id = nextId(), site = site, url = site.url, title = site.name)
        return (tabs + tab) to tab.id
    }

    /** 新增空白标签页并聚焦。 */
    fun addNewTab(
        tabs: List<BrowserTab>,
        nextId: () -> Long,
    ): Pair<List<BrowserTab>, Long> {
        val tab = newTab(nextId())
        return (tabs + tab) to tab.id
    }

    /**
     * 关闭指定窗口。返回新列表与新的活跃 id。
     * 关到空时补一个新建标签页，保证至少有一个窗口。
     */
    fun close(
        tabs: List<BrowserTab>,
        activeId: Long,
        targetId: Long,
        nextId: () -> Long,
    ): Pair<List<BrowserTab>, Long> {
        val index = tabs.indexOfFirst { it.id == targetId }
        if (index < 0) return tabs to activeId
        val remaining = tabs.filterNot { it.id == targetId }.toMutableList()
        if (remaining.isEmpty()) {
            val fresh = newTab(nextId())
            remaining += fresh
            return remaining to fresh.id
        }
        if (activeId != targetId) return remaining to activeId
        val nextActive = remaining.getOrNull(index) ?: remaining.last()
        return remaining to nextActive.id
    }

    /** 更新某窗口的当前 url（WebView 导航回调）。 */
    fun updateUrl(tabs: List<BrowserTab>, id: Long, url: String): List<BrowserTab> =
        tabs.map { if (it.id == id) it.copy(url = url) else it }

    /** 更新页面标题（WebView onPageFinished 读到的 document.title）。 */
    fun updateTitle(tabs: List<BrowserTab>, id: Long, title: String): List<BrowserTab> =
        tabs.map { if (it.id == id && title.isNotBlank()) it.copy(title = title) else it }

    /** 活跃窗口；找不到时返回 null。 */
    fun active(tabs: List<BrowserTab>, activeId: Long): BrowserTab? =
        tabs.firstOrNull { it.id == activeId }
}
