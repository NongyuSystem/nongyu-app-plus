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
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.nongyu.appplus.net.model.NetJson
import okhttp3.MediaType.Companion.toMediaType

/**
 * 校内网站清单接口解码单测（school 第 1 步）。
 * 重点：信封 data/items/sites 三种 key、裸数组兜底、非法 JSON 返回 null。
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
    fun `信封 items 与 sites 同样解出`() = runTest {
        enqueue("""{"items":[{"name":"图书馆","url":"https://lib.example.com"}]}""")
        assertEquals("图书馆", SchoolSiteApi.decodeSites(api.list().body())!![0]["name"])

        enqueue("""{"sites":[{"name":"门户","url":"https://portal.example.com"}]}""")
        assertEquals("门户", SchoolSiteApi.decodeSites(api.list().body())!![0]["name"])
    }

    @Test
    fun `裸数组兜底`() = runTest {
        enqueue("""[{"name":"裸数组","url":"https://raw.example.com"}]""")
        val list = SchoolSiteApi.decodeSites(api.list().body())
        assertEquals(1, list?.size)
        assertEquals("裸数组", list!![0]["name"])
    }

    @Test
    fun `非法 JSON 返回 null`() = runTest {
        enqueue("not-json")
        assertNull(SchoolSiteApi.decodeSites(api.list().body()))
    }
}
