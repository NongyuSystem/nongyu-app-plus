package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.ExamItemDto
import com.nongyu.appplus.timetable.model.MappedExamSchedule
import com.nongyu.appplus.timetable.model.PERIOD_COUNT
import com.nongyu.appplus.timetable.model.ScheduleEntry
import com.nongyu.appplus.timetable.model.TOTAL_WEEKS
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 将教务 [ExamItemDto] 映射为课表 [ScheduleEntry]（纯逻辑，无 Android/Compose 依赖）。
 */
object ExamScheduleMapper {

    private val DATE_REGEX = Regex("(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})")
    private val WEEK_REGEX = Regex("第\\s*(\\d{1,2})\\s*周")
    private val WEEKDAY_CN_REGEX = Regex("(?:星期|周)([一二三四五六日天])")
    private val TIME_RANGE_REGEX = Regex("(\\d{1,2}):(\\d{2})\\s*[-~～至]\\s*(\\d{1,2}):(\\d{2})")
    private val PERIOD_RANGE_REGEX = Regex("第?\\s*(\\d{1,2})\\s*[-~～]\\s*(\\d{1,2})\\s*节")

    fun map(
        exam: ExamItemDto,
        termStart: LocalDate,
        nowIso: String,
    ): MappedExamSchedule? {
        val courseName = exam.courseName.trim()
        val timeText = exam.examTime.trim()
        if (courseName.isEmpty() || timeText.isEmpty()) return null

        val date = parseDate(timeText)
        val termMonday = termStart.minusDays((termStart.dayOfWeek.value - 1).toLong())

        val week = WEEK_REGEX.find(timeText)?.groupValues?.get(1)?.toIntOrNull()
            ?: date?.let {
                val days = ChronoUnit.DAYS.between(termMonday, it)
                if (days >= 0) (days / 7L).toInt() + 1 else -1
            }

        val day = date?.let { it.dayOfWeek.value - 1 }
            ?: parseWeekdayCn(timeText)
            ?: return null

        val (periodRange, hasExactPeriod) = parsePeriodRange(timeText)
        val startPeriod = periodRange.first.coerceIn(1, PERIOD_COUNT)
        val endPeriod = periodRange.second.coerceIn(startPeriod, PERIOD_COUNT)
        val weeksList = if (week != null) listOf(week) else emptyList()

        val roomPart = exam.examRoom.trim()
        val seatPart = exam.seatNumber.trim().takeIf { it.isNotEmpty() }?.let { "座号 $it" }.orEmpty()
        val location = listOf(roomPart, seatPart).filter { it.isNotEmpty() }.joinToString(" · ")

        val contentParts = buildList {
            add("时间：$timeText")
            exam.assessmentMethod.trim().takeIf { it.isNotEmpty() }?.let { add("考核方式：$it") }
            if (!hasExactPeriod) {
                add("未含具体时段，默认第 1-2 节")
            }
        }

        val idSeed = "${courseName}_$timeText"
        val id = "exam_${idSeed.hashCode().toUInt().toString(16)}"

        val entry = ScheduleEntry(
            id = id,
            title = "考试 · $courseName",
            content = contentParts.joinToString("\n"),
            location = location,
            day = day,
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            weeksList = weeksList,
            colorIndex = 4,
            createdAt = nowIso,
            updatedAt = nowIso,
        )

        val weekLabel = week?.let { "第${it}周 " }.orEmpty()
        val dayLabel = WEEKDAY_LABELS.getOrNull(day).orEmpty()
        val periodLabel = if (startPeriod == endPeriod) "第${startPeriod}节" else "第${startPeriod}-${endPeriod}节"
        val summaryLabel = "$weekLabel$dayLabel $periodLabel".trim()

        return MappedExamSchedule(
            exam = exam,
            entry = entry,
            hasExactPeriod = hasExactPeriod,
            summaryLabel = summaryLabel,
        )
    }

    private fun parseDate(text: String): LocalDate? {
        val m = DATE_REGEX.find(text) ?: return null
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull() ?: return null
        val d = m.groupValues[3].toIntOrNull() ?: return null
        return runCatching { LocalDate.of(y, mo, d) }.getOrNull()
    }

    private fun parseWeekdayCn(text: String): Int? = when (WEEKDAY_CN_REGEX.find(text)?.groupValues?.get(1)) {
        "一" -> 0
        "二" -> 1
        "三" -> 2
        "四" -> 3
        "五" -> 4
        "六" -> 5
        "日", "天" -> 6
        else -> null
    }

    private fun parsePeriodRange(text: String): Pair<Pair<Int, Int>, Boolean> {
        PERIOD_RANGE_REGEX.find(text)?.let { m ->
            val s = m.groupValues[1].toIntOrNull()
            val e = m.groupValues[2].toIntOrNull()
            if (s != null && e != null && s in 1..PERIOD_COUNT && e >= s) {
                return (s to e.coerceAtMost(PERIOD_COUNT)) to true
            }
        }

        TIME_RANGE_REGEX.find(text)?.let { m ->
            val sh = m.groupValues[1].toIntOrNull()
            val sm = m.groupValues[2].toIntOrNull()
            val eh = m.groupValues[3].toIntOrNull()
            val em = m.groupValues[4].toIntOrNull()
            if (sh != null && sm != null && eh != null && em != null) {
                val startMin = sh * 60 + sm
                val endMin = eh * 60 + em
                val overlapping = COURSE_TIMES.mapIndexedNotNull { index, pt ->
                    val ps = toMinutes(pt.start)
                    val pe = toMinutes(pt.end)
                    if (ps < endMin && pe > startMin) index + 1 else null
                }
                if (overlapping.isNotEmpty()) {
                    return (overlapping.first() to overlapping.last()) to true
                }
                val nearest = COURSE_TIMES.indices.minByOrNull { idx ->
                    kotlin.math.abs(toMinutes(COURSE_TIMES[idx].start) - startMin)
                } ?: 0
                val p = nearest + 1
                return (p to (p + 1).coerceAtMost(PERIOD_COUNT)) to true
            }
        }

        return when {
            text.contains("上午") -> (1 to 2) to false
            text.contains("下午") -> (5 to 6) to false
            text.contains("晚上") || text.contains("晚间") -> (9 to 10) to false
            else -> (1 to 2) to false
        }
    }

    private fun toMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }
}
