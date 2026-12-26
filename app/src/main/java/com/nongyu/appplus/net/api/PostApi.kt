package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.CreatePostRequest
import com.nongyu.appplus.net.model.CreateReplyRequest
import com.nongyu.appplus.net.model.MyCommentsListDto
import com.nongyu.appplus.net.model.MyReactionsListDto
import com.nongyu.appplus.net.model.PostDetailDto
import com.nongyu.appplus.net.model.PostEnvelopeDto
import com.nongyu.appplus.net.model.PostListDto
import com.nongyu.appplus.net.model.PostReplyEnvelopeDto
import com.nongyu.appplus.net.model.PostTypeRulesResponseDto
import com.nongyu.appplus.net.model.ReceivedInteractionsListDto
import com.nongyu.appplus.net.model.ReceivedSummaryDto
import com.nongyu.appplus.net.model.ReviewListDto
import com.nongyu.appplus.net.model.StatusOkDto
import com.nongyu.appplus.net.model.UpdatePostRequest
import com.nongyu.appplus.net.model.UploadAttachmentDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 帖子域（后端 internal/content/post/，12 条用户侧路由；admin 3 条不接）。
 *
 * ## 响应形状（与 identity 域不同，必须按端点分开）
 *
 * | 端点 | 形状 |
 * | --- | --- |
 * | GET /posts | items + next |
 * | GET /posts/:id | data + replies |
 * | POST /posts | HTTP 201 加 data |
 * | PATCH /posts/:id | data |
 * | POST /posts/:id/replies | HTTP 201 加 data |
 * | 删除 / 点赞 / 收藏 / 回复点赞 | status（后端可能附带 count/state 等额外字段，由 `ignoreUnknownKeys` 忽略） |
 * | posts/reviews 两条 | items + next + query |
 * | posts/me/reactions、posts/me/comments | items + next（发起侧我的互动） |
 *
 * 所有响应 DTO 都按端点各自建模，不共用通用解包器；`items` + `next` 分页中 `next` 为不透明游标，
 * 原样回填到下一页的 `cursor` 查询参数。
 *
 * ## ⚠️ 鉴权：全部端点都需要 Bearer（2026-11-23 后端收紧）
 * 后端提交 481afec 清空 publicReadablePaths，所有业务端点一律要求认证。
 * 历史上 GET /posts 与 GET /posts/:id 曾匿名可读，现已不再。
 *
 * ## 路径不写前导斜杠
 * 与 IdentityApi 同一规则。
 */
interface PostApi {

    /**
     * GET /posts?board=&cursor=&limit=&mine= —— 列表，需 Bearer。
     *
     * @param board 板块过滤（可选）
     * @param cursor 上一页返回的 next 游标（可选）
     * @param mine 为 true 时只看自己发的帖子（后端 2026-11-23 新增）。
     */
    @GET("posts")
    suspend fun list(
        @Query("board") board: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("mine") mine: Boolean? = null,
    ): Response<PostListDto>

