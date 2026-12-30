package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.TOTAL_WEEKS
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.coursesInWeek

/**
 * 桌面小组件纯逻辑（无 Android / Compose 依赖，可纯 JVM 单测）。
 */
object TimetableWidgetLogic {

    // 与课表页一致，教学周结束后保留考试周，避免把上周课程当成本周。
    const val LAST_GRID_WEEK = TOTAL_WEEKS + 1


    data class WidgetCourseItem(
        val name: String,
        val room: String,
        val periodRange: String,
        val timeRange: String,
        val startPeriod: Int,
        val endPeriod: Int,
    )

    data class NextCourseResult(
        val title: String,
        val subtitle: String,
        val isToday: Boolean,
        val course: WidgetCourseItem? = null,
        val daysAhead: Int = 0,
    )

    fun periodTimeRange(startPeriod: Int, endPeriod: Int): String {
        val start = COURSE_TIMES.getOrNull(startPeriod - 1)?.start ?: return "第${startPeriod}-${endPeriod}节"
        val end = COURSE_TIMES.getOrNull(endPeriod - 1)?.end ?: return "第${startPeriod}-${endPeriod}节"
        return "$start-$end"
    }

    fun selectTodayCourses(
        courses: List<CourseEntry>,
        week: Int,
        dayIndex: Int,
    ): List<WidgetCourseItem> {
        return courses
            .coursesInWeek(week)
            .filter { it.day == dayIndex }
            .sortedBy { it.startPeriod }
            .map { c ->
                val periodText = if (c.startPeriod == c.endPeriod) {
                    "第${c.startPeriod}节"
                } else {
                    "第${c.startPeriod}-${c.endPeriod}节"
                }
                WidgetCourseItem(
                    name = c.name,
                    room = c.room,
                    periodRange = periodText,
                    timeRange = periodTimeRange(c.startPeriod, c.endPeriod),
                    startPeriod = c.startPeriod,
                    endPeriod = c.endPeriod,
                )
            }
    }

    fun selectNextCourse(
        courses: List<CourseEntry>,
        week: Int,
        dayIndex: Int,
        nowMinutes: Int,
    ): NextCourseResult {
        val today = selectTodayCourses(courses, week, dayIndex)
        val upcomingToday = today.firstOrNull { item ->
            val start = COURSE_TIMES.getOrNull(item.startPeriod - 1)?.start ?: return@firstOrNull false
            TimetableGeometry.hourMinuteToMinutes(start) > nowMinutes
        }
        if (upcomingToday != null) {
            return NextCourseResult(
                title = upcomingToday.name,
                subtitle = "${upcomingToday.periodRange} · ${upcomingToday.timeRange} · ${upcomingToday.room}",
                isToday = true,
                course = upcomingToday,
            )
        }
        // 今日没有尚未开始的课，继续查找本学期后续日期（含隔周课）。
        for (offset in 1..((TOTAL_WEEKS - week) * 7 + 6 - dayIndex)) {
            val nextDay = (dayIndex + offset) % 7
            val nextWeek = week + (dayIndex + offset) / 7
            val dayCourses = selectTodayCourses(courses, nextWeek, nextDay)
            val first = dayCourses.firstOrNull()
            if (first != null) {
                val label = WEEKDAY_LABELS.getOrNull(nextDay) ?: "次日"
                return NextCourseResult(
                    title = first.name,
                    subtitle = "第${nextWeek}周 $label ${first.timeRange} · ${first.room}",
                    isToday = false,
                    course = first,
                    daysAhead = offset,
                )
            }
        }
        return NextCourseResult(
            title = "暂无待上课程",
            subtitle = "本学期无后续排课",
            isToday = true,
        )
    }

    fun summarizeWeekByDay(
        courses: List<CourseEntry>,
        week: Int,
        includeWeekends: Boolean = true,
    ): List<Pair<String, String>> {
        val days = if (includeWeekends) 0..6 else 0..4
        return days.map { d ->
            val label = WEEKDAY_LABELS.getOrNull(d) ?: "周${d + 1}"
            val items = selectTodayCourses(courses, week, d)
            val summary = if (items.isEmpty()) {
                "无课"
            } else {
                items.take(3).joinToString(" / ") { "${it.name}(${it.startPeriod}-${it.endPeriod})" } +
                    if (items.size > 3) " 等${items.size}节" else ""
            }
            label to summary
        }
    }
}
