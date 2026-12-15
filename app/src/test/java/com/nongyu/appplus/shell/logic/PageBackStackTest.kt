package com.nongyu.appplus.shell.logic

import com.nongyu.appplus.shell.model.PageNavigationRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 返回栈测试：多级返回、无来源回退、清空。 */
class PageBackStackTest {

    private fun req(target: String, source: String, id: Long = 0L) =
        PageNavigationRequest(targetPage = target, sourcePage = source, id = id)

    @Test
    fun `单级返回回到来源页`() {
        val s = PageBackStack()
        s.push(req("profile:me", "profile:roots"))
        assertEquals("profile:roots", s.back())
    }

    @Test
    fun `多级返回逐级回退A到B到C`() {
        val s = PageBackStack()
        s.push(req("profile:me", "profile:roots"))        // roots → me
        s.push(req("profile:score", "profile:me"))        // me → score
        assertEquals(2, s.size)
        assertEquals("profile:me", s.back())              // score → me
        assertEquals("profile:roots", s.back())           // me → roots
        assertEquals(0, s.size)
    }

    @Test
    fun `栈空返回回退到profile`() {
        val s = PageBackStack()
        assertEquals(PageBackStack.FALLBACK_PAGE, s.back())
    }

    @Test
    fun `来源为空时回退到profile`() {
        val s = PageBackStack()
        s.push(req("profile:me", ""))
        assertEquals(PageBackStack.FALLBACK_PAGE, s.back())
    }

    @Test
    fun `peek不弹栈`() {
        val s = PageBackStack()
        s.push(req("profile:me", "profile:roots"))
        assertEquals("profile:roots", s.peekSource())
        assertEquals(1, s.size)
        assertEquals("profile:roots", s.back())
        assertNull(s.peekSource())
    }

    @Test
    fun `clear清空栈`() {
        val s = PageBackStack()
        s.push(req("profile:me", "profile:roots"))
        s.push(req("profile:score", "profile:me"))
        s.clear()
        assertEquals(0, s.size)
        assertEquals(PageBackStack.FALLBACK_PAGE, s.back())
    }

    @Test
    fun `同组子窗体来回切换后一次返回到进入前来源`() {
        val s = PageBackStack()
        s.push(req("explore:me:likes", "explore:me"))
        s.push(req("explore:me:favorites", "explore:me:likes"))
        s.push(req("explore:me:views", "explore:me:favorites"))
        s.push(req("explore:me:likes", "explore:me:views"))
        assertEquals(1, s.size)
        assertEquals("explore:me", s.back("explore:me:likes"))
        assertEquals(0, s.size)
    }

    @Test
    fun `朋友与信息互切不叠栈且子弹窗仍逐级返回`() {
        val s = PageBackStack()
        s.push(req("explore:me:friends", "profile:setting:user"))
        s.push(req("explore:me:messages", "explore:me:friends"))
        s.push(req("explore:me:friends", "explore:me:messages"))
        s.push(req("explore:me:qr", "explore:me:friends"))
        assertEquals(2, s.size)
        assertEquals("explore:me:friends", s.back("explore:me:qr"))
        assertEquals("profile:setting:user", s.back("explore:me:friends"))
        assertEquals(0, s.size)
    }
}
