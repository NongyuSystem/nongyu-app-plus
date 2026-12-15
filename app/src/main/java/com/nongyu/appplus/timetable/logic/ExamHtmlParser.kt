package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.ExamItemDto

/**
 * 教务「考试安排」页面 HTML → [ExamItemDto] 列表（纯逻辑，不依赖 Android/Compose）。
 *
 * 对应后端 parser 名 `jiaowu-exam-v1`。按表头关键字定位列，避免列序变化导致错位。
 */
object ExamHtmlParser {

    data class Result(
        val items: List<ExamItemDto>,
        val looksLikeExamPage: Boolean,
    )

    private val TR_REGEX = Regex("<tr\\b[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TD_REGEX = Regex("<t[dh]\\b[^>]*>(.*?)</t[dh]>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TAG_REGEX = Regex("<[^>]+>")

    private val HEADER_KEYS = listOf(
        "courseName" to listOf("课程名称", "课程"),
        "examTime" to listOf("考试时间", "时间"),
        "examRoom" to listOf("考试地点", "考场", "教室", "地点"),
        "seatNumber" to listOf("座位号", "座号", "座位"),
        "assessmentMethod" to listOf("考核方式", "考试方式"),
    )

    fun parse(html: String): Result {
        val rows = TR_REGEX.findAll(html).map { it.groupValues[1] }.toList()
        val headerIdx = rows.indexOfFirst { row ->
            val cells = cellsOf(row)
            val hasCourse = cells.any { it.contains("课程") }
            val hasTimeOrRoom = cells.any { it.contains("考试时间") || it.contains("考场") || it.contains("考试地点") }
            hasCourse && hasTimeOrRoom
        }
        if (headerIdx < 0) return Result(emptyList(), false)

        val headerCells = cellsOf(rows[headerIdx])
        val colOf = HEADER_KEYS.associate { (field, keys) -> field to findColumn(headerCells, keys) }

        val items = rows.drop(headerIdx + 1).mapNotNull { row ->
            val cells = cellsOf(row)
            val courseName = cellAt(cells, colOf["courseName"])
            val examTime = cellAt(cells, colOf["examTime"])
            if (courseName.isBlank() && examTime.isBlank()) return@mapNotNull null
            ExamItemDto(
                courseName = courseName,
                examTime = examTime,
                examRoom = cellAt(cells, colOf["examRoom"]),
                seatNumber = cellAt(cells, colOf["seatNumber"]),
                assessmentMethod = cellAt(cells, colOf["assessmentMethod"]),
            )
        }
        return Result(items = items, looksLikeExamPage = true)
    }

    private fun cellsOf(rowHtml: String): List<String> =
        TD_REGEX.findAll(rowHtml)
            .map { decodeText(it.groupValues[1]) }
            .toList()

    private fun decodeText(raw: String): String =
        TAG_REGEX.replace(raw, "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#39;", "'")
            .replace("&quot;", "\"")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun findColumn(headers: List<String>, keys: List<String>): Int {
        for (key in keys) {
            val exact = headers.indexOfFirst { it == key }
            if (exact >= 0) return exact
            val fuzzy = headers.indexOfFirst { it.contains(key) }
            if (fuzzy >= 0) return fuzzy
        }
        return -1
    }

    private fun cellAt(cells: List<String>, index: Int?): String {
        if (index == null || index < 0 || index >= cells.size) return ""
        return cells[index].trim()
    }
}
