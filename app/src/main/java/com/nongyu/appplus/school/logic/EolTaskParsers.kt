package com.nongyu.appplus.school.logic

import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * EOL 课程列表（`/Students/Default.cshtml`）的纯 JVM 解析结果。
 *
 * 字段与后端 `internal/school/tasks` 的 `SyncCourse` 对齐。
 */
data class EolCourse(
    val classId: String,
    val courseName: String,
    val courseId: String? = null,
)

/**
 * EOL 单条课程任务的纯 JVM 解析结果。
 */
data class EolTask(
    val taskId: String,
    val taskName: String,
    val taskType: String,
    val deadline: String,
    val status: String,
    val canSubmit: Boolean,
    val canResubmit: Boolean,
)

/**
 * EOL 课程列表解析器。
 *
 * 只解析后端下发的原始 HTML，不持有网络、Android 或 Compose 依赖。
 * `classid` 大小写混用（实测 `ClassTasks` 与 `CLassTasks` 同时存在），
 * 所有 href 匹配必须忽略大小写。
 */
object EolCourseParser {
    private val options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private val rowWithId = Regex("""<tr\b[^>]*\bid\s*=\s*["']row\d+["'][^>]*>(.*?)</tr>""", options)
    private val anyRow = Regex("""<tr\b[^>]*>(.*?)</tr>""", options)
    private val anchor = Regex(
        """<a\b[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*>(.*?)</a>""",
        options,
    )
    private val classIdPattern = Regex("""(?i)classTasks\?classid=(\d+)""")
    private val courseIdPattern = Regex("""(?i)courseid=(\d+)""")

    /**
     * 真实课程行里同一个 classid 会出现两次链接：课程名链接（第 2 列）与「已完成 11 / 11」
     * 这类进度链接（第 6 列）。后者不能当课程名，否则标题会变成进度文本。
     */
    private val progressText = Regex("""^(已完成|未完成|待完成|学习中)""")

    fun parse(html: String): List<EolCourse> {
        val rows = rowWithId.findAll(html).map { it.groupValues[1] }.toList()
            .ifEmpty { anyRow.findAll(html).map { it.groupValues[1] }.toList() }
        return rows.mapNotNull(::parseRow).distinctBy { it.classId }
    }

    private fun parseRow(row: String): EolCourse? {
        var classId: String? = null
        var courseName = ""
        var fallbackClassId: String? = null
        var fallbackName = ""
        var courseId: String? = null
        anchor.findAll(row).forEach { match ->
            val href = match.groupValues[1]
            val text = cleanText(match.groupValues[2])
            val cid = classIdPattern.find(href)?.groupValues?.get(1)
            if (cid != null && text.isNotBlank()) {
                if (fallbackClassId == null) {
                    fallbackClassId = cid
                    fallbackName = text
                }
                if (classId == null && !progressText.containsMatchIn(text)) {
                    classId = cid
                    courseName = text
                }
            }
            if (courseId == null) {
                courseId = courseIdPattern.find(href)?.groupValues?.get(1)
            }
        }
        val cid = classId ?: fallbackClassId ?: return null
        if (courseName.isBlank()) courseName = fallbackName
        if (courseName.isBlank()) return null
        return EolCourse(classId = cid, courseName = courseName, courseId = courseId)
    }
}

/**
 * EOL 课程任务表（`/Students/ClassTasks?classid=…`）解析器。
 *
 * 页面有两种形态：`mytable1`（未提交，8 列）与 `mytable2`（已提交，11 列）。
 * **不能按列下标硬编码**：先按 `thead th` 文本建列名到索引的映射，再取值。
 * 找不到任务名/任务 id 的行会被跳过，不用假数据补齐。
 */
