package com.nongyu.appplus.net.model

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
 * `GET /identity/devices` 的真实响应形状回归测试。
 *
 * ## 这个 bug 的来历
 * 后端 `internal/identity/flow/account.go` 的 `DeviceView`：
 * ```go
 * CreatedAt int64 `json:"createdAt"`   // Unix 秒 → JSON 数字
 * ExpiresAt int64 `json:"expiresAt"`
 * ```
 * 而客户端 DTO 曾把 `createdAt` 声明成 `String?`，kotlinx.serialization 遇到
 * 数字会抛 `JsonDecodingException`；该异常被 UI 的 `runCatching` 吞掉后返回 null，
 * 界面就显示「网络异常，暂时仅展示本机信息」——**其他接口却都正常**，
 * 因为只有这个 DTO 解析失败。这正是「网络正常但设备列表不可用」的原因。
 *
 * 本测试用后端真实形状的报文钉死该字段类型。
 */
class DeviceListContractTest {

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

    private fun api(): com.nongyu.appplus.net.api.IdentityApi = Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(NetJson.converterFactory())
        .build()
        .create(com.nongyu.appplus.net.api.IdentityApi::class.java)

    @Test
    fun `后端真实形状能被解析-时间字段是数字`() = runTest {
        // 与 DeviceView 的 json tag 一一对应
        server.enqueue(
            MockResponse().setBody(
                """{"items":[{"sessionId":"s-1","deviceId":"dev-abc","createdAt":1765000000,"expiresAt":1765043200,"current":true}]}""",
            ),
        )
        val resp = api().listDevices()
        assertTrue("应当请求成功", resp.isSuccessful)
        val items = resp.body()?.items.orEmpty()
        assertEquals(1, items.size)
        val d = items[0]
        assertEquals("s-1", d.sessionId)
        assertEquals("dev-abc", d.deviceId)
        assertEquals(1765000000L, d.createdAt)
        assertEquals(1765043200L, d.expiresAt)
        assertTrue("current 应为 true", d.current)
    }

    @Test
    fun `多台设备与空列表都能解析`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"items":[
                  {"sessionId":"s-1","deviceId":"a","createdAt":1765000000,"expiresAt":1765043200,"current":true},
                  {"sessionId":"s-2","deviceId":"b","createdAt":1764900000,"expiresAt":1764943200,"current":false}
                ]}""",
            ),
        )
        val items = api().listDevices().body()?.items.orEmpty()
        assertEquals(2, items.size)
        assertTrue("第一台应为当前设备", items[0].current)
        assertTrue("第二台不应是当前设备", !items[1].current)

        server.enqueue(MockResponse().setBody("""{"items":[]}"""))
        assertEquals(0, api().listDevices().body()?.items.orEmpty().orEmpty().size)
    }

    @Test
    fun `deviceId 可能为空串-老客户端没传`() = runTest {
        // 后端注释：DeviceID 可能为空串
        server.enqueue(
            MockResponse().setBody(
                """{"items":[{"sessionId":"s-1","deviceId":"","createdAt":1765000000,"expiresAt":1765043200,"current":false}]}""",
            ),
        )
        val d = api().listDevices().body()?.items.orEmpty()[0]
        assertEquals("", d.deviceId)
    }
}
