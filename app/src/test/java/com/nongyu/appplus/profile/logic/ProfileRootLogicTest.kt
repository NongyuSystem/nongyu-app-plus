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
    fun `stemSoilJunction produces downward-left tangent matching green stem`() {
        val j = ProfileRootLogic.stemSoilJunction(1080f, 1920f, 234f, 1f)
        assertTrue(j.tangentX < 0f)
        assertTrue(j.tangentY > 0f)
    }

    @Test
    fun `layoutNodes balances all 5 buttons across left and right sides`() {
        val w = 1080f
        val h = 1920f
        val orb = 234f
        val density = 3f
        val nodes = ProfileRootLogic.layoutNodes(w, h, orb, 1f, density)
        assertEquals(5, nodes.size)
        assertEquals(
            listOf(
                RootFruitId.SCHOOL_SITE,
                RootFruitId.ABOUT,
                RootFruitId.SETTINGS,
                RootFruitId.ME,
                RootFruitId.INBOX,
            ),
            nodes.map { it.id },
        )
        assertTrue(nodes.any { it.isLeftSide })
        assertTrue(nodes.any { !it.isLeftSide })
        assertTrue(ProfileRootLogic.babyPotatoes.any { it.offsetXFraction < 0f })
        assertTrue(ProfileRootLogic.babyPotatoes.any { it.offsetXFraction > 0f })

        val first = nodes.first()
        assertNull(ProfileRootLogic.hitTestNode(first.noduleX, first.cardCenterY, w, h, orb, 0.1f, density))
        assertEquals(
            RootFruitId.SCHOOL_SITE,
            ProfileRootLogic.hitTestNode(first.noduleX, first.cardCenterY, w, h, orb, 1f, density),
        )
    }
}
