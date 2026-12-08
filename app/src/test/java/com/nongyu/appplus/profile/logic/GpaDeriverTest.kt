package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.ScoreItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * GPA 派生测试（维护者口径：学分加权、等级制跳过但仍计入门数、按学期降序）。
 */
class GpaDeriverTest {

    private fun course(
        name: String,
        gp: String?,
        credit: String?,
        term: String,
    ) = ScoreItem(courseName = name, score = "90", gradePoint = gp, credit = credit, term = term)

    @Test
    fun `学分加权GPA计算正确`() {
        // 2023-2024-1: 课A gp4.0/3学分, 课B gp3.0/1学分 → (12+3)/4 = 3.75
        val items = listOf(
            course("A", "4", "3", "2023-2024-1"),
            course("B", "3", "1", "2023-2024-1"),
        )
        val s = GpaDeriver.derive(items)
        assertEquals(3.75, s.overallGpa!!, 0.01)
        assertEquals(3.75, s.terms[0].gpa!!, 0.01)
        assertEquals(2, s.terms[0].courseCount)
        assertEquals(2, s.countedCourses)
        assertEquals(listOf("A", "B"), s.terms[0].courses.map { it.courseName })
    }

    @Test
    fun `等级制与缺绩点跳过不计入但计入门数`() {
        // 课C gp为空（优秀），课D gp非数字，只有课E gp4/2学分有效
        val items = listOf(
            course("C", null, "3", "2023-2024-2"), // 等级制
            course("D", "优秀", "2", "2023-2024-2"), // 非数字
            course("E", "4", "2", "2023-2024-2"),
        )
        val s = GpaDeriver.derive(items)
        assertEquals(4.0, s.overallGpa!!, 0.01) // 不被等级制拉低
        assertEquals(3, s.terms[0].courseCount) // 三门都计入
        assertEquals(1, s.terms[0].countedCount) // 只有一门算 GPA
        assertEquals(3, s.totalCourses)
        assertEquals(1, s.countedCourses)
    }

    @Test
    fun `学分非正数或为0的课不计入`() {
        val items = listOf(
            course("A", "4", "0", "2024-2025-1"),
            course("B", "4", "-1", "2024-2025-1"),
        )
        val s = GpaDeriver.derive(items)
        assertNull(s.overallGpa)
        assertEquals(2, s.totalCourses)
        assertEquals(0, s.countedCourses)
    }

    @Test
    fun `按学期降序排列`() {
        val items = listOf(
            course("旧", "3", "2", "2022-2023-1"),
            course("新", "4", "2", "2024-2025-1"),
            course("中", "3.5", "2", "2023-2024-1"),
        )
        val s = GpaDeriver.derive(items)
        assertEquals("2024-2025-1", s.terms[0].term)
        assertEquals("2023-2024-1", s.terms[1].term)
        assertEquals("2022-2023-1", s.terms[2].term)
    }

    @Test
    fun `保留两位小数`() {
        // (3.333×3)/3 = 3.333 → 3.33
        val items = listOf(course("A", "3.333", "3", "2024-2025-1"))
        assertEquals(3.33, GpaDeriver.derive(items).overallGpa!!, 0.001)
    }

    @Test
    fun `空列表返回空汇总`() {
        val s = GpaDeriver.derive(emptyList())
        assertNull(s.overallGpa)
        assertEquals(0, s.totalCourses)
        assertEquals(emptyList<Any>(), s.terms)
    }

    @Test
    fun `term为空归入空学期并排最后`() {
        val items = listOf(
            course("无学期", "4", "2", ""),
            course("有学期", "3", "2", "2024-2025-1"),
        )
        val s = GpaDeriver.derive(items)
        assertEquals("2024-2025-1", s.terms[0].term)
        assertEquals("", s.terms[1].term)
    }
}
