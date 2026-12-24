package com.nongyu.appplus.island.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class MetaverseMovementTest {

    @Test
    fun step_movesWithinBoundsAndStopsBelowDeadzone() {
        val moved = MetaverseMovement.step(
            current = LocalAvatarState(x = 0.0, z = 0.0),
            joyX = 1f,
            joyY = 0f,
            dtSec = 0.05f,
        )
        assertTrue(moved.moving)
        assertTrue(moved.x > 0.0)
        assertEquals(0.0, moved.z, 1e-6)

        val clamped = MetaverseMovement.step(
            current = LocalAvatarState(x = 17.99, z = 0.0),
            joyX = 1f,
            joyY = 0f,
            dtSec = 0.05f,
        )
        assertEquals(MetaverseMovement.DEFAULT_BOUND, clamped.x, 1e-6)

        val stopped = MetaverseMovement.step(
            current = moved,
            joyX = 0.02f,
            joyY = 0.02f,
            dtSec = 0.05f,
        )
        assertFalse(stopped.moving)
        assertEquals(moved.x, stopped.x, 1e-6)
    }

    @Test
    fun lerpAngle_takesShortestWrapAroundPath() {
        val mid = MetaverseMovement.lerpAngle(PI - 0.1, -PI + 0.1, 0.5)
        // 最短路径跨越 ±π，中点绝对值应接近 π 而非 0
        assertTrue(kotlin.math.abs(mid) > 3.0)
    }
}
