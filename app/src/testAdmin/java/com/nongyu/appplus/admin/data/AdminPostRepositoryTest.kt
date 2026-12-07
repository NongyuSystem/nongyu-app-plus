package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminPostApi
import com.nongyu.appplus.net.model.AdminPostUpdateRequest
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
 * 帖子管理端 4 条路由契约测试（admin 源集，跑 `testAdminDebugUnitTest`）。
 */
class AdminPostRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminPostRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminPostApi::class.java)
        repo = AdminPostRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `列表是跨板块的-不带 board 参数`() = runTest {
        enqueue("""{"items":[],"next":null}""")
        repo.list()
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("/admin/posts", req.path)
    }

    @Test
    fun `列表项带 authorId`() = runTest {
        enqueue(
            """{"items":[{"id":3,"board":"campus","title":"标题","body":"正文","authorId":42,"publishedAt":"2026-12-01T00:00:00Z"}],"next":"c9"}""",
        )
        val r = repo.list()
        assertTrue(r is AdminResult.Success)
        val data = (r as AdminResult.Success).data
        assertEquals(1, data.first.size)
        assertEquals(42L, data.first[0].authorId)
        assertEquals("campus", data.first[0].board)
        assertEquals("c9", data.second)
    }

    @Test
    fun `详情解信封 data`() = runTest {
        enqueue("""{"data":{"id":3,"title":"详情","authorId":42}}""")
        val r = repo.detail(3)
        assertTrue(r is AdminResult.Success)
        assertEquals("详情", (r as AdminResult.Success).data.title)
        assertEquals("/admin/posts/3", server.takeRequest().path)
    }

    @Test
    fun `detail 为空视为不存在`() = runTest {
        enqueue("""{"data":null}""")
        assertEquals(AdminResult.NotFound, repo.detail(3))
    }

    @Test
    fun `修改走 PATCH 且只传改动字段`() = runTest {
        enqueue("""{"data":{"id":3,"title":"改后"}}""")
        repo.update(3, AdminPostUpdateRequest(title = "改后"))
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/posts/3", req.path)
        val sent = req.body.readUtf8()
        assertTrue("应含 title：$sent", sent.contains("\"title\""))
        assertTrue("未改字段不应出现：$sent", !sent.contains("\"body\""))
        assertTrue("未改字段不应出现：$sent", !sent.contains("\"attachments\""))
    }

    @Test
    fun `detail 字段是任意 JSON-数字评分能解析`() = runTest {
        // rating 是数字，用 Map<String,String> 会解析失败
        enqueue(
            """{"data":{"id":5,"board":"review","detail":{"teacherName":"张老师","rating":5,"easy":true}}}""",
        )
        val r = repo.detail(5)
        assertTrue(r is AdminResult.Success)
        val detail = (r as AdminResult.Success).data.detail
        assertTrue(detail != null)
        assertTrue("应保留数字 5：$detail", detail.toString().contains("5"))
    }

    @Test
    fun `删除走 DELETE 带 id`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        assertEquals(AdminResult.Done, repo.delete(3))
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/posts/3", req.path)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.list())
    }

    @Test
    fun `404 归一为不存在`() = runTest {
        enqueue("""{"code":"not_found"}""", 404)
        assertEquals(AdminResult.NotFound, repo.detail(999))
    }
}
