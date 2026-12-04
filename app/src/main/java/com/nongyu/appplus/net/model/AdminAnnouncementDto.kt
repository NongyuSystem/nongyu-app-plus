package com.nongyu.appplus.net.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 公告管理端 DTO（后端 `internal/content/announcement/handler.go`）。
 *
 * ## 与用户侧 DTO 的区别
 * | | 用户侧 `AnnouncementDto` | 管理端 `AdminAnnouncementDto` |
 * | --- | --- | --- |
 * | 草稿 | 不返回 | **返回**（`status`） |
 * | 受众 | 无 | `audience` 子对象 |
 * | 版本 | 无 | `publishRevision` |
 *
 * 两者形状不同，不能复用同一个 DTO。
 */

/** 受众（后端 `audienceView`）。`roles` 为空数组时序列化会省略。 */
@Serializable
data class AnnouncementAudienceDto(
    /** 受众范围；具体取值由后端定义（如全校/按角色/按学院）。 */
    val scope: String? = null,
    val roles: List<Int>? = null,
    val college: String? = null,
    val grade: String? = null,
)

/** 管理端单条公告（后端 `adminView`）。时间字段是 RFC3339 字符串。 */
@Serializable
data class AdminAnnouncementDto(
    val id: Long = 0,
    val title: String? = null,
    val body: String? = null,
    /** 发布状态（如 draft / published），由后端定义。 */
    val status: String? = null,
    val publishedAt: String? = null,
    val effectiveFrom: String? = null,
    val expiresAt: String? = null,
    val pinned: Boolean = false,
    val publishRevision: Int = 0,
    val audience: AnnouncementAudienceDto? = null,
)

/** 管理端列表响应（后端 `adminListResponse`）：`{"items":[...],"next":"..."}`。 */
@Serializable
data class AdminAnnouncementListDto(
    val items: List<AdminAnnouncementDto>? = null,
    val next: String? = null,
)

/** 单条信封（详情返回 `{"data":{...}}`）。 */
@Serializable
data class AdminAnnouncementEnvelopeDto(
    val data: AdminAnnouncementDto? = null,
)

/**
 * 新建公告请求（后端 `createRequest`）。
 *
 * ⚠️ 字段名必须与后端 json tag 完全一致：`effectiveFrom` / `expiresAt` / `publish`。
 * 时间为 RFC3339；不设时间就传 null（不要传空串，后端会解析失败）。
 */
@Serializable
data class AdminAnnouncementCreateRequest(
    val title: String,
    val body: String,
    val effectiveFrom: String? = null,
    val expiresAt: String? = null,
    val pinned: Boolean = false,
    val audience: AnnouncementAudienceDto? = null,
    /** 是否立即发布；false = 存草稿。 */
    val publish: Boolean = false,
)

/**
 * 修改公告请求（后端 `updateRequest`）。
 *
 * ## 两个容易写错的地方
 * 1. **全部字段可空**：后端用指针区分「不修改」与「改成空」——
 *    传 null = 不动该字段，不是清空。
 * 2. **清空时间要用独立开关**：`clearEffectiveFrom` / `clearExpiresAt`，
 *    因为只传 null 表达不了「清空」。
 *
 * 若用 kotlinx 的默认值序列化（`encodeDefaults=false`），null 字段不会出现在 JSON 里，
 * 恰好符合「不修改」语义。
 */
@Serializable
data class AdminAnnouncementUpdateRequest(
    val title: String? = null,
    val body: String? = null,
    val effectiveFrom: String? = null,
    @SerialName("clearEffectiveFrom") val clearEffectiveFrom: Boolean? = null,
    val expiresAt: String? = null,
    @SerialName("clearExpiresAt") val clearExpiresAt: Boolean? = null,
    val pinned: Boolean? = null,
    val audience: AnnouncementAudienceDto? = null,
)
