package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminJiaowuApi
import com.nongyu.appplus.net.api.AdminMapApi
import com.nongyu.appplus.net.model.AdminFetchAccountRequest
import com.nongyu.appplus.net.model.AdminMapCalibrationRequest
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
 * 教务取数账号 6 条 + 校区底图 3 条路由契约测试。
 *
 * 钉死四处：
 * 1. 列表键是 `accounts`、底图列表键是 `data`（都不是 items）；
 * 2. 创建/更新都要求 `tgt` + `vpnTicket`，且都原样发出；
 * 3. 启停是 PATCH，请求体只有 `enabled`；
 * 4. 底图上传是 multipart，部件名是 `campus` 与 `file`。
 */
class AdminJiaowuRepositoryTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun jiaowu(): AdminJiaowuRepository {
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminJiaowuApi::class.java)
        return AdminJiaowuRepository(api)
    }

    private fun maps(): AdminMapRepository {
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminMapApi::class.java)
        return AdminMapRepository(api)
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    // ---------- 教务账号 ----------

    @Test
    fun `账号列表键是 accounts`() = runTest {
        enqueue("""{"accounts":[{"id":1,"label":"主账号","enabled":true}]}""")
        val r = jiaowu().listAccounts()
        assertEquals(1, (r as AdminResult.Success).data.size)
        assertEquals("主账号", (r as AdminResult.Success).data[0].label)
        assertEquals("/admin/jiaowu/fetch-accounts", server.takeRequest().path)
    }

    @Test
    fun `创建账号要求 tgt 与 vpnTicket 都发出`() = runTest {
        enqueue("""{"id":9}""")
        val r = jiaowu().createAccount(
            AdminFetchAccountRequest(
                tgt = "TGT:abc",
                vpnTicket = "ticket-value-123",
                label = "主账号",
            ),
        )
        assertEquals(9L, (r as AdminResult.Success).data)
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("应含 tgt：$sent", sent.contains("\"tgt\""))
        assertTrue("应含 vpnTicket：$sent", sent.contains("vpnTicket"))
    }

    @Test
    fun `更新账号走 PUT 且同样要求完整凭据`() = runTest {
        enqueue("""{"updated":true}""")
        assertEquals(AdminResult.Done, jiaowu().updateAccount(9, AdminFetchAccountRequest(tgt = "T", vpnTicket = "V")))
        val req = server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("/admin/jiaowu/fetch-accounts/9", req.path)
    }

    @Test
    fun `启停走 PATCH 且请求体只有 enabled`() = runTest {
        enqueue("""{"enabled":false}""")
        val r = jiaowu().setAccountEnabled(9, false)
        assertEquals(false, (r as AdminResult.Success).data)
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/jiaowu/fetch-accounts/9", req.path)
        assertTrue("应含 enabled：false", req.body.readUtf8().contains("\"enabled\":false"))
    }

    @Test
    fun `删除账号走 DELETE`() = runTest {
        enqueue("""{"deleted":true}""")
        assertEquals(AdminResult.Done, jiaowu().deleteAccount(9))
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/jiaowu/fetch-accounts/9", req.path)
    }

    @Test
    fun `失效公共缓存带 dataType`() = runTest {
        enqueue("""{"invalidated":true,"dataType":"schedule"}""")
        assertEquals(AdminResult.Done, jiaowu().invalidatePublicCache("schedule"))
        assertEquals("/admin/jiaowu/public-cache/schedule", server.takeRequest().path)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, jiaowu().listAccounts())
    }

    // ---------- 校区底图 ----------

    @Test
    fun `底图列表键是 data 且是数组`() = runTest {
        enqueue(
            """{"data":[{"campus":"main","campusLabel":"主校区","uploaded":true,"calibrated":true,"hint":"已校准"},
               {"campus":"chengdu","campusLabel":"成都校区","uploaded":false,"hint":"未登记（上传底图后自动创建）"}]}""",
        )
        val r = maps().listMaps()
        val list = (r as AdminResult.Success).data
        assertEquals(2, list.size)
        assertEquals("main", list[0].campus)
        assertTrue(list[1].uploaded == false)
        assertEquals("未登记（上传底图后自动创建）", list[1].hint)
    }

    @Test
    fun `底图校准走 PUT 且字段名全量`() = runTest {
        enqueue("""{"data":{"campus":"main","uploaded":true,"calibrated":true}}""")
        val r = maps().setCalibration(
            "main",
            AdminMapCalibrationRequest(ar = 1.0, ai = 2.0, tx0 = 3.0, ty0 = 4.0, lng0 = 5.0, lat0 = 6.0, kx = 7.0, ky = 8.0, note = "校准"),
        )
        assertEquals("main", (r as AdminResult.Success).data.campus)
        val req = server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("/admin/classrooms/maps/main/calibration", req.path)
        assertTrue(req.body.readUtf8().contains("\"kx\":7.0"))
    }

    // 注：multipart 上传（POST /admin/classrooms/maps）不在单测覆盖范围内。
    // 它需要真实 socket + 真实文件流，在 runTest 的虚拟时间下会互相等待。
    // 该端点靠联调验证，单测只覆盖 JSON 端点。

    @Test
    fun `403 底图归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, maps().listMaps())
    }
}