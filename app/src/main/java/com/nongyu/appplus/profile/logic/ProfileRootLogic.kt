package com.nongyu.appplus.profile.logic

import kotlin.math.hypot
import kotlin.math.max

/**
 * 第 10 步：个人主页上滑「真实马铃薯地下根系与块茎窝簇」纯逻辑（无 Android / Compose 依赖）。
 *
 * 形态设计：
 * - 地面上调至 4%，绿茎入土后经 0.00~0.12 地下茎领渐变过渡并分出 3 条柔和蜿蜒的主根/须根干
 *   （告别单条粗脊柱感，也避免直线扫把感）；
 * - 块茎全部生长在 0.17~0.78 真实块茎层（不贴草皮表面），每颗大功能土豆旁均伴生 3~4 颗
 *   大小错落的小土豆形成自然薯窝；
 * - 深土层（0.76~0.96）纯由柔波细须根向下舒展。
 */
enum class RootFruitId(val label: String) {
    SCHOOL_SITE("学校网站"),
    ABOUT("关于农屿"),
    SETTINGS("设置"),
    ME("我"),
    INBOX("信息"),
    /**
     * 管理端入口（仅 admin 补丁包可见）。
     *
     * 是否显示由调用方按 `BuildConfig.BUILD_HAS_ADMIN` 过滤，
     * 枚举本身常驻，避免 main 源集出现两套 UI 分支。
     */
    ADMIN("管理端"),
}

data class StemSoilJunction(
    val x: Float,
    val y: Float,
    val tangentX: Float,
    val tangentY: Float,
)

data class RootNodeLayout(
    val id: RootFruitId,
    val trunkIndex: Int,
    val trunkFraction: Float,
    val isLeftSide: Boolean,
    val noduleX: Float,
    val noduleY: Float,
    val noduleRadiusPx: Float,
    val tiltDeg: Float,
    val shapeVariant: Int,
    val cardLeftX: Float,
    val cardRightX: Float,
    val cardCenterY: Float,
    val cardHalfHeightPx: Float,
    val appearThreshold: Float,
)

/** 伴生小土豆规格：围绕大功能土豆与 S 形根系分层成窝分布。 */
data class BabyPotatoSpec(
    val trunkIndex: Int,
    val trunkFraction: Float,
    val centerXFraction: Float,
    val depthFraction: Float,
    val radiusDp: Float,
    val tiltDeg: Float,
    val offsetXFraction: Float,
    val isForeground: Boolean = true,
)

/** 波浪状次级须根规格。 */
data class SecondaryBranchSpec(
    val trunkIndex: Int,
    val trunkFraction: Float,
    val endXFraction: Float,
    val endYOffsetFraction: Float,
    val waveAmplitudeDp: Float,
    val strokeDp: Float,
)

object ProfileRootLogic {

    /** 展开到根系态时地面上调至约 4%（紧贴状态栏下方）。 */
    const val EXPANDED_SOIL_TOP_FRACTION = 0.04f

    fun shouldSnapRevealed(progress: Float, velocityY: Float = 0f): Boolean {
        val p = progress.coerceIn(0f, 1f)
        if (velocityY < -650f && p > 0.12f) return true
        if (velocityY > 650f && p < 0.88f) return false
        return p >= 0.35f
    }

    fun worldShiftDistance(height: Float, orbSizePx: Float): Float {
        val base = FieldBackdropLogic.soilHorizonY(height, orbSizePx)
        val expanded = height * EXPANDED_SOIL_TOP_FRACTION
        return (base - expanded).coerceAtLeast(1f)
    }

    fun worldShiftY(height: Float, orbSizePx: Float, revealProgress: Float): Float {
        return -worldShiftDistance(height, orbSizePx) * revealProgress.coerceIn(0f, 1f)
    }

    fun expandedUsableDepth(height: Float, density: Float): Float {
        val expandedSoilY = height * EXPANDED_SOIL_TOP_FRACTION
        return (height - expandedSoilY - 96f * density).coerceAtLeast(260f * density)
    }

