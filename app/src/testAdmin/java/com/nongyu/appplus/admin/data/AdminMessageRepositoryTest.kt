package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminMessageApi
import com.nongyu.appplus.net.model.AdminNotifyRequest
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * 消息管理端 2 条路由契约测试。
 *
 * 重点：本地前置校验（空收件人 / 超 500 人）不该发请求；
 * `sourceObjectId` 作为幂等键必须原样发出。
 */
class AdminMessageRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminMessageRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminMessageApi::class.java)
        repo = AdminMessageRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `列表走 GET admin messages`() = runTest {
        enqueue("""{"items":[]}""")
        repo.list()
        assertEquals("/admin/messages", server.takeRequest().path)
    }

    @Test
    fun `列表参数名是 recipientId`() = runTest {
        enqueue("""{"items":[]}""")
        repo.list(recipientId = 7, kind = "notify", limit = 10)
        val path = server.takeRequest().path!!
        assertTrue("应含 recipientId=7：$path", path.contains("recipientId=7"))
        assertTrue("应含 kind：$path", path.contains("kind=notify"))
    }

    @Test
    fun `列表解出条目与游标`() = runTest {
        enqueue(
            """{"items":[{"id":1,"recipientId":7,"kind":"notify","title":"标题","body":"正文","hits":2,"createdAt":"2026-12-01T00:00:00Z"}],"next":"c1"}""",
        )
        val r = repo.list()
        val data = (r as AdminResult.Success).data
        assertEquals(1, data.first.size)
        assertEquals(7L, data.first[0].recipientId)
        assertEquals(2, data.first[0].hits)
        assertEquals("c1", data.second)
    }

    @Test
    fun `空收件人本地拦下不发请求`() = runTest {
        val r = repo.notify(AdminNotifyRequest(title = "t", body = "b", recipientIds = emptyList()))
        assertTrue(r is AdminResult.Failure)
        assertTrue((r as AdminResult.Failure).message.contains("不能为空"))
        assertEquals("不应发出请求", 0, server.requestCount)
    }

    @Test
    fun `超过500人本地拦下不发请求`() = runTest {
        val tooMany = (1L..501L).toList()
        val r = repo.notify(AdminNotifyRequest(title = "t", body = "b", recipientIds = tooMany))
        assertTrue(r is AdminResult.Failure)
        assertTrue((r as AdminResult.Failure).message.contains("500"))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `恰好500人允许发送`() = runTest {
        enqueue("""{"ok":true,"sent":500}""")
        val ok = (1L..500L).toList()
        val r = repo.notify(AdminNotifyRequest(title = "t", body = "b", recipientIds = ok))
        assertTrue(r is AdminResult.Success)
        assertEquals(500, (r as AdminResult.Success).data.sent)
    }

    @Test
    fun `推送走 POST 且 sourceObjectId 原样发出`() = runTest {
        enqueue("""{"ok":true,"sent":2,"failed":[]}""")
        repo.notify(
            AdminNotifyRequest(
                title = "停水",
                body = "今晚 22 点",
                recipientIds = listOf(1, 2),
                sourceObjectId = "notice-2026-12-07",
            ),
        )
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/admin/messages/notify", req.path)
        val sent = req.body.readUtf8()
        assertTrue("应含幂等键：$sent", sent.contains("notice-2026-12-07"))
        assertTrue("应含收件人：$sent", sent.contains("\"recipientIds\":[1,2]"))
    }

    @Test
    fun `推送结果能解出失败列表`() = runTest {
        enqueue("""{"ok":true,"sent":1,"failed":[9]}""")
        val r = repo.notify(AdminNotifyRequest(title = "t", body = "b", recipientIds = listOf(1, 9)))
        val data = (r as AdminResult.Success).data
        assertEquals(1, data.sent)
        assertEquals(listOf(9L), data.failed)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.list())
    }
}