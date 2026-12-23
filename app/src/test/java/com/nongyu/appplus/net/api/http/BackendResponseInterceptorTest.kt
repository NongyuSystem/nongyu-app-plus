package com.nongyu.appplus.net.api.http

import com.nongyu.appplus.net.core.ApiErrorCode
import com.nongyu.appplus.net.core.NetworkOverlayState
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * 全局后端响应处理拦截器：429 退避重试 / 操作频繁提示 / 写请求不重试 / 升级放行。
 */
class BackendResponseInterceptorTest {

    private lateinit var server: MockWebServer
    private val sleeps = mutableListOf<Long>()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        sleeps.clear()
        NetworkOverlayState.tooltipEvent.value?.let { NetworkOverlayState.consumeTooltip(it.id) }
    }

    @After
    fun tearDown() {
        server.shutdown()
        NetworkOverlayState.tooltipEvent.value?.let { NetworkOverlayState.consumeTooltip(it.id) }
    }

    private fun client(interceptor: BackendResponseInterceptor = BackendResponseInterceptor()): OkHttpClient {
        interceptor.sleepBackoff = { sleeps += it }
        return OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .build()
    }

    private fun rateLimited(): MockResponse =
        MockResponse()
            .setResponseCode(429)
            .setHeader("Content-Type", "application/json; charset=utf-8")
            .setBody("""{"code":"rate_limited","message":"too fast"}""")

    @Test
    fun `GET 429 按 1s 与 3s 退避重试，第三次 429 后提示操作频繁`() {
        repeat(3) { server.enqueue(rateLimited()) }
        val client = client()

        val response = client.newCall(Request.Builder().url(server.url("/feed")).build()).execute()

        assertEquals(429, response.code)
        assertEquals(3, server.requestCount)
        assertEquals(listOf(1000L, 3000L), sleeps)
        val tip = NetworkOverlayState.tooltipEvent.value
        assertNotNull(tip)
        assertEquals("操作频繁，请稍后再试", tip?.message)
    }

    @Test
    fun `GET 429 后恢复 200 立即返回成功`() {
        server.enqueue(rateLimited())
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        val client = client()

        val response = client.newCall(Request.Builder().url(server.url("/feed")).build()).execute()

        assertEquals(200, response.code)
        assertEquals(2, server.requestCount)
        assertEquals(listOf(1000L), sleeps)
        assertNull(NetworkOverlayState.tooltipEvent.value)
    }

    @Test
    fun `POST 429 不重试直接透传给业务域`() {
        server.enqueue(rateLimited())
        val client = client()

        val response = client.newCall(
            Request.Builder().url(server.url("/identity/login")).post(okhttp3.RequestBody.create(null, "{}")).build(),
        ).execute()

        assertEquals(429, response.code)
        assertEquals(1, server.requestCount)
        assertEquals(emptyList<Long>(), sleeps)
        assertNull(NetworkOverlayState.tooltipEvent.value)
    }

    @Test
    fun `课表缓存刷新 429 交给业务域透传不重试`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody("""{"code":"${ApiErrorCode.REFRESH_TOO_SOON}","message":"wait 60s"}"""),
        )
        val client = client()

        val response = client.newCall(
            Request.Builder().url(server.url("/school/jiaowu/cache/course")).delete().build(),
        ).execute()

        assertEquals(429, response.code)
        assertEquals(1, server.requestCount)
        assertEquals(emptyList<Long>(), sleeps)
        assertNull(NetworkOverlayState.tooltipEvent.value)
    }

    @Test
    fun `POST 413 app_sign_too_large 全局提示超过 1 MiB 且不重试`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(413)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody("""{"code":"${ApiErrorCode.APP_SIGN_TOO_LARGE}"}"""),
        )
        val client = client()

        val response = client.newCall(
            Request.Builder().url(server.url("/chat/attachments")).post(okhttp3.RequestBody.create(null, "x")).build(),
        ).execute()

        assertEquals(413, response.code)
        assertEquals(1, server.requestCount)
        assertEquals(emptyList<Long>(), sleeps)
        val tip = NetworkOverlayState.tooltipEvent.value
        assertNotNull(tip)
        assertEquals("文件过大（超过 1 MiB 限制），请压缩后重试", tip?.message)
    }

    @Test
    fun `POST 413 其他或无 code 全局提示文件或请求体过大且不重试`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(413)
                .setHeader("Content-Type", "application/json; charset=utf-8")
                .setBody("""{"code":"${ApiErrorCode.PAYLOAD_TOO_LARGE}"}"""),
        )
        val client = client()

        val response = client.newCall(
            Request.Builder().url(server.url("/school/upload")).post(okhttp3.RequestBody.create(null, "x")).build(),
        ).execute()

        assertEquals(413, response.code)
        assertEquals(1, server.requestCount)
        assertEquals(emptyList<Long>(), sleeps)
        val tip = NetworkOverlayState.tooltipEvent.value
        assertNotNull(tip)
        assertEquals("文件或请求体过大，请压缩后重试", tip?.message)
    }
}
