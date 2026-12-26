package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * 帖子域 DTO（后端 `internal/content/post/handler.go`，2026-11-17 逐 handler 对账）。
 *
 * ## ⚠️ 本域的响应形状与 identity 域**不同**，不要套用裸结构体
 * identity 域成功时直接吐业务结构体（`c.JSON(200, addressResponse{...})`），
 * **帖子域用信封**，且有三种：
 *
 * | 形状 | 用在 |
 * | --- | --- |
 * | `{"items":[...],"next":"..."}` | `GET /posts` 列表 |
 * | `{"data":{...},"replies":[...]}` | `GET /posts/:id` 详情 |
 * | `{"data":{...}}` | `POST /posts`、`PATCH /posts/:id`（**HTTP 201 / 200**） |
 * | `{"status":"ok"}` | 删除、点赞、收藏、回复点赞等无载荷操作 |
 *
 * 所以每个端点的 DTO **必须按它自己的信封建**，不能共用一个 `PostDto`。
 *
 * ## 时间字段
 * `publishedAt` / `editedAt` 是 Go `time.Time`，序列化成 **RFC3339 字符串**，
 * 不是 Unix 秒。与 identity 的 `expiresAt`（Long）不同型。
 */

/**
 * 帖子本体（后端 `publicView`）。
 *
 * ⚠️ **`likedByMe` / `favoritedByMe` 只在详情里有值**：后端注释明写
 * 「这两个字段不进列表响应（列表不逐条查反应，成本高且用途低）」。
 * 列表里恒为 `null` 不是 bug。
 */
@Serializable
data class PostDto(
    val id: Long? = null,
    val board: String? = null,
    val title: String? = null,
    val body: String? = null,
    /** `omitempty`：无附件时字段不出现。 */
    val attachments: List<String>? = null,
    val anonymous: Boolean = false,
    /** `omitempty`：无附件时字段不出现。 */
    val attachmentUrls: List<String>? = null,
    /** RFC3339 字符串。 */
    val publishedAt: String? = null,
    /** 未编辑为 `null`。 */
    val editedAt: String? = null,
    val isMine: Boolean? = null,
    val status: String? = null,
    val moderationReason: String? = null,
    /** 仅详情有值。 */
    val likedByMe: Boolean? = null,
    /** 仅详情有值。 */
    val favoritedByMe: Boolean? = null,
    /** 互动计数（2026-12-10 后端 ranking 补全，不透出内部 hotScore）。 */
    val clickCount: Int = 0,
    val likeCount: Int = 0,
    val favoriteCount: Int = 0,
    val replyCount: Int = 0,
    /**
     * 结构化字段（评价贴的 teacherName / courseName / rating）。
     *
     * 后端 `publicView.Detail` 带 `omitempty`：普通帖子没有该字段 → null。
     * #109 只补了 `CreatePostRequest.detail`，漏了响应侧，这里补上，
     * 否则评价查询拿不到评分（UI 只能显示纯文本）。
     */
    val detail: Map<String, JsonElement>? = null,
)

/**
 * `GET /posts` 列表响应：`{"items":[...],"next":"..."}`。
 *
 * `next` 是**游标**（不是页码），`omitempty`，为空表示没有下一页。
 */
@Serializable
data class PostListDto(
    val items: List<PostDto>? = null,
    val next: String? = null,
)

/**
 * 回复（后端 `replyView`）。作者匿名不下发，但 `likedByMe` 要下发以便渲染已选中态。
 *
 * 多级评论（2026-12-19）：`parentReplyId` 为 0/null 表示一级评论，非 0 指向同帖父评论；
 * `likeCount` 用于逐条画点赞数。后端按 publishedAt 升序平铺返回，不返回树。
 */
@Serializable
data class PostReplyDto(
    val id: Long? = null,
    val postId: Long? = null,
    val body: String? = null,
    /** RFC3339 字符串。 */
    val publishedAt: String? = null,
    /** 父评论 id；0/null = 一级评论。 */
    val parentReplyId: Long? = null,
    /** 该评论的点赞数（逐请求现算）。 */
    val likeCount: Int = 0,
    val likedByMe: Boolean? = null,
)

