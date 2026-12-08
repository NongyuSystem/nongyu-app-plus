package com.nongyu.appplus.profile.logic

import com.nongyu.appplus.profile.model.ScoreItem
import com.nongyu.appplus.profile.model.TermGpa
import com.nongyu.appplus.profile.model.GpaSummary
import kotlin.math.roundToInt

/**
 * 成绩 → 学期总览 / GPA 汇总的派生（纯 Kotlin，无 Android/Compose 依赖）。
 *
 * ## 口径（维护者 2026-12-08 定）
 * - GPA = Σ(gradePoint × credit) / Σcredit，**按学分加权**；
 * - 只有 gradePoint 与 credit **都能转成正数**的课计入 GPA；
 *   `gradePoint` 为空 / `score` 是"优秀/合格"等等级制文本的课
 *   **跳过不计入 GPA，但仍计入门数**（不被当成 0 拉低）；
 * - 按 `term` 分组（如 `2023-2024-1`），**降序**排列（最新学期在前）；
 * - 结果保留两位小数。
 *
 * ## 为什么客户端算
 * 后端 `score.json` schema 只给课程数组（courseName/score/credit/gradePoint/term，
 * 全 string），**没有 GPA/汇总字段**；旧客户端也是自己按 term 分组。
 * 派生口径写在这里由纯 JVM 单测锁定，不放进 UI。
 */
object GpaDeriver {

    /**
     * 从课程列表派生 GPA 汇总。
     *
     * @param items 课程数组（来自 `score` 缓存 payload）
     */
    fun derive(items: List<ScoreItem>): GpaSummary {
        if (items.isEmpty()) return GpaSummary(
            overallGpa = null,
            terms = emptyList(),
            totalCourses = 0,
            countedCourses = 0,
        )

        // 按 term 分组，term 为空的归入 ""（仍展示，排最后）
        val byTerm = items.groupBy { it.term.orEmpty() }

        val termRows = byTerm.map { (term, courses) ->
            val counted = courses.mapNotNull { it.weighted() }
            val gpa = weightedAverage(counted)
            TermGpa(
                term = term,
                gpa = gpa,
                courseCount = courses.size,
                countedCount = counted.size,
                courses = courses,
            )
        }.sortedWith(compareByDescending<TermGpa> { it.term })

        val allCounted = items.mapNotNull { it.weighted() }
        return GpaSummary(
            overallGpa = weightedAverage(allCounted),
            terms = termRows,
            totalCourses = items.size,
            countedCourses = allCounted.size,
        )
    }

    /** 一门课的可计权二元组；gradePoint 与 credit 都必须是正数才有效。 */
    private fun ScoreItem.weighted(): Pair<Double, Double>? {
        val gp = gradePoint?.toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        val cr = credit?.toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        return gp to cr
    }

    /** Σ(gp×credit)/Σcredit，保留两位小数；无有效项返回 null。 */
    private fun weightedAverage(counted: List<Pair<Double, Double>>): Double? {
        if (counted.isEmpty()) return null
        val weightSum = counted.sumOf { it.second }
        if (weightSum <= 0) return null
        val raw = counted.sumOf { it.first * it.second } / weightSum
        return (raw * 100).roundToInt() / 100.0
    }
}
