package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.AboutAgreementsResponseDto
import com.nongyu.appplus.net.model.AboutContributorsResponseDto
import com.nongyu.appplus.net.model.AboutHistoryResponseDto
import com.nongyu.appplus.net.model.AboutHonorsResponseDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 「关于农屿」只读接口（后端 `internal/extras/about/`，均需 Bearer 会话与 NY1 签名）。
 */
interface AboutApi {

    @GET("about/history")
    suspend fun history(
        @Query("applicationId") applicationId: String,
    ): Response<AboutHistoryResponseDto>

    @GET("about/honors")
    suspend fun honors(): Response<AboutHonorsResponseDto>

    @GET("about/contributors")
    suspend fun contributors(): Response<AboutContributorsResponseDto>

    @GET("about/agreements")
    suspend fun agreements(): Response<AboutAgreementsResponseDto>
}
