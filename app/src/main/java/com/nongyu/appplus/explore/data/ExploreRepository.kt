package com.nongyu.appplus.explore.data

import android.content.Context
import com.nongyu.appplus.explore.logic.ExploreWaterfallLogic
import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory
import com.nongyu.appplus.explore.model.ExploreFeedSnapshot
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.AnnouncementDto
import com.nongyu.appplus.net.model.PostDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * 探索页真实数据源仓库（并行聚合帖子、公告等真实后端数据，不写 mock 兜底）。
 */
object ExploreRepository {

    suspend fun load(context: Context): ExploreFeedSnapshot = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        coroutineScope {
            val postsDeferred = async {
                runCatching { NetHolder.posts(appCtx).list(limit = 20) }.getOrNull()
            }
            val announcementsDeferred = async {
                runCatching { NetHolder.announcements(appCtx).list(limit = 10) }.getOrNull()
            }

            val postsResp = postsDeferred.await()
            val announcementsResp = announcementsDeferred.await()

            val postItems = if (postsResp != null && postsResp.isSuccessful) {
                postsResp.body()?.items.orEmpty().mapIndexed { idx, dto ->
                    mapPost(dto, idx)
                }
            } else {
                emptyList()
            }

            val noticeItems = if (announcementsResp != null && announcementsResp.isSuccessful) {
                announcementsResp.body()?.items.orEmpty().mapIndexed { idx, dto ->
                    mapAnnouncement(dto, idx)
                }
            } else {
                emptyList()
            }

            // 交错混排不同类型卡片，呈现自然的流动式内容流
            val merged = interleave(noticeItems, postItems)
            val err = if (merged.isEmpty() &&
                (postsResp == null || !postsResp.isSuccessful) &&
                (announcementsResp == null || !announcementsResp.isSuccessful)
            ) {
                "暂时无法连接到校园服务，请检查网络后重试"
            } else {
                null
            }

            ExploreFeedSnapshot(
                items = merged,
                isLoading = false,
                errorMessage = err,
            )
        }
    }

    private fun mapPost(dto: PostDto, idx: Int): ExploreCardItem {
        val (ax, ay) = ExploreWaterfallLogic.deterministicMapAnchor(idx)
        val boardLabel = when (dto.board) {
            "course_review" -> "课程评价"
            null, "" -> "校园帖子"
            else -> dto.board
        }
        return ExploreCardItem(
            id = "post_${dto.id ?: idx}",
            category = ExploreCategory.POST,
            badgeText = boardLabel,
            title = dto.title?.takeIf { it.isNotBlank() } ?: "校园动态",
            body = dto.body?.trim().orEmpty(),
            metaLeft = dto.board?.takeIf { it.isNotBlank() }?.let { "#$it" } ?: "广场",
            metaRight = dto.publishedAt?.take(10).orEmpty(),
            hasCoverBand = !dto.attachmentUrls.isNullOrEmpty() || (idx % 3 == 0),
            fallbackMapX = ax,
            fallbackMapY = ay,
        )
    }

    private fun mapAnnouncement(dto: AnnouncementDto, idx: Int): ExploreCardItem {
        val (ax, ay) = ExploreWaterfallLogic.deterministicMapAnchor(idx + 1)
        return ExploreCardItem(
            id = "notice_${dto.id ?: idx}",
            category = ExploreCategory.NOTICE,
            badgeText = if (dto.pinned == true) "置顶通知" else "校园通知",
            title = dto.title?.takeIf { it.isNotBlank() } ?: "校园公告",
            body = dto.body?.trim().orEmpty(),
            metaLeft = "官方通知",
            metaRight = dto.publishedAt?.take(10).orEmpty(),
            hasCoverBand = dto.pinned == true,
            fallbackMapX = ax,
            fallbackMapY = ay,
        )
    }

    private fun interleave(
        first: List<ExploreCardItem>,
        second: List<ExploreCardItem>,
    ): List<ExploreCardItem> {
        val out = ArrayList<ExploreCardItem>(first.size + second.size)
        val max = maxOf(first.size, second.size)
        for (i in 0 until max) {
            if (i < first.size) out += first[i]
            if (i < second.size) out += second[i]
        }
        return out
    }
}
