package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 课程学习平台（EOL 任务板）契约 DTO，严格对齐后端 `internal/school/tasks/`。
 *
 * ## 后端当前已提供能力
 * - `GET /school/tasks/board?includeDismissed=false` —— 任务板列表、汇总与同步水位
 * - `GET /school/tasks/recipes?semester=` —— 两段式 WebVPN 抓取配方
 * - `POST /school/tasks/sync` —— 回传解析结果（`op=sync`）或标记已读/忽略（`op=ack`）
 *
 * ## 后端当前缺失能力（仅记录，不在客户端造假数据）
 * - 独立「在学课程列表」接口（当前仅能从任务条目中反推有作业的课程）
 * - 课件/章节/公告/测验/讨论区接口
 * - 作业详情（正文、附件、成绩/评语）与在线提交接口
 * - 任务板筛选/分页参数（仅 `includeDismissed`）
 * - 手动强制刷新配方开关（`shouldSync` 固定 1h/6h 间隔）
 */
@Serializable
data class TaskBoardResponse(
    val items: List<TaskBoardItemDto> = emptyList(),
    val summary: TaskBoardSummaryDto = TaskBoardSummaryDto(),
    val syncState: TaskSyncStateDto = TaskSyncStateDto(),
)

@Serializable
data class TaskBoardItemDto(
    val taskKey: String,
    val classId: String,
    val taskId: String,
    val courseName: String,
    val taskName: String,
    val taskType: String? = null,
    val deadline: String? = null,
    val status: String,
    val canSubmit: Boolean = false,
    val canResubmit: Boolean = false,
    val isNew: Boolean = false,
    val read: Boolean = false,
    val dismissed: Boolean = false,
    val firstSeenAt: String = "",
    val lastSyncedAt: String = "",
)

@Serializable
data class TaskBoardSummaryDto(
    val total: Int = 0,
    val unsubmitted: Int = 0,
    val unread: Int = 0,
    val nearestDeadline: String? = null,
)

@Serializable
data class TaskSyncStateDto(
    val lastSyncAt: String? = null,
    val stale: Boolean = false,
)

/**
 * `POST /school/tasks/sync` 的 `op=ack` 载荷：标记已读 / 忽略任务。
 *
 * `op` 不能给默认值：`NetJson` 未开 `encodeDefaults`，带默认值的字段不会序列化，
 * 缺了 `op` 后端会按 `op=sync` 处理（回 200 但什么都不改）。
 */
@Serializable
data class TaskAckRequest(
    val op: String,
    val action: String,
    val taskKeys: List<String>,
)

/** `POST /school/tasks/sync` 的 `op=sync` 载荷：客户端回传解析出的课程任务。 */
@Serializable
data class TaskSyncRequest(
    val op: String,
    val semester: String = "",
    val fetchedAt: String = "",
    val courses: List<TaskSyncCourse> = emptyList(),
)

@Serializable
data class TaskSyncCourse(
    val classId: String,
    val courseName: String,
    val tasks: List<TaskSyncTask> = emptyList(),
)

@Serializable
data class TaskSyncTask(
    val taskId: String,
    val taskName: String,
    val taskType: String = "",
    val deadline: String = "",
    val status: String,
    val canSubmit: Boolean = false,
    val canResubmit: Boolean = false,
)

/** `POST /school/tasks/sync` 在 `op=sync` 时的回执。 */
@Serializable
data class TaskSyncResultDto(
    val added: Int = 0,
    val updated: Int = 0,
    val unchanged: Int = 0,
    // 后端在「没有新任务」时可能回 null（Go nil slice），这里允许为空并在消费处 orEmpty()。
    val newTaskKeys: List<String>? = null,
    val shouldNotify: Boolean = false,
)

@Serializable
data class TaskRecipesResponse(
    val needSync: Boolean = false,
    val reason: String? = null,
    val semester: String? = null,
    val steps: List<TaskRecipeStepDto> = emptyList(),
    val mode: String? = null,
    val session: String = "",
)

@Serializable
data class TaskRecipeStepDto(
    val step: Int,
    val purpose: String,
    val parser: String,
    val address: String? = null,
    val addressTemplate: String? = null,
    val repeatFor: String? = null,
    val method: String,
    val cookies: List<TaskCookieDto> = emptyList(),
)

@Serializable
data class TaskCookieDto(
    val name: String,
    val value: String,
)
