package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.CreditRatio
import com.nongyu.appplus.profile.model.ScoreItem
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

    /** 组件最多展示几条成绩（列表只是预览，完整数据在成绩页）。 */
    const val SCORE_PREVIEW_LIMIT = 3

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
            items = items.take(SCORE_PREVIEW_LIMIT),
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

    /** 读字符串字段；空串当作无值。 */
    private fun JsonObject.text(key: String): String? =
        this[key]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
}
