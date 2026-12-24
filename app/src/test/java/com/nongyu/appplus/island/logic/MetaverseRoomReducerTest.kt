package com.nongyu.appplus.island.logic

import com.nongyu.appplus.net.model.MetaverseChatBubbleDto
import com.nongyu.appplus.net.model.MetaverseEntityDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaverseRoomReducerTest {

    @Test
    fun applySnapshot_andLifecycleEventsWork() {
        var state = MetaverseRoomReducer.applySnapshot(
            roomKey = "plaza-1",
            mapKey = "campus",
            mapVersion = 2,
            selfUserId = 7L,
            entities = listOf(MetaverseEntityDto(userId = 7L, state = "idle")),
            recentChats = listOf(MetaverseChatBubbleDto(userId = 7L, body = "hi", clientMsgId = "c1")),
        )
        assertEquals("plaza-1", state.roomKey)
        assertEquals(1, state.entities.size)

        state = MetaverseRoomReducer.applyUserJoined(state, MetaverseEntityDto(userId = 9L, state = "idle"))
        assertEquals(2, state.entities.size)

        state = MetaverseRoomReducer.applyStateBatch(
            state,
            listOf(MetaverseEntityDto(userId = 9L, seq = 5L, state = "walking", pos = listOf(1.0, 0.0, 2.0))),
        )
        assertEquals("walking", state.entities[9L]?.state)

        state = MetaverseRoomReducer.applyAvatarChanged(state, 9L, "abc123")
        assertEquals("abc123", state.entities[9L]?.avatarHash)

        state = MetaverseRoomReducer.applyUserLeft(state, 9L)
        assertFalse(state.entities.containsKey(9L))
        assertTrue(state.entities.containsKey(7L))
    }

    @Test
    fun applyChat_dedupsByClientMsgIdAndCapsLength() {
        var state = MetaverseRoomState()
        val msg = MetaverseChatBubbleDto(userId = 7L, body = "hello", clientMsgId = "m-1")
        state = MetaverseRoomReducer.applyChat(state, msg)
        state = MetaverseRoomReducer.applyChat(state, msg)
        assertEquals(1, state.chats.size)

        for (i in 1..40) {
            state = MetaverseRoomReducer.applyChat(
                state,
                MetaverseChatBubbleDto(userId = 7L, body = "msg $i", clientMsgId = "k-$i"),
            )
        }
        assertEquals(30, state.chats.size)
        assertEquals("msg 40", state.chats.last().body)
    }
}
