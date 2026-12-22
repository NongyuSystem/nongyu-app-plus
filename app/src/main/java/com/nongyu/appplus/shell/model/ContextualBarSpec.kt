package com.nongyu.appplus.shell.model

/**
 * 子页面「上下文底栏」公共契约（纯 Kotlin，无 Android / Compose 依赖）。
 *
 * 供不需要底部 4-Tab 导航栏的子页面（如二课详情、评教表单、回校签到详情等）复用：
 * 底栏容器原地变形为「左侧关键信息 + 右侧主操作 + 盒内右侧缩小星云球 AI」。
 */
data class ContextualBarSpec(
    /** 归属标识（建议 `<page>:<key>`）；退出时只清理自己注册的 spec，避免覆盖新页面。 */
    val id: String,
    /** 左侧状态/字段标签（如「报名时间」「当前评分」「当前定位」）。 */
    val label: String,
    /** 左侧核心摘要（单行省略，如「12-22 10:00 ~ 12-25 18:00」）。 */
    val value: String,
    /** 右侧主操作按钮文案（如「添加到日程」「提交评教」「提交签到」）。 */
    val actionLabel: String,
    /** 主操作是否可点击。 */
    val actionEnabled: Boolean = true,
    /** 主操作是否处于已完成态（如「已加到日程 ✓」）。 */
    val actionDone: Boolean = false,
    /** 主操作点击回调。 */
    val onAction: () -> Unit,
)
