package com.nongyu.appplus.shell.model

import com.nongyu.appplus.island.logic.AllPageSearchCatalog
import com.nongyu.appplus.shell.logic.PageBackStack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 发起侧「我的互动」三个新页面码的 SSOT / 深链 / 返回栈 / 搜索索引一致性测试。
 */
class MyActivityPageCodesTest {

    private val cases = listOf(
        Triple(AppPageId.EXPLORE_MY_LIKES, Page.ExploreSub.MyLikes, "nongyu://page/explore/my/likes"),
        Triple(AppPageId.EXPLORE_MY_FAVORITES, Page.ExploreSub.MyFavorites, "nongyu://page/explore/my/favorites"),
        Triple(AppPageId.EXPLORE_MY_COMMENTS, Page.ExploreSub.MyComments, "nongyu://page/explore/my/comments"),
    )

    @Test
    fun `AppPageId 与 Page path 一致且未与接收侧页面码冲突`() {
        cases.forEach { (id, page, _) ->
            assertEquals(id, page.path)
            assertTrue(PageCodec.ALL_PATHS.contains(id))
            assertEquals(page, PageCodec.parse(id))
            assertEquals(
                ParsedPageTarget.ExplorePage(id),
                PageNavigationParser.parse(id),
            )
            assertEquals("explore:me", PageBackStack.backGroupOf(id))
        }
        assertTrue(PageCodec.ALL_PATHS.contains(AppPageId.EXPLORE_ME_LIKES))
        assertTrue(PageCodec.ALL_PATHS.contains(AppPageId.EXPLORE_ME_FAVORITES))
        assertEquals("explore:workbench", PageBackStack.backGroupOf(AppPageId.EXPLORE_ME_LIKES))
    }

    @Test
    fun `深链可直达三个新页面`() {
        cases.forEach { (id, page, uri) ->
            assertEquals(page, DeepLinkParser.parse(uri))
            assertEquals(id, DeepLinkParser.toPagePath(uri))
        }
    }

    @Test
    fun `全部搜索索引包含三个新页面且均可解析`() {
        cases.forEach { (id, _, _) ->
            val item = AllPageSearchCatalog.items.firstOrNull { it.pageId == id }
            assertNotNull("缺少搜索索引：$id", item)
            assertNotNull(PageNavigationParser.parse(item!!.pageId))
        }
    }
}
