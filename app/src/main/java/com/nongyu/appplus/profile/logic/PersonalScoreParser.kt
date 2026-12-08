package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.ScoreItem

/**
 * 教务「个人成绩单」（`bchengjike.asp`）HTML → 课程记录列表。
 *
 * ## 这一页最特殊：**一行 12 格 = 两条记录**
 * 表头是左右两栏并排重复的：
 * ```
 * 序号|课程|成绩|学分|性质|备注 || 序号|课程|成绩|学分|性质|备注
 * ```
 * 数据行同样是 12 格，前 6 格一条、后 6 格一条（实测 12 行数据 × 2 = 24 门课）。
 * **不能**当成一条 12 列记录处理。
 *
 * ## 顶部学生信息块
 * 表格外还有学号/姓名/学院等键值块，本解析器**不取**（学籍信息走 `personal` 域）。
 *
 * 夹具：`score_personal_real.html`（2026-12-08 真实页面）。
 */
object PersonalScoreParser {

    /** 一栏的列名顺序（两栏相同）。 */
    private val SLOT_KEYS = listOf("序号", "课程", "成绩", "学分", "性质", "备注")
    private const val SLOT_SIZE = 6

    data class Result(
        val items: List<ScoreItem>,
        /** 是否找到成绩单表头（用于区分登录页/空页）。 */
        val looksLikeTranscript: Boolean,
    )

    fun parse(html: String): Result {
        val rows = AspTable.rows(html)
        val headerIdx = rows.indexOfFirst { cells ->
            cells.count { it == "序号" } >= 2 && cells.count { it == "课程" } >= 2
        }
        if (headerIdx < 0) return Result(emptyList(), false)

        val items = ArrayList<ScoreItem>()
        for (row in rows.drop(headerIdx + 1)) {
            if (AspTable.isNavRow(row) || AspTable.isFooterRow(row)) continue
            // 按 6 格一栏切；不足一栏的跳过
            var offset = 0
            while (offset + SLOT_SIZE <= row.size) {
                val slot = row.subList(offset, offset + SLOT_SIZE)
                val item = slotToItem(slot)
                if (item != null) items.add(item)
                offset += SLOT_SIZE
            }
        }
        return Result(items, true)
    }

    /**
     * 一栏 → 一条记录。
     *
     * 有效性：课程名与成绩都非空（与 `ScoreHtmlParser` 同口径，
     * 未录入成绩的行丢弃）。
     */
    private fun slotToItem(slot: List<String>): ScoreItem? {
        val courseName = slot.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        val score = slot.getOrNull(2)?.takeIf { it.isNotBlank() } ?: return null
        return ScoreItem(
            courseName = courseName,
            score = score,
            credit = slot.getOrNull(3)?.takeIf { it.isNotBlank() },
            gradePoint = null,
            term = null,
            courseType = slot.getOrNull(4)?.takeIf { it.isNotBlank() },
        )
    }

    /** 供文档/测试引用：本页表头的标准列序。 */
    fun expectedHeader(): List<String> = SLOT_KEYS + SLOT_KEYS
}
