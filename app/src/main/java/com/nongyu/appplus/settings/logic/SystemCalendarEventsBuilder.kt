package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.timetable.logic.AttendanceStats
import com.nongyu.appplus.timetable.logic.COURSE_TIMES
import com.nongyu.appplus.timetable.model.CourseEntry
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * 纯 JVM 可测的「课表 → 系统日历事件」映射。
 */
data class SystemCalendarEventSpec(
    val title: String,
    val location: String,
    val description: String,
    val startMillis: Long,
    val endMillis: Long,
)

object SystemCalendarEventsBuilder {

    const val SYNC_TAG = "[农屿课表同步]"

    fun build(
        courses: List<CourseEntry>,
        termStart: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<SystemCalendarEventSpec> {
        if (courses.isEmpty()) return emptyList()
        val out = ArrayList<SystemCalendarEventSpec>()
        for (course in courses) {
            val startTime = parseTime(COURSE_TIMES.getOrNull(course.startPeriod - 1)?.start) ?: continue
            val endTime = parseTime(COURSE_TIMES.getOrNull(course.endPeriod - 1)?.end) ?: continue
            if (!endTime.isAfter(startTime)) continue

            val teacherPart = course.teacher.trim().takeIf { it.isNotEmpty() }?.let { " · 教师：$it" }.orEmpty()
            val description = "$SYNC_TAG 第${course.startPeriod}-${course.endPeriod}节$teacherPart"
            val title = course.name.ifBlank { "课程" }
            val location = course.room.trim()

            for (date in AttendanceStats.sessionDates(course, termStart)) {
                val startMillis = date.atTime(startTime).atZone(zoneId).toInstant().toEpochMilli()
                val endMillis = date.atTime(endTime).atZone(zoneId).toInstant().toEpochMilli()
                out.add(
                    SystemCalendarEventSpec(
                        title = title,
                        location = location,
                        description = description,
                        startMillis = startMillis,
                        endMillis = endMillis,
                    ),
                )
            }
        }
        return out
    }

    private fun parseTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }
}
