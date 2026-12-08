package com.nongyu.appplus.profile.model

/**
 * 「我」页下方两个数据组件的模型（纯 Kotlin，无 Android 依赖）。
 *
 * 字段与后端 schema 一一对应：
 * - 成绩：`internal/school/jiaowu/schema/score.json`
 * - 二课分：`internal/school/secondclass/schema/secondclassCredit.json`
 *
 * 两者都来自「读缓存」端点，**缓存可能未命中**——
 * 未命中是正常态（还没抓取过），UI 应显示「暂无数据」而不是报错。
 */

/** 一条成绩（schema 要求 courseName 与 score 必填）。 */
data class ScoreItem(
    val courseName: String,
    val score: String,
    val credit: String? = null,
    val gradePoint: String? = null,
    val term: String? = null,
    val courseType: String? = null,
)

/** 成绩组件的展示数据：取前若干条 + 总数。 */
data class ScoreSummary(
    val items: List<ScoreItem>,
    val total: Int,
    val fetchedAt: String? = null,
)

/** 二课分组件（schema：payload 是单对象）。 */
data class SecondClassCreditSummary(
    val unitName: String? = null,
    val totalTitle: String? = null,
    val totalHours: String? = null,
    val thisTermTitle: String? = null,
    val thisTermHours: String? = null,
    /** 分类学时占比：parentTypeName → scale。 */
    val ratios: List<CreditRatio> = emptyList(),
    val appealCount: Int? = null,
    val fetchedAt: String? = null,
)

/** 二课分类学时。 */
data class CreditRatio(
    val parentTypeName: String,
    val scale: String,
    val parentValidCredit: Double? = null,
)
