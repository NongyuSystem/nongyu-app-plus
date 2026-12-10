package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.profile.model.CampusId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreMapLogicTest {

    @Test
    fun publishPathForCampus_mapsEachCampusAndFallsBackOffCampusToYaan() {
        assertEquals("map_model-yaan.jpeg", ExploreMapLogic.publishPathForCampus(CampusId.YAAN))
        assertEquals("map_model-chengdu.jpeg", ExploreMapLogic.publishPathForCampus(CampusId.CHENGDU))
        assertEquals("map_model-dujiangyan.jpeg", ExploreMapLogic.publishPathForCampus(CampusId.DUJIANGYAN))
        assertEquals("map_model-yaan.jpeg", ExploreMapLogic.publishPathForCampus(CampusId.OFF_CAMPUS))
    }

    @Test
    fun computeFitRect_centersLandscapeImageInsidePortraitContainer() {
        val rect = ExploreMapLogic.computeFitRect(
            containerWidth = 1080f,
            containerHeight = 1920f,
            imageWidth = 1600,
            imageHeight = 1200,
        )
        assertEquals(0f, rect.left, 0.5f)
        assertEquals(1080f, rect.width, 0.5f)
        assertEquals(810f, rect.height, 0.5f)
        assertEquals(555f, rect.top, 0.5f)
    }

    @Test
    fun uniformMapPoints_keepsAllPointsInsideDisplayRect() {
        val rect = MapDisplayRect(left = 0f, top = 500f, width = 1080f, height = 810f)
        val pts = ExploreMapLogic.uniformMapPoints(count = 16, rect = rect)
        assertEquals(16, pts.size)
        pts.forEach { (x, y) ->
            assertTrue("x=$x out of rect", x > rect.left && x < rect.left + rect.width)
            assertTrue("y=$y out of rect", y > rect.top && y < rect.top + rect.height)
        }
    }

    @Test
    fun pickUniformPointsInMask_selectsOnlyInsideOccupiedCells() {
        val cols = 4
        val rows = 4
        val mask = BooleanArray(16)
        // 仅中间 2x2 区域为校区有效区域
        mask[1 * 4 + 1] = true
        mask[1 * 4 + 2] = true
        mask[2 * 4 + 1] = true
        mask[2 * 4 + 2] = true
        val rect = MapDisplayRect(left = 0f, top = 0f, width = 400f, height = 400f)
        val pts = ExploreMapLogic.pickUniformPointsInMask(cols, rows, mask, count = 4, rect = rect)
        assertEquals(4, pts.size)
        pts.forEach { (x, y) ->
            assertTrue("x=$x should be in [100,300]", x in 100f..300f)
            assertTrue("y=$y should be in [100,300]", y in 100f..300f)
        }
    }

    @Test
    fun zoomedScatterPoint_expandsAwayFromZoomOrigin() {
        val (nx, ny) = ExploreMapLogic.zoomedScatterPoint(
            pointX = 200f,
            pointY = 300f,
            originX = 500f,
            originY = 500f,
            scale = 2.0f,
        )
        assertEquals(-100f, nx, 0.1f)
        assertEquals(100f, ny, 0.1f)
    }
}
