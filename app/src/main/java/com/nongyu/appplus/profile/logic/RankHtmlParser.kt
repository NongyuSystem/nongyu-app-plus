package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.ScoreRank

/**
 * 教务三个加权排名页 HTML → [ScoreRank]。
 *
 * | dataType | 页面 | 表头列序 |
 * | --- | --- | --- |
 * | `rank`（有效必修） | `zytongbf.asp` | 序·校区·系别·专业·年级·学号·姓名·班级·**有效必修加权成绩**·专业排名·在读情况 |
 * | `rankAll`（全部成绩） | `zytongall.asp` | 序·校区·系别·专业·**班级**·学号·年级·姓名·**加权平均分**·专业排名 |
 * | `rankFirstRequired`（初修必修） | `zytong_cx.asp` | 序·校区·系别·专业·年级·学号·姓名·班级·**初修必修加权成绩**·专业排名·在读情况·学制 |
 *
 * ## 三页列序不同，不能共用下标
 * 最明显的是「班级」：`zytongall` 在第 5 位，`zytongbf` 在第 8 位。
 * 成绩列名也各不相同（加权平均分 / 初修必修加权成绩 / 有效必修加权成绩）。
 * 所以**按列名定位**，不按固定下标。
 *
 * ## 表头单元格内嵌 table
 * 这三页的表头格里有排序小图标（`<td><table><tr><td width=16><img></td><td><A>列名</A></td></tr></table></td>`），
 * 用朴素正则会数错格。统一走 [AspTable.cellsOf] 的深度感知。
 *
 * 夹具：`score_rank_real.html`（三页合一，2026-12-08 真实页面）。
 */
object RankHtmlParser {

    /** 三个页面的「成绩列」候选名，按优先级排列（更长/更具体者优先）。 */
    private val SCORE_KEYS = listOf(
        "初修必修加权成绩",
        "有效必修加权成绩",
        "加权平均分",
        "加权成绩",
    )

    data class Result(
        val rank: ScoreRank?,
        /** 是否找到排名表头（用于区分登录页）。 */
        val looksLikeRankPage: Boolean,
    )

    fun parse(html: String): Result {
        val rows = AspTable.rows(html)
        // 表头行：含「专业排名」且含「学号」
        val headerIdx = rows.indexOfFirst { cells ->
            !AspTable.isNavRow(cells) &&
                cells.any { it == "专业排名" } &&
                cells.any { it == "学号" }
        }
        if (headerIdx < 0) return Result(null, false)

        val header = rows[headerIdx]
        val scoreCol = findScoreColumn(header)
        val rankCol = header.indexOf("专业排名").takeIf { it >= 0 }
        if (scoreCol == null || rankCol == null) return Result(null, true)

        // 数据行：首格是纯数字，且列数够（≥ 表头最小数）
        val dataRow = rows.drop(headerIdx + 1).firstOrNull { cells ->
            !AspTable.isNavRow(cells) &&
                !AspTable.isFooterRow(cells) &&
                cells.firstOrNull()?.let { it.toIntOrNull() != null } == true &&
                cells.size > maxOf(scoreCol, rankCol)
        } ?: return Result(null, true)

        val weighted = dataRow.getOrNull(scoreCol)?.takeIf { it.isNotBlank() }
        val rank = dataRow.getOrNull(rankCol)?.takeIf { it.isNotBlank() }

        return Result(
            ScoreRank(
                weightedScore = weighted,
                majorRank = rank,
                // 排名页同时给出人数信息在表头上下文里，这里不猜，留空
                totalStudents = null,
                studentNo = dataRow.getOrNull(header.indexOf("学号").coerceAtLeast(0))
                    ?.takeIf { it.isNotBlank() },
                fetchedAt = null,
            ),
            true,
        )
    }

    /**
     * 找成绩列。
     *
     * 按 [SCORE_KEYS] 顺序（**长名优先**）精确匹配表头；
     * 失败再退到「含『加权』且不含『排名』」的子串匹配。
     */
    private fun findScoreColumn(header: List<String>): Int? {
        for (key in SCORE_KEYS) {
            val idx = header.indexOfFirst { it == key }
            if (idx >= 0) return idx
        }
        return header.indexOfFirst { "加权" in it && "排名" !in it }
            .takeIf { it >= 0 }
    }
}
