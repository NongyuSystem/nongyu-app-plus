package com.nongyu.appplus.profile.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 「我」页头部滚动折叠逻辑测试（维护者 2026-12-08 修正版）。
 *
 * 钉死四条：
 * 1. 头像与名称始终在**左侧**，水平位置固定；
 * 2. 初始头像中心在分割线**上方 10dp**（不压线）；
 * 3. 滚动中头像/昵称同步缩小、同步上移，**相对位置保持不变**；
 * 4. 到顶后头像**上边缘**卡在顶部边线，昵称在顶部边线下方一点。
 */
class MeHeaderCollapseLogicTest {

    private val w = 1000f
    private val h = 1000f
    private val avatar = 100f
    private val fontSize = 16f
    private val density = 2f // 10dp = 20px

    @Test
    fun `水平位置固定-头像与昵称始终在左侧不随进度变化`() {
        val start = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0f)
        val end = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 1f)

        assertEquals(start.avatarCenterX, end.avatarCenterX, 0.01f)
        assertEquals(start.nameLeftPx, end.nameLeftPx, 0.01f)
        // 昵称始终在头像右侧
        assertTrue(end.nameLeftPx > end.avatarCenterX)
        // 且都在画面左半边
        assertTrue(end.avatarCenterX < w / 2f)
        assertTrue(end.nameLeftPx < w / 2f)
    }

    @Test
    fun `初始头像在分割线上方10dp`() {
        val s = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0f)
        assertEquals(250f, s.dividerY, 0.01f)
        // 分割线 - 头像中心 = 10dp = 20px
        assertEquals(20f, s.dividerY - s.avatarCenterY, 0.01f)
        assertEquals(avatar, s.avatarDiameterPx, 0.01f)
    }

    @Test
    fun `滚动中同步上移并缩小且相对位置不变`() {
        val start = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0f)
        val mid = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0.5f)

        assertTrue("分界线上移", mid.dividerY < start.dividerY)
        assertTrue("头像上移", mid.avatarCenterY < start.avatarCenterY)
        assertTrue("头像缩小", mid.avatarDiameterPx < start.avatarDiameterPx)
        assertTrue("字号缩小", mid.nameFontSizeSp < start.nameFontSizeSp)

        // 昵称与头像的相对竖直距离保持稳定（两者同步移动）
        val startGap = start.nameCenterY - start.avatarCenterY
        val midGap = mid.nameCenterY - mid.avatarCenterY
        assertEquals("昵称与头像相对位置应保持", startGap, midGap, 2f)
    }

    @Test
    fun `到顶时头像上方五分之二露在卡片外`() {
        val s = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 1f)
        assertEquals(0f, s.dividerY, 0.01f)
        // 中心 = 直径*0.1 → 上边缘 = 0.1d - 0.5d = -0.4d
        // 即上方 2/5 露在卡片外（负值），下方 3/5 在卡内
        val topEdge = s.avatarCenterY - s.avatarDiameterPx / 2f
        assertEquals(-s.avatarDiameterPx * 0.4f, topEdge, 0.01f)
    }

    @Test
    fun `到顶时昵称顶到卡片顶边`() {
        val s = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 1f)
        val nameHeightPx = fontSize * density * 1.2f
        // 昵称中心 = 半个字高 + 2dp(4px)，紧贴顶边下方
        assertEquals(nameHeightPx / 2f + 4f, s.nameCenterY, 0.01f)
        assertTrue("昵称文字顶部不应超出卡片", s.nameCenterY - nameHeightPx / 2f >= 0f)
    }

    @Test
    fun `进度越界被钳制`() {
        val start = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 0f)
        val end = MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 1f)
        assertEquals(start, MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, -1f))
        assertEquals(end, MeHeaderCollapseLogic.compute(w, h, avatar, fontSize, density, 2f))
    }
}