    fun soilTopY(height: Float, orbSizePx: Float, revealProgress: Float): Float {
        return FieldBackdropLogic.soilHorizonY(height, orbSizePx) +
            worldShiftY(height, orbSizePx, revealProgress)
    }

    fun stemSoilJunction(
        width: Float,
        height: Float,
        orbSizePx: Float,
        revealProgress: Float,
    ): StemSoilJunction {
        val baseSoilY = FieldBackdropLogic.soilHorizonY(height, orbSizePx)
        val currentSoilY = soilTopY(height, orbSizePx, revealProgress)

        val startX = width / 2f
        val startY = height - orbSizePx * 0.22f - orbSizePx / 2f
        val endX = StemGrowth.END_LEFT_INSET_PX
        val endY = height * StemGrowth.END_TOP_FRACTION

        val rightY = StemGrowth.solveRightPointY(startX, startY, endX, endY, width)
        val circle = StemGrowth.circle3(startX, startY, width - StemGrowth.RIGHT_GAP_PX, rightY, endX, endY)
            ?: return StemSoilJunction(width * 0.52f, currentSoilY, -0.5f, 0.866f)

        val (cx, cy, r) = circle
        val jx = StemGrowth.xOnCircleAt(cx, cy, r, baseSoilY, preferRight = true, screenWidth = width)
            ?: (width * 0.52f)
        val rx = jx - cx
        val ry = baseSoilY - cy
        val len = max(1f, hypot(rx, ry))
        return StemSoilJunction(
            x = jx,
            y = currentSoilY,
            tangentX = -ry / len,
            tangentY = rx / len,
        )
    }

    /**
     * 3 条明显 S 形蜿蜒分叉的主须根干：
     * - 0 号左侧主根干：明显大 S 形左摆→右回→左探→收束深土；
     * - 1 号右侧主根干：互补 S 形右摆→左回→右探→收束深土；
     * - 2 号中路深根干：柔和 S 形穿梭于块茎窝间下探深土。
     */
    fun rootTrunks(
        width: Float,
        height: Float,
        orbSizePx: Float,
        revealProgress: Float,
        density: Float,
    ): List<List<Pair<Float, Float>>> {
        val j = stemSoilJunction(width, height, orbSizePx, revealProgress)
        val d = expandedUsableDepth(height, density)
        val collarX = (j.x + j.tangentX * d * 0.05f).coerceIn(width * 0.35f, width * 0.65f)
        val collarY = j.y + d * 0.085f

        val leftTrunk = listOf(
            j.x to j.y,
            collarX to collarY,
            width * 0.28f to j.y + d * 0.24f,
            width * 0.49f to j.y + d * 0.48f,
            width * 0.30f to j.y + d * 0.72f,
            width * 0.44f to j.y + d * 0.94f,
        )
        val rightTrunk = listOf(
            collarX to collarY,
            width * 0.64f to j.y + d * 0.24f,
            width * 0.42f to j.y + d * 0.47f,
            width * 0.63f to j.y + d * 0.71f,
            width * 0.51f to j.y + d * 0.95f,
        )
        val centerTrunk = listOf(
            width * 0.37f to j.y + d * 0.22f,
            width * 0.54f to j.y + d * 0.44f,
            width * 0.38f to j.y + d * 0.68f,
            width * 0.49f to j.y + d * 0.90f,
        )
        return listOf(leftTrunk, rightTrunk, centerTrunk)
    }

