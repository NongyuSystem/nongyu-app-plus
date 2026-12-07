package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminApiKeyApi
import com.nongyu.appplus.net.api.AdminTrackApi
import com.nongyu.appplus.net.model.AdminApiKeyRequest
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
 * 高德密钥池 5 条 + 埋点汇总 1 条路由契约测试。
 *
 * 钉死三处：
 * 1. 响应**不含明文密钥**（只有 hint）；
 * 2. 单条响应有 `{"data":...}` 信封，删除回 `{"status":"ok"}`；
 * 3. `enabled` 是 `*bool` 三态：null 必须被省略，false 必须被发出。
 */
class AdminApiKeyRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminApiKeyRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        fun <T> api(clazz: Class<T>): T = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(clazz)
        repo = AdminApiKeyRepository(api(AdminApiKeyApi::class.java))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `列表解 items 且无明文字段`() = runTest {
        enqueue(
            """{"items":[{"id":1,"platform":"amap","hint":"abcd","qpsLimit":5,"enabled":true,"usedCount":12,"createdAt":"2026-12-01T00:00:00Z"}]}""",
        )
        val r = repo.list()
        val k = (r as AdminResult.Success).data[0]
        assertEquals("abcd", k.hint)
        assertEquals(5, k.qpsLimit)
        assertEquals(12L, k.usedCount)
        assertEquals("/admin/keys/amap", server.takeRequest().path)
    }

    @Test
    fun `列表按 platform 过滤`() = runTest {
        enqueue("""{"items":[]}""")
        repo.list(platform = "amap")
        assertTrue(server.takeRequest().path!!.contains("platform=amap"))
    }

    @Test
    fun `创建走 POST 响应有 data 信封`() = runTest {
        enqueue("""{"data":{"id":2,"platform":"amap","hint":"wxyz","enabled":true}}""", 201)
        val r = repo.create(AdminApiKeyRequest(platform = "amap", key = "secret-key", qpsLimit = 5))
        assertEquals(2L, (r as AdminResult.Success).data.id)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertTrue("应发出明文 key：", req.body.readUtf8().contains("secret-key"))
    }

    @Test
    fun `详情解 data 信封`() = runTest {
        enqueue("""{"data":{"id":2,"platform":"amap","hint":"wxyz"}}""")
        val r = repo.detail(2)
        assertEquals("wxyz", (r as AdminResult.Success).data.hint)
        assertEquals("/admin/keys/amap/2", server.takeRequest().path)
    }

    @Test
    fun `详情 data 为空视为不存在`() = runTest {
        enqueue("""{"data":null}""")
        assertEquals(AdminResult.NotFound, repo.detail(2))
    }

    @Test
    fun `修改时 enabled 传 null 必须被省略`() = runTest {
        enqueue("""{"data":{"id":2,"platform":"amap","hint":"wxyz"}}""")
        repo.update(2, AdminApiKeyRequest(platform = "amap", key = "", qpsLimit = 9, enabled = null))
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("null 应被省略：$sent", !sent.contains("\"enabled\""))
    }

    @Test
    fun `修改时 enabled 传 false 必须发出`() = runTest {
        enqueue("""{"data":{"id":2,"platform":"amap","hint":"wxyz"}}""")
        repo.update(2, AdminApiKeyRequest(platform = "amap", key = "", qpsLimit = 9, enabled = false))
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("false 必须发出：$sent", sent.contains("\"enabled\":false"))
    }

    @Test
    fun `删除回 status ok`() = runTest {
        enqueue("""{"status":"ok"}""")
        assertEquals(AdminResult.Done, repo.delete(2))
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/keys/amap/2", req.path)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.list())
    }

    @Test
    fun `埋点汇总解动态键 map`() = runTest {
        server.shutdown()
        server = MockWebServer()
        server.start()
        val track = AdminTrackRepository(
            Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(NetJson.converterFactory())
                .build()
                .create(AdminTrackApi::class.java),
        )
        enqueue("""{"counts":{"login":5,"view":12}}""")
        val r = track.summary(from = "2026-12-01T00:00:00Z", to = "2026-12-07T00:00:00Z")
        val counts = (r as AdminResult.Success).data
        assertEquals(5, counts["login"])
        assertEquals(12, counts["view"])
        val path = server.takeRequest().path!!
        assertTrue("应含 from：$path", path.contains("from="))
        assertTrue("应含 to：$path", path.contains("to="))
        assertTrue("路径应为 /track/events/summary：$path", path.startsWith("/track/events/summary"))
    }
}