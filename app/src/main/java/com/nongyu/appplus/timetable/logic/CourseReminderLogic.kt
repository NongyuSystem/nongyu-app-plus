package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.coursesInWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 即将触发的单节课程提醒实例（纯数据，无 Android / Compose 依赖）。
 */
data class UpcomingCourseReminder(
    val courseName: String,
    val room: String,
    val periodRange: String,
    val startTimeText: String,
    val triggerAtMillis: Long,
    val courseStartMillis: Long,
    val requestCode: Int,
)

/**
 * 课程提醒调度纯逻辑（无 Android 依赖，可纯 JVM 单测）。
 */
object CourseReminderLogic {

    /**
     * 计算接下来 [horizonDays] 天内需要调度的课程提醒，按触发时间升序返回最多 [maxCount] 条。
     */
    fun findUpcomingReminders(
        courses: List<CourseEntry>,
        termStart: LocalDate,
        nowMillis: Long,
        zoneId: ZoneId,
        enabled: Boolean,
        leadMinutes: Int,
        mutedCourseNames: Set<String>,
        horizonDays: Int = 14,
        maxCount: Int = 16,
    ): List<UpcomingCourseReminder> {
        if (!enabled || courses.isEmpty() || maxCount <= 0) return emptyList()
        val safeLeadMinutes = leadMinutes.coerceIn(1, 120)
        val termMonday = termStart.minusDays((termStart.dayOfWeek.value - 1).toLong())
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()

        val result = mutableListOf<UpcomingCourseReminder>()
        for (offset in 0 until horizonDays) {
            val date = today.plusDays(offset.toLong())
            val daysSinceTermStart = ChronoUnit.DAYS.between(termMonday, date)
            if (daysSinceTermStart < 0L) continue
            val week = (daysSinceTermStart / 7L).toInt() + 1
            val dayIndex = date.dayOfWeek.value - 1 // 0 = 周一 .. 6 = 周日

            val dayCourses = courses
                .coursesInWeek(week)
                .filter { it.day == dayIndex && it.name !in mutedCourseNames }
                .sortedBy { it.startPeriod }

            for (course in dayCourses) {
                val startStr = COURSE_TIMES.getOrNull(course.startPeriod - 1)?.start ?: continue
                val startTime = parseHmOrNull(startStr) ?: continue
                val courseStartMillis = date
                    .atTime(startTime)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
                val triggerAtMillis = courseStartMillis - safeLeadMinutes * 60_000L
                if (triggerAtMillis <= nowMillis) continue

                val periodRange = if (course.startPeriod == course.endPeriod) {
                    "第${course.startPeriod}节"
                } else {
                    "第${course.startPeriod}-${course.endPeriod}节"
                }
                val requestCode = buildRequestCode(date, course.startPeriod, course.name)
                result += UpcomingCourseReminder(
                    courseName = course.name,
                    room = course.room,
                    periodRange = periodRange,
                    startTimeText = startStr,
                    triggerAtMillis = triggerAtMillis,
                    courseStartMillis = courseStartMillis,
                    requestCode = requestCode,
                )
            }
        }
        return result.sortedBy { it.triggerAtMillis }.take(maxCount)
    }

    private fun parseHmOrNull(hm: String): LocalTime? {
        val parts = hm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, m) }.getOrNull()
    }

    private fun buildRequestCode(date: LocalDate, startPeriod: Int, name: String): Int {
        var hash = date.toEpochDay().toInt()
        hash = 31 * hash + startPeriod
        hash = 31 * hash + name.hashCode()
        return hash and 0x7FFFFFFF
    }
}
