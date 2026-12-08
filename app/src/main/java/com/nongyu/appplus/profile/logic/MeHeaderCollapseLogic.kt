package com.nongyu.appplus.profile.logic

import kotlin.math.max

/**
 * 「我」页头部的滚动折叠计算（纯 Kotlin，无 Android/Compose 依赖）。
 *
 * ## 交互约定（维护者 2026-12-08 修正后）
 * - 头像与昵称**始终在左侧**，水平位置固定不变（头像圆的左侧 x 不变）；
 * - 初始：头像中心相对 1/4 分割线**上移 10dp**、不压线；
 * - 向上滑动：分割线上移，头像/昵称跟随分割线上移并缩小，
 *   **两者相对位置保持不变**（昵称始终在头像右侧）；
 * - 到顶：头像**上边缘卡在顶部边线**，昵称在顶部边线下方一点。
 *
 * ## 坐标口径
 * 所有位置都是相对方框左上角的 px；字号 sp。density 用于 10dp 等换算。
 */
object MeHeaderCollapseLogic {

    /** 分割线初始位置占框高的比例。 */
    const val INITIAL_DIVIDER_FRACTION = 0.25f

    /** 头像直径缩小到的最终比例。 */
    private const val AVATAR_SHRINK = 0.47f

    /** 昵称字号缩小到的最终比例。 */
    private const val NAME_SHRINK = 0.72f

    /**
     * @param progress 0 = 未滚动，1 = 完全折叠
     */
    fun compute(
        boxWidthPx: Float,
        boxHeightPx: Float,
        baseAvatarDiameterPx: Float,
        baseNameFontSizeSp: Float,
        density: Float,
        progress: Float,
    ): MeHeaderLayout {
        val p = progress.coerceIn(0f, 1f)

        // 分割线：25% 高度 → 0（与卡片顶边重合）
        val dividerY = boxHeightPx * INITIAL_DIVIDER_FRACTION * (1f - p)

        // 头像尺寸随进度缩小
        val avatarDiameter = baseAvatarDiameterPx * (1f - AVATAR_SHRINK * p)
        val liftPx = 10f * density

        // 水平位置固定：头像左侧距边 16dp，昵称紧贴头像右侧 12dp
        val avatarLeftPx = 16f * density
        val avatarCenterX = avatarLeftPx + baseAvatarDiameterPx / 2f
        val nameLeftPx = avatarLeftPx + baseAvatarDiameterPx + 12f * density

        // 头像竖直：跟随分割线（上移 lift）；
        // 到顶时中心停在「直径 × 1/10」处 —— 此时头像上方 2/5 露在卡片外、
        // 下方 3/5 在卡内（维护者口径），且头像本身不被卡片圆角裁切。
        val followY = dividerY - liftPx
        val pinnedY = avatarDiameter * 0.1f
        val avatarCenterY = max(followY, pinnedY)

        // 昵称竖直：初始跟随头像（保持相对位置）；到顶时**顶到卡片顶边**：
        // 中心 = 半个字高 + 2dp，紧贴顶边下方。
        val nameHeightPx = baseNameFontSizeSp * density * 1.2f
        val nameFollowY = avatarCenterY - nameHeightPx * 0.1f
        val namePinnedY = nameHeightPx / 2f + 2f * density
        val nameCenterY = max(nameFollowY, namePinnedY)

        return MeHeaderLayout(
            dividerY = dividerY,
            avatarDiameterPx = avatarDiameter,
            avatarCenterX = avatarCenterX,
            avatarCenterY = avatarCenterY,
            nameFontSizeSp = baseNameFontSizeSp * (1f - NAME_SHRINK * p * 0.28f),
            nameLeftPx = nameLeftPx,
            nameCenterY = nameCenterY,
        )
    }
}

/** 某一滚动进度下的头部布局快照（px / sp）。 */
data class MeHeaderLayout(
    val dividerY: Float,
    val avatarDiameterPx: Float,
    /** 头像中心 x（固定，不随进度变化）。 */
    val avatarCenterX: Float,
    val avatarCenterY: Float,
    val nameFontSizeSp: Float,
    /** 昵称左侧 x（固定，始终在头像右侧）。 */
    val nameLeftPx: Float,
    val nameCenterY: Float,
)