    /** `GET /users/:id/posts` —— 查看指定用户已发布且非匿名的公开帖子。需 Bearer。 */
    @GET("users/{id}/posts")
    suspend fun listPublicByAuthor(
        @Path("id") userId: Long,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<PostListDto>

    /** `GET /posts/type-rules` —— 获取全部已启用发帖类型与字段规则（含中文映射）。需 Bearer。 */
    @GET("posts/type-rules")
    suspend fun typeRules(): Response<PostTypeRulesResponseDto>

    /** `GET /posts/me/received-summary` —— 今日/累计获赞与被收藏汇总及关注者列表。需 Bearer。 */
    @GET("posts/me/received-summary")
    suspend fun receivedSummary(): Response<ReceivedSummaryDto>

    /** `GET /posts/me/interactions` —— 我收到的点赞/收藏明细分页列表。需 Bearer。 */
    @GET("posts/me/interactions")
    suspend fun receivedInteractions(
        @Query("type") type: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<ReceivedInteractionsListDto>

    /**
     * `GET /posts/me/reactions` —— 发起侧我的点赞/收藏明细分页列表。需 Bearer。
     *
     * @param type `like` / `favorite` / `all`
     * @param cursor 上一页返回的 `next` 游标，原样透传
     */
    @GET("posts/me/reactions")
    suspend fun myReactions(
        @Query("type") type: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<MyReactionsListDto>

    /** `GET /posts/me/comments` —— 发起侧我的评论/回复明细分页列表。需 Bearer。 */
    @GET("posts/me/comments")
    suspend fun myComments(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<MyCommentsListDto>

    /** GET /posts/:id —— 详情，需 Bearer。回复在 replies，不在 data 里。 */
    @GET("posts/{id}")
    suspend fun detail(@Path("id") id: Long): Response<PostDetailDto>

    /** POST /posts —— 发帖（201）。需 Bearer。 */
    @POST("posts")
    suspend fun create(@Body body: CreatePostRequest): Response<PostEnvelopeDto>

    /** PATCH /posts/:id —— 编辑（部分更新）。需 Bearer，且只能改自己的。 */
    @PATCH("posts/{id}")
    suspend fun update(
        @Path("id") id: Long,
        @Body body: UpdatePostRequest,
    ): Response<PostEnvelopeDto>

    /** DELETE /posts/:id —— 删除。需 Bearer。 */
    @DELETE("posts/{id}")
    suspend fun delete(@Path("id") id: Long): Response<StatusOkDto>

    /**
     * POST /posts/attachments —— 上传单个附件，返回标识。
     *
     * 拿到标识后填进 CreatePostRequest.attachments 再发帖。
     */
    @Multipart
    @POST("posts/attachments")
    suspend fun uploadAttachment(@Part file: MultipartBody.Part): Response<UploadAttachmentDto>

    /** POST /posts/:id/replies —— 回复（201）。需 Bearer。 */
    @POST("posts/{id}/replies")
    suspend fun reply(
        @Path("id") id: Long,
        @Body body: CreateReplyRequest,
    ): Response<PostReplyEnvelopeDto>

    /** POST /posts/:id/like —— 点赞。需 Bearer。 */
    @POST("posts/{id}/like")
    suspend fun like(@Path("id") id: Long): Response<StatusOkDto>

    /** DELETE /posts/:id/like —— 取消点赞。需 Bearer。 */
    @DELETE("posts/{id}/like")
    suspend fun unlike(@Path("id") id: Long): Response<StatusOkDto>

    /** POST /posts/:id/favorite —— 收藏。需 Bearer。 */
    @POST("posts/{id}/favorite")
    suspend fun favorite(@Path("id") id: Long): Response<StatusOkDto>

    /** DELETE /posts/:id/favorite —— 取消收藏。需 Bearer。 */
    @DELETE("posts/{id}/favorite")
    suspend fun unfavorite(@Path("id") id: Long): Response<StatusOkDto>

    /** POST /posts/:id/replies/:replyId/like —— 给回复点赞。需 Bearer。 */
    @POST("posts/{id}/replies/{replyId}/like")
    suspend fun likeReply(
        @Path("id") id: Long,
        @Path("replyId") replyId: Long,
    ): Response<StatusOkDto>

    /** DELETE /posts/:id/replies/:replyId/like —— 取消回复点赞。需 Bearer。 */
    @DELETE("posts/{id}/replies/{replyId}/like")
    suspend fun unlikeReply(
        @Path("id") id: Long,
        @Path("replyId") replyId: Long,
    ): Response<StatusOkDto>

    /**
     * DELETE /posts/:id/replies/:replyId —— 删除**自己的**评论（2026-11-25 新增）。
     *
     * 后端校验作者本人，非作者回错误；成功回 `{"status":"ok"}`。
     * 删帖时后端会级联软删其下所有评论。
     */
    @DELETE("posts/{id}/replies/{replyId}")
    suspend fun deleteReply(
        @Path("id") id: Long,
        @Path("replyId") replyId: Long,
    ): Response<StatusOkDto>

    // ---------- 评价专用查询（后端 2026-11-23 新增） ----------

    /**
     * GET /posts/reviews/teacher?teacherName=&cursor=&limit= —— 按老师查评价。
     *
     * 这是**课程模块的固定入口**，不是通用搜索接口（后端已明确澄清）。
     * 需 Bearer。
     *
     * 响应 ReviewListDto 比普通帖子列表多一个 query 字段，回显实际过滤条件。
     */
    @GET("posts/reviews/teacher")
    suspend fun teacherReviews(
        @Query("teacherName") teacherName: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<ReviewListDto>

    /**
     * GET /posts/reviews/teacher-course?teacherName=&courseName=&cursor=&limit= ——
     * 按「老师 + 课程」查评价。
     *
     * 需 Bearer。同样含 query 回显。
     */
    @GET("posts/reviews/teacher-course")
    suspend fun teacherCourseReviews(
        @Query("teacherName") teacherName: String,
        @Query("courseName") courseName: String,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int? = null,
    ): Response<ReviewListDto>
}
