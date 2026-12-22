package com.nongyu.appplus.island.logic

import com.nongyu.appplus.shell.model.PageNavigationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AllPageSearchCatalogTest {

    @Test
    fun `empty query returns full catalog`() {
        assertEquals(AllPageSearchCatalog.items.size, AllPageSearchCatalog.filter("").size)
        assertEquals(AllPageSearchCatalog.items.size, AllPageSearchCatalog.filter("   ").size)
    }

    @Test
    fun `every catalog item resolves to a valid navigation target`() {
        AllPageSearchCatalog.items.forEach { item ->
            assertNotNull("Unparseable pageId: ${item.pageId}", PageNavigationParser.parse(item.pageId))
        }
    }

    @Test
    fun `filter matches title keyword category and pageId case-insensitively`() {
        assertTrue(AllPageSearchCatalog.filter("二课").any { it.pageId == "second_class" })
        assertTrue(AllPageSearchCatalog.filter("gpa").any { it.pageId == "profile:score" })
        assertTrue(AllPageSearchCatalog.filter("评教").any { it.pageId == "academic:evaluation" })
        assertTrue(AllPageSearchCatalog.filter("扫码").any { it.pageId == "explore:me:scan" })
        assertTrue(AllPageSearchCatalog.filter("不存在的页面XYZ").isEmpty())
    }
}
