package com.nongyu.appplus.secondclass.logic

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 二课平台响应的**外壳剥离**。
 *
 * ## 为什么要剥
 * 二课所有接口统一返回：
 * ```json
 * {"code":"0","message":"成功","content":{ ...业务数据... }}
 * ```
 * 业务数据在 `content` 里。后端 `cacheSubmitHandler` 的 payload 要求
 * **直接是业务对象**，如果整包回传就会多一层 `content`——
 * 后端能存（schema 校验只要求是 object），但客户端读出来取不到字段，
 * UI 永远空白（2026-12-08 实测踩过）。
 *
 * ## 契约
 * 只认这一种形状：`code == "0"` 且 `content` 存在。不写多形状兼容
 * （没有 `data` 兜底、没有裸对象兜底）——形状不对就是契约变了，应当报错暴露。
 */
object PuEnvelope {

    /** 成功码（字符串，不是 int）。 */
    const val SUCCESS_CODE = "0"

    /**
     * 取出业务对象。
     *
     * @throws IllegalArgumentException 不是 JSON 对象 / 有 `content` 但 code 非 0 / 缺 `content`
     */
    fun payloadOf(rawJson: String): JsonElement {
        val obj = Json.parseToJsonElement(rawJson) as? JsonObject
            ?: throw IllegalArgumentException("二课响应不是 JSON 对象")

        val code = (obj["code"] as? JsonPrimitive)?.content
        // code 缺失不算错（后端配方可能直出业务体）；给了就必须是 "0"
        if (code != null && code != SUCCESS_CODE) {
            throw IllegalArgumentException("二课返回错误码 $code")
        }
        return obj["content"]
            ?: throw IllegalArgumentException("二课响应缺少 content")
    }
}
