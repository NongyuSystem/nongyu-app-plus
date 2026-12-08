package com.nongyu.appplus.profile.logic

import kotlin.math.max

/**
 * 「我」页头部的滚动折叠计算（纯 Kotlin，无 Android/Compose 依赖）。
 *
 * ## 交互约定（维护者 2026-12-08 定义）
 * - 初始：头像中心相对 1/4 分割线**上移 10dp**（不再正好压在分割线上）；
 * - 向上滑动：分割线上移，头像与昵称**跟随分割线上移并缩小**；
 * - 到位：头像卡在**方框顶部边线的水平中间**，昵称在**顶部边线下方**。
 *
 * ## 坐标口径
 * 所有位置都是相对方框左上角的 **px**，字号是 **sp**。
 * 输入含 `density` 仅用于把 dp 换算成 px（10dp 上移量、昵称间距等）。
 */
object MeHeaderCollapseLogic {

    /** 分割线初始位置占框高的比例。 */
    const val INITIAL_DIVIDER_FRACTION = 0.25f

    /** 头像直径缩小的最终比例（0.5 = 缩到一半）。 */
    private const val AVATAR_SHRINK = 0.5f

    /** 昵称字号缩小的最终比例。 */
    private const val NAME_SHRINK = 0.75f

    /**
     * 计算某一滚动进度下的全部头部布局。
     *
     * @param progress 0 = 未滚动，1 = 完全折叠（滑到底）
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

        // 分割线：从 25% 高度线性上移到 0（顶部边线）
        val dividerY = boxHeightPx * INITIAL_DIVIDER_FRACTION * (1f - p)

        // 头像：随进度缩小到一半
        val avatarDiameter = baseAvatarDiameterPx * (1f - AVATAR_SHRINK * p)
        val liftPx = 10f * density

        // 头像水平：从左边缘 + 16dp + 半径，插值到框宽中点
        val startX = 16f * density + baseAvatarDiameterPx / 2f
        val endX = boxWidthPx / 2f
        val avatarCenterX = startX + (endX - startX) * p

        // 头像竖直：跟随分割线（再上移 lift），但不得越过顶部——到顶后卡住
        val followY = dividerY - liftPx
        val pinnedY = avatarDiameter / 2f
        val avatarCenterY = max(followY, pinnedY)

        // 昵称：字号缩小，水平从右侧插值到中点
        val nameFontSizeSp = baseNameFontSizeSp * (1f - NAME_SHRINK * p * 0.25f)
        val nameStartX = boxWidthPx * 0.72f
        val nameCenterX = nameStartX + (endX - nameStartX) * p

        // 昵称竖直：跟随分割线（上移 lift，落在分割线上方）；
        // 到顶后卡在头像下方（顶部边线下方）。
        val nameHeightPx = baseNameFontSizeSp * density * 1.2f
        val nameFollowY = dividerY - liftPx - nameHeightPx / 2f
        val namePinnedY = avatarDiameter + nameHeightPx / 2f + 4f * density
        val nameCenterY = max(nameFollowY, namePinnedY)

        return MeHeaderLayout(
            dividerY = dividerY,
            avatarDiameterPx = avatarDiameter,
            avatarCenterX = avatarCenterX,
            avatarCenterY = avatarCenterY,
            nameFontSizeSp = nameFontSizeSp,
            nameCenterX = nameCenterX,
            nameCenterY = nameCenterY,
        )
    }
}

/** 某一滚动进度下的头部布局快照（全部为 px / sp）。 */
data class MeHeaderLayout(
    val dividerY: Float,
    val avatarDiameterPx: Float,
    val avatarCenterX: Float,
    val avatarCenterY: Float,
    val nameFontSizeSp: Float,
    val nameCenterX: Float,
    val nameCenterY: Float,
)
