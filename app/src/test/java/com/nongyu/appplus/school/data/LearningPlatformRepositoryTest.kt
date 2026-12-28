package com.nongyu.appplus.school.data

import com.nongyu.appplus.net.api.TasksApi
import com.nongyu.appplus.net.model.TaskAckRequest
import com.nongyu.appplus.net.model.TaskBoardItemDto
import com.nongyu.appplus.net.model.TaskBoardResponse
import com.nongyu.appplus.net.model.TaskCookieDto
import com.nongyu.appplus.net.model.TaskRecipeStepDto
import com.nongyu.appplus.net.model.TaskRecipesResponse
import com.nongyu.appplus.net.model.TaskSyncRequest
import com.nongyu.appplus.net.model.TaskSyncResultDto
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.time.OffsetDateTime
import java.time.ZoneOffset

class LearningPlatformRepositoryTest {

    @Test
    fun `按两段配方抓取并回传课程任务后刷新任务板`() = runBlocking {
        val api = FakeTasksApi()
        val fetched = ArrayList<String>()
        val repo = LearningPlatformRepository(
            api = api,
            fetchRecipe = { address, _, _ ->
                fetched += address.orEmpty()
                if (address.orEmpty().contains("Default.cshtml")) COURSE_HTML else TASK_HTML
            },
            now = { OffsetDateTime.of(2026, 12, 28, 13, 0, 0, 0, ZoneOffset.ofHours(8)) },
        )

        val result = repo.load(includeDismissed = false)

        assertEquals(null, result.error)
        assertEquals(2, fetched.size)
        assertTrue(fetched[0].contains("Default.cshtml"))
        assertTrue(fetched[1].contains("classid=300529211"))
        val sync = requireNotNull(api.syncRequest)
        assertEquals("2026-2027-1", sync.semester)
        assertEquals("2026-12-28T13:00:00+08:00", sync.fetchedAt)
        assertEquals(1, sync.courses.size)
        assertEquals("300529211", sync.courses[0].classId)
        assertEquals("人工智能导论", sync.courses[0].courseName)
        assertEquals("1", sync.courses[0].tasks[0].taskId)
        assertEquals("实验报告汇总", sync.courses[0].tasks[0].taskName)
        assertEquals("2026-12-31T23:59:00+08:00", sync.courses[0].tasks[0].deadline)
        assertEquals(2, api.boardCalls)
        assertEquals(2, result.board?.items?.size)
        assertTrue(result.message.orEmpty().contains("已同步 1 门课程 / 1 个任务"))
        assertEquals(false, result.recipes?.needSync)
        assertEquals(null, result.recipes?.reason)
    }

    @Test
    fun `没有票据时不抓取且保留缓存任务板`() = runBlocking {
        val api = FakeTasksApi(
            recipes = TaskRecipesResponse(
                needSync = true,
                session = "unavailable",
                reason = "用户没有可用的网关票",
            ),
        )
        var fetched = 0
        val repo = LearningPlatformRepository(
            api = api,
            fetchRecipe = { _, _, _ ->
                fetched++
                error("没有票据时不应发上游请求")
            },
        )

        val result = repo.load(includeDismissed = false)

        assertEquals(0, fetched)
        assertEquals(1, api.boardCalls)
        assertEquals(1, result.board?.items?.size)
        assertTrue(result.message.orEmpty().contains("WebVPN"))
    }

    private class FakeTasksApi(
        private val recipes: TaskRecipesResponse = TaskRecipesResponse(
            needSync = true,
            session = "ok",
            semester = "2026-2027-1",
            steps = listOf(
                TaskRecipeStepDto(
                    step = 1,
                    purpose = "enumerate_courses",
                    parser = "eol_courses_v1",
                    address = "https://webvpn.example/Students/Default.cshtml",
                    method = "GET",
                    cookies = listOf(TaskCookieDto("wengine_vpn_ticket", "t")),
                ),
                TaskRecipeStepDto(
                    step = 2,
                    purpose = "fetch_tasks",
                    parser = "eol_class_tasks_v1",
                    addressTemplate = "https://webvpn.example/Students/ClassTasks?classid={classId}",
                    repeatFor = "step1.classIds",
                    method = "GET",
                    cookies = listOf(TaskCookieDto("wengine_vpn_ticket", "t")),
                ),
            ),
        ),
    ) : TasksApi {
        var boardCalls = 0
        var syncRequest: TaskSyncRequest? = null

        override suspend fun board(includeDismissed: Boolean): Response<TaskBoardResponse> {
            boardCalls++
            val items = if (boardCalls == 1) {
                listOf(TaskBoardItemDto("300529211:1", "300529211", "1", "人工智能导论", "实验报告汇总", status = "unsubmitted"))
            } else {
                listOf(
                    TaskBoardItemDto("300529211:1", "300529211", "1", "人工智能导论", "实验报告汇总", status = "unsubmitted"),
                    TaskBoardItemDto("300529211:2", "300529211", "2", "人工智能导论", "习题1", status = "submitted"),
                )
            }
            return Response.success(TaskBoardResponse(items = items))
        }

        override suspend fun recipes(semester: String?): Response<TaskRecipesResponse> =
            Response.success(recipes)

        override suspend fun ack(body: TaskAckRequest): Response<JsonElement> = Response.success(JsonNull)

        override suspend fun sync(body: TaskSyncRequest): Response<TaskSyncResultDto> {
            syncRequest = body
            return Response.success(TaskSyncResultDto(added = 1))
        }
    }

    companion object {
        private const val COURSE_HTML = """
            <table id="mytable"><tbody>
              <tr id="row0"><td>1</td><td>
                <a href="/Courses/Default?courseid=21219864"><img src="i.gif"></a>
                <a href="/Students/ClassTasks?classid=300529211">人工智能导论</a>
              </td></tr>
            </tbody></table>
        """

        private const val TASK_HTML = """
            <table id="mytable1"><thead><tr>
              <th>No.</th><th>任务名称</th><th>类型</th><th>开始/截止</th><th>操作</th>
            </tr></thead><tbody><tr>
              <td>1</td><td>实验报告汇总</td><td>上传文件</td>
              <td><span class="red">2026-12-31 23:59</span></td>
              <td><a href="/Students/ClassTaskSubmit?classid=300529211&taskid=1">提交</a></td>
            </tr></tbody></table>
        """
    }
}
