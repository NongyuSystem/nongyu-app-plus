package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 农屿元宇宙房间列表响应（对应后端 `GET /metaverse/rooms`）。
 */
@Serializable
data class MetaverseRoomListResponse(
    val items: List<MetaverseRoomViewDto> = emptyList(),
)

/**
 * 房间视图项（对应后端 `internal/metaverse/types.go` 的 `RoomView`）。
 */
@Serializable
data class MetaverseRoomViewDto(
    val roomKey: String = "",
    val roomType: String = "",
    val mapKey: String = "",
    val ownerUserId: Long? = null,
    val title: String = "",
    val visibility: String = "public",
    val hasPassword: Boolean = false,
    val onlineCount: Int = 0,
    val maxPlayers: Int = 15,
    val active: Boolean = false,
)

/**
 * 房间元数据（对应后端 `POST /metaverse/rooms/personal` 与 `PATCH /metaverse/rooms/:roomKey`）。
 */
@Serializable
data class MetaverseRoomDto(
    val id: Long = 0L,
    val roomKey: String = "",
    val roomType: String = "",
    val mapId: Long = 0L,
    val mapKey: String = "",
    val ownerUserId: Long? = null,
    val title: String = "",
    val visibility: String = "public",
    val maxPlayers: Int = 15,
    val status: String = "active",
    val createdAt: String = "",
    val updatedAt: String = "",
)

/**
 * 房主更新个人房间请求体（`PATCH /metaverse/rooms/:roomKey`）。
 */
@Serializable
data class UpdatePersonalRoomRequest(
    val title: String? = null,
    val visibility: String? = null,
    val password: String? = null,
)

/**
 * 实体状态快照（对应后端 `EntitySnapshot`）。
 */
@Serializable
data class MetaverseEntityDto(
    val userId: Long = 0L,
    val seq: Long = 0L,
    val state: String = "idle",
    val pos: List<Double> = listOf(0.0, 0.0, 0.0),
    val rotY: Double = 0.0,
    val actionId: String = "",
    val avatarHash: String = "",
)

/**
 * 房间内临时聊天气泡（对应后端 `ChatBubble`）。
 */
@Serializable
data class MetaverseChatBubbleDto(
    val userId: Long = 0L,
    val body: String = "",
    val clientMsgId: String = "",
    val sentAt: String = "",
)
