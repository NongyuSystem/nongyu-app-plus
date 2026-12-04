package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * 校内网站域两个端点的契约单测（对齐后端 `internal/school/sites/handler.go`）。
 */
class SchoolSiteApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: SchoolSiteApi

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(SchoolSiteApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `清单路径是 school sites`() = runTest {
        enqueue("""{"data":[]}""")
        api.list()
        assertEquals("/school/sites", server.takeRequest().path)
    }

    @Test
    fun `清单解出 id 为数字的站点`() = runTest {
        enqueue(
            """{"data":[{"id":7,"name":"教务系统","url":"https://jiaowu.sicau.edu.cn","description":"课表"}]}""",
        )
        val resp = api.list()
        assertTrue(resp.isSuccessful)
        val dto = resp.body()?.data?.first()
        assertEquals(7L, dto?.id)
        assertEquals("教务系统", dto?.name)
        assertEquals("https://jiaowu.sicau.edu.cn", dto?.url)
    }

    @Test
    fun `description 缺省时为空`() = runTest {
        enqueue("""{"data":[{"id":1,"name":"图书馆","url":"https://lib.sicau.edu.cn"}]}""")
        val dto = api.list().body()?.data?.first()
        assertEquals(null, dto?.description)
        assertEquals(1L, dto?.id)
    }

    @Test
    fun `cookie 端点路径带 id`() = runTest {
        enqueue("""{"siteId":7,"mode":"direct","available":false,"cookies":[]}""")
        api.cookies(7, "campus")
        val req = server.takeRequest()
        assertEquals("/school/sites/7/cookies", req.path)
        assertEquals("campus", req.getHeader("X-Nongyu-Campus-Network"))
    }

    @Test
    fun `cookie 响应解析-available 为 false 是正常态`() = runTest {
        enqueue("""{"siteId":7,"mode":"vpn","available":false,"cookies":[]}""")
        val body = api.cookies(7, null).body()
        assertEquals(7L, body?.siteId)
        assertEquals("vpn", body?.mode)
        assertFalse(body?.available == true)
        assertTrue(body?.cookies.isNullOrEmpty())
    }

    @Test
    fun `cookie 响应解析-正常带 cookie`() = runTest {
        enqueue(
            """{"siteId":7,"mode":"direct","available":true,"cookies":[{"name":"JSESSIONID","value":"abc"}]}""",
        )
        val body = api.cookies(7, "campus").body()
        assertTrue(body?.available == true)
        assertEquals("JSESSIONID", body?.cookies?.first()?.name)
        assertEquals("abc", body?.cookies?.first()?.value)
    }

    @Test
    fun `错误信封可解出 code`() {
        assertEquals(
            "site_not_found",
            SchoolSiteApi.decodeErrorCode("""{"code":"site_not_found","message":"站点不存在"}"""),
        )
        assertEquals(null, SchoolSiteApi.decodeErrorCode("not-json"))
    }
}
