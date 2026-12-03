package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.coursesInWeek

/**
 * 桌面小组件纯逻辑（无 Android / Compose 依赖，可纯 JVM 单测）。
 */
object TimetableWidgetLogic {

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
            val endMin = periodEndMinuteOf(item.endPeriod) ?: Int.MAX_VALUE
            endMin > nowMinutes
        }
        if (upcomingToday != null) {
            return NextCourseResult(
                title = upcomingToday.name,
                subtitle = "${upcomingToday.periodRange} · ${upcomingToday.timeRange} · ${upcomingToday.room}",
                isToday = true,
            )
        }
        // 今日课程已全部结束，往后顺延查找本周下一天的第一节课
        for (offset in 1..6) {
            val nextDay = (dayIndex + offset) % 7
            val nextWeek = if (dayIndex + offset >= 7) week + 1 else week
            val dayCourses = selectTodayCourses(courses, nextWeek, nextDay)
            val first = dayCourses.firstOrNull()
            if (first != null) {
                val label = WEEKDAY_LABELS.getOrNull(nextDay) ?: "次日"
                return NextCourseResult(
                    title = first.name,
                    subtitle = "$label ${first.timeRange} · ${first.room}",
                    isToday = false,
                )
            }
        }
        return NextCourseResult(
            title = "暂无待上课程",
            subtitle = "本周无更多排课",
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
