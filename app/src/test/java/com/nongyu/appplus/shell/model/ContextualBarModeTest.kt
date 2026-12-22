package com.nongyu.appplus.shell.model

import androidx.compose.ui.unit.dp
import com.nongyu.appplus.shell.geometry.BarMetrics
import com.nongyu.appplus.shell.geometry.barTargetHeight
import org.junit.Assert.assertEquals
import org.junit.Test

class ContextualBarModeTest {

    @Test
    fun deriveBarMode_returnsContextualWhenNoHigherModeActive() {
        val mode = deriveBarMode(
            addingSchedule = null,
            scheduleDetailId = null,
            hasDetailCourse = false,
            orbMode = OrbMode.Idle,
            hasContextualBar = true,
        )
        assertEquals(BarMode.Contextual, mode)
    }

    @Test
    fun deriveBarMode_inputOverridesContextual() {
        val mode = deriveBarMode(
            addingSchedule = null,
            scheduleDetailId = null,
            hasDetailCourse = false,
            orbMode = OrbMode.Input,
            hasContextualBar = true,
        )
        assertEquals(BarMode.Input, mode)
    }

    @Test
    fun dismissTargetOf_contextualIsNone() {
        assertEquals(DismissTarget.None, dismissTargetOf(BarMode.Contextual))
    }

    @Test
    fun barTargetHeight_contextualUsesOverrideWhenProvided() {
        val metrics = BarMetrics(
            brief = 128.dp,
            full = 340.dp,
            fullDelete = 384.dp,
            addSchedule = 430.dp,
            scheduleDetail = 430.dp,
        )
        assertEquals(
            62.dp,
            barTargetHeight(BarMode.Contextual, false, DetailStage.Brief, 0f, metrics, 62.dp),
        )
        assertEquals(
            50.dp,
            barTargetHeight(BarMode.Contextual, false, DetailStage.Brief, 0f, metrics, 62.dp, contextualOverride = 50.dp),
        )
        assertEquals(
            62.dp,
            barTargetHeight(BarMode.Contextual, true, DetailStage.Brief, 0f, metrics, 62.dp, contextualOverride = 50.dp),
        )
    }
}
