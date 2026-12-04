package com.nongyu.appplus.school.logic

import com.nongyu.appplus.school.model.BrowserTab
import com.nongyu.appplus.school.model.SchoolSite

/**
 * 浏览器窗口管理纯逻辑（纯 JVM，无 Android/Compose 依赖）。
 *
 * 规则：
 * - 点导航栏站点：若该站点已有窗口，切到那个窗口；否则新开窗口并置为活跃。
 * - 关闭窗口：关闭活跃窗口后，活跃项落到相邻窗口（优先后一个，否则前一个）。
 * - 全部关闭：活跃项为空，内容区显示空态。
 */
object BrowserTabs {

    /** 点站点：已开则切换，未开则新开并成为活跃窗口。 */
    fun openOrFocus(
        tabs: List<BrowserTab>,
        site: SchoolSite,
        nextId: () -> Long,
    ): Pair<List<BrowserTab>, Long> {
        val existing = tabs.firstOrNull { it.site.url == site.url }
        if (existing != null) return tabs to existing.id
        val tab = BrowserTab(id = nextId(), site = site, url = site.url)
        return (tabs + tab) to tab.id
    }

    /** 关闭指定窗口，返回新列表与新的活跃 id（全关时为 -1）。 */
    fun close(
        tabs: List<BrowserTab>,
        activeId: Long,
        targetId: Long,
    ): Pair<List<BrowserTab>, Long> {
        val index = tabs.indexOfFirst { it.id == targetId }
        if (index < 0) return tabs to activeId
        val remaining = tabs.filterNot { it.id == targetId }
        if (remaining.isEmpty()) return remaining to -1L
        if (activeId != targetId) return remaining to activeId
        // 关的是活跃窗口：落到后一个，没有则前一个
        val nextActive = remaining.getOrNull(index) ?: remaining.last()
        return remaining to nextActive.id
    }

    /** 更新某窗口的当前 url（WebView 导航回调）。 */
    fun updateUrl(tabs: List<BrowserTab>, id: Long, url: String): List<BrowserTab> =
        tabs.map { if (it.id == id) it.copy(url = url) else it }

    /** 活跃窗口；找不到时返回 null。 */
    fun active(tabs: List<BrowserTab>, activeId: Long): BrowserTab? =
        tabs.firstOrNull { it.id == activeId }
}