    /** 10 条柔和波浪状次级分叉须根，向左右及深层自然舒展。 */
    val secondaryBranches: List<SecondaryBranchSpec> = listOf(
        SecondaryBranchSpec(0, 0.20f, 0.14f, 0.18f, waveAmplitudeDp = 15f, strokeDp = 2.6f),
        SecondaryBranchSpec(0, 0.42f, 0.09f, 0.22f, waveAmplitudeDp = 16f, strokeDp = 2.4f),
        SecondaryBranchSpec(1, 0.22f, 0.88f, 0.16f, waveAmplitudeDp = 14f, strokeDp = 2.5f),
        SecondaryBranchSpec(1, 0.48f, 0.91f, 0.20f, waveAmplitudeDp = 16f, strokeDp = 2.3f),
        SecondaryBranchSpec(0, 0.64f, 0.15f, 0.23f, waveAmplitudeDp = 16f, strokeDp = 2.2f),
        SecondaryBranchSpec(0, 0.78f, 0.26f, 0.19f, waveAmplitudeDp = 13f, strokeDp = 1.9f),
        SecondaryBranchSpec(2, 0.56f, 0.30f, 0.22f, waveAmplitudeDp = 14f, strokeDp = 2.0f),
        SecondaryBranchSpec(2, 0.74f, 0.62f, 0.20f, waveAmplitudeDp = 13f, strokeDp = 1.9f),
        SecondaryBranchSpec(1, 0.66f, 0.80f, 0.22f, waveAmplitudeDp = 15f, strokeDp = 2.1f),
        SecondaryBranchSpec(1, 0.82f, 0.68f, 0.14f, waveAmplitudeDp = 12f, strokeDp = 1.8f),
    )

    /**
     * 40 颗（原 20 颗的 2 倍数量）硕大块茎（半径 24~42dp）：
     * 采用分层抖动网格 + 最小间距约束实现均匀分布，穿插于 S 形根系前后，避开 5 个按钮与右上孤岛。
     */
    val babyPotatoes: List<BabyPotatoSpec> = buildHarvestPotatoes()

