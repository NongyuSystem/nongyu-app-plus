package com.nongyu.appplus.island.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

class IslandSceneMathTest {

    @Test
    fun computeDiveCamera_matchesGodAndGroundEndpoints() {
        val god = IslandSceneMath.computeDiveCamera(
            yawRad = 0.42f,
            godPitchRad = 0.24f,
            enterProgress = 0f,
        )
        val expectedGod = IslandSceneMath.computeGodEye(0.42f, 0.24f, 26.0f, targetY = -0.8f)
        assertEquals(expectedGod[0], god[0], 1e-4f)
        assertEquals(expectedGod[1], god[1], 1e-4f)
        assertEquals(expectedGod[2], god[2], 1e-4f)
        assertEquals(-0.8f, god[4], 1e-4f)

        val ground = IslandSceneMath.computeDiveCamera(
            yawRad = 0.42f,
            godPitchRad = 0.24f,
            enterProgress = 1f,
        )
        val dist = sqrt(ground[0] * ground[0] + (ground[1] - ground[4]) * (ground[1] - ground[4]) + ground[2] * ground[2])
        assertEquals(6.8f, dist, 1e-3f)
        assertEquals(0.55f, ground[4], 1e-4f)
        // 最终进入俯视视角，pitch 应明显大于初始 0.24rad
        val finalPitch = atan2(ground[1] - ground[4], hypot(ground[0], ground[2]))
        assertTrue(finalPitch > 0.9f)
    }

    @Test
    fun computeDiveCamera_rotatesAndTiltsOverheadMidway() {
        val start = IslandSceneMath.computeDiveCamera(0.0f, 0.24f, 0f)
        val mid = IslandSceneMath.computeDiveCamera(0.0f, 0.24f, 0.5f)
        val startPitch = atan2(start[1] - start[4], hypot(start[0], start[2]))
        val midPitch = atan2(mid[1] - mid[4], hypot(mid[0], mid[2]))
        assertTrue(midPitch > startPitch + 0.3f)
        val midDist = sqrt(mid[0] * mid[0] + (mid[1] - mid[4]) * (mid[1] - mid[4]) + mid[2] * mid[2])
        assertTrue(midDist in 6.8f..26.0f)
    }
}
