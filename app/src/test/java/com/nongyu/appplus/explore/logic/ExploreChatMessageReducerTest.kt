package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.explore.model.ChatUiMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreChatMessageReducerTest {

    private fun pending(clientId: String, seq: Long = 1L) = ChatUiMessage(
        key = "pending_$clientId",
        id = 0L,
        seq = seq,
        senderId = 1L,
        kind = "text",
        body = "hello",
        recalled = false,
        createdAt = "",
        clientMsgId = clientId,
        pending = true,
    )

    private fun confirmed(id: Long, seq: Long, clientMsgId: String = "") = ChatUiMessage(
        key = "msg_${id}_$seq",
        id = id,
        seq = seq,
        senderId = 1L,
        kind = "text",
        body = "hello",
        recalled = false,
        createdAt = "",
        clientMsgId = clientMsgId,
    )

    @Test
    fun `message 先到再 ack 不产生重复 key，pending 被确认消息替换`() {
        var list = listOf(pending("c1"))
        list = ExploreChatMessageReducer.applyMessage(list, confirmed(10L, 5L, "c1"))
        assertEquals(1, list.size)
        assertEquals("msg_10_5", list[0].key)
        assertFalse(list[0].pending)

        list = ExploreChatMessageReducer.applyAck(list, "c1", confirmed(10L, 5L, "c1"))
        assertEquals(1, list.size)
        assertEquals(listOf("msg_10_5"), list.map { it.key })
    }

    @Test
    fun `ack 先到再收到 message 事件不重复追加`() {
        var list = listOf(pending("c1"))
        list = ExploreChatMessageReducer.applyAck(list, "c1", confirmed(10L, 5L, "c1"))
        assertEquals(1, list.size)

        list = ExploreChatMessageReducer.applyMessage(list, confirmed(10L, 5L, "c1"))
        assertEquals(1, list.size)
        assertEquals("msg_10_5", list[0].key)
    }

    @Test
    fun `同一服务端 id 的 message 重复到达只保留一条`() {
        var list = ExploreChatMessageReducer.applyMessage(emptyList(), confirmed(11L, 6L))
        list = ExploreChatMessageReducer.applyMessage(list, confirmed(11L, 6L))
        assertEquals(1, list.size)
        assertEquals("msg_11_6", list[0].key)
    }

    @Test
    fun `sync 合并确认消息并移除对应 pending，未确认 pending 保留`() {
        val current = listOf(
            pending("c1", seq = 1L),
            pending("c2", seq = 2L),
            confirmed(9L, 4L),
        )
        val merged = ExploreChatMessageReducer.applySync(
            current,
            listOf(confirmed(10L, 5L, "c1"), confirmed(11L, 6L)),
        )
        assertEquals(listOf(9L, 10L, 11L), merged.filter { !it.pending }.map { it.id })
        assertEquals(listOf("c2"), merged.filter { it.pending }.map { it.clientMsgId })
        assertEquals(4, merged.size)
        assertEquals(merged.size, merged.map { it.key }.distinct().size)
    }

    @Test
    fun `error 标记 pending 失败后 ack 仍只保留一条确认消息`() {
        var list = ExploreChatMessageReducer.applyError(listOf(pending("c1")), "c1")
        assertFalse(list[0].pending)
        assertTrue(list[0].failed)

        list = ExploreChatMessageReducer.applyAck(list, "c1", confirmed(12L, 7L, "c1"))
        assertEquals(1, list.size)
        assertEquals("msg_12_7", list[0].key)
    }

    @Test
    fun `normalize 对重复 key 与重复 id 去重`() {
        val normalized = ExploreChatMessageReducer.normalize(
            listOf(
                confirmed(10L, 5L),
                confirmed(10L, 5L),
                confirmed(11L, 5L),
                pending("c1", seq = 5L),
                pending("c1", seq = 5L),
            ),
        )
        assertEquals(3, normalized.size)
        assertEquals(normalized.size, normalized.map { it.key }.distinct().size)
        assertEquals(normalized.size, normalized.filter { it.id > 0L }.map { it.id }.distinct().size + normalized.count { it.id == 0L })
    }

    @Test
    fun `mergeHistory 保留缓存旧消息并用服务端同 id 新状态覆盖`() {
        val cached = listOf(
            confirmed(1L, 1L),
            confirmed(2L, 2L).copy(body = "旧正文"),
            confirmed(3L, 3L),
        )
        val server = listOf(
            confirmed(2L, 2L).copy(body = "新正文", recalled = true),
            confirmed(4L, 4L),
        )
        val merged = ExploreChatMessageReducer.mergeHistory(cached, server)
        assertEquals(listOf(1L, 2L, 3L, 4L), merged.map { it.id })
        assertEquals("新正文", merged.first { it.id == 2L }.body)
        assertEquals(true, merged.first { it.id == 2L }.recalled)
        assertEquals(4, merged.size)
    }

    @Test
    fun `prependOlder 合并旧页并去重，oldestConfirmedSeq 取最小确认 seq`() {
        val current = listOf(confirmed(5L, 5L), confirmed(6L, 6L))
        val older = listOf(confirmed(3L, 3L), confirmed(4L, 4L), confirmed(5L, 5L))
        val merged = ExploreChatMessageReducer.prependOlder(current, older)
        assertEquals(listOf(3L, 4L, 5L, 6L), merged.map { it.id })
        assertEquals(3L, ExploreChatMessageReducer.oldestConfirmedSeq(merged))
        assertEquals(null, ExploreChatMessageReducer.oldestConfirmedSeq(listOf(pending("c1"))))
    }

    @Test
    fun `appendPending 若同 clientMsgId 已确认则忽略 pending，避免卡在发送中`() {
        val current = listOf(confirmed(15L, 9L, "c1"))
        val merged = ExploreChatMessageReducer.appendPending(current, pending("c1", seq = 10L))
        assertEquals(1, merged.size)
        assertEquals(15L, merged[0].id)
        assertFalse(merged[0].pending)
    }
}
