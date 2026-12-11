package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.WeekRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SystemCalendarEventsBuilderTest {

    @Test
    fun `单双周与节次时间映射正确`() {
        val zone = ZoneId.of("Asia/Shanghai")
        val termStart = LocalDate.of(2026, 9, 7) // 周一
        val course = CourseEntry(
            id = "c1",
            name = "高等数学",
            teacher = "张老师",
            room = "1教-201",
            day = 0,
            startPeriod = 1,
            endPeriod = 2,
            weeks = WeekRange(1, 4),
            odd = true,
            even = false,
        )

        val events = SystemCalendarEventsBuilder.build(listOf(course), termStart, zone)
        // 1-4 周单周 -> 第 1 周 (2026-09-07) 和 第 3 周 (2026-09-21)
        assertEquals(2, events.size)
        assertEquals("高等数学", events[0].title)
        assertEquals("1教-201", events[0].location)
        assertTrue(events[0].description.contains(SystemCalendarEventsBuilder.SYNC_TAG))

        val firstStart = Instant.ofEpochMilli(events[0].startMillis).atZone(zone)
        val firstEnd = Instant.ofEpochMilli(events[0].endMillis).atZone(zone)
        assertEquals(LocalDate.of(2026, 9, 7), firstStart.toLocalDate())
        assertEquals(8, firstStart.hour)
        assertEquals(10, firstStart.minute)
        assertEquals(9, firstEnd.hour)
        assertEquals(50, firstEnd.minute)

        val secondStart = Instant.ofEpochMilli(events[1].startMillis).atZone(zone)
        assertEquals(LocalDate.of(2026, 9, 21), secondStart.toLocalDate())
    }
}
