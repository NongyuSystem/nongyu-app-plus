package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminAnnouncementApi
import com.nongyu.appplus.net.model.AdminAnnouncementCreateRequest
import com.nongyu.appplus.net.model.AdminAnnouncementUpdateRequest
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
 * 公告管理端 5 条路由的契约测试（admin 源集专属，跑 `testAdminDebugUnitTest`）。
 *
 * 重点：
 * - 路径与 HTTP 方法正确（PATCH 不是 PUT、DELETE 有 id）
 * - 列表含草稿、信封解包
 * - 失败码归一：401/403 → Forbidden，404 → NotFound
 * - 请求体字段名与后端 json tag 一致（`effectiveFrom`/`clearExpiresAt`）
 */
class AdminAnnouncementRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminAnnouncementRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminAnnouncementApi::class.java)
        repo = AdminAnnouncementRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `列表走 GET admin announcements`() = runTest {
        enqueue("""{"items":[],"next":null}""")
        repo.list()
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/admin/announcements", req.path)
    }

    @Test
    fun `列表解出条目与下一页游标`() = runTest {
        enqueue(
            """{"items":[{"id":7,"title":"停水通知","body":"今晚","status":"published","pinned":true,"publishRevision":3,"audience":{"scope":"all"}}],"next":"c2"}""",
        )
        val r = repo.list()
        assertTrue(r is AdminResult.Success)
        val data = (r as AdminResult.Success).data
        val items = data.first
        val next = data.second
        assertEquals(1, items.size)
        assertEquals("停水通知", items[0].title)
        assertEquals("published", items[0].status)
        assertTrue(items[0].pinned)
        assertEquals(3, items[0].publishRevision)
        assertEquals("all", items[0].audience?.scope)
        assertEquals("c2", next)
    }

    @Test
    fun `详情解信封 data`() = runTest {
        enqueue("""{"data":{"id":7,"title":"详情标题","status":"draft"}}""")
        val r = repo.detail(7)
        assertTrue(r is AdminResult.Success)
        assertEquals("详情标题", (r as AdminResult.Success).data.title)
        assertEquals("/admin/announcements/7", server.takeRequest().path)
    }

    @Test
    fun `详情 data 为空视为不存在`() = runTest {
        enqueue("""{"data":null}""")
        assertEquals(AdminResult.NotFound, repo.detail(7))
    }

    @Test
    fun `创建走 POST 且请求体字段名与后端一致`() = runTest {
        enqueue("""{"id":8,"title":"新公告"}""", 201)
        repo.create(
            AdminAnnouncementCreateRequest(
                title = "新公告",
                body = "正文",
                effectiveFrom = "2026-12-05T00:00:00Z",
                pinned = true,
                publish = false,
            ),
        )
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/admin/announcements", req.path)
        val sent = req.body.readUtf8()
        assertTrue("应含 effectiveFrom：$sent", sent.contains("\"effectiveFrom\""))
        assertTrue("应含 publish：$sent", sent.contains("\"publish\":false"))
        assertTrue("应含 pinned：$sent", sent.contains("\"pinned\":true"))
    }

    @Test
    fun `修改走 PATCH 且支持清空开关`() = runTest {
        enqueue("""{"id":8,"title":"改后"}""")
        repo.update(
            8,
            AdminAnnouncementUpdateRequest(
                title = "改后",
                clearExpiresAt = true,
            ),
        )
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/announcements/8", req.path)
        val sent = req.body.readUtf8()
        assertTrue("应含 clearExpiresAt：$sent", sent.contains("\"clearExpiresAt\":true"))
        // 未设置的字段不应出现在请求体里（后端视为「不修改」）
        assertTrue("不应含 body 字段：$sent", !sent.contains("\"body\""))
    }

    @Test
    fun `删除走 DELETE 带 id`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        val r = repo.delete(8)
        assertEquals(AdminResult.Done, r)
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/announcements/8", req.path)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.list())
    }

    @Test
    fun `401 归一为无权限`() = runTest {
        enqueue("""{"code":"unauthorized"}""", 401)
        assertEquals(AdminResult.Forbidden, repo.delete(1))
    }

    @Test
    fun `404 归一为不存在`() = runTest {
        enqueue("""{"code":"not_found"}""", 404)
        assertEquals(AdminResult.NotFound, repo.detail(99))
    }

    @Test
    fun `500 归一为失败并带码`() = runTest {
        enqueue("""{"code":"internal"}""", 500)
        val r = repo.list()
        assertTrue(r is AdminResult.Failure)
        assertTrue((r as AdminResult.Failure).message.contains("500"))
    }
}
