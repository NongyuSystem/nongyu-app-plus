package com.nongyu.appplus.explore.data

import android.content.Context
import com.nongyu.appplus.explore.logic.ExploreWaterfallLogic
import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory
import com.nongyu.appplus.explore.model.ExploreFeedSnapshot
import com.nongyu.appplus.explore.model.ExploreQueryState
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.FeedItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 探索页真实数据源仓库：对接后端统一内容流 `GET /feed`（帖子、通知、二课活动统一重排，不写 mock 兜底）。
 */
object ExploreRepository {

    suspend fun load(
        context: Context,
        queryState: ExploreQueryState = ExploreQueryState(),
        cursor: String? = null,
    ): ExploreFeedSnapshot = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val qTrimmed = queryState.searchQuery.trim().takeIf { it.isNotEmpty() }
        val feedResp = runCatching {
            NetHolder.feed(appCtx).list(
                source = queryState.category.wireSource,
                pinned = if (queryState.onlyPinned) true else null,
                query = qTrimmed,
                sort = queryState.sort.wireCode,
                cursor = cursor,
                limit = 20,
            )
        }.getOrNull()

        if (feedResp != null && feedResp.isSuccessful) {
            val body = feedResp.body()
            val items = body?.items.orEmpty().mapIndexed { idx, dto ->
                mapFeedItem(dto, idx)
            }
            return@withContext ExploreFeedSnapshot(
                items = items,
                nextCursor = body?.next?.takeIf { it.isNotBlank() },
                hasMore = body?.hasMore ?: false,
                isLoading = false,
                isLoadingMore = false,
                errorMessage = null,
            )
        }

        ExploreFeedSnapshot(
            items = emptyList(),
            nextCursor = null,
            hasMore = false,
            isLoading = false,
            isLoadingMore = false,
            errorMessage = "暂时无法连接到校园服务，请检查网络后重试",
        )
    }

    private fun mapFeedItem(dto: FeedItemDto, idx: Int): ExploreCardItem {
        val (ax, ay) = ExploreWaterfallLogic.deterministicMapAnchor(idx)
        val (category, defaultBadge, metaLeft) = when (dto.sourceType) {
            "announcement" -> Triple(
                ExploreCategory.NOTICE,
                if (dto.pinned) "置顶通知" else "校园通知",
                "官方通知",
            )
            "secondclass_post" -> Triple(
                ExploreCategory.SECOND_CLASS,
                "第二课堂",
                "二课活动",
            )
            "activity" -> Triple(
                ExploreCategory.ACTIVITY,
                "校园活动",
                "农屿活动",
            )
            else -> Triple(
                ExploreCategory.POST,
                if (dto.pinned) "置顶动态" else "校园动态",
                "👍 ${dto.likeCount} · 💬 ${dto.replyCount}",
            )
        }
        return ExploreCardItem(
            id = "feed_${dto.id}",
            feedId = dto.id,
            category = category,
            badgeText = defaultBadge,
            title = dto.title.ifBlank { "校园动态" },
            body = dto.summary?.trim().orEmpty(),
            metaLeft = metaLeft,
            metaRight = dto.feedAt.take(10),
            pinned = dto.pinned,
            hasCoverBand = !dto.coverUrl.isNullOrBlank() || dto.pinned || (idx % 3 == 0),
            fallbackMapX = ax,
            fallbackMapY = ay,
        )
    }
}
