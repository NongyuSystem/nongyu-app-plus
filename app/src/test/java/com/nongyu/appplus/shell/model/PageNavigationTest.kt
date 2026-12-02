package com.nongyu.appplus.shell.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageNavigationTest {

    @Test
    fun `parses tabs, timetable setting, profile subpages, and dialogs`() {
        assertEquals(ParsedPageTarget.Tab(0), PageNavigationParser.parse(AppPageId.ALL))
        assertEquals(ParsedPageTarget.Tab(1), PageNavigationParser.parse(AppPageId.TIMETABLE))
        assertEquals(ParsedPageTarget.Tab(2), PageNavigationParser.parse(AppPageId.EXPLORE))
        assertEquals(
            ParsedPageTarget.TimetableSettings("timetable"),
            PageNavigationParser.parse(AppPageId.TIMETABLE_SETTING),
        )
        assertEquals(
            ParsedPageTarget.ProfilePage(AppPageId.PROFILE_ABOUT_HISTORY),
            PageNavigationParser.parse(AppPageId.PROFILE_ABOUT_HISTORY),
        )
        assertEquals(
            ParsedPageTarget.GlobalDialog(AppPageId.DIALOG_UPDATE),
            PageNavigationParser.parse("profile:about:intro@dialog:update"),
        )
        assertNull(PageNavigationParser.parse("unknown_page"))
    }
}
