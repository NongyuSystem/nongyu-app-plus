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

/**
 * 一条创新创业折算成绩（`shsj_cj.asp`）。
 *
 * 实测（2026-12-08）本账号 [point]/[score] 均为空——尚未折算。
 * 因此这两个字段可空，且**不为空才展示**。
 */
data class InnovationScore(
    /** 课程名称（如「创新创业实践」）。判行的唯一依据。 */
    val courseName: String,
    /** 分值（折算前）。 */
    val point: String? = null,
    /** 折算后的成绩。 */
    val score: String? = null,
    /** 培养层次（本科 / 专科）。 */
    val level: String? = null,
)

/**
 * 一条加权排名（教务三个排名页共用一个模型）。
 *
 * 三页字段虽有差异，但**展示只需要三个数**：加权成绩、专业排名、学号。
 * 校区/系别/专业/班级/年级这些每人相同，不重复存。
 *
 * 对应后端 dataType：`rank`（有效必修）/ `rankAll`（全部成绩）/
 * `rankFirstRequired`（初修必修）。
 */
data class ScoreRank(
    /** 加权成绩（如 `83.7` / `84.62`）。上游是字符串，保留原样不转 Double。 */
    val weightedScore: String? = null,
    /** 专业排名位次（如 `169`）。 */
    val majorRank: String? = null,
    /** 专业总人数；上游排名页不下发，恒为 null。 */
    val totalStudents: String? = null,
    val studentNo: String? = null,
    val fetchedAt: String? = null,
)

/** 某个学期的 GPA 小计。 */
data class TermGpa(
    val term: String,
    /** 该学期加权 GPA；无有效绩点时为 null。 */
    val gpa: Double?,
    /** 该学期课程总数（含未计入 GPA 的）。 */
    val courseCount: Int,
    /** 实际计入 GPA 的课程数。 */
    val countedCount: Int,
    /** 该学期全部课程（成绩子窗体按学期展示用）。 */
    val courses: List<ScoreItem> = emptyList(),
)

/** 成绩派生出的 GPA 汇总（客户端按课程数组计算，后端无汇总字段）。 */
data class GpaSummary(
    /** 总体加权 GPA；无有效绩点时为 null。 */
    val overallGpa: Double?,
    /** 按学期降序排列的小计。 */
    val terms: List<TermGpa>,
    val totalCourses: Int,
    val countedCourses: Int = 0,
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

/**
 * 综测成绩单（二课 `myReportCard`，后端 `reportCard` dataType）。
 *
 * ## 字段名以真实响应为准（2026-12-08 实测）
 * 上游 `myReportCard` 返回的是 `totalPerScore` / `totalCreditScore`，
 * **不是**后端 schema 写的 `totalScore`（schema 与实测不符，按实测实现）。
 *
 * - [totalPerScore]：综测分数（12.38）——**成绩卡显示的就是它**
 * - [totalCreditScore]：学分分数（42.5）
 * - 其余为班级/专业/年级/全校排名位次与人数
 */
data class ReportCardSummary(
    /** 综测分数（上游 `totalPerScore`）。 */
    val totalPerScore: Double? = null,
    /** 学分分数（上游 `totalCreditScore`）。 */
    val totalCreditScore: Double? = null,
    /** 班级排名（0 表示无排名数据）。 */
    val classTop: Int? = null,
    val classPeopleNum: Int? = null,
    val majorTop: Int? = null,
    val majorPeopleNum: Int? = null,
    val gradeTop: Int? = null,
    val gradePeopleNum: Int? = null,
    val schoolTop: Int? = null,
    val schoolPeopleNum: Int? = null,
    val fetchedAt: String? = null,
)
