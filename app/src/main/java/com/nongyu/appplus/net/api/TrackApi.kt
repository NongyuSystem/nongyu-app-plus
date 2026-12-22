package com.nongyu.appplus.net.api

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * 用户行为埋点接口（对应后端 `internal/extras/track/handler.go`）。
 *
 * - 路由：`POST /track/events`（需会话 + NY1 签名，复用 `NetHolder.retrofitFor(context)`）。
 * - 契约：`MaxBatch = 100`，响应为 `{accepted, duplicated, rejected, dropped}`（无外层 Result 信封）。
 */
interface TrackApi {
    @POST("track/events")
    suspend fun reportEvents(@Body body: TrackReportRequestDto): Response<TrackReportResponseDto>
}

@Serializable
data class TrackReportRequestDto(
    val events: List<TrackEventDto>,
)

@Serializable
data class TrackEventDto(
    val eventId: String,
    val eventType: String,
    val eventName: String,
    val clientTsMs: Long,
    val sessionId: String,
    val appVersion: String,
    val platform: String = "android",
    val props: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap(),
)

@Serializable
data class TrackReportResponseDto(
    val accepted: Int = 0,
    val duplicated: Int = 0,
    val rejected: Int = 0,
    val dropped: Int = 0,
)
