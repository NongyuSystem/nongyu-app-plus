package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminClassroomApi
import com.nongyu.appplus.net.model.AdminBuildingRequest
import com.nongyu.appplus.net.model.AdminRouteRequest
import com.nongyu.appplus.net.model.AdminRoutePointRequest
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
 * 教室楼栋 8 条路由契约测试。
 *
 * 钉死三处：
 * 1. 视图字段是 `no`，请求字段是 `buildingNo`；
 * 2. 路线改/删走 `/routes/{routeId}`，不是 buildings 下面；
 * 3. `enabled` 是 `*bool` 三态，null 要省略、false 要发出。
 */
class AdminClassroomRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminClassroomRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminClassroomApi::class.java)
        repo = AdminClassroomRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `楼栋列表可按校区过滤且解 items`() = runTest {
        enqueue(
            """{"items":[{"id":1,"key":"b1","no":"1号楼","zone":"A","displayName":"一教","campus":"main","lat":36.0,"lng":116.0,"mapPx":10,"mapPy":20,"enabled":true,"routes":[]}]}""",
        )
        repo.listBuildings(campus = "main")
        assertEquals("/admin/classrooms/buildings?campus=main", server.takeRequest().path)
    }

    @Test
    fun `视图字段是 no 不是 buildingNo`() = runTest {
        enqueue("""{"data":{"id":1,"key":"b1","no":"1号楼","displayName":"一教","enabled":true}}""")
        val r = repo.getBuilding(1)
        assertEquals("1号楼", (r as AdminResult.Success).data.no)
        assertEquals("/admin/classrooms/buildings/1", server.takeRequest().path)
    }

    @Test
    fun `创建楼栋请求体用 buildingNo`() = runTest {
        enqueue("""{"data":{"id":1,"no":"1号楼","enabled":true}}""", 201)
        repo.createBuilding(
            AdminBuildingRequest(
                buildingNo = "1号楼",
                displayName = "一教",
                campus = "main",
                mapPx = 10.0,
                mapPy = 20.0,
            ),
        )
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("应含 buildingNo：$sent", sent.contains("\"buildingNo\":\"1号楼\""))
        assertTrue("不应出现视图字段 no：$sent", !sent.contains("\"no\":"))
    }

    @Test
    fun `楼栋详情 data 为空视为不存在`() = runTest {
        enqueue("""{"data":null}""")
        assertEquals(AdminResult.NotFound, repo.getBuilding(1))
    }

    @Test
    fun `修改楼栋 enabled 传 null 被省略 false 被发出`() = runTest {
        enqueue("""{"data":{"id":1,"no":"1号楼","enabled":false}}""")
        repo.updateBuilding(1, AdminBuildingRequest(buildingNo = "1号楼", mapPx = 1.0, mapPy = 2.0))
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("null 应省略：$sent", !sent.contains("\"enabled\""))

        enqueue("""{"data":{"id":1,"no":"1号楼","enabled":false}}""")
        repo.updateBuilding(
            1,
            AdminBuildingRequest(
                buildingNo = "1号楼",
                mapPx = 1.0,
                mapPy = 2.0,
                enabled = false,
            ),
        )
        val sentFalse = server.takeRequest().body.readUtf8()
        assertTrue("false 必须发出：$sentFalse", sentFalse.contains("\"enabled\":false"))
    }

    @Test
    fun `删除楼栋走 DELETE`() = runTest {
        enqueue("""{"status":"ok"}""")
        assertEquals(AdminResult.Done, repo.deleteBuilding(1))
        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/admin/classrooms/buildings/1", req.path)
    }

    @Test
    fun `加路线挂在楼栋的 routes 路径下`() = runTest {
        enqueue("""{"data":{"id":7,"title":"正门到顶","points":[]}}""", 201)
        repo.createRoute(1, AdminRouteRequest(title = "正门到顶"))
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/admin/classrooms/buildings/1/routes", req.path)
    }

    @Test
    fun `路线的修改与删除按 routeId`() = runTest {
        enqueue("""{"data":{"id":7,"title":"改"}}""")
        repo.updateRoute(7, AdminRouteRequest(title = "改"))
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/classrooms/routes/7", req.path)

        enqueue("""{"status":"ok"}""")
        repo.deleteRoute(7)
        val del = server.takeRequest()
        assertEquals("DELETE", del.method)
        assertEquals("/admin/classrooms/routes/7", del.path)
    }

    @Test
    fun `路线的点必须带 mapPx mapPy`() = runTest {
        enqueue("""{"data":{"id":7,"title":"x"}}""", 201)
        repo.createRoute(
            1,
            AdminRouteRequest(
                title = "x",
                points = listOf(
                    AdminRoutePointRequest(
                        lat = 36.0,
                        lng = 116.0,
                        mapPx = 5.0,
                        mapPy = 6.0,
                        label = "起点",
                    ),
                ),
            ),
        )
        val sent = server.takeRequest().body.readUtf8()
        assertTrue("应含 mapPx：$sent", sent.contains("\"mapPx\":5.0"))
        assertTrue("应含 mapPy：$sent", sent.contains("\"mapPy\":6.0"))
        assertTrue("应含 label：$sent", sent.contains("起点"))
    }

    @Test
    fun `路线详情能解出 points 与 seq`() = runTest {
        enqueue(
            """{"data":{"id":7,"title":"x","points":[{"seq":1,"lat":36.0,"lng":116.0,"mapPx":5.0,"mapPy":6.0,"label":"起点"},{"seq":2,"lat":36.1,"lng":116.1,"label":"终点"}]}}""",
        )
        val r = repo.updateRoute(7, AdminRouteRequest(title = "x"))
        val route = (r as AdminResult.Success).data
        assertEquals(2, route.points!!.size)
        assertEquals(1, route.points!![0].seq)
        assertEquals("终点", route.points!![1].label)
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.listBuildings())
    }
}