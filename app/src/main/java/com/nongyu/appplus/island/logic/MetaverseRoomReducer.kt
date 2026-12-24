package com.nongyu.appplus.island.logic

import com.nongyu.appplus.net.model.MetaverseChatBubbleDto
import com.nongyu.appplus.net.model.MetaverseEntityDto

/**
 * 岛屿房间内存运行态快照（纯 Kotlin，无 Android / Compose 依赖）。
 */
data class MetaverseRoomState(
    val roomKey: String = "",
    val mapKey: String = "",
    val mapVersion: Int = 0,
    val selfUserId: Long = 0L,
    val entities: Map<Long, MetaverseEntityDto> = emptyMap(),
    val chats: List<MetaverseChatBubbleDto> = emptyList(),
)

/**
 * 元宇宙房间事件归约器（纯函数，可纯 JVM 单测）。
 */
object MetaverseRoomReducer {
    private const val MAX_CHATS = 30

    fun applySnapshot(
        roomKey: String,
        mapKey: String,
        mapVersion: Int,
        selfUserId: Long,
        entities: List<MetaverseEntityDto>,
        recentChats: List<MetaverseChatBubbleDto>,
    ): MetaverseRoomState = MetaverseRoomState(
        roomKey = roomKey,
        mapKey = mapKey,
        mapVersion = mapVersion,
        selfUserId = selfUserId,
        entities = entities.associateBy { it.userId },
        chats = recentChats.takeLast(MAX_CHATS),
    )

    fun applyUserJoined(state: MetaverseRoomState, entity: MetaverseEntityDto): MetaverseRoomState =
        state.copy(entities = state.entities + (entity.userId to entity))

    fun applyUserLeft(state: MetaverseRoomState, userId: Long): MetaverseRoomState =
        state.copy(entities = state.entities - userId)

    fun applyStateBatch(state: MetaverseRoomState, updates: List<MetaverseEntityDto>): MetaverseRoomState {
        if (updates.isEmpty()) return state
        val next = state.entities.toMutableMap()
        updates.forEach { entity -> next[entity.userId] = entity }
        return state.copy(entities = next)
    }

    fun applyAvatarChanged(state: MetaverseRoomState, userId: Long, avatarHash: String): MetaverseRoomState {
        val existing = state.entities[userId] ?: return state
        return state.copy(entities = state.entities + (userId to existing.copy(avatarHash = avatarHash)))
    }

    /**
     * 追加聊天消息（按非空 `clientMsgId` 去重，最多保留最近 [MAX_CHATS] 条）。
     */
    fun applyChat(state: MetaverseRoomState, bubble: MetaverseChatBubbleDto): MetaverseRoomState {
        if (bubble.clientMsgId.isNotBlank() && state.chats.any { it.clientMsgId == bubble.clientMsgId }) {
            return state
        }
        return state.copy(chats = (state.chats + bubble).takeLast(MAX_CHATS))
    }
}
