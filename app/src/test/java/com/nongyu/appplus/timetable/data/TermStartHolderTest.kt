package com.nongyu.appplus.timetable.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/**
 * 开学日期 SSOT 的纯逻辑测试：周一对齐是「改开学日期」功能的核心不变量。
 *
 * 现有 weekOfTerm / AttendanceStats 都假设开学日是周一，所以用户选任意日期后
 * 必须统一对齐到所在周的周一，否则全链路周次会错。
 */
class TermStartHolderTest {

    @Test
    fun `周一保持不变`() {
        val monday = LocalDate.of(2026, 9, 7)
        assertEquals(monday, TermStartHolder.resolveToMonday(monday))
    }

    @Test
    fun `周中对齐到本周周一`() {
        // 2026-09-09 是周三 → 对齐到 09-07 周一
        assertEquals(
            LocalDate.of(2026, 9, 7),
            TermStartHolder.resolveToMonday(LocalDate.of(2026, 9, 9)),
        )
    }

    @Test
    fun `周日对齐到本周周一`() {
        // 2026-09-13 是周日 → 仍是 09-07 周一
        assertEquals(
            LocalDate.of(2026, 9, 7),
            TermStartHolder.resolveToMonday(LocalDate.of(2026, 9, 13)),
        )
    }

    @Test
    fun `对齐后 weekOfTerm 按新锚点计算`() {
        val picked = LocalDate.of(2026, 9, 9) // 周三
        val monday = TermStartHolder.resolveToMonday(picked)
        assertEquals(1, weekOfTerm(monday, monday))
        assertEquals(2, weekOfTerm(monday.plusWeeks(1), monday))
        assertEquals(3, weekOfTerm(monday.plusDays(14), monday))
    }

    @Test
    fun `设置与初始化都走周一对齐`() {
        TermStartHolder.setTermStart(LocalDate.of(2026, 10, 15)) // 周四
        assertEquals(LocalDate.of(2026, 10, 12), TermStartHolder.current)
        TermStartHolder.initialize(LocalDate.of(2026, 11, 1)) // 周日
        assertEquals(LocalDate.of(2026, 10, 26), TermStartHolder.current)
        TermStartHolder.reset()
        assertEquals(DEFAULT_TERM_START, TermStartHolder.current)
    }
}
