package com.nongyu.appplus.net.api

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import com.nongyu.appplus.net.model.NetJson

/**
 * 校内网站清单接口解码单测。
 * 重点：只认信封的 data（items/sites/裸数组都不认，维护者 2026-12-04 定）。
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

    private fun enqueue(json: String) {
        server.enqueue(MockResponse().setResponseCode(200).setBody(json))
    }

    @Test
    fun `路径是 school sites`() = runTest {
        enqueue("""{"data":[{"name":"教务","url":"https://jw.example.com"}]}""")
        api.list()
        assertEquals("/school/sites", server.takeRequest().path)
    }

    @Test
    fun `信封 data 解出站点 map`() = runTest {
        enqueue("""{"data":[{"name":"教务","url":"https://jw.example.com","cookieJar":"jw","description":"课表"}]}""")
        val list = SchoolSiteApi.decodeSites(api.list().body())
        assertEquals(1, list?.size)
        assertEquals("教务", list!![0]["name"])
        assertEquals("jw", list[0]["cookieJar"])
    }

    @Test
    fun `data 为空返回空列表`() = runTest {
        enqueue("""{"data":[]}""")
        assertEquals(0, SchoolSiteApi.decodeSites(api.list().body())?.size)
    }

    @Test
    fun `只认 data-其他 key 与裸数组都不认`() = runTest {
        enqueue("""{"items":[{"name":"X","url":"https://x.example.com"}]}""")
        assertNull(SchoolSiteApi.decodeSites(api.list().body()))

        enqueue("""{"sites":[{"name":"Y","url":"https://y.example.com"}]}""")
        assertNull(SchoolSiteApi.decodeSites(api.list().body()))

        enqueue("""[{"name":"Z","url":"https://z.example.com"}]""")
        assertNull(SchoolSiteApi.decodeSites(api.list().body()))
    }

    @Test
    fun `非法 JSON 返回 null`() = runTest {
        enqueue("not-json")
        assertNull(SchoolSiteApi.decodeSites(api.list().body()))
    }
}
