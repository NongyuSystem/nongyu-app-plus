package com.nongyu.appplus.shell.state

import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.PageNavigationRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellNavigationStateTest {

    private fun nav(id: Long, targetPage: String) = PageNavigationRequest(
        id = id,
        targetPage = targetPage,
        sourcePage = "",
    )

    @Test
    fun resetOverlays_clearsAllRootFlagsIncludingAllSearch() {
        val state = ShellNavigationState().apply {
            learningPlatformOpen = true
            islandOpen = true
            allSearchOpen = true
            pendingExploreNavigation = nav(1L, AppPageId.EXPLORE)
            pendingProfileNavigation = nav(2L, AppPageId.PROFILE)
        }
        assertTrue(state.rootOverlayOpen)

        state.resetOverlays()

        assertFalse(state.rootOverlayOpen)
        assertFalse(state.learningPlatformOpen)
        assertFalse(state.islandOpen)
        assertFalse(state.allSearchOpen)
        assertNull(state.secondClassPage)
        assertNull(state.academicPage)
        assertNull(state.pendingExploreNavigation)
        assertNull(state.pendingProfileNavigation)
    }

    @Test
    fun applyNavigation_exploreSettingsClearsPreviousAllSearchAndLearningPlatform() {
        val state = ShellNavigationState().apply {
            allSearchOpen = true
            learningPlatformOpen = true
        }
        var selectedTab = -1
        var openedSection: SettingsSectionKey? = null
        var consumedId = -1L

        state.applyNavigation(
            nav = nav(99L, AppPageId.EXPLORE_SETTINGS),
            onSelectTab = { selectedTab = it },
            onOpenSettings = { sec, _ -> openedSection = sec },
            onCloseSettings = {},
            onConsumePending = { consumedId = it },
            onNavigateHost = { _, _ -> },
            onForceGuide = {},
        )

        assertEquals(AppPageId.TAB_EXPLORE, selectedTab)
        assertEquals(SettingsSectionKey.Activity, openedSection)
        assertEquals(99L, consumedId)
        assertFalse(state.allSearchOpen)
        assertFalse(state.learningPlatformOpen)
        assertFalse(state.rootOverlayOpen)
    }

    @Test
    fun applyNavigation_allSearchAndLearningPlatformAreMutuallyExclusive() {
        val state = ShellNavigationState()
        state.applyNavigation(
            nav = nav(1L, AppPageId.ALL_SEARCH),
            onSelectTab = {},
            onOpenSettings = { _, _ -> },
            onCloseSettings = {},
            onConsumePending = {},
            onNavigateHost = { _, _ -> },
            onForceGuide = {},
        )
        assertTrue(state.allSearchOpen)
        assertTrue(state.rootOverlayOpen)

        state.applyNavigation(
            nav = nav(2L, AppPageId.LEARNING_PLATFORM),
            onSelectTab = {},
            onOpenSettings = { _, _ -> },
            onCloseSettings = {},
            onConsumePending = {},
            onNavigateHost = { _, _ -> },
            onForceGuide = {},
        )
        assertFalse(state.allSearchOpen)
        assertTrue(state.learningPlatformOpen)
        assertTrue(state.rootOverlayOpen)
    }

    @Test
    fun shouldHideBottomBar_keepsBarForExplorePostDetail() {
        val state = ShellNavigationState()

        assertFalse(state.shouldHideBottomBar(AppPageId.TAB_EXPLORE))

        // 帖子详情用上下文底栏「原地变形」承载底部互动栏，因此不能隐藏底栏
        state.exploreSubpage = AppPageId.explorePostDetail(42L)
        assertFalse(state.shouldHideBottomBar(AppPageId.TAB_EXPLORE))

        state.exploreSubpage = AppPageId.EXPLORE_ME_SCAN
        assertTrue(state.shouldHideBottomBar(AppPageId.TAB_EXPLORE))

        state.exploreSubpage = AppPageId.EXPLORE_ME
        assertFalse(state.shouldHideBottomBar(AppPageId.TAB_EXPLORE))
    }
}
