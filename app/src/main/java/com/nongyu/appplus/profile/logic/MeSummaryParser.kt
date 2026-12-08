package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.CreditRatio
import com.nongyu.appplus.profile.model.InnovationScore
import com.nongyu.appplus.profile.model.ReportCardSummary
import com.nongyu.appplus.profile.model.ScoreItem
import com.nongyu.appplus.profile.model.ScoreRank
import com.nongyu.appplus.profile.model.ScoreSummary
import com.nongyu.appplus.profile.model.SecondClassCreditSummary
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 「我」页成绩 / 二课分两个组件的 payload 解析（纯函数，无 Android/Compose 依赖）。
 *
 * ## 为什么单独抽出来
 * 两个接口的 payload 都是 `JsonElement` 原样透传（后端不解析内部字段）。
 * 解析逻辑必须能纯 JVM 单测，且**形状错误时返回 null 而不是抛异常**——
 * 缓存里可能是旧版本数据，不能让「我」页崩掉。
 *
 * 字段口径来自后端 schema：
 * - score.json：payload 是数组，每项要求 courseName + score
 * - secondclassCredit.json：payload 是单对象
 */
object MeSummaryParser {

    /**
     * 解析成绩 payload。
     *
     * @return null 表示 payload 不是预期的数组形状（缓存缺失/损坏）
     */
    fun parseScores(payload: JsonElement?, fetchedAt: String?): ScoreSummary? {
        val arr = payload as? JsonArray ?: return null
        val items = arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val name = obj.text("courseName") ?: return@mapNotNull null
            val score = obj.text("score") ?: return@mapNotNull null
            ScoreItem(
                courseName = name,
                score = score,
                credit = obj.text("credit"),
                gradePoint = obj.text("gradePoint"),
                term = obj.text("term"),
                courseType = obj.text("courseType"),
            )
        }
        // 数组非空但全部解析失败 → 视为形状不符，返回 null（不展示假数据）
        if (arr.isNotEmpty() && items.isEmpty()) return null
        return ScoreSummary(
            // 保留完整数组：我页 GPA 与成绩子窗体都基于全部课程；
            // 卡片预览要截断时由 UI 自己做，不在数据层丢数据。
            items = items,
            total = items.size,
            fetchedAt = fetchedAt,
        )
    }

    /**
     * 解析二课学分 payload（单对象）。
     *
     * @return null 表示 payload 不是对象形状
     */
    fun parseSecondClassCredit(
        payload: JsonElement?,
        fetchedAt: String?,
    ): SecondClassCreditSummary? {
        val obj = payload as? JsonObject ?: return null
        val ratioArr = obj["ratio"] as? JsonArray
        val ratios = ratioArr?.mapNotNull { el ->
            val r = el as? JsonObject ?: return@mapNotNull null
            val name = r.text("parentTypeName") ?: return@mapNotNull null
            CreditRatio(
                parentTypeName = name,
                scale = r.text("scale").orEmpty(),
                parentValidCredit = r["parentValidCredit"]?.jsonPrimitive?.doubleOrNull,
            )
        }.orEmpty()
        return SecondClassCreditSummary(
            unitName = obj.text("unitName"),
            totalTitle = obj.text("totalTitle"),
            totalHours = obj.text("totalHours"),
            thisTermTitle = obj.text("thisTermTitle"),
            thisTermHours = obj.text("thisTermHours"),
            ratios = ratios,
            appealCount = obj["appealCount"]?.jsonPrimitive?.content?.toIntOrNull(),
            fetchedAt = fetchedAt,
        )
    }

    /**
     * 解析综测成绩单 payload（二课 `myReportCard`）。
     *
     * ⚠️ 字段名按**真实响应**：`totalPerScore` / `totalCreditScore`，
     * 不是后端 schema 写的 `totalScore`（schema 与实测不符，2026-12-08）。
     *
     * @return null 表示 payload 不是对象形状
     */
    fun parseReportCard(
        payload: JsonElement?,
        fetchedAt: String?,
    ): ReportCardSummary? {
        val obj = payload as? JsonObject ?: return null
        fun num(key: String): Double? = obj[key]?.jsonPrimitive?.doubleOrNull
        fun int(key: String): Int? = obj[key]?.jsonPrimitive?.content?.toIntOrNull()
        return ReportCardSummary(
            totalPerScore = num("totalPerScore"),
            totalCreditScore = num("totalCreditScore"),
            classTop = int("classTop"),
            classPeopleNum = int("classPeopleNum"),
            majorTop = int("majorTop"),
            majorPeopleNum = int("majorPeopleNum"),
            gradeTop = int("gradeTop"),
            gradePeopleNum = int("gradePeopleNum"),
            schoolTop = int("schoolTop"),
            schoolPeopleNum = int("schoolPeopleNum"),
            fetchedAt = fetchedAt,
        )
    }

    /**
     * 解析加权排名 payload（schema `rank*.json`：payload 是单对象）。
     *
     * 三页上游列名不同，但**回传后的统一形状**是这三个字段
     * （weightedScore / majorRank / totalStudents / studentNo），
     * 所以解析只认这套键，与页面列名无关。
     *
     * @return null 表示 payload 不是对象
     */
    fun parseRank(
        payload: JsonElement?,
        fetchedAt: String?,
    ): ScoreRank? {
        val obj = payload as? JsonObject ?: return null
        return ScoreRank(
            weightedScore = obj.text("weightedScore"),
            majorRank = obj.text("majorRank"),
            totalStudents = obj.text("totalStudents"),
            studentNo = obj.text("studentNo"),
            fetchedAt = fetchedAt,
        )
    }

    /**
     * 解析成绩条目数组（成绩单 / 有效学分等 `shapeArray` 的 dataType）。
     *
     * 与 [parseScores] 的区别：这里只取数组本身，不包 [ScoreSummary]。
     * 形状不符返回空列表（不抛异常、不造假数据）。
     */
    fun parseScoreItems(payload: JsonElement?): List<ScoreItem> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val name = o.text("courseName") ?: return@mapNotNull null
            val score = o.text("score") ?: return@mapNotNull null
            ScoreItem(
                courseName = name,
                score = score,
                credit = o.text("credit"),
                gradePoint = o.text("gradePoint"),
                term = o.text("term"),
                courseType = o.text("courseType"),
            )
        }
    }

    /**
     * 解析创新创业折算数组（`scoreInnovation` 的 payload）。
     *
     * **判行只看 `courseName`**：实测本账号 `point`/`score` 都为空（尚未折算），
     * 若要求成绩非空会把整页丢光。
     */
    fun parseInnovation(payload: JsonElement?): List<InnovationScore> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val name = o.text("courseName") ?: return@mapNotNull null
            InnovationScore(
                courseName = name,
                point = o.text("point"),
                score = o.text("score"),
                level = o.text("level"),
            )
        }
    }

    /** 读字符串字段；空串当作无值。 */
    private fun JsonObject.text(key: String): String? =
        this[key]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
}
