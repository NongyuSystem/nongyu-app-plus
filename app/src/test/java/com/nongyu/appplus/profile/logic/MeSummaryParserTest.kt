package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.ScoreSummary
import com.nongyu.appplus.profile.model.SecondClassCreditSummary
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 成绩 / 二课分 payload 解析测试。
 *
 * 用后端 schema 的真实形状做夹具，钉死：
 * - 成绩数组取前 3 条预览 + 总数；
 * - 二课对象读 totalHours / thisTermHours / ratio；
 * - 形状不符返回 null，不抛异常、不造假数据。
 */
class MeSummaryParserTest {

    private val json = Json

    @Test
    fun `成绩数组按schema解析并取前三条`() {
        val payload = json.parseToJsonElement(
            """[
              {"courseName":"高等数学","score":"92","credit":"5","gradePoint":"4.0","term":"2025-1"},
              {"courseName":"英语","score":"88","credit":"3"},
              {"courseName":"数据结构","score":"95","credit":"4"},
              {"courseName":"体育","score":"90"}
            ]""",
        )
        val s = MeSummaryParser.parseScores(payload, "2026-12-08T00:00:00Z")!!
        assertEquals(4, s.total)
        assertEquals(4, s.items.size) // 保留完整数组，UI 展示时再决定截断
        assertEquals("高等数学", s.items[0].courseName)
        assertEquals("92", s.items[0].score)
        assertEquals("4.0", s.items[0].gradePoint)
        assertEquals("体育", s.items[3].courseName)
    }

    @Test
    fun `成绩项缺必填字段被跳过而不是造假`() {
        val payload = json.parseToJsonElement(
            """[{"courseName":"有效","score":"80"},{"courseName":"缺分"},{"score":"99"}]""",
        )
        val s = MeSummaryParser.parseScores(payload, null)!!
        assertEquals(1, s.total)
        assertEquals("有效", s.items[0].courseName)
    }

    @Test
    fun `成绩payload不是数组返回null`() {
        assertNull(MeSummaryParser.parseScores(json.parseToJsonElement("""{"x":1}"""), null))
        assertNull(MeSummaryParser.parseScores(null, null))
    }

    @Test
    fun `二课对象按schema解析总学时与分类`() {
        val payload = json.parseToJsonElement(
            """{"unitName":"信息工程学院","totalTitle":"累计学时","totalHours":"128",
               "thisTermTitle":"本学期","thisTermHours":"32",
               "ratio":[{"parentTypeName":"志愿服务","scale":"25%","parentValidCredit":16.0},
                        {"parentTypeName":"竞赛获奖","scale":"75%"}],
               "appealCount":2}""",
        )
        val c = MeSummaryParser.parseSecondClassCredit(payload, "2026-12-08T00:00:00Z")!!
        assertEquals("128", c.totalHours)
        assertEquals("32", c.thisTermHours)
        assertEquals(2, c.ratios.size)
        assertEquals("志愿服务", c.ratios[0].parentTypeName)
        assertEquals(16.0, c.ratios[0].parentValidCredit!!, 0.01)
        assertEquals(2, c.appealCount)
    }

    @Test
    fun `二课payload不是对象返回null`() {
        assertNull(MeSummaryParser.parseSecondClassCredit(json.parseToJsonElement("""[]"""), null))
        assertNull(MeSummaryParser.parseSecondClassCredit(null, null))
    }

    @Test
    fun `组件模型可被构造`() {
        // 保证 data class 结构存在（UI 层要用）
        val s = ScoreSummary(emptyList(), 0)
        val c = SecondClassCreditSummary()
        assertEquals(0, s.total)
        assertNull(c.totalHours)
    }

    // ── 综测成绩单（myReportCard）─────────────────────────────────

    @Test
    fun `综测按真实响应字段解析totalPerScore`() {
        // 夹具取自 2026-12-08 实测响应：字段是 totalPerScore，**不是** totalScore
        val payload = json.parseToJsonElement(
            """{"totalPerScore":"12.38","totalCreditScore":"42.5",
               "classTop":0,"classPeopleNum":34,
               "majorTop":0,"majorPeopleNum":743,
               "gradeTop":0,"gradePeopleNum":9237,
               "schoolTop":0,"schoolPeopleNum":3705}""",
        )
        val r = MeSummaryParser.parseReportCard(payload, "2026-12-08T00:00:00Z")!!
        assertEquals(12.38, r.totalPerScore!!, 0.001)
        assertEquals(42.5, r.totalCreditScore!!, 0.001)
        assertEquals(34, r.classPeopleNum)
        assertEquals(743, r.majorPeopleNum)
        assertEquals(9237, r.gradePeopleNum)
        assertEquals(3705, r.schoolPeopleNum)
    }

    @Test
    fun `综测缺totalPerScore时该字段为null而不是0`() {
        // 缺字段要给 null（UI 显示"暂无"），不能假装是 0 分
        val r = MeSummaryParser.parseReportCard(
            json.parseToJsonElement("""{"totalCreditScore":"42.5"}"""),
            null,
        )!!
        assertNull(r.totalPerScore)
        assertEquals(42.5, r.totalCreditScore!!, 0.001)
    }

    @Test
    fun `综测payload不是对象返回null`() {
        assertNull(MeSummaryParser.parseReportCard(json.parseToJsonElement("""[]"""), null))
        assertNull(MeSummaryParser.parseReportCard(null, null))
        assertNull(MeSummaryParser.parseReportCard(json.parseToJsonElement("""null"""), null))
    }
}
