package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory

/**
 * 瀑布流单卡排布结果（纯坐标，单位 px，无 Android / Compose 依赖）。
 */
data class WaterfallPlacement(
    val item: ExploreCardItem,
    val column: Int,
    val xPx: Float,
    val yPx: Float,
    val widthPx: Float,
    val heightPx: Float,
) {
    val centerXPx: Float get() = xPx + widthPx / 2f
    val centerYPx: Float get() = yPx + heightPx / 2f
}

/**
 * 探索页两列等宽不等高流动式瀑布流纯逻辑（可纯 JVM 单测）。
 */
object ExploreWaterfallLogic {

    /**
     * 按两列等宽、高度随内容变化的规则排布卡片，始终把下一张放入当前较矮的一列。
     */
    fun layoutTwoColumns(
        items: List<ExploreCardItem>,
        cardHeightsPx: List<Float>,
        containerWidthPx: Float,
        horizontalPaddingPx: Float,
        columnGapPx: Float,
        rowGapPx: Float,
        topOffsetPx: Float,
    ): List<WaterfallPlacement> {
        if (items.isEmpty() || containerWidthPx <= 0f) return emptyList()
        val colWidth = ((containerWidthPx - horizontalPaddingPx * 2f - columnGapPx) / 2f)
            .coerceAtLeast(1f)
        val colHeights = floatArrayOf(topOffsetPx, topOffsetPx)
        val placements = ArrayList<WaterfallPlacement>(items.size)

        items.forEachIndexed { index, item ->
            val h = cardHeightsPx.getOrElse(index) { 0f }.coerceAtLeast(1f)
            val col = if (colHeights[0] <= colHeights[1]) 0 else 1
            val x = horizontalPaddingPx + col * (colWidth + columnGapPx)
            val y = colHeights[col]
            placements += WaterfallPlacement(
                item = item,
                column = col,
                xPx = x,
                yPx = y,
                widthPx = colWidth,
                heightPx = h,
            )
            colHeights[col] = y + h + rowGapPx
        }
        return placements
    }

    /**
     * 按分类过滤卡片。
     */
    fun filterByCategory(
        items: List<ExploreCardItem>,
        category: ExploreCategory,
    ): List<ExploreCardItem> {
        if (category == ExploreCategory.ALL) return items
        return items.filter { it.category == category }
    }

    /**
     * 基于卡片内容估算确定性高度因子，用于预排占位或单测对比；实际 UI 会用真实测量高度。
     */
    fun deterministicMapAnchor(index: Int): Pair<Float, Float> {
        val anchors = listOf(
            0.30f to 0.24f,
            0.69f to 0.25f,
            0.70f to 0.41f,
            0.31f to 0.42f,
            0.31f to 0.60f,
            0.69f to 0.69f,
            0.38f to 0.74f,
            0.66f to 0.78f,
        )
        return anchors[index % anchors.size]
    }
}
