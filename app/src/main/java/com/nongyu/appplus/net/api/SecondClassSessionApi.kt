package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.PuTokenClearDto
import com.nongyu.appplus.net.model.PuTokenStatusDto
import com.nongyu.appplus.net.model.PuTokenSubmitDto
import com.nongyu.appplus.net.model.PuTokenSubmitRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * i川农（PU）token 托管接口（与后端 `internal/school/secondclass/putoken.go` 对齐）。
 *
 * ## 与 [WebVpnApi] 完全同构的三条路由
 * | 路由 | 用途 |
 * | --- | --- |
 * | `POST /school/secondclass-session` | 提交 PU token，后端加密保管 |
 * | `GET /school/secondclass-session` | 查询是否已保管（**永不回 token 值**） |
 * | `DELETE /school/secondclass-session` | 清除（登出 / token 失效） |
 *
 * ## 为什么必须托管到后端而不是存客户端
 * 二课平台 `jk.sicau.edu.cn` 需要 `x-access-token`；把 token 交给后端保管后，
 * 后端可代客户端取二课数据，客户端本地不落任何 token（与 WebVPN 票同一安全边界）。
 *
 * ## 全部需要 Bearer
 * 身份只来自认证中间件（`requireUserID`），无票即 401；请求体绝不接受 userID。
 */
interface SecondClassSessionApi {

    /** `POST /school/secondclass-session` —— 提交 token。 */
    @POST("school/secondclass-session")
    suspend fun submit(@Body body: PuTokenSubmitRequest): Response<PuTokenSubmitDto>

    /** `GET /school/secondclass-session` —— 查询是否已保管（**永不回 token 值**）。 */
    @GET("school/secondclass-session")
    suspend fun status(): Response<PuTokenStatusDto>

    /** `DELETE /school/secondclass-session` —— 清除。响应 `{"cleared":true}`。 */
    @DELETE("school/secondclass-session")
    suspend fun clear(): Response<PuTokenClearDto>
}
