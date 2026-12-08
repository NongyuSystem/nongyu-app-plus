package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.InnovationScore

/**
 * 教务「创新创业折算成绩」（`shsj_cj.asp`）HTML → 折算记录。
 *
 * ## 与其它成绩页完全不同的一张表
 * 14 列，没有「学期」「学分」「绩点」，且以「课程名称 + 分值」为核心：
 * ```
 * 序|校区|学号|姓名|性别|系别|专业|班级|年级|课程名称|分值|成绩|培养层次|分值详细
 * ```
 *
 * ## 实测：本账号 `分值`/`成绩` 均为空
 * 页面返回 1 条记录（`创新创业实践`），但分值与成绩还没折算出来。
 * 所以**不能因为成绩为空就丢行**——否则整页变空，用户以为坏了。
 * 只有「课程名称」是判行依据。
 *
 * 夹具：`score_innovation_real.html`。
 */
object InnovationScoreParser {

    data class Result(
        val items: List<InnovationScore>,
        /** 是否找到折算表头（用于区分登录页）。 */
        val looksLikeInnovationPage: Boolean,
    )

    fun parse(html: String): Result {
        val rows = AspTable.rows(html)
        val headerIdx = rows.indexOfFirst { cells ->
            !AspTable.isNavRow(cells) &&
                cells.any { it == "课程名称" } &&
                cells.any { it == "分值" }
        }
        if (headerIdx < 0) return Result(emptyList(), false)

        val header = rows[headerIdx]
        val colCourse = header.indexOf("课程名称")
        val colPoint = header.indexOf("分值")
        val colScore = header.indexOf("成绩")
        val colLevel = header.indexOf("培养层次")
        if (colCourse < 0) return Result(emptyList(), true)

        val items = ArrayList<InnovationScore>()
        for (row in rows.drop(headerIdx + 1)) {
            if (AspTable.isNavRow(row) || AspTable.isFooterRow(row)) continue
            // 首格必须是序号（排除筛选提示行与空行）
            if (row.firstOrNull()?.toIntOrNull() == null) continue
            val course = row.getOrNull(colCourse)?.takeIf { it.isNotBlank() } ?: continue

            items.add(
                InnovationScore(
                    courseName = course,
                    point = row.getOrNull(colPoint)?.takeIf { it.isNotBlank() },
                    score = if (colScore >= 0) row.getOrNull(colScore)?.takeIf { it.isNotBlank() } else null,
                    level = if (colLevel >= 0) row.getOrNull(colLevel)?.takeIf { it.isNotBlank() } else null,
                ),
            )
        }
        return Result(items, true)
    }
}
