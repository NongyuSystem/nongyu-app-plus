package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.WeekRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableWidgetLogicTest {

    private val sampleCourses = listOf(
        CourseEntry(
            id = "c1",
            name = "数据结构",
            teacher = "张老师",
            room = "1-404",
            day = 0,
            startPeriod = 1,
            endPeriod = 2,
            weeks = WeekRange(1, 16),
        ),
        CourseEntry(
            id = "c2",
            name = "高等数学",
            teacher = "李老师",
            room = "10-A201",
            day = 0,
            startPeriod = 5,
            endPeriod = 6,
            weeks = WeekRange(1, 16),
        ),
        CourseEntry(
            id = "c3",
            name = "大学英语",
            teacher = "王老师",
            room = "4-B102",
            day = 1,
            startPeriod = 3,
            endPeriod = 4,
            weeks = WeekRange(1, 16),
        ),
    )

    @Test
    fun `selects today courses sorted by start period`() {
        val today = TimetableWidgetLogic.selectTodayCourses(sampleCourses, week = 5, dayIndex = 0)
        assertEquals(2, today.size)
        assertEquals("数据结构", today[0].name)
        assertEquals("08:10-09:50", today[0].timeRange)
        assertEquals("高等数学", today[1].name)
    }

    @Test
    fun `selectNextCourse picks upcoming today or rolls to next day`() {
        val morning = TimetableWidgetLogic.selectNextCourse(
            courses = sampleCourses,
            week = 5,
            dayIndex = 0,
            nowMinutes = 8 * 60,
        )
        assertTrue(morning.isToday)
        assertEquals("数据结构", morning.title)

        val night = TimetableWidgetLogic.selectNextCourse(
            courses = sampleCourses,
            week = 5,
            dayIndex = 0,
            nowMinutes = 22 * 60,
        )
        assertFalse(night.isToday)
        assertEquals("大学英语", night.title)
    }

    @Test
    fun nextCourseExcludesStartedLessons() {
        for (minute in listOf(490, 510, 590)) {
            assertEquals("高等数学", TimetableWidgetLogic.selectNextCourse(sampleCourses, 5, 0, minute).title)
        }
    }

    @Test
    fun nextCourseFindsLaterWeeksAndStopsAtTermEnd() {
        val courses = listOf(sampleCourses.first().copy(weeks = WeekRange(7, 7)))
        val next = TimetableWidgetLogic.selectNextCourse(courses, 5, 0, 600)
        assertTrue(next.subtitle.startsWith("第7周"))
        assertFalse(next.isToday)
        assertEquals("暂无待上课程", TimetableWidgetLogic.selectNextCourse(sampleCourses, 16, 6, 0).title)
    }
    @Test
    fun nextCardKeepsRoomTimeAndDayOffset() {
        val next = TimetableWidgetLogic.selectNextCourse(sampleCourses, 5, 0, 23 * 60)
        assertEquals(1, next.daysAhead)
        assertEquals("4-B102", next.course?.room)
        assertEquals(3, next.course?.startPeriod)
        assertEquals(null, TimetableWidgetLogic.selectNextCourse(emptyList(), 5, 0, 0).course)
    }

    @Test
    fun gridDoesNotRepeatLastTeachingWeekDuringExams() {
        val start = java.time.LocalDate.of(2026, 9, 7)
        val week = com.nongyu.appplus.timetable.data.weekOfTerm(
            start.plusWeeks(16), start, TimetableWidgetLogic.LAST_GRID_WEEK,
        )
        assertEquals(17, week)
        assertTrue(TimetableWidgetLogic.selectTodayCourses(sampleCourses, week, 0).isEmpty())
    }
}