    private fun buildHarvestPotatoes(): List<BabyPotatoSpec> {
        val buttonCenters = listOf(
            0.62f to 0.18f,
            0.77f to 0.31f,
            0.22f to 0.44f,
            0.35f to 0.58f,
            0.74f to 0.71f,
        )
        val result = ArrayList<BabyPotatoSpec>(40)
        var seed = 104729
        fun nextRand(): Float {
            seed = seed * 1664525 + 1013904223
            return ((seed ushr 16) and 0xFFFF) / 65535f
        }

        // 第一轮：严格间距（Poisson-like），确保 40 颗均匀铺开不扎堆
        // 第二轮：若受按钮避让影响不足 40 颗，放宽间距补足
        for (pass in 0..1) {
            val minDist = if (pass == 0) 0.145f else 0.105f
            val cols = 6
            val rows = 9
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (result.size >= 40) break
                    val cx = (0.10f + (c / (cols - 1f)) * 0.80f + (nextRand() - 0.5f) * 0.09f).coerceIn(0.09f, 0.91f)
                    val cy = (0.16f + (r / (rows - 1f)) * 0.62f + (nextRand() - 0.5f) * 0.045f).coerceIn(0.15f, 0.79f)

                    if (cx > 0.74f && cy < 0.24f) continue
                    val hitsButton = buttonCenters.any { (bx, by) ->
                        kotlin.math.abs(cx - bx) < 0.195f && kotlin.math.abs(cy - by) < 0.072f
                    }
                    if (hitsButton) continue

                    val tooClose = result.any { existing ->
                        hypot((cx - existing.centerXFraction), (cy - existing.depthFraction) * 1.65f) < minDist
                    }
                    if (tooClose) continue

                    val radiusDp = 24f + nextRand() * 17f // 24..41dp 硕大均匀
                    // 依所属根干方位与重力方向自然倾斜（左枝朝左下垂、右枝朝右下垂，±12° 有机微调）
                    val trunkIdx = if (cx < 0.41f) 0 else if (cx > 0.57f) 1 else 2
                    val trunkCenterX = when (trunkIdx) {
                        0 -> 0.36f
                        1 -> 0.56f
                        else -> 0.46f
                    }
                    val dirTilt = ((cx - trunkCenterX) * 95f).coerceIn(-36f, 36f)
                    val tiltDeg = (dirTilt + (nextRand() - 0.5f) * 24f).coerceIn(-44f, 44f)
                    val trunkFrac = (cy - 0.05f).coerceIn(0.08f, 0.84f)
                    val isForeground = (result.size % 3 == 0) || (cx in 0.38f..0.64f && cy in 0.38f..0.52f)
                    result += BabyPotatoSpec(
                        trunkIndex = trunkIdx,
                        trunkFraction = trunkFrac,
                        centerXFraction = cx,
                        depthFraction = cy,
                        radiusDp = radiusDp,
                        tiltDeg = tiltDeg,
                        offsetXFraction = cx - 0.5f,
                        isForeground = isForeground,
                    )
                }
                if (result.size >= 40) break
            }
        }
        return result
    }

    /**
     * 功能土豆按钮布局（默认 5 颗；admin 包传 6 颗含「管理端」）。
     *
     * 位置表按需裁到 [visible] 的长度：前 5 颗沿用原手工坐标，
     * 第 6 颗（管理端）落在块茎层下部的空档，不与前 5 颗重叠。
     */
    fun layoutNodes(
        width: Float,
        height: Float,
        orbSizePx: Float,
        revealProgress: Float,
        density: Float,
        visible: List<RootFruitId> = RootFruitId.entries.filter { it != RootFruitId.ADMIN },
    ): List<RootNodeLayout> {
        val j = stemSoilJunction(width, height, orbSizePx, revealProgress)
        val usableDepth = expandedUsableDepth(height, density)

        val trunkIndices = listOf(1, 1, 0, 0, 1, 0)
        val trunkFractions = listOf(0.12f, 0.28f, 0.36f, 0.54f, 0.68f, 0.80f)
        val centerXFractions = listOf(0.62f, 0.77f, 0.22f, 0.35f, 0.74f, 0.50f)
        val yFractions = listOf(0.18f, 0.31f, 0.44f, 0.58f, 0.71f, 0.84f)
        val tilts = listOf(-16f, 15f, -15f, 16f, -14f, 0f)
        val halfW = 58f * density
        val halfH = 34f * density

        return visible.mapIndexed { idx, id ->
            // 索引超出坐标表时按最后一个位置兜底，避免越界
            val ki = idx.coerceAtMost(yFractions.lastIndex)
            val targetY = j.y + usableDepth * yFractions[ki]
            val cx = (width * centerXFractions[ki])
                .coerceIn(halfW + 14f * density, width - halfW - 14f * density)
            val isLeft = idx == 2 || idx == 3
            RootNodeLayout(
                id = id,
                trunkIndex = trunkIndices[ki],
                trunkFraction = trunkFractions[ki],
                isLeftSide = isLeft,
                noduleX = cx,
                noduleY = targetY,
                noduleRadiusPx = halfW,
                tiltDeg = tilts[ki],
                shapeVariant = idx % 3,
                cardLeftX = cx - halfW,
                cardRightX = cx + halfW,
                cardCenterY = targetY,
                cardHalfHeightPx = halfH,
                appearThreshold = 0.16f + idx * 0.10f,
            )
        }
    }

    fun hitTestNode(
        tapX: Float,
        tapY: Float,
        width: Float,
        height: Float,
        orbSizePx: Float,
        revealProgress: Float,
        density: Float,
        visible: List<RootFruitId> = RootFruitId.entries.filter { it != RootFruitId.ADMIN },
    ): RootFruitId? {
        if (revealProgress < 0.45f) return null
        return layoutNodes(width, height, orbSizePx, revealProgress, density, visible)
            .firstOrNull { node ->
                if (revealProgress < node.appearThreshold) return@firstOrNull false
                tapX in (node.cardLeftX - 6f * density)..(node.cardRightX + 6f * density) &&
                    kotlin.math.abs(tapY - node.cardCenterY) <= node.cardHalfHeightPx + 6f * density
            }
            ?.id
    }
}
