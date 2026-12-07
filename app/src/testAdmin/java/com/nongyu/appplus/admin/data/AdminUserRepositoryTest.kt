package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.AdminUserApi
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
 * 用户管理端 4 条路由契约测试。
 *
 * 钉死三处容易写错的地方：
 * 1. 游标参数是 `afterId`（整数），不是 `cursor`；
 * 2. 改状态的路由叫 `/status` 但请求体字段是 `enabled`；
 * 3. `enabled=false` 必须真的出现在请求体里（否则「停用」发不出去）。
 */
class AdminUserRepositoryTest {

    private lateinit var server: MockWebServer
    private lateinit var repo: AdminUserRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetJson.converterFactory())
            .build()
            .create(AdminUserApi::class.java)
        repo = AdminUserRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun enqueue(json: String, code: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(json))
    }

    @Test
    fun `列表走 GET admin users`() = runTest {
        enqueue("""{"items":[]}""")
        repo.list()
        assertEquals("/admin/users", server.takeRequest().path)
    }

    @Test
    fun `列表解出条目与整数游标`() = runTest {
        enqueue(
            """{"items":[{"id":12,"studentNo":"2024001","name":"张三","role":1,"status":0,"createdAt":"2026-12-01T00:00:00Z"}],"nextAfterId":12}""",
        )
        val r = repo.list()
        assertTrue(r is AdminResult.Success)
        val data = (r as AdminResult.Success).data
        assertEquals(1, data.first.size)
        assertEquals("2024001", data.first[0].studentNo)
        assertEquals(1, data.first[0].role)
        assertEquals(12L, data.second)
    }

    @Test
    fun `没有下一页时游标为空`() = runTest {
        enqueue("""{"items":[{"id":1,"studentNo":"x","name":"y","role":0,"status":0,"createdAt":""}]}""")
        val r = repo.list()
        assertEquals(null, (r as AdminResult.Success).data.second)
    }

    @Test
    fun `筛选参数用 afterId 不是 cursor`() = runTest {
        enqueue("""{"items":[]}""")
        repo.list(keyword = "张", afterId = 50, limit = 20, role = 1, status = 0)
        val path = server.takeRequest().path!!
        assertTrue("应含 afterId=50：$path", path.contains("afterId=50"))
        assertTrue("应含 keyword：$path", path.contains("keyword="))
        assertTrue("应含 role=1：$path", path.contains("role=1"))
        assertTrue("不应出现 cursor：$path", !path.contains("cursor"))
    }

    @Test
