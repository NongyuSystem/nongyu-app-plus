package com.nongyu.appplus.secondclass

import com.nongyu.appplus.secondclass.logic.PuLoginContract
import com.nongyu.appplus.secondclass.model.PuLoginResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * i川农登录契约测试（2026-12-08 实网 + DEX 印证）。
 *
 * 钉死两个最容易写错的点：
 * 1. 外层字段是 `content` 不是 `data`；
 * 2. `code` 是字符串 `"0"`，用整数比较会一直失败。
 */
class PuLoginContractTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `成功响应从content_loginInfo_token取token`() {
        val raw = """
            {"code":"0","message":"成功",
             "content":{"loginInfo":{"token":"abc123","uid":"570"}}}
        """.trimIndent()
        val r = json.decodeFromString(PuLoginResponse.serializer(), raw)
        assertEquals("0", r.code)
        assertEquals("abc123", r.content?.loginInfo?.token)
    }

    @Test
    fun `code是字符串0而非整数`() {
        // 这条钉死「不能用整数比较」：若把 code 声明成 Int，
        // 后端返回 "0" 会解析失败；用字符串才正确。
        val raw = """{"code":"0","message":"成功","content":{}}"""
        val r = json.decodeFromString(PuLoginResponse.serializer(), raw)
        assertEquals(PuLoginContract.SUCCESS_CODE, r.code)
        assertNotEquals(0, r.code) // String 与 Int 不相等，语义上强调类型
    }

    @Test
    fun `错误码2表示用户不存在`() {
        val raw = """{"code":"2","message":"用户不存在"}"""
        val r = json.decodeFromString(PuLoginResponse.serializer(), raw)
        assertNotEquals(PuLoginContract.SUCCESS_CODE, r.code)
        assertNull(r.content)
        assertEquals("i川农 账号不存在，请检查学号", PuLoginContract.messageForCode(r.code, r.message))
    }

    @Test
    fun `错误码100表示密码格式不对`() {
        val raw = """{"code":"100","message":"密码格式不对"}"""
        val r = json.decodeFromString(PuLoginResponse.serializer(), raw)
        assertEquals("密码格式不对（6~15 位）", PuLoginContract.messageForCode(r.code, r.message))
    }

    @Test
    fun `错误码11表示参数错误`() {
        assertEquals("登录参数错误，请稍后再试", PuLoginContract.messageForCode("11", "参数错误"))
    }

    @Test
    fun `未知错误码回落服务端message`() {
        assertEquals("某个自定义错误", PuLoginContract.messageForCode("999", "某个自定义错误"))
    }

    @Test
    fun `密码长度校验6到15位`() {
        assertEquals("i川农 密码至少 6 位", PuLoginContract.validate("202502204", "12345"))
        assertNull(PuLoginContract.validate("202502204", "123456"))
        assertNull(PuLoginContract.validate("202502204", "123456789012345"))
        assertEquals("i川农 密码最多 15 位", PuLoginContract.validate("202502204", "1234567890123456"))
    }

    @Test
    fun `学号与密码非空校验`() {
        assertEquals("请输入 i川农 账号（学号）", PuLoginContract.validate("", "123456"))
        assertEquals("请输入 i川农 密码", PuLoginContract.validate("202502204", ""))
    }

    @Test
    fun `sid是川农固定值且登录路径带user前缀`() {
        assertEquals("f1c97a0e81c24e98adb1ebdadca0699b", PuLoginContract.SID)
        assertEquals("user/login/v1.0.0/snoLogin", PuLoginContract.LOGIN_PATH)
        assertTrue(PuLoginContract.LOGIN_PATH.startsWith("user/"))
    }
}
