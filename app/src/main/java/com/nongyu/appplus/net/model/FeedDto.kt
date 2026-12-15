package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 统一内容流 DTO（后端 `internal/content/feed/`，2026-12-10 对齐）。
 */

@Serializable
data class FeedItemDto(
    val id: Long,
    val sourceType: String,
    val sourceId: Long,
    val title: String,
    val summary: String? = null,
    val coverUrl: String? = null,
    val feedAt: String,
    val pinned: Boolean = false,
    val expiresAt: String? = null,
    val sponsored: Boolean = false,
    val clickCount: Int = 0,
    val likeCount: Int = 0,
    val favoriteCount: Int = 0,
    val replyCount: Int = 0,
    val payload: JsonElement? = null,
)

@Serializable
data class FeedRefreshHintDto(
    val recipe: JsonElement? = null,
    val ingestToken: String? = null,
    val ingestTTLSeconds: Int? = null,
    val reason: String? = null,
    val staleSeconds: Int = 0,
    val detailRecipe: JsonElement? = null,
    val detailIngestToken: String? = null,
    val detailIngestTTLSeconds: Int? = null,
)

@Serializable
data class FeedListDto(
    val items: List<FeedItemDto> = emptyList(),
    val next: String? = null,
    val hasMore: Boolean = false,
    val refresh: FeedRefreshHintDto? = null,
)

@Serializable
data class FeedActivityInput(
    val id: String,
    val title: String,
    val description: String = "",
    val logo: String = "",
    val addr: String = "",
    val signupStartTime: String = "",
    val signupEndTime: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val realPeriod: String = "",
    val statusName: String = "",
    val typeName: String = "",
    val tagNames: List<String> = emptyList(),
    val allowCollegeNames: List<String> = emptyList(),
    val allowClassNames: List<String> = emptyList(),
    val groupName: String = "",
    val gid: String = "",
)

@Serializable
data class FeedSubmitActivitiesRequest(
    val ingestToken: String,
    val activities: List<FeedActivityInput>,
)

@Serializable
data class FeedSubmitActivitiesResult(
    val accepted: Int = 0,
    val duplicated: Int = 0,
    val skipped: Int = 0,
    val reasons: List<String>? = null,
)

@Serializable
data class FeedActivityDetailRequest(
    val id: String,
    val description: String = "",
    val signupEndTime: String = "",
    val realPeriod: JsonElement,
    val statusName: String = "",
)

@Serializable
data class FeedItemRefRequest(
    val itemId: Long,
)

@Serializable
data class FeedAffinityItemDto(
    val category: String = "",
    val score: Double = 0.0,
    val updatedAt: String = "",
)

@Serializable
data class FeedAffinityListDto(
    val items: List<FeedAffinityItemDto> = emptyList(),
)
