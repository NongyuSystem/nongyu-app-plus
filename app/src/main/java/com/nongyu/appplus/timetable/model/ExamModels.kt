package com.nongyu.appplus.timetable.model

import kotlinx.serialization.Serializable

/**
 * 教务「考试安排」缓存条目（对齐后端 `internal/school/jiaowu/schema/exam.json`）。
 */
@Serializable
data class ExamItemDto(
    val courseName: String = "",
    val examTime: String = "",
    val examRoom: String = "",
    val seatNumber: String = "",
    val assessmentMethod: String = "",
)

/**
 * 映射为课表日程后的预览项。
 */
data class MappedExamSchedule(
    val exam: ExamItemDto,
    val entry: ScheduleEntry,
    val hasExactPeriod: Boolean,
    val summaryLabel: String,
)