/**
 * `GET /posts/:id` 详情响应：`{"data":{publicView},"replies":[replyView...]}`。
 *
 * ⚠️ 详情**不是**直接把 `publicView` 铺平返回，而是包在 `data` 里、回复另放 `replies`。
 */
@Serializable
data class PostDetailDto(
    val data: PostDto? = null,
    val replies: List<PostReplyDto>? = null,
)

/**
 * 带单个帖子的信封：`{"data":{publicView}}`。
 *
 * 用在 `POST /posts`（201）与 `PATCH /posts/:id`（200）。
 */
@Serializable
data class PostEnvelopeDto(
    val data: PostDto? = null,
)

/** 无载荷操作的成功响应：`{"status":"ok"}`。 */
@Serializable
data class StatusOkDto(
    val status: String? = null,
)

/**
 * 评价列表响应（后端 `reviewListResponse`，2026-11-23 新增的两个评价查询专用）。
 *
 * 形状与普通帖子列表**不同**：多了 `query` 字段回显本次实际使用的过滤条件
 * （后端已 trim）。它用来让 UI 显示「按 张老师 筛选」这类说明，并避免
 * 客户端自己维护一份筛选状态导致回显与后端不一致。
 *
 * `items` 复用 [PostDto]：后端 `toPublic` 出的就是同一种 `publicView`。
 */
@Serializable
data class ReviewListDto(
    val items: List<PostDto>? = null,
    /** 游标，`omitempty`，为空表示没有下一页。 */
    val next: String? = null,
    /**
     * 本次实际使用的过滤条件（已 trim）。
     *
     * 键名由后端决定：按老师查是 `teacherName`，按老师+课程查是 `teacherName` + `courseName`。
     * 用 `Map` 承接而不是固定字段，是为了后端将来加条件时客户端不改代码。
     */
    val query: Map<String, String>? = null,
)

/**
 * `POST /posts` 的请求体（后端 `createRequest`）。
 *
 * `attachments` 是**先调 `/posts/attachments` 上传拿到的标识列表**，不是文件本身。
 */
@Serializable
data class CreatePostRequest(
    val board: String? = null,
    val title: String? = null,
    val body: String? = null,
    val attachments: List<String>? = null,
    val anonymous: Boolean = false,
    /**
     * 结构化字段（评价贴必填）。
     *
     * 课程评价 `board = course_review` 需：
     * - `courseName`（必填，1-128）
     * - `teacherName`（选填，1-64）
     * - `rating`（必填，1-5 整数）
     *
     * 用 `JsonElement` 而不是 `Map<String, Any>`：kotlinx.serialization 无法序列化 Any。
     */
    val detail: Map<String, JsonElement>? = null,
)

/** `PATCH /posts/:id` 的请求体（部分更新，未传的字段不动）。 */
@Serializable
data class UpdatePostRequest(
    val title: String? = null,
    val body: String? = null,
    val attachments: List<String>? = null,
    val detail: Map<String, JsonElement>? = null,
)

/**
 * `POST /posts/:id/replies` 的请求体。
 *
 * `parentReplyId` 为 0/省略表示评论帖子本身（一级评论）；非 0 表示回复同帖某条评论（多级评论）。
 */
@Serializable
data class CreateReplyRequest(
    val body: String? = null,
    val parentReplyId: Long? = null,
)

/**
 * `POST /posts/:id/replies` 的成功响应：`{"data":{replyView}}`（HTTP 201）。
 *
 * 与帖子的 `PostEnvelopeDto` 分开：`data` 里是回复，不是帖子。
 */
@Serializable
data class PostReplyEnvelopeDto(
    val data: PostReplyDto? = null,
)

/**
 * `POST /posts/attachments` 的上传响应：`{"key":"posts/yyyy/MM/uuid.ext"}`。
 *
 * 后端 `UploadResult` 只返回对象 key（不是 id / url）；上传成功后把 [key] 填进
 * [CreatePostRequest] 的 `attachments` 再发帖。
 */
@Serializable
data class UploadAttachmentDto(
    val key: String? = null,
)

/**
 * `GET /posts/type-rules` 单字段规则（后端 `post.DetailRule`）。
 */
@Serializable
data class PostDetailRuleDto(
    val field: String,
    val valueType: String,
    val required: Boolean = false,
    val minLen: Int = 0,
    val maxLen: Int = 0,
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val label: String = "",
)

