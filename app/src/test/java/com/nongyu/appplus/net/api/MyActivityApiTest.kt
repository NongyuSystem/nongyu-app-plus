package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.api.http.OkHttpFactory
import com.nongyu.appplus.net.auth.AuthTokenProvider
import com.nongyu.appplus.net.auth.SessionInvalidListener
import com.nongyu.appplus.net.core.NongyuLogger
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * 发起侧「我的互动」两条端点的契约单测（与后端 c54658f 对齐）。
 */
class MyActivityApiTest {

    private lateinit var server: MockWebServer
    private lateinit var api: PostApi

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
            .create(PostApi::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `myReactions 按 like 类型请求并解析完整 items 与 next`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[
                    {"id":9001,"type":"like","createdAt":"2026-12-25T10:00:00+08:00",
                     "post":{"id":123,"title":"校园秋色","board":"campus",
                             "coverUrl":"/posts/attachments/2026/12/a.jpg",
                             "likeCount":12,"favoriteCount":3,"replyCount":4,"clickCount":88}}
                ],"next":"cursor-2"}""",
            ),
        )

        val body = api.myReactions(type = "like", cursor = "cursor-1", limit = 20).body()!!
        assertEquals("cursor-2", body.next)
        assertEquals(1, body.items.size)
        val item = body.items.first()
        assertEquals(9001L, item.id)
        assertEquals("like", item.type)
        assertEquals("2026-12-25T10:00:00+08:00", item.createdAt)
        assertEquals(123L, item.post.id)
        assertEquals("校园秋色", item.post.title)
        assertEquals("campus", item.post.board)
        assertEquals("/posts/attachments/2026/12/a.jpg", item.post.coverUrl)
        assertEquals(12, item.post.likeCount)
        assertEquals(3, item.post.favoriteCount)
        assertEquals(4, item.post.replyCount)
        assertEquals(88, item.post.clickCount)

        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertTrue(req.path!!.startsWith("/posts/me/reactions?"))
        assertTrue(req.path!!.contains("type=like"))
        assertTrue(req.path!!.contains("cursor=cursor-1"))
        assertTrue(req.path!!.contains("limit=20"))
        assertEquals("Bearer TEST-TOKEN", req.getHeader("Authorization"))
    }

    @Test
    fun `myReactions 支持 favorite 类型与空 next`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"items":[],"next":null}"""))
        val body = api.myReactions(type = "favorite").body()!!
        assertTrue(body.items.isEmpty())
        assertNull(body.next)
        val path = server.takeRequest().path!!
        assertTrue(path.contains("type=favorite"))
        assertFalse(path.contains("cursor="))
        assertFalse(path.contains("limit="))
    }

    @Test
    fun `myComments 解析回复标记与 post 摘要`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[
                    {"id":5001,"postId":321,"parentReplyId":0,"body":"一级评论",
                     "publishedAt":"2026-12-24T09:00:00+08:00","likeCount":5,
                     "likedByMe":true,"isMine":true,
                     "post":{"id":321,"title":"好用","board":"campus",
                             "coverUrl":"/posts/attachments/2026/12/b.png",
                             "likeCount":7,"favoriteCount":2,"replyCount":9,"clickCount":40}},
                    {"id":5002,"postId":321,"parentReplyId":5001,"body":"回复别人",
                     "publishedAt":"2026-12-24T09:10:00+08:00","likeCount":0,
                     "likedByMe":false,"isMine":false,
                     "post":{"id":321,"title":"好用","board":"campus","coverUrl":""}}
                ],"next":"c9"}""",
            ),
        )

        val body = api.myComments(cursor = "c8", limit = 20).body()!!
        assertEquals("c9", body.next)
        assertEquals(2, body.items.size)
        val first = body.items[0]
        assertEquals(5001L, first.id)
        assertEquals(321L, first.postId)
        assertEquals(0L, first.parentReplyId)
        assertEquals("一级评论", first.body)
        assertEquals("2026-12-24T09:00:00+08:00", first.publishedAt)
        assertEquals(5, first.likeCount)
        assertTrue(first.likedByMe)
        assertTrue(first.isMine)
        assertEquals(321L, first.post.id)
        assertEquals("/posts/attachments/2026/12/b.png", first.post.coverUrl)

        val second = body.items[1]
        assertEquals(5001L, second.parentReplyId)
        assertFalse(second.isMine)
        assertEquals("", second.post.coverUrl)
        assertEquals(0, second.post.clickCount)

        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertTrue(req.path!!.startsWith("/posts/me/comments?"))
        assertTrue(req.path!!.contains("cursor=c8"))
        assertTrue(req.path!!.contains("limit=20"))
        assertEquals("Bearer TEST-TOKEN", req.getHeader("Authorization"))
    }

    @Test
    fun `deleteReply 成功响应附带额外计数字段仍可由 StatusOkDto 解码`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"status":"ok","likeCount":4,"likedByMe":false,"replyCount":2}""",
            ),
        )

        val body = api.deleteReply(321L, 5001L).body()!!
        assertEquals("ok", body.status)

        val req = server.takeRequest()
        assertEquals("DELETE", req.method)
        assertEquals("/posts/321/replies/5001", req.path)
        assertEquals("Bearer TEST-TOKEN", req.getHeader("Authorization"))
    }

    @Test
    fun `like 成功响应附带计数与状态字段不破坏旧解码`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"status":"ok","likeCount":13,"likedByMe":true}""",
            ),
        )
        val body = api.like(123L).body()!!
        assertEquals("ok", body.status)
        assertEquals("/posts/123/like", server.takeRequest().path)
    }
}
