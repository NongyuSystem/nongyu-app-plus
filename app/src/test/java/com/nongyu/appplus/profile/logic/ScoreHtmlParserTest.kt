package com.nongyu.appplus.profile.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 成绩 HTML 解析器测试：真实夹具 + 形状边界。 */
class ScoreHtmlParserTest {

    private fun realHtml(): String =
        javaClass.classLoader.getResourceAsStream("score_real.html")!!
            .bufferedReader(charset = Charsets.UTF_8).readText()

    @Test
    fun `真实夹具解析出课程行`() {
        val r = ScoreHtmlParser.parse(realHtml())
        assertTrue("应识别为成绩页", r.looksLikeScorePage)
        assertTrue("应解析出课程，实际 ${r.items.size}", r.items.isNotEmpty())
        // 夹具首行：大学生心理健康与职业发展Ⅱ / 0.5 学分 / 2025-2026-1 / 93 分 / 4.3 绩点
        val first = r.items.first()
        assertEquals("大学生心理健康与职业发展Ⅱ（心理健康教育）", first.courseName)
        assertEquals("0.5", first.credit)
        assertEquals("2025-2026-1", first.term)
        assertEquals("93", first.score)
        assertEquals("4.3", first.gradePoint)
    }

    @Test
    fun `真实夹具解析条数与页面标示一致`() {
        val r = ScoreHtmlParser.parse(realHtml())
        // 页面标示 (24条)，解析器应把所有「课程+成绩」有效的行都取到
        assertEquals(24, r.items.size)
    }

    @Test
    fun `非成绩页返回空且looksLike为false`() {
        val r = ScoreHtmlParser.parse("<html><body>登录页</body></html>")
        assertFalse(r.looksLikeScorePage)
        assertTrue(r.items.isEmpty())
    }

    @Test
    fun `缺成绩的行被丢弃但课程名保留时不伪造`() {
        val html = """
            <table class=tablebody>
              <tr class=g_column>
                <td>课程</td><td>学分</td><td>学期</td><td>成绩</td><td>绩点</td>
              </tr>
              <tr class=g_body_1>
                <td>高数</td><td>4</td><td>2024-2025-1</td><td></td><td>4.0</td>
              </tr>
              <tr class=g_body_2>
                <td>英语</td><td>3</td><td>2024-2025-1</td><td>88</td><td>3.3</td>
              </tr>
            </table>
        """.trimIndent()
        val r = ScoreHtmlParser.parse(html)
        assertTrue(r.looksLikeScorePage)
        assertEquals(1, r.items.size)
        assertEquals("英语", r.items[0].courseName)
    }

    @Test
    fun `列序变化不影响按表头定位`() {
        val html = """
            <table class=tablebody>
              <tr class=g_column><td>绩点</td><td>课程</td><td>成绩</td><td>学分</td><td>学期</td></tr>
              <tr class=g_body_1><td>4.0</td><td>物理</td><td>90</td><td>5</td><td>2024-2025-2</td></tr>
            </table>
        """.trimIndent()
        val r = ScoreHtmlParser.parse(html)
        assertEquals(1, r.items.size)
        assertEquals("物理", r.items[0].courseName)
        assertEquals("5", r.items[0].credit)
        assertEquals("4.0", r.items[0].gradePoint)
        assertEquals("2024-2025-2", r.items[0].term)
    }
}
