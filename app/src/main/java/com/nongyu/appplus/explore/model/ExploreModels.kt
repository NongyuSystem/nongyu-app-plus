package com.nongyu.appplus.explore.model

/**
 * 探索页内容分类（与顶部分类筛选一一对应）。
 */
enum class ExploreCategory(val label: String) {
    ALL("全部"),
    POST("帖子"),
    NOTICE("通知"),
    SECOND_CLASS("二课"),
}

/**
 * 单张探索卡片的数据模型（纯数据，无 Android / Compose 依赖）。
 */
data class ExploreCardItem(
    val id: String,
    val category: ExploreCategory,
    val badgeText: String,
    val title: String,
    val body: String,
    val metaLeft: String,
    val metaRight: String,
    /** 封面色板提示（仅用于区分卡片视觉层次，无网络图片时提供顶部色条或留空）。 */
    val hasCoverBand: Boolean = false,
    /** 默认地图轮廓上的归一化锚点 [0f..1f]（异步排版尚未就绪时作为雷达落点）。 */
    val fallbackMapX: Float = 0.5f,
    val fallbackMapY: Float = 0.45f,
)

/**
 * 探索页数据加载状态。
 */
data class ExploreFeedSnapshot(
    val items: List<ExploreCardItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)
