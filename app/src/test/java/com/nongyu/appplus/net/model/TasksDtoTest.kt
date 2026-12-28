package com.nongyu.appplus.net.model

import kotlinx.serialization.encodeToString
import org.junit.Assert.assertTrue
import org.junit.Test

class TasksDtoTest {

    @Test
    fun `ack 请求必须把 op 序列化进请求体`() {
        // 少了 op 后端会按 op=sync 处理，回 200 但已读/忽略不会生效。
        val json = NetJson.instance.encodeToString(
            TaskAckRequest(op = "ack", action = "read", taskKeys = listOf("300529211:1")),
        )
        assertTrue(json, json.contains("\"op\":\"ack\""))
        assertTrue(json, json.contains("\"action\":\"read\""))
    }

    @Test
    fun `sync 请求必须把 op 序列化进请求体`() {
        val json = NetJson.instance.encodeToString(TaskSyncRequest(op = "sync"))
        assertTrue(json, json.contains("\"op\":\"sync\""))
    }
}
