package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminSiteApi
import com.nongyu.appplus.net.model.AdminSiteDto
import com.nongyu.appplus.net.model.AdminSiteUpsertRequest
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SiteStepDto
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
 * 校内网站管理端 4 条路由契约测试。
 *
 * 重点钉死两件容易出事的地方：
 * 1. 列表用**小写**字段名（后端待改 tag）；
 * 2. PATCH 是**全量覆盖**，`enabled` 必须被显式发送。
 */
class AdminSiteRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminSiteRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminSiteApi::class.java)
        repo = AdminSiteRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `列表走 GET 且解小写字段`() = runTest {
        enqueue("""{"items":[{"id":1,"name":"教务","url":"https://jw.sicau.edu.cn","description":"查成绩","sortOrder":3,"enabled":true}]}""")
        val r = repo.list()
        assertTrue(r is AdminResult.Success)
        val items = (r as AdminResult.Success).data
        assertEquals(1, items.size)
        assertEquals("教务", items[0].name)
        assertEquals(3, items[0].sortOrder)
        assertTrue(items[0].enabled)
        assertEquals("/admin/school/sites", server.takeRequest().path)
    }

    @Test
    fun `列表能解 steps 当后端返回时`() = runTest {
        enqueue(
            """{"items":[{"id":1,"name":"教务","url":"https://jw.sicau.edu.cn","enabled":true,
               "steps":[{"method":"GET","url":"https://jw.sicau.edu.cn/login","cookieFrom":"SESSION"}]}]}""",
        )
        val r = repo.list()
        val items = (r as AdminResult.Success).data
        val steps = items[0].steps
        assertTrue(steps != null && steps.size == 1)
        assertEquals("GET", steps!![0].method)
        assertEquals("SESSION", steps[0].cookieFrom)
    }

    @Test
    fun `列表的 steps 空时是空数组不是 null`() = runTest {
        // 后端 AdminListWithSteps 在 steps 为 nil 时补成 []Step{}，
        // 所以管理端能区分「确知为空链路」与「后端没告诉」——steps 编辑器依赖这一点。
        enqueue("""{"items":[{"id":2,"name":"无链路","url":"https://b.sicau.edu.cn","enabled":true,"steps":[]}]}""")
        val r = repo.list()
        val site = (r as AdminResult.Success).data[0]
        assertEquals(emptyList<SiteStepDto>(), site.steps)
    }

    @Test
    fun `列表能解多步链路并按顺序保序`() = runTest {
        enqueue(
            """{"items":[{"id":3,"name":"三步","url":"https://c.sicau.edu.cn","enabled":true,"steps":[
               {"method":"GET","url":"https://c.sicau.edu.cn/a","cookieFrom":"S1"},
               {"method":"POST","url":"https://c.sicau.edu.cn/b","headers":{"Content-Type":"application/json"},"body":"{}","cookieFrom":"S2"},
               {"method":"GET","url":"https://c.sicau.edu.cn/c"}
            ]}]}""",
        )
        val r = repo.list()
        val steps = (r as AdminResult.Success).data[0].steps!!
        assertEquals(3, steps.size)
        // 顺序就是执行顺序，不能被重排
        assertEquals("https://c.sicau.edu.cn/a", steps[0].url)
        assertEquals("https://c.sicau.edu.cn/b", steps[1].url)
        assertEquals("POST", steps[1].method)
        assertEquals("S2", steps[1].cookieFrom)
        assertEquals(null, steps[2].cookieFrom)
    }

    @Test
    fun `创建走 POST 且响应是裸对象无信封`() = runTest {
        enqueue("""{"id":9,"name":"新站","url":"https://a.sicau.edu.cn","enabled":true}""", 201)
        val r = repo.create(
            AdminSiteUpsertRequest(
                name = "新站",
                url = "https://a.sicau.edu.cn",
            ),
        )
        assertTrue(r is AdminResult.Success)
        assertEquals(9L, (r as AdminResult.Success).data.id)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/admin/school/sites", req.path)
    }

    @Test
    fun `创建请求体必须显式带 enabled`() = runTest {
        enqueue("""{"id":9,"name":"新站","url":"https://a.sicau.edu.cn"}""", 201)
        repo.create(AdminSiteUpsertRequest(name = "新站", url = "https://a.sicau.edu.cn"))
        val sent = server.takeRequest().body.readUtf8()
        // encodeDefaults=false 会省略 enabled，必须靠 @EncodeDefault 强制带上
        assertTrue("enabled 必须出现：$sent", sent.contains("\"enabled\""))
        assertTrue("steps 必须以空数组出现：$sent", sent.contains("\"steps\""))
    }

    @Test
    fun `修改走 PATCH 且全量字段都发送`() = runTest {
        enqueue("""{"id":9,"name":"改后","url":"https://a.sicau.edu.cn","enabled":false}""")
        repo.update(
            9,
            AdminSiteUpsertRequest(
                name = "改后",
                url = "https://a.sicau.edu.cn",
                description = "说明",
                sortOrder = 5,
                // 故意传 false：全量覆盖时必须显式带上，否则后端也会当 false，
                // 但我们要确保这是「主动传的 false」而不是「漏传」
                enabled = false,
                steps = emptyList(),
            ),
        )
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/school/sites/9", req.path)
        val sent = req.body.readUtf8()
        assertTrue("enabled 必须显式出现：$sent", sent.contains("\"enabled\":false"))
        assertTrue("sortOrder 必须出现：$sent", sent.contains("\"sortOrder\":5"))
    }

    @Test
    fun `updateKeepingIdentity 保留原对象未改字段`() = runTest {
        enqueue("""{"id":9,"name":"改名","url":"https://a.sicau.edu.cn","sortOrder":7,"enabled":false}""")
        val origin = AdminSiteDto(
            id = 9,
            name = "原名",
            url = "https://a.sicau.edu.cn",
            sortOrder = 7,
            enabled = false,
        )
        repo.updateKeepingIdentity(origin) { it.copy(name = "改名") }
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("enabled 应保持 false：$sent", sent.contains("\"enabled\":false"))
        assertTrue("sortOrder 应保持 7：$sent", sent.contains("\"sortOrder\":7"))
        assertTrue("名字应已改：$sent", sent.contains("改名"))
    }

    @Test
    fun `steps 全链路字段能序列化`() = runTest {
        enqueue("""{"id":9,"name":"x","url":"https://a.sicau.edu.cn"}""", 201)
        repo.create(
            AdminSiteUpsertRequest(
                name = "x",
                url = "https://a.sicau.edu.cn",
                steps = listOf(
                    SiteStepDto(
                        method = "POST",
                        url = "https://a.sicau.edu.cn/login",
                        headers = mapOf("Content-Type" to "application/json"),
                        body = """{"u":"1"}""",
                        cookieFrom = "PREV",
                    ),
                ),
            ),
        )
        val sent = server.takeRequest().body.readUtf8()
        assertTrue(sent.contains("\"method\":\"POST\""))
        assertTrue(sent.contains("\"cookieFrom\":\"PREV\""))
        assertTrue(sent.contains("Content-Type"))
    }

    @Test
    fun `删除走 DELETE`() = runTest {
        enqueue("""{"ok":true}""")
        assertEquals(AdminResult.Done, repo.delete(9))
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/school/sites/9", req.path)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.list())
    }
}
