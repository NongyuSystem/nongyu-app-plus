package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.TaskAckRequest
import com.nongyu.appplus.net.model.TaskBoardResponse
import com.nongyu.appplus.net.model.TaskRecipesResponse
import com.nongyu.appplus.net.model.TaskSyncRequest
import com.nongyu.appplus.net.model.TaskSyncResultDto
import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * 课程学习平台（EOL 任务板）接口（后端 `internal/school/tasks/`）。
 *
 * 均需 Bearer 鉴权。
 */
interface TasksApi {

    @GET("school/tasks/board")
    suspend fun board(
        @Query("includeDismissed") includeDismissed: Boolean = false,
    ): Response<TaskBoardResponse>

    @GET("school/tasks/recipes")
    suspend fun recipes(
        @Query("semester") semester: String? = null,
    ): Response<TaskRecipesResponse>

    @POST("school/tasks/sync")
    suspend fun ack(@Body body: TaskAckRequest): Response<JsonElement>

    /** `op=sync`：回传 EOL 解析结果；响应字段与 ack 不同。 */
    @POST("school/tasks/sync")
    suspend fun sync(@Body body: TaskSyncRequest): Response<TaskSyncResultDto>
}
