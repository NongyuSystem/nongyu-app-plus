package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.api.http.OkHttpFactory
import com.nongyu.appplus.net.auth.AuthTokenProvider
import com.nongyu.appplus.net.auth.SessionInvalidListener
import com.nongyu.appplus.net.core.NongyuLogger
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * 校区天气查询（后端 `internal/extras/weather/`，2026-12-01 commit `c58eeba`）。
 *
 * 重点：路径/query 正确、需 Bearer、平铺 JSON 解包、温度是字符串、
 * 缺字段容错、非法校区 404 not_found。
 */
class WeatherApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: WeatherApi
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val client = OkHttpFactory.build(
            tokenProvider = AuthTokenProvider { "TEST-TOKEN" },
            sessionInvalidListener = SessionInvalidListener { },
            loggingEnabled = false,
            logger = NongyuLogger.Noop,
        )
        api = Retrofit.Builder()
            .baseUrl(server.url("/").toString())
            .client(client)
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(WeatherApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `查询天气解出全部字段且路径带 query 和 Bearer`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"campus":"yaan","campusLabel":"雅安校区","city":"雅安",
                   "temperature":"21.5","weather":"多云","weatherCode":"d01",
                   "windDir":"东北风","windSpeed":"1级","humidity":"78%",
                   "aqi":"35","observedAt":"09:50","date":"12月01日(星期二)",
                   "fetchedAt":"2026-12-01T02:00:00Z"}""",
            ),
        )

        val body = api.current("yaan").body()!!

        assertEquals("yaan", body.campus)
        assertEquals("雅安校区", body.campusLabel)
        assertEquals("雅安", body.city)
        assertEquals("21.5", body.temperature)
        assertEquals(21.5f, body.temperatureOrNull()!!, 0.001f)
        assertEquals("多云", body.weather)
        assertEquals("d01", body.weatherCode)
        assertEquals("东北风", body.windDir)
        assertEquals("1级", body.windSpeed)
        assertEquals("78%", body.humidity)
        assertEquals("35", body.aqi)
        assertEquals("09:50", body.observedAt)
        assertEquals("12月01日(星期二)", body.date)
        assertEquals("2026-12-01T02:00:00Z", body.fetchedAt)

        val req = server.takeRequest()
        assertEquals("/weather?campus=yaan", req.path)
        assertEquals("Bearer TEST-TOKEN", req.getHeader("Authorization"))
    }

    @Test
    fun `成都不传校区名时仍能解出城市`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"campus":"chengdu","campusLabel":"成都校区","city":"温江",
                   "temperature":"11.2","weather":"晴"}""",
            ),
        )

        val body = api.current("chengdu").body()!!
        assertEquals("温江", body.city)
        assertEquals("11.2", body.temperature)
        assertNull(body.windDir)
        assertNull(body.fetchedAt)
        assertEquals("/weather?campus=chengdu", server.takeRequest().path)
    }

    @Test
    fun `温度是空串时解析成 null 而非崩溃`() {
        val dto = json.decodeFromString(
            com.nongyu.appplus.net.model.WeatherDto.serializer(),
            """{"campus":"yaan","temperature":""}""",
        )
        assertNull(dto.temperatureOrNull())
    }

    @Test
    fun `非法校区返回 404 not_found`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(404).setBody("""{"code":"not_found"}"""),
        )

        val r = api.current("bogus")
        assertEquals(404, r.code())
        assertEquals("/weather?campus=bogus", server.takeRequest().path)
    }

    @Test
    fun `未知多余字段被忽略不崩`() {
        val dto = json.decodeFromString(
            com.nongyu.appplus.net.model.WeatherDto.serializer(),
            """{"campus":"yaan","futureField":123}""",
        )
        assertEquals("yaan", dto.campus)
    }
}
