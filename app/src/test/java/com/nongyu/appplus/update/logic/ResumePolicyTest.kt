package com.nongyu.appplus.update.logic

import com.nongyu.appplus.update.model.RangeDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 断点续传判定（契约 §3.1.1）。
 *
 * 这些分支错一个的后果是「装上一个字节错乱的 APK」，所以每条都锁死。
 */
class ResumePolicyTest {

    // ---------- Range 头 ----------

    @Test
    fun `本地没有残片不发 Range`() {
        assertNull(ResumePolicy.rangeHeader(localBytes = 0L, totalBytes = 1000L))
    }

    @Test
    fun `已有残片发 bytes N-`() {
        assertEquals("bytes=512-", ResumePolicy.rangeHeader(localBytes = 512L, totalBytes = 1000L))
    }

    @Test
    fun `残片已达总长不发 Range（交给校验判定）`() {
        assertNull(ResumePolicy.rangeHeader(localBytes = 1000L, totalBytes = 1000L))
        assertNull(ResumePolicy.rangeHeader(localBytes = 1200L, totalBytes = 1000L))
    }

    @Test
    fun `总长未知时仍按残片发 Range`() {
        assertEquals("bytes=7-", ResumePolicy.rangeHeader(localBytes = 7L, totalBytes = 0L))
    }

    // ---------- 200：服务端忽略 Range ----------

    @Test
    fun `200 且本地有残片必须从头写`() {
        assertEquals(
            RangeDecision.RestartFromZero,
            ResumePolicy.decide(status = 200, contentRange = null, localBytes = 512L, totalBytes = 1000L),
        )
    }

    @Test
    fun `200 且本地无残片直接追加`() {
        assertEquals(
            RangeDecision.Append,
            ResumePolicy.decide(status = 200, contentRange = null, localBytes = 0L, totalBytes = 1000L),
        )
    }

    // ---------- 206：正常续传 ----------

    @Test
    fun `206 起点与本地残片吻合才追加`() {
        assertEquals(
            RangeDecision.Append,
            ResumePolicy.decide(
                status = 206,
                contentRange = "bytes 512-999/1000",
                localBytes = 512L,
                totalBytes = 1000L,
            ),
        )
    }

    @Test
    fun `206 起点不吻合要重下（防错位）`() {
        assertEquals(
            RangeDecision.RestartFromZero,
            ResumePolicy.decide(
                status = 206,
                contentRange = "bytes 100-999/1000",
                localBytes = 512L,
                totalBytes = 1000L,
            ),
        )
    }

    @Test
    fun `206 缺少 Content-Range 判失败`() {
        val d = ResumePolicy.decide(status = 206, contentRange = null, localBytes = 512L, totalBytes = 1000L)
        assertTrue(d is RangeDecision.Failed)
    }

    @Test
    fun `206 总长与期望不一致判失败`() {
        val d = ResumePolicy.decide(
            status = 206,
            contentRange = "bytes 512-1999/2000",
            localBytes = 512L,
            totalBytes = 1000L,
        )
        assertTrue(d is RangeDecision.Failed)
    }

    @Test
    fun `206 总长为星号时不做总长比对`() {
        assertEquals(
            RangeDecision.Append,
            ResumePolicy.decide(
                status = 206,
                contentRange = "bytes 512-999/*",
                localBytes = 512L,
                totalBytes = 1000L,
            ),
        )
    }

    // ---------- 416 ----------

    @Test
    fun `416 丢弃残片重来`() {
        assertEquals(
            RangeDecision.DiscardAndRestart,
            ResumePolicy.decide(status = 416, contentRange = "bytes */1000", localBytes = 1000L, totalBytes = 1000L),
        )
    }

    // ---------- 其它 ----------

    @Test
    fun `其它状态码判失败并带码`() {
        val d = ResumePolicy.decide(status = 404, contentRange = null, localBytes = 0L, totalBytes = 0L)
        assertTrue(d is RangeDecision.Failed)
        assertTrue((d as RangeDecision.Failed).reason.contains("404"))
    }

    // ---------- Content-Range 解析 ----------

    @Test
    fun `解析 Content-Range 起点与总长`() {
        assertEquals(512L, ResumePolicy.parseContentRangeStart("bytes 512-999/1000"))
        assertEquals(1000L, ResumePolicy.parseContentRangeTotal("bytes 512-999/1000"))
    }

    @Test
    fun `Content-Range 格式异常返回 null 或 0`() {
        assertNull(ResumePolicy.parseContentRangeStart(null))
        assertNull(ResumePolicy.parseContentRangeStart("bytes */1000"))
        assertNull(ResumePolicy.parseContentRangeStart("pages 1-2/9"))
        assertEquals(0L, ResumePolicy.parseContentRangeTotal("bytes 0-1/*"))
        assertEquals(0L, ResumePolicy.parseContentRangeTotal("garbage"))
    }

    // ---------- 重试 ----------

    @Test
    fun `网络异常与 5xx 可重试，普通 4xx 不可`() {
        assertTrue(ResumePolicy.isRetryable(0))
        assertTrue(ResumePolicy.isRetryable(408))
        assertTrue(ResumePolicy.isRetryable(429))
        assertTrue(ResumePolicy.isRetryable(500))
        assertTrue(ResumePolicy.isRetryable(503))
        assertFalse(ResumePolicy.isRetryable(400))
        assertFalse(ResumePolicy.isRetryable(401))
        assertFalse(ResumePolicy.isRetryable(404))
    }

    @Test
    fun `退避是指数且封顶 8 秒`() {
        assertEquals(1000L, ResumePolicy.backoffMillis(1))
        assertEquals(2000L, ResumePolicy.backoffMillis(2))
        assertEquals(4000L, ResumePolicy.backoffMillis(3))
        assertEquals(8000L, ResumePolicy.backoffMillis(4))
        assertEquals(8000L, ResumePolicy.backoffMillis(9))
        // 0 或负数按第 1 次算，不返回 0 导致忙等
        assertEquals(1000L, ResumePolicy.backoffMillis(0))
    }
}
