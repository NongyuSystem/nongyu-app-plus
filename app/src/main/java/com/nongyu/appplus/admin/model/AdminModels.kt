package com.nongyu.appplus.admin.model

/**
 * 管理端功能项（管理台首页列表用）。
 *
 * 只收录**后端已实现、App 端可用**的条目；未接入的不占位，避免点了报错。
 */
data class AdminFeature(
    val key: String,
    val title: String,
    val subtitle: String,
    val enabled: Boolean = true,
)

/**
 * 管理端首页的能力清单（纯数据，无 Android 依赖）。
 */
object AdminFeatures {
    const val KEY_USER_LOOKUP = "user_lookup"

    /** 全部功能；`BUILD_HAS_ADMIN=false` 的包里这个清单不会被展示。 */
    val all: List<AdminFeature> = listOf(
        AdminFeature(
            key = KEY_USER_LOOKUP,
            title = "按学号查用户",
            subtitle = "查看该学号的公开画像（不含身份证/住址）",
        ),
    )
}
