package com.nongyu.appplus.timetable.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import com.nongyu.appplus.timetable.model.TOTAL_WEEKS

/**
 * 学期周次相关的**纯逻辑**（票 #12 第 3、7 条）。
 *
 * ## 这里曾经有 mock 数据
 * 本文件原名 `TimetableMock.kt`，除周次函数外还放着 `MOCK_COURSES` / `MOCK_SCHEDULES`
 * 与 `MOCK_TERM_START`。按仓库契约纪律（AGENTS.md「契约纪律」节）：
 * **`src/main` 里不许出现 mock 数据** —— 那些常量曾被桌面小组件与详情卡直接引用，
 * 发布包会显示假课表。现已全部删除：
 *
 * - 真实课表数据统一走 [CourseRepository] / [CourseCache]。
 * - 学期首日的默认值改为 [DEFAULT_TERM_START]（真实配置默认值，非 mock）。
 *
 * 本文件只留「给一个日期，算出它是第几周 / 那周的周一」这类纯函数，
 * 不持有任何数据。
 */

/**
 * 计算 [today] 属于学期第几周（1 起）。
 *
 * 学期开始前返回 1（钳制，不返回 0 或负数）；超过总周数时钳到 [TOTAL_WEEKS]。
 * 这样 `currentWeek` 永远落在合法范围内，切周逻辑不用到处判空。
 */
fun weekOfTerm(
    today: LocalDate,
    termStart: LocalDate = TermStartHolder.current,
    maxWeek: Int = TOTAL_WEEKS,
): Int {
    val days = ChronoUnit.DAYS.between(termStart, today)
    // 负数（开学前）向下取整会得到 -1，所以要 floorDiv 而不是整数除
    val week = Math.floorDiv(days, 7L).toInt() + 1
    return week.coerceIn(1, maxWeek.coerceAtLeast(TOTAL_WEEKS))
}

/**
 * 本周周一。用于表头显示日期，以及「回到今天」时定位到哪一周。
 */
fun mondayOfWeek(today: LocalDate): LocalDate =
    today.minusDays((today.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