/**
 * `GET /posts/type-rules` 单个帖子类型配置（后端 `post.TypeRule`）。
 */
@Serializable
data class PostTypeRuleDto(
    val code: String,
    val name: String = "",
    val sortOrder: Int = 0,
    val fields: List<PostDetailRuleDto> = emptyList(),
)

/** `GET /posts/type-rules` 响应：`{"items":[...]}`。 */
@Serializable
data class PostTypeRulesResponseDto(
    val items: List<PostTypeRuleDto> = emptyList(),
)

/** `GET /posts/me/received-summary` 关注者条目。 */
@Serializable
data class WatcherDto(
    val anonymous: Boolean = false,
    val userId: Long? = null,
    val nickname: String = "",
    val avatarUrl: String = "",
    val interactionCount: Int = 0,
    val lastInteractedAt: String = "",
)

/** `GET /posts/me/received-summary` 响应。 */
@Serializable
data class ReceivedSummaryDto(
    val todayLikes: Int = 0,
    val todayFavorites: Int = 0,
    val totalLikes: Int = 0,
    val totalFavorites: Int = 0,
    val watchers: List<WatcherDto> = emptyList(),
)

/** `GET /posts/me/interactions` 互动发起方。 */
@Serializable
data class InteractionActorDto(
    val userId: Long? = null,
    val nickname: String = "",
    val avatarUrl: String = "",
)

/** `GET /posts/me/interactions` 被互动作品摘要。 */
@Serializable
data class InteractionPostDto(
    val id: Long = 0L,
    val title: String = "",
    val board: String = "",
    val coverUrl: String = "",
)

/** `GET /posts/me/interactions` 单条明细。 */
@Serializable
data class ReceivedInteractionItemDto(
    val id: Long = 0L,
    val type: String = "",
    val createdAt: String = "",
    val anonymous: Boolean = false,
    val actor: InteractionActorDto = InteractionActorDto(),
    val post: InteractionPostDto = InteractionPostDto(),
)

/** `GET /posts/me/interactions` 响应：`{"items":[...],"next":"..."}`。 */
@Serializable
data class ReceivedInteractionsListDto(
    val items: List<ReceivedInteractionItemDto> = emptyList(),
    val next: String? = null,
)

/**
 * 发起侧「我的互动」列表中的帖子摘要（后端 `postBriefView`）。
 *
 * `coverUrl` 是后端相对路径（如 `/posts/attachments/...`），用 [com.nongyu.appplus.profile.data.AvatarImageLoader]
 * 加载（它负责拼 BASE_URL 与签名/鉴权）。
 */
@Serializable
data class MyActivityPostDto(
    val id: Long = 0L,
    val title: String = "",
    val board: String = "",
    val coverUrl: String = "",
    val likeCount: Int = 0,
    val favoriteCount: Int = 0,
    val replyCount: Int = 0,
    val clickCount: Int = 0,
)

/** `GET /posts/me/reactions` 单条：我发起的一次点赞或收藏。 */
@Serializable
data class MyReactionItemDto(
    val id: Long = 0L,
    val type: String = "",
    val createdAt: String = "",
    val post: MyActivityPostDto = MyActivityPostDto(),
)

/** `GET /posts/me/reactions` 响应：`{"items":[...],"next":"..."}`。 */
@Serializable
data class MyReactionsListDto(
    val items: List<MyReactionItemDto> = emptyList(),
    val next: String? = null,
)

/** `GET /posts/me/comments` 单条：我发表的一条评论或回复。 */
@Serializable
data class MyCommentItemDto(
    val id: Long = 0L,
    val postId: Long = 0L,
    /** `> 0` 表示回复另一条评论；0/缺失表示一级评论。 */
    val parentReplyId: Long = 0L,
    val body: String = "",
    val publishedAt: String = "",
    val likeCount: Int = 0,
    val likedByMe: Boolean = false,
    val isMine: Boolean = false,
    val post: MyActivityPostDto = MyActivityPostDto(),
)

/** `GET /posts/me/comments` 响应：`{"items":[...],"next":"..."}`。 */
@Serializable
data class MyCommentsListDto(
    val items: List<MyCommentItemDto> = emptyList(),
    val next: String? = null,
)
