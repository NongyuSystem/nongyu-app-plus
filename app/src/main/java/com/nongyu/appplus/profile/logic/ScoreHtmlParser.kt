package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.ScoreItem

/**
 * 教务「全部成绩」页面 HTML → [ScoreItem] 列表（纯逻辑，不依赖 Android/Compose）。
 *
 * 对应后端 parser 名 `jiaowu-score-v1`。夹具：
 * `nongyu-backend-plus/testdata/jiaowu/real-2026-11-11/2-成绩.html`
 * （客户端测试资源 `score_real.html`）。
 *
 * ## 页面结构（以真实夹具为准）
 * - 主表 `<table class=tablebody ...>`，表头行 `<tr class=g_column>`，
 *   列关键字：序 / 姓名 / 班级 / 年级 / **课程** / 教师 / 课程性质 / **学分** /
 *   记分 / **学期** / **成绩** / **绩点** / 成绩来源 / 有效 / ...
 * - 数据行 `class=g_body_1` 或 `g_body_2`，每格 `<td ...>值</td>`。
 *
 * ## 为什么不写死列号
 * 契约文档明确列序可能变化；这里按表头关键字定位列（更长关键字优先，
 * 避免「课程」抢「开课课程性质」等），与实际顺序无关。
 *
 * ## 行有效性
 * 门是 `courseName && score` 同时非空（与旧仓 scoreInfoExtractor 一致）：
 * 有课程名但没成绩的行（未录入）静默丢弃。
 */
object ScoreHtmlParser {

    data class Result(
        val items: List<ScoreItem>,
        /** 是否找到了成绩表头（用于判断是不是成绩页，避免把登录页当成空成绩）。 */
        val looksLikeScorePage: Boolean,
    )

    private val TR_REGEX = Regex("<tr\\b[^>]*>(.*?)</tr>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TD_REGEX = Regex("<td\\b[^>]*>(.*?)</td>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val TAG_REGEX = Regex("<[^>]+>")

    // 目标列的表头关键字（更长者优先，避免短词抢占）
    private val HEADER_KEYS = listOf(
        "courseName" to listOf("课程名称", "课程"),
        "credit" to listOf("学分"),
        "term" to listOf("学年学期", "学期"),
        "score" to listOf("总评成绩", "最终成绩", "成绩"),
        "gradePoint" to listOf("绩点"),
    )

    fun parse(html: String): Result {
        val rows = TR_REGEX.findAll(html).map { it.groupValues[1] }.toList()
        // 找成绩表头行：同时含「课程」「学分」「绩点」的行
        val headerIdx = rows.indexOfFirst { row ->
            val cells = cellsOf(row)
            cells.any { it == "课程" } && cells.any { it == "学分" } && cells.any { it == "绩点" }
        }
        if (headerIdx < 0) return Result(emptyList(), false)

        val headerCells = cellsOf(rows[headerIdx])
        val colOf = HEADER_KEYS.associate { (field, keys) -> field to findColumn(headerCells, keys) }

        val items = rows.drop(headerIdx + 1).mapNotNull { row ->
            val cells = cellsOf(row)
            fun at(field: String): String? = colOf[field]?.let { idx -> cells.getOrNull(idx) }
                ?.let { clean(it) }
                ?.takeIf { it.isNotBlank() }

            val courseName = at("courseName") ?: return@mapNotNull null
            val score = at("score") ?: return@mapNotNull null
            ScoreItem(
                courseName = courseName,
                score = score,
                credit = at("credit"),
                gradePoint = at("gradePoint"),
                term = at("term"),
                courseType = null,
            )
        }
        return Result(items, true)
    }

    /** 按关键字找列号：更长关键字优先，避免「课程」抢占「开课课程性质」。 */
    private fun findColumn(header: List<String>, keys: List<String>): Int? {
        for (key in keys.sortedByDescending { it.length }) {
            val idx = header.indexOfFirst { it == key }
            if (idx >= 0) return idx
        }
        // 退一步：子串包含（处理表头带空格等）
        for (key in keys.sortedByDescending { it.length }) {
            val idx = header.indexOfFirst { key in it }
            if (idx >= 0) return idx
        }
        return null
    }

    private fun cellsOf(row: String): List<String> =
        TD_REGEX.findAll(row).map { clean(it.groupValues[1]) }.toList()

    /** 去标签、去空白、解码常见实体。 */
    private fun clean(raw: String): String = raw
        .replace(TAG_REGEX, "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .trim()
}
