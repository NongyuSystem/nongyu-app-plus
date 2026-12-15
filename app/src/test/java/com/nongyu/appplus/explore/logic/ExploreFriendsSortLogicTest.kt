package com.nongyu.appplus.explore.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class ExploreFriendsSortLogicTest {

    @Test
    fun `拼音与英文字母分组排序正确_#排最后`() {
        val entries = listOf(
            ContactEntry(id = 101L, kind = ContactKind.GROUP, displayName = "算法交流群"), // S
            ContactEntry(id = 102L, kind = ContactKind.FRIEND, displayName = "用户 102"), // Y
            ContactEntry(id = 103L, kind = ContactKind.FRIEND, displayName = "Alice"), // A
            ContactEntry(id = 104L, kind = ContactKind.GROUP, displayName = "2025级大数据群"), // #
        )

        val sections = ExploreFriendsSortLogic.filterAndGroup(entries, "")
        assertEquals(listOf('A', 'S', 'Y', '#'), sections.map { it.letter })
        assertEquals("Alice", sections[0].items.first().displayName)
        assertEquals("2025级大数据群", sections[3].items.first().displayName)
    }

    @Test
    fun `支持按ID或名称搜索过滤`() {
        val entries = listOf(
            ContactEntry(id = 2001L, kind = ContactKind.GROUP, displayName = "大数据班群"),
            ContactEntry(id = 3002L, kind = ContactKind.FRIEND, displayName = "用户 3002"),
        )

        val byId = ExploreFriendsSortLogic.filterAndGroup(entries, "3002")
        assertEquals(1, byId.size)
        assertEquals(3002L, byId[0].items[0].id)

        val byName = ExploreFriendsSortLogic.filterAndGroup(entries, "大数据")
        assertEquals(1, byName.size)
        assertEquals("大数据班群", byName[0].items[0].displayName)
    }
}
