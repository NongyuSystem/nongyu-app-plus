package com.nongyu.appplus.secondclass.model

/**
 * 我参与过的二课活动卡片模型（纯 Kotlin，无 Android 依赖）。
 *
 * 字段对应后端 `internal/school/secondclass/schema/myActList.json`。
 */
data class SecondClassActivityItem(
    val id: String,
    val title: String,
    val addr: String? = null,
    val logo: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val status: String? = null,
    val statusName: String? = null,
    val type: String? = null,
    val typeName: String? = null,
    val period: String? = null,
    val signFlag: String? = null,
    val signUpTime: String? = null,
    val signOutTime: String? = null,
)

/**
 * 二课活动详情模型（对应 `actDetail.json`）。
 */
data class SecondClassActivityDetail(
    val id: String? = null,
    val title: String,
    val groupName: String? = null,
    val schoolName: String? = null,
    val typeName: String? = null,
    val levelName: String? = null,
    val addr: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val statusName: String? = null,
    val startTime: String? = null,
    val endTime: String? = null,
    val signupStartTime: String? = null,
    val signupEndTime: String? = null,
    val activityMemberCounts: Int? = null,
    val allowUserCount: Int? = null,
    val tagNames: List<String> = emptyList(),
    val signInTime: String? = null,
    val signBackTime: String? = null,
    val evaluationScore: Double? = null,
    val signWay: String? = null,
)
