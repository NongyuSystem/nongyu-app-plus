package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class ExploreWaterfallLogicTest {

    private fun item(id: String, cat: ExploreCategory) = ExploreCardItem(
        id = id,
        category = cat,
        badgeText = cat.label,
        title = "标题 $id",
        body = "内容 $id",
        metaLeft = "左",
        metaRight = "右",
    )

    @Test
    fun `layoutTwoColumns places next card into shorter column`() {
        val items = listOf(
            item("1", ExploreCategory.POST),
            item("2", ExploreCategory.NOTICE),
            item("3", ExploreCategory.SECOND_CLASS),
        )
        val result = ExploreWaterfallLogic.layoutTwoColumns(
            items = items,
            cardHeightsPx = listOf(200f, 100f, 150f),
            containerWidthPx = 400f,
            horizontalPaddingPx = 20f,
            columnGapPx = 10f,
            rowGapPx = 10f,
            topOffsetPx = 50f,
        )
        assertEquals(3, result.size)
        // 第 1 张进左列(0), 第 2 张进右列(1), 右列更矮(160 < 260)故第 3 张进右列(1)
        assertEquals(0, result[0].column)
        assertEquals(1, result[1].column)
        assertEquals(1, result[2].column)
        assertEquals(175f, result[0].widthPx, 0.01f)
        assertEquals(50f + 100f + 10f, result[2].yPx, 0.01f)
    }

    @Test
    fun `filterByCategory returns matching items or all`() {
        val items = listOf(
            item("1", ExploreCategory.POST),
            item("2", ExploreCategory.NOTICE),
        )
        assertEquals(2, ExploreWaterfallLogic.filterByCategory(items, ExploreCategory.ALL).size)
        assertEquals(listOf("2"), ExploreWaterfallLogic.filterByCategory(items, ExploreCategory.NOTICE).map { it.id })
    }
}
