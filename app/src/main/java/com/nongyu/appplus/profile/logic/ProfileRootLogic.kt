package com.nongyu.appplus.profile.logic

import kotlin.math.hypot

/**
 * 第 10 步：个人主页上滑「地下根系 + 三颗土豆果实」纯逻辑（无 Android / Compose 依赖）。
 */
enum class RootFruitId(val label: String, val subtitle: String) {
    REFRESH("刷新画像", "同步最新学籍"),
    ANNOUNCEMENTS("校内信息", "校园公告速览"),
    ABOUT("关于农屿", "版本与致谢"),
}

data class RootFruitLayout(
    val id: RootFruitId,
    val centerX: Float,
    val centerY: Float,
    val radiusPx: Float,
    val branchStartX: Float,
    val branchStartY: Float,
    val appearThreshold: Float,
)

object ProfileRootLogic {

    /** 拖拽松手后吸附判定：展开比例超过 35% 或快速上划均吸附到展开态。 */
    fun shouldSnapRevealed(progress: Float, velocityY: Float = 0f): Boolean {
        val p = progress.coerceIn(0f, 1f)
        if (velocityY < -650f && p > 0.12f) return true
        if (velocityY > 650f && p < 0.88f) return false
        return p >= 0.35f
    }

    /** 土壤地平线随上滑进度向上抬升，露出地下根系空间。 */
    fun soilTopY(height: Float, revealProgress: Float, density: Float = 3f): Float {
        val base = FieldBackdropLogic.soilHorizonY(height, 78f * density)
        val expandedTop = height * 0.44f
        val p = revealProgress.coerceIn(0f, 1f)
        return base + (expandedTop - base) * p
    }

    /** 计算三条根系末端三颗土豆果实的布局坐标。 */
    fun layoutFruits(
        width: Float,
        height: Float,
        revealProgress: Float,
        density: Float,
    ): List<RootFruitLayout> {
        val p = revealProgress.coerceIn(0f, 1f)
        val startX = width * 0.50f
        val startY = soilTopY(height, p, density) + 12f * density
        val usableDepth = (height - startY - 96f * density).coerceAtLeast(120f * density)

        return listOf(
            RootFruitLayout(
                id = RootFruitId.REFRESH,
                centerX = width * 0.24f,
                centerY = startY + usableDepth * 0.42f,
                radiusPx = 28f * density,
                branchStartX = startX,
                branchStartY = startY,
                appearThreshold = 0.28f,
            ),
            RootFruitLayout(
                id = RootFruitId.ANNOUNCEMENTS,
                centerX = width * 0.52f,
                centerY = startY + usableDepth * 0.68f,
                radiusPx = 31f * density,
                branchStartX = startX,
                branchStartY = startY,
                appearThreshold = 0.42f,
            ),
            RootFruitLayout(
                id = RootFruitId.ABOUT,
                centerX = width * 0.78f,
                centerY = startY + usableDepth * 0.48f,
                radiusPx = 28f * density,
                branchStartX = startX,
                branchStartY = startY,
                appearThreshold = 0.55f,
            ),
        )
    }

    /** 命中判定：展开进度足够且点击落在果实半径（含 10dp 容差）内。 */
    fun hitTestFruit(
        tapX: Float,
        tapY: Float,
        width: Float,
        height: Float,
        revealProgress: Float,
        density: Float,
    ): RootFruitId? {
        if (revealProgress < 0.45f) return null
        val hitSlop = 10f * density
        return layoutFruits(width, height, revealProgress, density)
            .firstOrNull { fruit ->
                revealProgress >= fruit.appearThreshold &&
                    hypot(tapX - fruit.centerX, tapY - fruit.centerY) <= fruit.radiusPx + hitSlop
            }
            ?.id
    }
}
