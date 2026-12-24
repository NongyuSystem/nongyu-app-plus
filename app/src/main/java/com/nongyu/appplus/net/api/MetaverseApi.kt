package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.MetaverseRoomDto
import com.nongyu.appplus.net.model.MetaverseRoomListResponse
import com.nongyu.appplus.net.model.UpdatePersonalRoomRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 农屿元宇宙房间 HTTP 接口（对齐后端 `internal/metaverse/handler.go`）。
 *
 * 所有接口均需会话鉴权，返回裸业务结构体；错误响应由 `NetJson.parseErrorEnvelope` 解包。
 */
interface MetaverseApi {

    @GET("metaverse/rooms")
    suspend fun listRooms(
        @Query("type") type: String? = null,
    ): Response<MetaverseRoomListResponse>

    @POST("metaverse/rooms/personal")
    suspend fun ensurePersonalRoom(): Response<MetaverseRoomDto>

    @PATCH("metaverse/rooms/{roomKey}")
    suspend fun updatePersonalRoom(
        @Path("roomKey") roomKey: String,
        @Body body: UpdatePersonalRoomRequest,
    ): Response<MetaverseRoomDto>
}
