package com.nongyu.appplus.secondclass.logic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * 二课外壳剥离测试。
 *
 * 钉死契约：`{"code":"0","message":"...","content":{...}}` → 返回 `content` 本身。
 * 这层错一次就会让二课 UI 永远空白（2026-12-08 实测），所以值得逐条锁住。
 */
class PuEnvelopeTest {

    @Test
    fun `成功响应返回content本身`() {
        val raw = """{"code":"0","message":"成功","content":{"totalHours":"39.0"}}"""
        val payload = PuEnvelope.payloadOf(raw) as JsonObject
        // 关键：拿到的必须是 content 的内容，不是整包
        assertEquals("39.0", payload["totalHours"]!!.jsonPrimitive.content)
        assertEquals(null, payload["code"])
    }

    @Test
    fun `content是数组时原样返回`() {
        val raw = """{"code":"0","message":"成功","content":[{"a":1},{"a":2}]}"""
        val payload = PuEnvelope.payloadOf(raw)
        assertEquals(2, (payload as kotlinx.serialization.json.JsonArray).size)
    }

    @Test
    fun `code非0抛异常`() {
        val raw = """{"code":"100","message":"密码格式不对","content":null}"""
        val e = assertThrows(IllegalArgumentException::class.java) {
            PuEnvelope.payloadOf(raw)
        }
        // 错误码要出现在消息里，便于定位
        assertEquals(true, e.message!!.contains("100"))
    }

    @Test
    fun `缺content抛异常`() {
        assertThrows(IllegalArgumentException::class.java) {
            PuEnvelope.payloadOf("""{"code":"0","message":"成功"}""")
        }
    }

    @Test
    fun `不是JSON对象抛异常`() {
        assertThrows(IllegalArgumentException::class.java) {
            PuEnvelope.payloadOf("""[]""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            PuEnvelope.payloadOf("""不是JSON""")
        }
    }

    @Test
    fun `code缺失但content存在时仍取content`() {
        // 后端配方若直出业务体（无壳），也要能用——但**不**为别的字段名兜底
        val payload = PuEnvelope.payloadOf("""{"content":{"x":1}}""") as JsonObject
        assertEquals("1", payload["x"]!!.jsonPrimitive.content)
    }

    @Test
    fun `成功码常量是字符串零`() {
        // 二课用的是 String code，不是 int —— 用整数比较会永远失败
        assertEquals("0", PuEnvelope.SUCCESS_CODE)
    }
}
