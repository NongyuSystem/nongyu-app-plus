package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.profile.logic.CampusLocatorLogic
import com.nongyu.appplus.profile.model.CampusId
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 底图在容器内的实际显示矩形（纯 JVM，无 Android / Compose 依赖）。
 */
data class MapDisplayRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * 探索页校园底图路径映射与选点分布纯逻辑（纯 JVM，禁止 import android.* / androidx.compose.*）。
 */
object ExploreMapLogic {

    /**
     * 根据识别出的校区生成后端 `GET /files/publish/{path}` 相对路径。
     *
     * 校外时通过 [CampusLocatorLogic.weatherQueryCampus] 回落雅安主校区。
     */
    fun publishPathForCampus(detectedCampus: CampusId): String {
        val wire = CampusLocatorLogic.weatherQueryCampus(detectedCampus).wireCode
        return "map_model-$wire.jpeg"
    }

    /**
     * 计算 `ContentScale.Fit` 下图片在容器内的实际显示矩形。
     */
    fun computeFitRect(
        containerWidth: Float,
        containerHeight: Float,
        imageWidth: Int,
        imageHeight: Int,
    ): MapDisplayRect {
        if (containerWidth <= 0f || containerHeight <= 0f) {
            return MapDisplayRect(0f, 0f, 0f, 0f)
        }
        if (imageWidth <= 0 || imageHeight <= 0) {
            return MapDisplayRect(
                left = containerWidth * 0.08f,
                top = containerHeight * 0.16f,
                width = containerWidth * 0.84f,
                height = containerHeight * 0.64f,
            )
        }
        val scale = min(
            containerWidth / imageWidth.toFloat(),
            containerHeight / imageHeight.toFloat(),
        )
        val drawW = imageWidth * scale
        val drawH = imageHeight * scale
        return MapDisplayRect(
            left = (containerWidth - drawW) / 2f,
            top = (containerHeight - drawH) / 2f,
            width = drawW,
            height = drawH,
        )
    }

    /**
     * 基于校区轮廓掩码（[occupied]）用最远点采样在真实校区范围内均匀选点，
     * 避免选点落到图片四周空白边距。
     */
    fun pickUniformPointsInMask(
        cols: Int,
        rows: Int,
        occupied: BooleanArray,
        count: Int,
        rect: MapDisplayRect,
    ): List<Pair<Float, Float>> {
        if (count <= 0 || cols <= 0 || rows <= 0 || occupied.size < cols * rows) {
            return uniformMapPoints(count, rect)
        }
        val cellW = rect.width / cols
        val cellH = rect.height / rows
        val candidates = ArrayList<Pair<Float, Float>>()
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (occupied[r * cols + c]) {
                    val jitterX = (((c * 19 + r * 7) % 9) / 8f - 0.5f) * 0.36f
                    val jitterY = (((r * 23 + c * 11) % 9) / 8f - 0.5f) * 0.36f
                    val x = rect.left + (c + 0.5f + jitterX) * cellW
                    val y = rect.top + (r + 0.5f + jitterY) * cellH
                    candidates += x to y
                }
            }
        }
        if (candidates.isEmpty()) return uniformMapPoints(count, rect)
        if (candidates.size <= count) return candidates

        // 贪心最远点采样：先取靠近校区质心的候选点，再依次挑选与已选点集合最小距离最大的点
        val chosen = ArrayList<Pair<Float, Float>>(count)
        val used = BooleanArray(candidates.size)
        val avgX = candidates.sumOf { it.first.toDouble() }.toFloat() / candidates.size
        val avgY = candidates.sumOf { it.second.toDouble() }.toFloat() / candidates.size
        var firstIdx = 0
        var bestCenterDist = Float.MAX_VALUE
        candidates.forEachIndexed { i, (x, y) ->
            val d = hypot((x - avgX).toDouble(), (y - avgY).toDouble()).toFloat()
            if (d < bestCenterDist) {
                bestCenterDist = d
                firstIdx = i
            }
        }
        chosen += candidates[firstIdx]
        used[firstIdx] = true

        while (chosen.size < count) {
            var nextIdx = -1
            var bestMinDist = -1f
            candidates.forEachIndexed { i, (cx, cy) ->
                if (used[i]) return@forEachIndexed
                var minDist = Float.MAX_VALUE
                for (j in chosen.indices) {
                    val (px, py) = chosen[j]
                    val d = hypot((cx - px).toDouble(), (cy - py).toDouble()).toFloat()
                    if (d < minDist) minDist = d
                }
                if (minDist > bestMinDist) {
                    bestMinDist = minDist
                    nextIdx = i
                }
            }
            if (nextIdx < 0) break
            used[nextIdx] = true
            chosen += candidates[nextIdx]
        }
        return chosen
    }

    /**
     * 在底图显示矩形内生成均匀分布的锚点（无掩码时的兜底）。
     */
    fun uniformMapPoints(
        count: Int,
        rect: MapDisplayRect,
        insetFraction: Float = 0.09f,
    ): List<Pair<Float, Float>> {
        if (count <= 0 || rect.width <= 0f || rect.height <= 0f) return emptyList()
        val inset = insetFraction.coerceIn(0f, 0.35f)
        val innerLeft = rect.left + rect.width * inset
        val innerTop = rect.top + rect.height * inset
        val innerW = rect.width * (1f - inset * 2f)
        val innerH = rect.height * (1f - inset * 2f)

        val aspect = innerW / max(1f, innerH)
        val cols = max(2, ceil(sqrt(count * aspect).toDouble()).toInt())
        val rows = max(2, ceil(count.toDouble() / cols).toInt())
        val cellW = innerW / cols
        val cellH = innerH / rows

        val result = ArrayList<Pair<Float, Float>>(count)
        for (i in 0 until count) {
            val row = (i / cols) % rows
            val col = i % cols
            val jitterX = (((i * 37 + row * 13) % 11) / 10f - 0.5f) * 0.42f
            val jitterY = (((i * 53 + col * 17) % 11) / 10f - 0.5f) * 0.42f
            val x = innerLeft + (col + 0.5f + jitterX) * cellW
            val y = innerTop + (row + 0.5f + jitterY) * cellH
            result += x to y
        }
        return result
    }

    /**
     * 地图放大时，非卡片散点随地图缩放锚点同步外扩。
     */
    fun zoomedScatterPoint(
        pointX: Float,
        pointY: Float,
        originX: Float,
        originY: Float,
        scale: Float,
    ): Pair<Float, Float> {
        return (originX + (pointX - originX) * scale) to (originY + (pointY - originY) * scale)
    }
}
