package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.ExamItemDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExamScheduleTest {

    @Test
    fun `ExamHtmlParser parses standard jiaowu exam table`() {
        val html = """
            <html><body>
            <table>
                <tr class="g_column">
                    <td>课程名称</td><td>考试时间</td><td>考试地点</td><td>座位号</td><td>考核方式</td>
                </tr>
                <tr class="g_body_1">
                    <td>高等数学</td><td>【考试时间：2026-7-2】 第18周 08:30-10:30</td><td>雅安校区:10-A303</td><td>17</td><td>闭卷</td>
                </tr>
            </table>
            </body></html>
        """.trimIndent()
        val res = ExamHtmlParser.parse(html)
        assertTrue(res.looksLikeExamPage)
        assertEquals(1, res.items.size)
        assertEquals("高等数学", res.items[0].courseName)
        assertEquals("17", res.items[0].seatNumber)
        assertEquals("闭卷", res.items[0].assessmentMethod)
    }

    @Test
    fun `ExamScheduleMapper maps date, week, and clock range to ScheduleEntry`() {
        val exam = ExamItemDto(
            courseName = "高等数学",
            examTime = "【考试时间：2026-7-2】 第18周 08:30-10:30",
            examRoom = "雅安校区:10-A303",
            seatNumber = "17",
            assessmentMethod = "闭卷",
        )
        // 2026-07-02 is Thursday (day = 3)
        val mapped = ExamScheduleMapper.map(
            exam = exam,
            termStart = LocalDate.of(2026, 3, 2),
            nowIso = "2026-12-15T00:00:00Z",
        )
        assertNotNull(mapped)
        assertTrue(mapped!!.hasExactPeriod)
        assertEquals(3, mapped.entry.day)
        assertEquals(listOf(18), mapped.entry.weeksList)
        assertEquals(1, mapped.entry.startPeriod)
        assertEquals(3, mapped.entry.endPeriod)
        assertEquals("考试 · 高等数学", mapped.entry.title)
        assertEquals("雅安校区:10-A303 · 座号 17", mapped.entry.location)
    }

    @Test
    fun `ExamScheduleMapper falls back to period 1-2 when clock time is absent`() {
        val exam = ExamItemDto(
            courseName = "大学英语",
            examTime = "【考试时间：2026-7-2】 第18周",
            examRoom = "10-B201",
        )
        val mapped = ExamScheduleMapper.map(
            exam = exam,
            termStart = LocalDate.of(2026, 3, 2),
            nowIso = "2026-12-15T00:00:00Z",
        )
        assertNotNull(mapped)
        assertFalse(mapped!!.hasExactPeriod)
        assertEquals(1, mapped.entry.startPeriod)
        assertEquals(2, mapped.entry.endPeriod)
    }
}
