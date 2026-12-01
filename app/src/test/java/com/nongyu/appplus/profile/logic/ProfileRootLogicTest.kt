package com.nongyu.appplus.profile.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRootLogicTest {

    @Test
    fun `shouldSnapRevealed respects threshold and fling velocity`() {
        assertFalse(ProfileRootLogic.shouldSnapRevealed(0.20f, 0f))
        assertTrue(ProfileRootLogic.shouldSnapRevealed(0.40f, 0f))
        assertTrue(ProfileRootLogic.shouldSnapRevealed(0.18f, -900f))
        assertFalse(ProfileRootLogic.shouldSnapRevealed(0.75f, 900f))
    }

    @Test
    fun `soilTopY rises smoothly as revealProgress increases`() {
        val h = 2000f
        val collapsed = ProfileRootLogic.soilTopY(h, 0f)
        val expanded = ProfileRootLogic.soilTopY(h, 1f)
        assertTrue(expanded < collapsed)
    }

    @Test
    fun `hitTestFruit detects each fruit when revealed and ignores when collapsed`() {
        val w = 1080f
        val h = 1920f
        val density = 3f
        val fruits = ProfileRootLogic.layoutFruits(w, h, 1f, density)
        assertEquals(3, fruits.size)

        val middle = fruits[1]
        assertNull(ProfileRootLogic.hitTestFruit(middle.centerX, middle.centerY, w, h, 0.1f, density))
        assertEquals(
            RootFruitId.ANNOUNCEMENTS,
            ProfileRootLogic.hitTestFruit(middle.centerX, middle.centerY, w, h, 1f, density),
        )
    }
}
