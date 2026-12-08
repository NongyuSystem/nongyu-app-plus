package com.nongyu.appplus.secondclass.logic

import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * 按二课配方执行一次取数请求（POST form，带后端注入的 headers）。
 *
 * ## 为什么不复用 `net/core/RecipeFetcher`
 * 那个是**教务**取数专用：只支持 GET、只带 Cookie、按 GBK 解码、关重定向。
 * 二课是**公网 HTTPS + POST form + 自定义 headers（含 x-access-token）+ JSON 响应**，
 * 两者协议层不同，硬塞进一个类会让每个参数都变成开关。
 *
 * ## 客户端不决定任何事
 * 地址、方法、Content-Type、headers、字段全部来自后端下发的配方。
 * 客户端只做「执行」——这是维护者硬约束。
 *
 * ## 凭据
 * 已托管 token 时后端会把 `x-access-token` 注入配方 `headers`，
 * 客户端**不需要也不应该**自己持有 token。
 *
 * ## 同步阻塞
 * [fetch] 是同步调用，调用方必须已在 IO 线程。
 */
object SecondClassRecipeFetcher {

    private const val TIMEOUT_SECONDS = 20L

    /** 一个 header 对（名字与值都由后端下发）。 */
    data class HeaderPair(val name: String, val value: String)

    /**
     * 执行配方请求，返回响应体文本（JSON）。
     *
     * @param address 完整地址（后端下发的 `BASE + path`）
     * @param method 请求方式，空则 POST（二课配方全是 POST）
     * @param contentType 配方声明的类型，`form` 走表单、其它按 JSON
     * @param headers 配方 headers（可能含后端注入的 `x-access-token`）
     * @param formFields 表单字段（来自配方 fields；本类目前只传空，因为
     *   `secondclassCredit` 配方 `Fields` 为空）
     * @throws IllegalStateException HTTP 非 2xx
     */
    fun fetch(
        address: String,
        method: String?,
        contentType: String?,
        headers: List<HeaderPair>,
        formFields: Map<String, String> = emptyMap(),
    ): String {
        require(address.isNotBlank()) { "配方缺少地址" }
        val httpMethod = method.orEmpty().ifBlank { "POST" }.uppercase()

        val builder = Request.Builder().url(address)
        // 配方 headers 原样照发（含后端注入的凭据头）。
        for (h in headers) {
            if (h.name.isNotBlank()) builder.header(h.name, h.value)
        }

        val request = when (httpMethod) {
            "POST" -> {
                val body = if (contentType.orEmpty().contains("form", ignoreCase = true)) {
                    FormBody.Builder().apply {
                        for ((k, v) in formFields) add(k, v)
                    }.build()
                } else {
                    "".toRequestBody("application/json".toMediaType())
                }
                builder.post(body).build()
            }

            "GET" -> builder.get().build()

            else -> error("不支持的请求方式：$httpMethod")
        }

        return client().newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                // 二课 token 失效是 401/403，调用方据此触发重新登录。
                error("二课取数失败：HTTP ${resp.code}")
            }
            resp.body?.string().orEmpty()
        }
    }

    private val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    private var injectedClient: OkHttpClient? = null

    internal fun setClientForTest(client: OkHttpClient?) {
        injectedClient = client
    }

    internal fun resetForTest() {
        injectedClient = null
    }

    private fun client(): OkHttpClient = injectedClient ?: defaultClient
}
