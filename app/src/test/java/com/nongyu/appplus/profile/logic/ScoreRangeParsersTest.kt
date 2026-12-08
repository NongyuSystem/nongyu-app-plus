package com.nongyu.appplus.profile.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 教务成绩扩展范围的三个解析器测试。
 *
 * 夹具是 2026-12-08 从真实教务系统抓下来的 HTML（`src/test/resources/`），
 * 重点钉死两个实测踩过的坑：
 *
 * 1. **表头 td 内嵌 table**（排序图标）——朴素正则会多吐空串。
 * 2. **成绩单一行 12 格 = 两条记录**——两栏并排。
 */
class ScoreRangeParsersTest {

    private fun res(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream(name)) { "缺少夹具 $name" }
            .bufferedReader().use { it.readText() }

    private val rankHtml = res("score_rank_real.html")
    private val personalHtml = res("score_personal_real.html")

    // ── AspTable：嵌套感知 ──────────────────────────────────────────

    @Test
    fun `表头单元格里嵌了table时不多吐空格`() {
        // zytongbf 的表头「系别」「专业」两格里各有一个排序图标（内层 table）
        val rows = AspTable.rows(rankHtml)
        val header = rows.first { r -> r.any { it == "专业排名" } && r.any { it == "学号" } }
        // 正确是 11 格；朴素非贪婪正则会给 13 格（每格图标多一个空串）
        assertEquals(11, header.size)
        assertEquals(listOf("序", "校区", "系别", "专业", "年级", "学号", "姓名", "班级", "有效必修加权成绩", "专业排名", "在读情况"), header)
        // 关键：不能有任何空字符串混进来
        assertFalse(header.any { it.isEmpty() })
    }

    @Test
    fun `数据行首格的序号后面跟a标签也能取到纯数字`() {
        val rows = AspTable.rows(rankHtml)
        val data = rows.filter { it.firstOrNull()?.toIntOrNull() != null }
        assertTrue(data.isNotEmpty())
        assertEquals("1", data.first()[0])
    }

    // ── RankHtmlParser：三页列序不同 ─────────────────────────────────

    @Test
    fun `有效必修排名按列名取到成绩与排名`() {
        val r = RankHtmlParser.parse(rankHtml)
        assertTrue(r.looksLikeRankPage)
        val rank = r.rank!!
        // 三页夹具都在同一个 html 里，parser 取第一个命中（有效必修 83.7 / 169）
        assertEquals("83.7", rank.weightedScore)
        assertEquals("169", rank.majorRank)
        assertEquals("202502204", rank.studentNo)
    }

    @Test
    fun `全部成绩与初修必修页也能各自解析`() {
        // 单独抽出后两页的片段，确认列序不同也能按列名定位
        val allIdx = rankHtml.indexOf("全部成绩加权排名")
        val cxIdx = rankHtml.indexOf("初修必修加权排名")
        assertTrue(allIdx > 0 && cxIdx > allIdx)

        val allPart = rankHtml.substring(allIdx, cxIdx)
        val allRank = RankHtmlParser.parse(allPart).rank!!
        assertEquals("84.62", allRank.weightedScore)
        assertEquals("174", allRank.majorRank)

        val cxPart = rankHtml.substring(cxIdx)
        val cxRank = RankHtmlParser.parse(cxPart).rank!!
        // 初修必修与有效必修分数相同，但排名不同（167 vs 169）——这是实测事实
        assertEquals("83.7", cxRank.weightedScore)
        assertEquals("167", cxRank.majorRank)
    }

    @Test
    fun `非排名页返回looksLikeRankPage为false`() {
        val r = RankHtmlParser.parse("<html><body>请先登录</body></html>")
        assertFalse(r.looksLikeRankPage)
        assertEquals(null, r.rank)
    }

    // ── PersonalScoreParser：一行两条记录 ───────────────────────────

    @Test
    fun `成绩单一行12格拆成两条记录`() {
        val r = PersonalScoreParser.parse(personalHtml)
        assertTrue(r.looksLikeTranscript)
        // 夹具 4 个数据行 × 2 栏 = 8 条
        assertEquals(8, r.items.size)
    }

    @Test
    fun `成绩单左栏右栏都正确取出且不串位`() {
        val r = PersonalScoreParser.parse(personalHtml)
        val first = r.items[0]
        assertEquals("Python语言及应用", first.courseName)
        assertEquals("94", first.score)
        assertEquals("2.0", first.credit)
        assertEquals("必修", first.courseType)

        // 第二条来自同一行的右半（不是下一行）
        val second = r.items[1]
        assertEquals("Python语言及应用实验", second.courseName)
        assertEquals("100", second.score)
        assertEquals("1.0", second.credit)

        // 最后一条是最后一行的右栏
        val last = r.items.last()
        assertEquals("国家安全教育", last.courseName)
        assertEquals("93", last.score)
    }

    @Test
    fun `成绩单表头列序与实测一致`() {
        assertEquals(
            listOf("序号", "课程", "成绩", "学分", "性质", "备注", "序号", "课程", "成绩", "学分", "性质", "备注"),
            PersonalScoreParser.expectedHeader(),
        )
    }

    @Test
    fun `非成绩单页返回looksLikeTranscript为false`() {
        val r = PersonalScoreParser.parse("<html><body>登录超时</body></html>")
        assertFalse(r.looksLikeTranscript)
        assertTrue(r.items.isEmpty())
    }

    // ── InnovationScoreParser：分值/成绩为空也要保留行 ───────────────

    @Test
    fun `创新创业折算分值为空时仍保留记录`() {
        val html = res("score_innovation_real.html")
        val r = InnovationScoreParser.parse(html)
        assertTrue(r.looksLikeInnovationPage)
        // 实测本账号分值与成绩都空，但这一行必须留下，否则整页空白
        assertEquals(1, r.items.size)
        assertEquals("创新创业实践", r.items[0].courseName)
        assertEquals(null, r.items[0].point)
        assertEquals(null, r.items[0].score)
        assertEquals("本科", r.items[0].level)
    }

    @Test
    fun `非创新创业页返回looksLikeInnovationPage为false`() {
        val r = InnovationScoreParser.parse("<html><body>请登录</body></html>")
        assertFalse(r.looksLikeInnovationPage)
        assertTrue(r.items.isEmpty())
    }
}
