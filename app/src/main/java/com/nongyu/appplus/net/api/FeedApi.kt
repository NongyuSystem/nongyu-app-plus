package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.FeedActivityDetailRequest
import com.nongyu.appplus.net.model.FeedAffinityListDto
import com.nongyu.appplus.net.model.FeedItemDto
import com.nongyu.appplus.net.model.FeedItemRefRequest
import com.nongyu.appplus.net.model.FeedListDto
import com.nongyu.appplus.net.model.FeedSubmitActivitiesRequest
import com.nongyu.appplus.net.model.FeedSubmitActivitiesResult
import com.nongyu.appplus.net.model.StatusOkDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 统一内容流接口（后端 `internal/content/feed/handler.go` & `affinity_handler.go`，需 Bearer）。
 */
interface FeedApi {

    /**
     * `GET /feed` —— 统一内容流分页列表（支持来源筛选、置顶筛选、时间窗、关键词搜索与排序）。
     *
     * @param sort `recommend`（默认）、`hot` 或 `latest`
     */
    @GET("feed")
    suspend fun list(
        @Query("source") source: String? = null,
        @Query("pinned") pinned: Boolean? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("q") query: String? = null,
        @Query("sort") sort: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<FeedListDto>

    /** `GET /feed/:id` —— 单条内容流详情。 */
    @GET("feed/{id}")
    suspend fun detail(@Path("id") id: Long): Response<FeedItemDto>

    /** `POST /feed/affinity/click` —— 记录内容流条目的点击信号。 */
    @POST("feed/affinity/click")
    suspend fun recordClick(@Body body: FeedItemRefRequest): Response<StatusOkDto>

    /** `POST /feed/affinity/engage` —— 记录内容流条目的互动信号。 */
    @POST("feed/affinity/engage")
    suspend fun recordEngage(@Body body: FeedItemRefRequest): Response<StatusOkDto>

    /** `GET /feed/affinity` —— 读取当前用户兴趣亲和度列表。 */
    @GET("feed/affinity")
    suspend fun getAffinity(): Response<FeedAffinityListDto>

    /** `POST /feed/affinity/recompute` —— 触发重算当前用户兴趣亲和度。 */
    @POST("feed/affinity/recompute")
    suspend fun recomputeAffinity(): Response<FeedAffinityListDto>

    /** `POST /feed/secondclass/activities` —— 回灌二课活动列表（需携带 `ingestToken`）。 */
    @POST("feed/secondclass/activities")
    suspend fun submitSecondclassActivities(
        @Body body: FeedSubmitActivitiesRequest,
    ): Response<FeedSubmitActivitiesResult>

    /** `POST /feed/secondclass/activities/:sourceId/detail` —— 局部补全单条二课活动详情。 */
    @POST("feed/secondclass/activities/{sourceId}/detail")
    suspend fun submitSecondclassActivityDetail(
        @Path("sourceId") sourceId: String,
        @Header("X-Ingest-Token") ingestToken: String,
        @Body body: FeedActivityDetailRequest,
    ): Response<StatusOkDto>
}
