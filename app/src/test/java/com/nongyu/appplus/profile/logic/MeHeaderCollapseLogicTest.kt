package com.nongyu.appplus.profile.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「我」页头部滚动折叠逻辑测试。
 *
 * 钉死维护者的三条要求：
 * 1. 初始头像不在正中间，而是相对分割线**上移 10dp**；
 * 2. 滚动中头像/昵称随分割线上移并**缩小**；
 * 3. 完全折叠时头像卡在**顶部边线中间**，昵称在**顶部边线下方**。
 */
class MeHeaderCollapseLogicTest {

    private val w = 1000f
    private val h = 1000f
    private val avatar = 100f
    private val fontSize = 16f
    private val density = 2f // 10dp = 20px

    @Test
    fun `初始分割线在四分之一且头像上移10dp`() {
        val s = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0f)
        assertEquals(250f, s.dividerY, 0.01f)
        // 头像中心 = 分割线 - 10dp(20px)
        assertEquals(230f, s.avatarCenterY, 0.01f)
        // 头像在左侧，不在中间
        assertTrue(s.avatarCenterX < w / 2f)
        assertEquals(avatar, s.avatarDiameterPx, 0.01f)
    }

    @Test
    fun `滚动中头像与昵称都缩小且分割线上移`() {
        val mid = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0.5f)
        val start = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0f)
        assertTrue("分割线应上移", mid.dividerY < start.dividerY)
        assertTrue("头像应缩小", mid.avatarDiameterPx < start.avatarDiameterPx)
        assertTrue("字号应缩小", mid.nameFontSizeSp < start.nameFontSizeSp)
    }

    @Test
    fun `完全折叠时头像卡在顶部中间`() {
        val s = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 1f)
        assertEquals(0f, s.dividerY, 0.01f)
        // 头像水平中点
        assertEquals(w / 2f, s.avatarCenterX, 0.01f)
        // 头像竖直：卡在顶部（半径处），不会越过顶边
        val radius = s.avatarDiameterPx / 2f
        assertEquals(radius, s.avatarCenterY, 0.01f)
        assertTrue("头像应完整在框内", s.avatarCenterY - radius >= 0f)
    }

    @Test
    fun `完全折叠时昵称在顶部边线下方且在头像下面`() {
        val s = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 1f)
        assertEquals(w / 2f, s.nameCenterX, 0.01f)
        // 昵称中心应大于头像底部
        assertTrue("昵称应在头像下方", s.nameCenterY > s.avatarCenterY + s.avatarDiameterPx / 2f)
    }

    @Test
    fun `进度越界被钳制`() {
        val under = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, -1f)
        val start = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0f)
        assertEquals(start, under)

        val over = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 2f)
        val end = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 1f)
        assertEquals(end, over)
    }
}
