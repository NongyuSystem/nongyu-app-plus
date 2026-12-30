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

    // ---------- 周次 → 表头日期：必须从 termStart 正推 ----------

    @Test
    fun `mondayOfTermWeek 按开学日正推，不受 weekOfTerm 钳制影响`() {
        // 2026-12-30 距 2026-09-07 是真实第 17 周，被 weekOfTerm 钳到 16。
        // 旧实现用「本周周一 + (currentWeek - clampedWeek)」反推，
        // 导致开学日 9/7 与 9/14 的表头第 1 周都固定停在 9/14。
        val today = LocalDate.of(2026, 12, 30)
        assertEquals(16, weekOfTerm(today, LocalDate.of(2026, 9, 7)))
        assertEquals(16, weekOfTerm(today, LocalDate.of(2026, 9, 14)))

        assertEquals(LocalDate.of(2026, 9, 7), mondayOfTermWeek(LocalDate.of(2026, 9, 7), 1))
        assertEquals(LocalDate.of(2026, 9, 14), mondayOfTermWeek(LocalDate.of(2026, 9, 14), 1))
        assertEquals(LocalDate.of(2026, 9, 21), mondayOfTermWeek(LocalDate.of(2026, 9, 21), 1))
        assertEquals(
            LocalDate.of(2026, 9, 14),
            mondayOfTermWeek(LocalDate.of(2026, 9, 7), 2),
        )
    }

    @Test
    fun `不同开学日的表头第 1 周一一对齐各自开学日`() {
        val starts = listOf(
            LocalDate.of(2026, 8, 31),
            LocalDate.of(2026, 9, 7),
            LocalDate.of(2026, 9, 14),
            LocalDate.of(2026, 9, 21),
            LocalDate.of(2026, 10, 5),
        )
        starts.forEach { start ->
            assertEquals("开学日 $start 的第 1 周应等于自身", start, mondayOfTermWeek(start, 1))
        }
    }

    @Test
    fun `thisWeek 与 showingThisWeek 用同一个 maxWeek 时高亮日期等于今天`() {
        // 课表切周上限由考试日程最大周次决定（如 19 周），无考周日程时为 17。
        // 若 thisWeek / showingThisWeek 仍用 weekOfTerm 默认 16，
        // 今天 12/30 会被钳到第 16 周，高亮 12/23。
        val termStart = LocalDate.of(2026, 9, 7)
        val today = LocalDate.of(2026, 12, 30)
        listOf(17, 19).forEach { maxWeek ->
            val thisWeek = weekOfTerm(today, termStart, maxWeek = maxWeek)
            assertEquals(17, thisWeek)
            val highlighted = mondayOfTermWeek(termStart, thisWeek)
                .plusDays(today.dayOfWeek.value - 1L)
            assertEquals("maxWeek=$maxWeek 时高亮应为今天", today, highlighted)
        }
    }
}
