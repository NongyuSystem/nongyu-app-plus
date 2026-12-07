package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminOpsApi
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
 * 运维端 6 条路由契约测试。
 *
 * 最要紧的两条：
 * 1. `PUT runtime-config` 的 body 是**裸 JSON 值**（数字不用引号、字符串要带引号），
 *    不是 `{"value":...}` 包装；
 * 2. `value` 用 `JsonElement` 承接，数字项与字符串项都能解。
 */
class AdminOpsRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminOpsRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminOpsApi::class.java)
        repo = AdminOpsRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `审计列表走 GET 且带筛选`() = runTest {
        enqueue("""{"items":[]}""")
        repo.audit(userId = "12", action = "set_role", result = "ok")
        val path = server.takeRequest().path!!
        assertTrue(path.contains("/admin/ops/audit"))
        assertTrue(path.contains("userId=12"))
        assertTrue(path.contains("action=set_role"))
    }

    @Test
    fun `审计项能解出六个字段`() = runTest {
        enqueue(
            """{"items":[{"id":5,"requestId":"r1","userId":"12","action":"set_role","target":"user:9","result":"ok","occurredAt":"2026-12-07T00:00:00Z"}]}""",
        )
        val r = repo.audit()
        val row = (r as AdminResult.Success).data[0]
        assertEquals(5L, row.id)
        assertEquals("set_role", row.action)
        assertEquals("user:9", row.target)
    }

    @Test
    fun `审计统计走 stats`() = runTest {
        enqueue("""{"since":"2026-12-01T00:00:00Z","items":[]}""")
        repo.auditStats("2026-12-01T00:00:00Z")
        assertTrue(server.takeRequest().path!!.startsWith("/admin/ops/audit/stats"))
    }

    @Test
    fun `只读配置 configured false 是正常态`() = runTest {
        enqueue("""{"configured":false}""")
        val r = repo.config()
        assertTrue(r is AdminResult.Success)
        assertEquals(false, (r as AdminResult.Success).data.configured)
    }

    @Test
    fun `只读配置能解 requiresRestart`() = runTest {
        enqueue("""{"configured":true,"requiresRestart":["env（全部项）"]}""")
        val r = repo.config()
        assertEquals(listOf("env（全部项）"), (r as AdminResult.Success).data.requiresRestart)
    }

    @Test
    fun `运行时配置列表能同时解数字项与字符串项`() = runTest {
        enqueue(
            """{"items":[
              {"key":"rate_limit_per_minute","value":60,"note":"限流"},
              {"key":"semester_end_dates","value":"01-10,06-20","note":"学期末","fromEnv":true},
              {"key":"weather_cache_ttl_min","value":30,"updatedBy":"12","updatedAt":"2026-12-07T00:00:00Z"}
            ]}""",
        )
        val r = repo.runtimeConfig()
        val items = (r as AdminResult.Success).data
        assertEquals(3, items.size)
        // 数字项
        assertEquals("rate_limit_per_minute", items[0].key)
        assertEquals("60", items[0].value?.toString())
        // 字符串项
        assertEquals("\"01-10,06-20\"", items[1].value?.toString())
        assertEquals(true, items[1].fromEnv)
        // 覆盖过的项带 updatedBy
        assertEquals("12", items[2].updatedBy)
        assertEquals(false, items[2].fromEnv)
    }

    @Test
    fun `设置整数项发送裸数字`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        repo.setRuntimeConfigNumber("rate_limit_per_minute", 120)
        val req = server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("/admin/ops/runtime-config/rate_limit_per_minute", req.path)
        assertEquals("120", req.body.readUtf8())
    }

    @Test
    fun `设置字符串项发送带引号的 JSON 字符串`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        repo.setRuntimeConfigText("semester_end_dates", "01-10,06-20")
        // 必须是 "01-10,06-20"（含引号），裸文本会被后端当非法 JSON
        assertEquals("\"01-10,06-20\"", server.takeRequest().body.readUtf8())
    }

    @Test
    fun `字符串值中的引号被转义`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        repo.setRuntimeConfigText("k", "a\"b")
        assertEquals("\"a\\\"b\"", server.takeRequest().body.readUtf8())
    }

    @Test
    fun `重置走 DELETE`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        repo.resetRuntimeConfig("semester_end_dates")
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/ops/runtime-config/semester_end_dates", req.path)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.runtimeConfig())
    }
}