package com.nongyu.appplus.shell.state
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.nongyu.appplus.shell.geometry.BarMetrics
import com.nongyu.appplus.shell.geometry.barTargetHeight
import com.nongyu.appplus.shell.geometry.snapDetailStage
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.model.DetailStage
import com.nongyu.appplus.shell.state.BarMorphState
import com.nongyu.appplus.shell.state.rememberBarMorphState

/**
 * [BarMorphState] 的纯状态转移与占位高度上报守卫单测。
 */
class BarMorphStateTest {

    private val metrics = BarMetrics(
        brief = 128.dp,
        full = 340.dp,
        fullDelete = 384.dp,
        addSchedule = 392.dp,
        scheduleDetail = 210.dp,
    )
    private val navHeight = 62.dp

    private fun newState(): BarMorphState = BarMorphState(metrics, navHeight)

    @Test
    fun `拖拽与松手吸附：允许三档时可进入 FullDelete，仅两档时封顶在 Full`() {
        val state = newState()
        assertEquals(DetailStage.Brief, state.detailStage)

        // 从简介态上拉 250dp（128 + 250 = 378 > 362 中点）
        state.onDragStart()
        assertTrue(state.isDragging)
        state.onDragDelta(250f)
        state.onDragEnd(allowDeleteStage = true)

        assertFalse(state.isDragging)
        assertEquals(0f, state.detailDragDp, 0.0001f)
        assertEquals(DetailStage.FullDelete, state.detailStage)

        // 复位后在不允许删除档的场景（如个人主页画像字段详情卡）上拉同样距离，封顶在 Full
        state.resetToBrief()
        state.onDragStart()
        state.onDragDelta(250f)
        state.onDragEnd(allowDeleteStage = false)
        assertEquals(DetailStage.Full, state.detailStage)
    }

    @Test
    fun `下拉越过简介态五成五阈值时进入退出收拢态`() {
        val state = newState()
        state.onDragStart()
        state.onDragDelta(-65f) // 128 - 65 = 63 < 70.4
        state.onDragEnd(allowDeleteStage = true)

        assertTrue(state.isCollapsing)
        assertFalse(state.isDragging)
    }

    @Test
    fun `常态占位高度仅在 Normal 且高度已稳定等于 navHeight 时上报`() {
        val state = newState()
        assertNull(state.navOccupiedHeightPx)

        // 详情态下实测高度不应污染常态占位高度
        state.barHeight = 128.dp
        state.onContainerHeightMeasured(BarMode.Detail, 320f)
        assertNull(state.navOccupiedHeightPx)

        // 退出途中 barMode 已回 Normal 但 barHeight 尚未回落到 navHeight 时也不上报
        state.onContainerHeightMeasured(BarMode.Normal, 240f)
        assertNull(state.navOccupiedHeightPx)

        // 常态且 barHeight == navHeight 时才正常上报
        state.barHeight = navHeight
        state.onContainerHeightMeasured(BarMode.Normal, 180f)
        assertEquals(180f, state.navOccupiedHeightPx!!, 0.0001f)
    }
}