object EolTaskParser {
    private val options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private val table = Regex(
        """<table\b[^>]*\bid\s*=\s*["']mytable([12])["'][^>]*>(.*?)</table>""",
        options,
    )
    private val thead = Regex("""<thead\b[^>]*>(.*?)</thead>""", options)
    private val th = Regex("""<th\b[^>]*>(.*?)</th>""", options)
    private val tr = Regex("""<tr\b[^>]*>(.*?)</tr>""", options)
    private val td = Regex("""<td\b[^>]*>(.*?)</td>""", options)
    private val redSpan = Regex(
        """<span\b[^>]*class\s*=\s*["'][^"']*\bred\b[^"']*["'][^>]*>(.*?)</span>""",
        options,
    )
    private val dateTime = Regex(
        """(\d{4})\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})(?:\s*日)?(?:\s*[T ]\s*(\d{1,2})\s*[:：]\s*(\d{2}))?""",
    )
    private val taskIdPattern = Regex("""(?i)taskid=(\d+)""")
    private val statusIdPattern = Regex("""(?i)id\s*=\s*["']status_(\d+)["']""")
    private val submitLinkPattern = Regex("""(?i)/Students/ClassTaskSubmit\?""")
    private val resubmitPattern = Regex("""(?i)resubmit=1""")

    fun parse(html: String, classId: String, courseName: String): List<EolTask> {
        val out = ArrayList<EolTask>()
        table.findAll(html).forEach { match ->
            val mode = match.groupValues[1]
            val body = match.groupValues[2]
            val head = thead.find(body)
            val headers = th.findAll(head?.groupValues?.get(1).orEmpty())
                .map { cleanText(it.groupValues[1]) }
                .toList()
            if (headers.isEmpty()) return@forEach
            val rowsHtml = body.replace(head?.value.orEmpty(), "")
            tr.findAll(rowsHtml).forEach { rowMatch ->
                val row = rowMatch.groupValues[1]
                if (!row.contains("<td", ignoreCase = true)) return@forEach
                parseRow(row, headers, mode)?.let(out::add)
            }
        }
        return out.distinctBy { it.taskId }
    }

    private fun parseRow(row: String, headers: List<String>, mode: String): EolTask? {
        val rawCells = td.findAll(row).map { it.groupValues[1] }.toList()
        if (rawCells.isEmpty()) return null
        val cells = rawCells.map(::cleanText)
        val nameIndex = headerIndex(headers, "任务名称", "标题") ?: 1
        val typeIndex = headerIndex(headers, "类型", "提交方式")
        val deadlineIndex = headerIndex(headers, "截止")

        val taskName = cells.getOrNull(nameIndex).orEmpty().trim()
        if (taskName.isBlank()) return null
        val taskId = taskIdPattern.find(row)?.groupValues?.get(1)
            ?: statusIdPattern.find(row)?.groupValues?.get(1)
            ?: return null
        val taskType = typeIndex?.let { cells.getOrNull(it) }.orEmpty().trim()
        val deadlineRaw = deadlineIndex?.let { rawCells.getOrNull(it) }.orEmpty()
        val deadlineText = redSpan.find(deadlineRaw)?.groupValues?.get(1)?.let(::cleanText)
            ?: cleanText(deadlineRaw)
        val hasSubmitLink = submitLinkPattern.containsMatchIn(row)
        val canResubmit = mode == "2" && hasSubmitLink
        val status = when {
            mode == "1" -> "unsubmitted"
            hasSubmitLink -> "submitted"
            else -> "locked"
        }
        val canSubmit = mode == "1" || (mode == "2" && hasSubmitLink)
        return EolTask(
            taskId = taskId,
            taskName = taskName,
            taskType = taskType,
            deadline = parseDeadline(deadlineText),
            status = status,
            canSubmit = canSubmit,
            canResubmit = canResubmit,
        )
    }

    private fun headerIndex(headers: List<String>, vararg needles: String): Int? =
        headers.indexOfFirst { header -> needles.any { header.contains(it) } }.takeIf { it >= 0 }

    private fun parseDeadline(text: String): String {
        val match = dateTime.find(text) ?: return ""
        val year = match.groupValues[1].toIntOrNull() ?: return ""
        val month = match.groupValues[2].toIntOrNull() ?: return ""
        val day = match.groupValues[3].toIntOrNull() ?: return ""
        val hour = match.groupValues[4].ifBlank { "23" }.toIntOrNull() ?: return ""
        val minute = match.groupValues[5].ifBlank { "59" }.toIntOrNull() ?: return ""
        return runCatching {
            LocalDateTime.of(year, month, day, hour, minute)
                .atOffset(ZoneOffset.ofHours(8))
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX"))
        }.getOrDefault("")
    }
}

internal fun cleanText(html: String): String {
    val withoutTags = html.replace(Regex("""<[^>]+>"""), " ")
    val decoded = withoutTags
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
    return decoded.replace(Regex("""\s+"""), " ").trim()
}
