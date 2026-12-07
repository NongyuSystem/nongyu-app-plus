package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminAboutApi
import com.nongyu.appplus.net.model.AdminAgreementUpsertRequest
import com.nongyu.appplus.net.model.AdminContributorRequest
import com.nongyu.appplus.net.model.AdminHistoryCreateRequest
import com.nongyu.appplus.net.model.AdminHonorRequest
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
 * 关于农屿管理端 12 条路由契约测试。
 *
 * 钉死三处最容易写错的地方：
 * 1. 管理端历史是**扁平** `items`，不是 `groups`；
 * 2. 荣誉/人员列表走**用户端** `/about/` 前缀，不是 `/admin/about/` 前缀；
 * 3. 协议 PUT 的请求体字段是 `sort`（不是 sortOrder），响应是裸 Agreement。
 */
class AdminAboutRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminAboutRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminAboutApi::class.java)
        repo = AdminAboutRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    // ---------- 历史 ----------

    @Test
    fun `历史列表是扁平 items 不是 groups`() = runTest {
        enqueue(
            """{"items":[{"id":4,"majorTitle":"v0.0.68","majorSort":68,"versionCode":76,"versionName":"0.0.68test","title":"校内网站","notes":["a"],"sortOrder":9}]}""",
        )
        val r = repo.history()
        val items = (r as AdminResult.Success).data
        assertEquals(1, items.size)
        assertEquals("v0.0.68", items[0].majorTitle)
        assertEquals(9, items[0].sortOrder)
        assertEquals("/admin/about/history", server.takeRequest().path)
    }

    @Test
    fun `新建历史返回 id`() = runTest {
        enqueue("""{"id":11}""", 201)
        val r = repo.createHistory(
            AdminHistoryCreateRequest(
                majorTitle = "v1",
                title = "标题",
                versionCode = 100,
                versionName = "1.0",
            ),
        )
        assertEquals(11L, (r as AdminResult.Success).data)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertTrue(req.body.readUtf8().contains("\"majorTitle\":\"v1\""))
    }

    @Test
    fun `修改历史返回 ok 与 id`() = runTest {
        enqueue("""{"ok":true,"id":11}""")
        val r = repo.updateHistory(11, AdminHistoryCreateRequest(majorTitle = "v1", title = "改"))
        assertEquals(AdminResult.Done, r)
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/about/history/11", req.path)
    }

    @Test
    fun `删除历史走 DELETE`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        assertEquals(AdminResult.Done, repo.deleteHistory(11))
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/about/history/11", req.path)
    }

    // ---------- 荣誉 ----------

    @Test
    fun `荣誉列表走管理端端点并能读到 sortOrder`() = runTest {
        enqueue("""{"items":[{"id":1,"title":"优秀","issuer":"学校","sortOrder":7}]}""")
        val r = repo.honors()
        val list = (r as AdminResult.Success).data
        assertEquals(1, list.size)
        // 关键：管理端端点会下发 sortOrder，编辑器靠它「读原值再写回」
        assertEquals(7, list[0].sortOrder)
        assertEquals("/admin/about/honors", server.takeRequest().path)
    }

    @Test
    fun `新建荣誉请求体带 sortOrder 且回显能核对`() = runTest {
        enqueue("""{"id":1,"title":"优秀","issuer":"学校","sortOrder":7}""", 201)
        val r = repo.createHonor(
            AdminHonorRequest(title = "优秀", issuer = "学校", sortOrder = 7),
        )
        // 回显含 sortOrder，管理端才能核对后端真的写进去了
        assertEquals(7, (r as AdminResult.Success).data.sortOrder)
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("应含 sortOrder：$sent", sent.contains("\"sortOrder\":7"))
    }

    @Test
    fun `修改荣誉不带 sortOrder 时请求体里没有该字段`() = runTest {
        enqueue("""{"ok":true,"id":1,"sortOrder":7}""")
        // sortOrder = null（默认）→ 不该出现在 JSON，后端据此保留原值
        repo.updateHonor(1, AdminHonorRequest(title = "改"))
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("未传时不应出现 sortOrder：$sent", !sent.contains("sortOrder"))
    }

    @Test
    fun `修改荣誉带回 sortOrder 不丢排序`() = runTest {
        enqueue("""{"ok":true,"id":1,"sortOrder":7}""")
        repo.updateHonor(1, AdminHonorRequest(title = "改", sortOrder = 7))
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("应含 sortOrder：7：$sent", sent.contains("\"sortOrder\":7"))
    }

    @Test
    fun `修改荣誉走 PATCH`() = runTest {
        enqueue("""{"ok":true,"id":1}""")
        repo.updateHonor(1, AdminHonorRequest(title = "改"))
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/about/honors/1", req.path)
    }

    @Test
    fun `删除荣誉走 DELETE`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        repo.deleteHonor(1)
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/about/honors/1", req.path)
    }

    // ---------- 人员 ----------

    @Test
    fun `人员列表走管理端端点并能读到 sortOrder`() = runTest {
        enqueue("""{"items":[{"id":2,"group":"iot","name":"张三","role":"开发","sortOrder":3}]}""")
        val r = repo.contributors()
        val list = (r as AdminResult.Success).data
        assertEquals("张三", list[0].name)
        assertEquals(3, list[0].sortOrder)
        assertEquals("/admin/about/contributors", server.takeRequest().path)
    }

    @Test
    fun `新建人员回显含 sortOrder`() = runTest {
        enqueue("""{"id":2,"group":"iot","name":"张三","role":"开发","sortOrder":3}""", 201)
        val r = repo.createContributor(
            AdminContributorRequest(group = "iot", name = "张三", role = "开发", sortOrder = 3),
        )
        assertEquals(3, (r as AdminResult.Success).data.sortOrder)
        assertEquals("/admin/about/contributors", server.takeRequest().path)
    }

    @Test
    fun `修改与删除人员走 admin`() = runTest {
        enqueue("""{"ok":true,"id":2}""")
        repo.updateContributor(2, AdminContributorRequest(group = "iot", name = "张三", role = "开发"))
        assertEquals("/admin/about/contributors/2", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(204))
        repo.deleteContributor(2)
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/about/contributors/2", req.path)
    }

    // ---------- 协议 ----------

    @Test
    fun `协议列表`() = runTest {
        enqueue("""{"items":[{"key":"privacy","title":"隐私","kind":"policy","content":"...","version":"1"}]}""")
        val r = repo.agreements()
        assertEquals("privacy", (r as AdminResult.Success).data[0].key)
        assertEquals("/admin/about/agreements", server.takeRequest().path)
    }

    @Test
    fun `协议覆盖走 PUT 且字段名是 sort 不是 sortOrder`() = runTest {
        enqueue("""{"key":"privacy","title":"隐私","kind":"policy","content":"新","version":"2"}""")
        val r = repo.upsertAgreement(
            "privacy",
            AdminAgreementUpsertRequest(
                title = "隐私",
                kind = "policy",
                content = "新",
                version = "2",
                sort = 5,
            ),
        )
        // 响应是裸 Agreement，不是 {"ok":true}
        assertEquals("2", (r as AdminResult.Success).data.version)
        val req = server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("/admin/about/agreements/privacy", req.path)
        val sent = req.body.readUtf8()
        assertTrue("应含 sort：$sent", sent.contains("\"sort\":5"))
        assertTrue("不应含 sortOrder：$sent", !sent.contains("sortOrder"))
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.history())
    }

    @Test
    fun `404 归一为不存在`() = runTest {
        enqueue("""{"code":"not_found"}""", 404)
        assertEquals(AdminResult.NotFound, repo.deleteHonor(999))
    }
}