fun `详情解出 profile 子对象与 className 映射`() = runTest {
        enqueue(
            """{"id":12,"studentNo":"2024001","role":1,"status":0,"createdAt":"2026-12-01T00:00:00Z","profile":{"name":"张三","college":"信息工程学院","major":"软件工程","className":"软工2401","grade":"2024","nickname":"小张"}}""",
        )
        val r = repo.detail(12)
        assertTrue(r is AdminResult.Success)
        val u = (r as AdminResult.Success).data
        assertEquals(12L, u.id)
        assertEquals("软工2401", u.profile?.class_Name)
        assertEquals("信息工程学院", u.profile?.college)
        assertEquals("/admin/users/12", server.takeRequest().path)
    }

    @Test
    fun `超管档案能解出登录审计与头像源地址`() = runTest {
        enqueue(
            """{"id":12,"studentNo":"2024001","role":2,"status":0,"createdAt":"x",
               "profile":{"name":"张三","idCard":"510100200001011234","idCardSuffix4":"1234",
                          "avatarSourceUrl":"https://school/avatar.jpg","updatedAt":"2026-12-07T00:00:00Z",
                          "lastLoginIp":"10.0.0.1","lastLoginDevice":"dev-abc","lastLoginAt":"2026-12-07T01:00:00Z"}}""",
        )
        val p = (repo.detail(12) as AdminResult.Success).data.profile!!
        assertEquals("510100200001011234", p.idCard)
        assertEquals("1234", p.idCardSuffix4)
        assertEquals("https://school/avatar.jpg", p.avatarSourceUrl)
        assertEquals("10.0.0.1", p.lastLoginIp)
        assertEquals("dev-abc", p.lastLoginDevice)
        assertEquals("2026-12-07T01:00:00Z", p.lastLoginAt)
    }

    @Test
    fun `学籍档案块字段名小写且能解出`() = runTest {
        enqueue(
            """{"id":12,"studentNo":"2024001","role":2,"status":0,"createdAt":"x",
               "studentProfile":{"studentNo":"2024001","oneCardNo":"C001","studentName":"张三",
                 "sex":"1","sexName":"男","nationality":"01","nationalityName":"汉族",
                 "idCardSuffix4":"1234","collegeNo":"01","collegeName":"信息工程学院",
                 "specialtyNo":"0809","specialtyName":"软件工程","grade":"2024",
                 "classNo":"01","className":"软工2401","campusName":"成都校区",
                 "dormAddress":"1栋301","studyYears":"4","inSchoolDate":"2024-09",
                 "studentStateName":"在读","currentStateName":"正常",
                 "examineeNo":"E001","highSchool":"某中学","sourceLocation":"四川",
                 "email":"a@b.c","mobilePhone":"138","wechat":"wx","qq":"10001",
                 "emergencyContact":"李四","emergencyRelationship":"父亲","emergencyTelephone":"139",
                 "familyAddress":"某地","familyDetailAddress":"某街1号","familyTelephone":"028","familyPostalNo":"610000",
                 "namePinyin":"zhangsan","bloodTypeName":"A","height":"175","weight":"65",
                 "nativePlace":"四川","nickname":"小张","avatarUrl":"https://a/b.jpg",
                 "syncedAt":"2026-12-01T00:00:00Z","updatedAt":"2026-12-07T00:00:00Z"}}""",
        )
        val sp = (repo.detail(12) as AdminResult.Success).data.studentProfile!!
        assertEquals("2024001", sp.studentNo)
        assertEquals("C001", sp.oneCardNo)
        assertEquals("男", sp.sexName)
        assertEquals("汉族", sp.nationalityName)
        assertEquals("信息工程学院", sp.collegeName)
        assertEquals("软工2401", sp.className)
        assertEquals("1栋301", sp.dormAddress)
        assertEquals("李四", sp.emergencyContact)
        assertEquals("某街1号", sp.familyDetailAddress)
        assertEquals("A", sp.bloodTypeName)
        assertEquals("2026-12-07T00:00:00Z", sp.updatedAt)
    }

    @Test
    fun `学籍档案未同步时为 null 不是错误`() = runTest {
        // 后端：非超管或尚未同步都给 null，且非超管根本不读库
        enqueue("""{"id":12,"studentNo":"2024001","role":1,"status":0,"createdAt":"x","studentProfile":null}""")
        val r = repo.detail(12)
        assertTrue(r is AdminResult.Success)
        assertEquals(null, (r as AdminResult.Success).data.studentProfile)
    }

    @Test
    fun `学籍档案解出后不含身份证密文字段`() = runTest {
        // 后端已用 json:"-" 屏蔽 IDCardSealed；客户端 DTO 也没有该字段。
        // 这里只验证「该块能正常解析」且「密文键被忽略而不报错」。
        enqueue(
            """{"id":12,"studentNo":"2024001","role":2,"status":0,"createdAt":"x",
               "studentProfile":{"studentNo":"2024001","idCardSuffix4":"1234","IDCardSealed":"AAAA"}}""",
        )
        val sp = (repo.detail(12) as AdminResult.Success).data.studentProfile!!
        assertEquals("1234", sp.idCardSuffix4)
        // 未知键（大写 IDCardSealed）被忽略，不导致整条解析失败
        assertEquals("2024001", sp.studentNo)
    }

    @Test
    fun `画像未同步时 profile 为 null 不算错`() = runTest {
        enqueue("""{"id":12,"studentNo":"2024001","role":0,"status":0,"createdAt":"x","profile":null}""")
        val r = repo.detail(12)
        assertTrue(r is AdminResult.Success)
        assertEquals(null, (r as AdminResult.Success).data.profile)
    }

    @Test
    fun `改角色走 PATCH role`() = runTest {
        enqueue("""{"ok":true}""")
        repo.setRole(12, 2)
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/users/12/role", req.path)
        assertTrue(req.body.readUtf8().contains("\"role\":2"))
    }

    @Test
    fun `改状态走 PATCH status 但字段是 enabled`() = runTest {
        enqueue("""{"ok":true}""")
        repo.setEnabled(12, false)
        val req = server.takeRequest()
        assertEquals("PATCH", req.method)
        assertEquals("/admin/users/12/status", req.path)
        val sent = req.body.readUtf8()
        // enabled=false 必须真的发出去，否则停用请求会被后端当「未提供」
        assertTrue("应含 enabled:false：$sent", sent.contains("\"enabled\":false"))
        assertTrue("不应含 status 字段：$sent", !sent.contains("\"status\""))
    }

    @Test
    fun `启用 true 也能发出去`() = runTest {
        enqueue("""{"ok":true}""")
        repo.setEnabled(12, true)
        assertTrue(server.takeRequest().body.readUtf8().contains("\"enabled\":true"))
    }

    @Test
    fun `403 归一为无权限`() = runTest {
        enqueue("""{"code":"forbidden"}""", 403)
        assertEquals(AdminResult.Forbidden, repo.list())
    }

    @Test
    fun `404 详情归一为不存在`() = runTest {
        enqueue("""{"code":"not_found"}""", 404)
        assertEquals(AdminResult.NotFound, repo.detail(999))
    }
}