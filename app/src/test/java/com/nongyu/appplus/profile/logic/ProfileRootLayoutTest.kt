package com.nongyu.appplus.profile.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 功能土豆布局测试（含 admin 补丁包的第 6 颗）。
 *
 * 关键不变式：
 * - 默认（普通包）不出现管理端；
 * - 传入 6 颗时不会越界（坐标表有兜底）；
 * - 6 颗位置两两不重叠（否则点不中）。
 */
class ProfileRootLayoutTest {

    private val w = 1080f
    private val h = 1920f
    private val orb = 200f
    private val density = 2f

    private fun layout(visible: List<RootFruitId>) =
        ProfileRootLogic.layoutNodes(w, h, orb, 1f, density, visible)

    @Test
    fun `默认不包含管理端`() {
        val nodes = layout(RootFruitId.entries.filter { it != RootFruitId.ADMIN })
        assertEquals(5, nodes.size)
        assertFalse(nodes.any { it.id == RootFruitId.ADMIN })
    }

    @Test
    fun `admin 包包含 6 颗且含管理端`() {
        val nodes = layout(RootFruitId.entries)
        assertEquals(6, nodes.size)
        assertTrue(nodes.any { it.id == RootFruitId.ADMIN })
    }

    @Test
    fun `6 颗按钮两两不重叠`() {
        val nodes = layout(RootFruitId.entries)
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val a = nodes[i]
                val b = nodes[j]
                val overlapX = a.cardLeftX < b.cardRightX && b.cardLeftX < a.cardRightX
                val overlapY = kotlin.math.abs(a.cardCenterY - b.cardCenterY) <
                    (a.cardHalfHeightPx + b.cardHalfHeightPx) * 0.6f
                assertFalse(
                    "按钮 ${a.id} 与 ${b.id} 重叠",
                    overlapX && overlapY,
                )
            }
        }
    }

    @Test
    fun `命中测试能区分管理端与其它按钮`() {
        val visible = RootFruitId.entries
        val nodes = layout(visible)
        val adminNode = nodes.first { it.id == RootFruitId.ADMIN }
        val hit = ProfileRootLogic.hitTestNode(
            tapX = adminNode.noduleX,
            tapY = adminNode.cardCenterY,
            width = w,
            height = h,
            orbSizePx = orb,
            revealProgress = 1f,
            density = density,
            visible = visible,
        )
        assertEquals(RootFruitId.ADMIN, hit)
    }

    @Test
    fun `普通包点管理端位置不会命中它`() {
        val visible = RootFruitId.entries.filter { it != RootFruitId.ADMIN }
        val adminNode = layout(RootFruitId.entries).first { it.id == RootFruitId.ADMIN }
        val hit = ProfileRootLogic.hitTestNode(
            tapX = adminNode.noduleX,
            tapY = adminNode.cardCenterY,
            width = w,
            height = h,
            orbSizePx = orb,
            revealProgress = 1f,
            density = density,
            visible = visible,
        )
        assertFalse(hit == RootFruitId.ADMIN)
    }
}
