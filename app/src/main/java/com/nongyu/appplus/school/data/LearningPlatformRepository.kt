package com.nongyu.appplus.school.data

import com.nongyu.appplus.net.api.TasksApi
import com.nongyu.appplus.net.core.RecipeFetcher
import com.nongyu.appplus.net.model.TaskBoardResponse
import com.nongyu.appplus.net.model.TaskRecipesResponse
import com.nongyu.appplus.net.model.TaskSyncCourse
import com.nongyu.appplus.net.model.TaskSyncRequest
import com.nongyu.appplus.net.model.TaskSyncTask
import com.nongyu.appplus.school.logic.EolCourse
import com.nongyu.appplus.school.logic.EolCourseParser
import com.nongyu.appplus.school.logic.EolTask
import com.nongyu.appplus.school.logic.EolTaskParser
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** 一次任务板加载的结果：可同时带缓存任务板、配方状态和给用户看的结果说明。 */
data class LearningPlatformLoad(
    val board: TaskBoardResponse? = null,
    val recipes: TaskRecipesResponse? = null,
    val message: String? = null,
    val error: String? = null,
)

/**
 * 课程学习平台（EOL 任务板）的数据编排。
 *
 * 后端只下发两段式配方，**不代抓**；这里负责按配方：
 * 1. 取课程列表页并解析 `classId`；
 * 2. 按 `classId` 逐个取任务页并解析任务；
 * 3. 将解析结果一次性 `POST /school/tasks/sync`；
 * 4. 重新拉取任务板，让 UI 立即看到回传结果。
 *
 * 任何上游页面拉取/解析失败都不回传半成品；任务板仍展示上一轮缓存。
 */
class LearningPlatformRepository(
    private val api: TasksApi,
    private val fetchRecipe: (String?, String?, List<RecipeFetcher.CookiePair>) -> String =
        { address, method, cookies -> RecipeFetcher.fetch(address, method, cookies) },
    private val now: () -> OffsetDateTime = { OffsetDateTime.now(ZoneOffset.ofHours(8)) },
) {
    suspend fun load(includeDismissed: Boolean): LearningPlatformLoad {
        val boardRes = runCatching { api.board(includeDismissed) }.getOrElse {
            return LearningPlatformLoad(error = "请求任务板失败：${it.message ?: "网络异常"}")
        }
        if (!boardRes.isSuccessful) {
            return LearningPlatformLoad(error = "任务板接口返回 HTTP ${boardRes.code()}")
        }
        val board = boardRes.body() ?: return LearningPlatformLoad(error = "任务板响应为空")

        val recipeRes = runCatching { api.recipes() }.getOrNull()
        val recipes = recipeRes?.takeIf { it.isSuccessful }?.body()
            ?: return LearningPlatformLoad(
                board = board,
                message = "配方接口暂不可用，仅展示已有任务",
            )
        if (!recipes.needSync) {
            // UI 已展示配方里的「暂不需要同步 · 原因」，这里不再重复一条结果文案。
            return LearningPlatformLoad(board = board, recipes = recipes)
        }
        if (recipes.session != "ok") {
            return LearningPlatformLoad(
                board = board,
                recipes = recipes,
                message = "需要重新登录 WebVPN 后才能同步课程任务",
            )
        }

        val step1 = recipes.steps.firstOrNull { it.step == 1 && !it.address.isNullOrBlank() }
            ?: return LearningPlatformLoad(board = board, recipes = recipes, message = "同步配方缺少课程列表步骤")
        val step2 = recipes.steps.firstOrNull { it.step == 2 && !it.addressTemplate.isNullOrBlank() }
            ?: return LearningPlatformLoad(board = board, recipes = recipes, message = "同步配方缺少任务列表步骤")
        val addressTemplate = step2.addressTemplate
            ?: return LearningPlatformLoad(board = board, recipes = recipes, message = "同步配方缺少任务列表步骤")

        val step1Html = runCatching {
            fetchRecipe(step1.address, step1.method, step1.cookies.toPairs())
        }.getOrElse {
            return LearningPlatformLoad(
                board = board,
                recipes = recipes,
                message = "抓取课程列表失败：${it.message ?: "网络异常"}",
            )
        }
        val courses = EolCourseParser.parse(step1Html)
        if (courses.isEmpty()) {
            return LearningPlatformLoad(
                board = board,
                recipes = recipes,
                message = "未解析到课程，WebVPN 登录可能已失效",
            )
        }

        val parsed = ArrayList<EolCourseTasks>(courses.size)
        for (course in courses) {
            val address = addressTemplate.replace("{classId}", course.classId)
            val html = runCatching {
                fetchRecipe(address, step2.method, step2.cookies.toPairs())
            }.getOrElse {
                return LearningPlatformLoad(
                    board = board,
                    recipes = recipes,
                    message = "抓取「${course.courseName}」任务失败：${it.message ?: "网络异常"}",
                )
            }
            parsed += EolCourseTasks(course, EolTaskParser.parse(html, course.classId, course.courseName))
        }

        val request = TaskSyncRequest(
            op = "sync",
            semester = recipes.semester.orEmpty(),
            fetchedAt = now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            courses = parsed.map { courseTasks ->
                TaskSyncCourse(
                    classId = courseTasks.course.classId,
                    courseName = courseTasks.course.courseName,
                    tasks = courseTasks.tasks.map { task ->
                        TaskSyncTask(
                            taskId = task.taskId,
                            taskName = task.taskName,
                            taskType = task.taskType,
                            deadline = task.deadline,
                            status = task.status,
                            canSubmit = task.canSubmit,
                            canResubmit = task.canResubmit,
                        )
                    },
                )
            },
        )
        val syncRes = runCatching { api.sync(request) }.getOrElse {
            return LearningPlatformLoad(
                board = board,
                recipes = recipes,
                message = "任务回传失败：${it.message ?: "网络异常"}",
            )
        }
        if (!syncRes.isSuccessful) {
            return LearningPlatformLoad(
                board = board,
                recipes = recipes,
                message = "任务回传失败：HTTP ${syncRes.code()}",
            )
        }
        val result = syncRes.body()
        val refreshed = runCatching { api.board(includeDismissed) }.getOrNull()
        val newBoard = if (refreshed?.isSuccessful == true) refreshed.body() ?: board else board
        val totalTasks = parsed.sumOf { it.tasks.size }
        val message = buildString {
            append("已同步 ${parsed.size} 门课程 / $totalTasks 个任务")
            if (result != null && result.added > 0) append("，新增 ${result.added} 个")
            if (result != null && result.updated > 0) append("，更新 ${result.updated} 个")
        }
        // 本轮已经同步完：配方状态更新为「暂不需要同步」，否则界面会继续显示
        // 同步前的「需要同步 · 从未同步过」，与刚刷新的同步水位自相矛盾。
        return LearningPlatformLoad(
            board = newBoard,
            recipes = recipes.copy(needSync = false, reason = null),
            message = message,
        )
    }

    private fun List<com.nongyu.appplus.net.model.TaskCookieDto>.toPairs(): List<RecipeFetcher.CookiePair> =
        map { RecipeFetcher.CookiePair(it.name, it.value) }
}

private data class EolCourseTasks(
    val course: EolCourse,
    val tasks: List<EolTask>,
)
