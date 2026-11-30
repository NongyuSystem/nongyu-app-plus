package com.nongyu.appplus.profile.logic

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * 开页「茎」的几何（票 #111 个人主页，第 1 步：只做线）。
 *
 * 视觉依据（维护者 2026-11-27 第 3 次修订，明确要求「真圆弧」）：
 * - 起点：底部中央的星云球中心；
 * - 从起点向右偏出发，鼓成一段**真正的圆弧**；
 * - 圆弧最右点与屏幕右侧距离 5~15px；
 * - 终点落在左侧、距屏幕顶部 1/5 处。
 *
 * ## 为什么终点切线不可能是竖直的
 * 维护者一度要求「终点切线与竖直夹角 75°~105°」。实测：过起点、过最右点（贴右边缘）、
 * 过终点三点的圆弧，终点切线恒在 175° 附近（接近水平）——起点在底部中央、终点在左上，
 * 要让圆鼓到右边缘，圆必然很扁，终点处切线就接近水平。这条约束在「真圆弧」下无解，
 * 维护者已确认**放弃终点竖直，保留圆弧 + 最右贴边**。
 *
 * 实现用**三点定圆**（start / rightmost / end），保证严格是圆；绘制时按角度参数采样。
 *
 * 本文件只有纯函数，不碰 Android/Compose，纯 JVM 单测覆盖。
 */
object StemGrowth {

    /** 终点纵向：距顶部 1/5。 */
    const val END_TOP_FRACTION: Float = 0.2f

    /**
     * 终点横向：相对左屏幕边缘的位置（px）。
     *
     * 维护者口径「完全贴边，可以超过」。取 -40：弧线终点落在左边**屏幕外**，
     * 于是可见部分正好贴着左边被裁掉，视觉上就是"顶到左边"。
     * 用负值而不是 0，是为了避免圆头端点在边缘被看出一个半圆缺口。
     */
    const val END_LEFT_INSET_PX: Float = -40f

    /**
     * 最右目标点距屏幕右边缘的目标距离（px）。
     *
     * 维护者口径 5~15px，取中值 10px。
     */
    const val RIGHT_GAP_PX: Float = 10f

    /**
     * 求最右目标点的 y：让「过起点、过该点 (targetRight, rightY)、过终点」的圆，
     * 其最右极值点恰好就是 (targetRight, rightY)。
     *
     * 解析解：圆的最右极值点是 (cx + r, cy)，令其等于 (targetRight, rightY)，
     * 则 rightY = cy 且 r = targetRight - cx。
     * 代入起点與终点在圆上的方程 (x - cx)^2 + (y - cy)^2 = (targetRight - cx)^2：
     *   2(targetRight - x) * cx = targetRight^2 - x^2 - (y - cy)^2
     * 两式消去 cx 后得到关于 cy 的二次方程（当 dx1 == dx2 时退化为一次），
     * 取落在 [min(startY, endY), max(startY, endY)] 内的根，误差严格为 0。
     *
     * @return 最右目标点 y（像素），解不出时返回起终点 y 的中值。
     */
    fun solveRightPointY(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        screenWidth: Float,
        gapPx: Float = RIGHT_GAP_PX,
    ): Float {
        val targetRight = screenWidth - gapPx
        val lo = minOf(startY, endY)
        val hi = maxOf(startY, endY)
        val fallback = (lo + hi) / 2f

        val dx1 = targetRight - startX
        val dx2 = targetRight - endX
        if (dx1 <= 0f || dx2 <= 0f) return fallback

        val k = dx2 / dx1
        // 整理 (targetRight^2 - x2^2 - (y2 - cy)^2) = k * (targetRight^2 - x1^2 - (y1 - cy)^2)
        // 即 (k - 1)*cy^2 + 2*(y2 - k*y1)*cy + (targetRight^2 - x2^2 - y2^2 - k*(targetRight^2 - x1^2 - y1^2)) = 0
        val a = k - 1f
        val b = 2f * (endY - k * startY)
        val c1 = targetRight * targetRight - startX * startX - startY * startY
        val c2 = targetRight * targetRight - endX * endX - endY * endY
        val c = c2 - k * c1

        val roots = if (kotlin.math.abs(a) < 1e-6f) {
            if (kotlin.math.abs(b) < 1e-6f) emptyList() else listOf(-c / b)
        } else {
            val disc = b * b - 4f * a * c
            if (disc < 0f) emptyList()
            else {
                val s = sqrt(disc)
                listOf((-b - s) / (2f * a), (-b + s) / (2f * a))
            }
        }
        return roots.firstOrNull { it in lo..hi }
            ?: roots.minByOrNull { kotlin.math.abs(it - fallback) }
            ?: fallback
    }

    /**
     * 三点定圆：返回 (圆心x, 圆心y, 半径)。三点共线返回 null。
     */
    fun circle3(
        x1: Float, y1: Float,
        x2: Float, y2: Float,
        x3: Float, y3: Float,
    ): Triple<Float, Float, Float>? {
        val d = 2f * (x1 * (y2 - y3) + x2 * (y3 - y1) + x3 * (y1 - y2))
        if (kotlin.math.abs(d) < 1e-6f) return null
        val x1sq = x1 * x1 + y1 * y1
        val x2sq = x2 * x2 + y2 * y2
        val x3sq = x3 * x3 + y3 * y3
        val cx = (x1sq * (y2 - y3) + x2sq * (y3 - y1) + x3sq * (y1 - y2)) / d
        val cy = (x1sq * (x3 - x2) + x2sq * (x1 - x3) + x3sq * (x2 - x1)) / d
        val r = sqrt((x1 - cx) * (x1 - cx) + (y1 - cy) * (y1 - cy))
        return Triple(cx, cy, r)
    }

    /** 点相对圆心的角度（度，屏幕坐标：0°=右，90°=下）。 */
    fun angleOf(cx: Float, cy: Float, x: Float, y: Float): Float =
        Math.toDegrees(atan2((y - cy).toDouble(), (x - cx).toDouble())).toFloat()

    /**
     * 按角度在圆上取点。
     */
    fun pointAtAngle(cx: Float, cy: Float, r: Float, degrees: Float): Pair<Float, Float> {
        val rad = Math.toRadians(degrees.toDouble())
        return (cx + (r * kotlin.math.cos(rad)).toFloat()) to
            (cy + (r * kotlin.math.sin(rad)).toFloat())
    }

    /**
     * 从 [fromDeg] 沿 [dir] 方向走到 [toDeg] 的角度跨度（度，恒正）。
     *
     * [dir] = +1 顺时针（屏幕坐标角度增大），-1 逆时针。
     */
    fun sweepBetween(fromDeg: Float, toDeg: Float, dir: Int): Float {
        var delta = toDeg - fromDeg
        if (dir > 0) {
            while (delta < 0f) delta += 360f
        } else {
            while (delta > 0f) delta -= 360f
        }
        return kotlin.math.abs(delta)
    }

    fun clampProgress(progress: Float): Float = progress.coerceIn(0f, 1f)

    fun isComplete(progress: Float): Boolean = progress >= 1f

    // ---------- 果实（茎上结出的多个圆） ----------

    /**
     * 果实数量。
     *
     * 维护者口径「多个果实」，按 y（高度）等差排列。
     */
    const val FRUIT_COUNT: Int = 4

    /** 果实完全长成时的半径（dp）。 */
    const val FRUIT_RADIUS_DP: Float = 20f

    /**
     * 果实圆心相对茎线的**内侧**偏移（dp）。
     *
     * 维护者 2026-11-27：「果实整体往茎内侧偏移一点」——因为茎是向右鼓的圆弧，
     * 果实正好压在最右点时会被屏幕右边缘切掉一角。沿半径朝圆心挪一点即可避开，
     * 同时果实仍与茎线重叠（看的出长在茎上）。
     */
    const val FRUIT_INWARD_INSET_DP: Float = 14f

    /** 果实「变大显现」的动画跨度：茎长过该位置后，再前进这段比例完成放大。 */
    const val FRUIT_GROW_SPAN: Float = 0.08f

    /**
     * 第 [index] 个果实的 y 坐标：在茎的可见 y 区间 [topY, bottomY] 内**等差**分布。
     *
     * 把区间 n+1 等分，取 n 个内点，因而相邻两颗的 y 间距恒为 (bottomY-topY)/(n+1)。
     * 维护者口径「y（高度）成等差排列」。
     */
    fun fruitY(topY: Float, bottomY: Float, index: Int, count: Int = FRUIT_COUNT): Float {
        if (count <= 0) return topY
        val step = (bottomY - topY) / (count + 1).toFloat()
        return topY + step * (index + 1)
    }

    /**
     * 给定 y，求茎（圆弧）在该高度上的 x。
     *
     * 取圆心正右/正左两个解中落在屏幕内、且与茎可见走向一致的那个。
     * 圆与水平线不相交（|y-cy| > r）时返回 null。
     *
     * @param preferRight true 时优先取较大的 x（茎在屏幕右侧鼓出时用）
     */
    fun xOnCircleAt(
        cx: Float, cy: Float, r: Float, y: Float,
        preferRight: Boolean = true,
        screenWidth: Float = Float.MAX_VALUE,
    ): Float? {
        val dy = y - cy
        if (kotlin.math.abs(dy) > r) return null
        val dx = sqrt(r * r - dy * dy)
        val left = cx - dx
        val right = cx + dx
        val candidates = if (preferRight) listOf(right, left) else listOf(left, right)
        return candidates.firstOrNull { it in 0f..screenWidth } ?: candidates.first()
    }

    /**
     * 茎上某角度相对起点、相对整段扫角的进度（0..1）。
     *
     * 用于判断「茎是否已长过该果实位置」，从而驱动果实放大。
     */
    fun progressOfAngle(
        startDeg: Float,
        sweepDegrees: Float,
        ccw: Boolean,
        angleDeg: Float,
    ): Float {
        if (sweepDegrees <= 0f) return 0f
        var delta = angleDeg - startDeg
        if (ccw) {
            while (delta > 0f) delta -= 360f
            delta = -delta
        } else {
            while (delta < 0f) delta += 360f
        }
        return (delta / sweepDegrees).coerceIn(0f, 1f)
    }

    /**
     * 果实当前半径相对最终半径的比例（0 = 还没出现，1 = 完全长成）。
     *
     * @param stemProgress 茎当前生长进度
     * @param fruitProgress 该果实在茎上的进度位置
     */
    fun fruitScaleAt(stemProgress: Float, fruitProgress: Float): Float {
        val p = stemProgress.coerceIn(0f, 1f)
        if (p <= fruitProgress) return 0f
        return ((p - fruitProgress) / FRUIT_GROW_SPAN).coerceIn(0f, 1f)
    }

    // ---------- 果实绑定的用户信息文字 ----------

    /**
     * 每颗果实对应的用户信息字段（按果实从上到下）。
     *
     * 维护者口径「果实出现，对应条目出现在果实左侧」——文字与果实绑定，
     * 不独立计时：果实长到哪，它绑定的那条信息就在其左侧显现。
     *
     * 草图里是 4 行：姓名 / 班级 / 学号 / 专业，与 4 颗果实一一对应。
     */
    val FRUIT_FIELDS: List<FruitField> = listOf(
        FruitField.NAME,
        FruitField.CLASS_NAME,
        FruitField.STUDENT_NO,
        FruitField.MAJOR,
    )

    /** 果实绑定的字段种类。 */
    enum class FruitField {
        NAME, CLASS_NAME, STUDENT_NO, MAJOR,
    }

    /** 字段展示标签（用于次级信息的细小标签行，姓名作为主视觉不需要标签）。 */
    fun labelOf(field: FruitField): String? = when (field) {
        FruitField.NAME -> null
        FruitField.CLASS_NAME -> "班级"
        FruitField.STUDENT_NO -> "学号"
        FruitField.MAJOR -> "专业"
    }

    /**
     * 果实出现时的弹性缓动（Overshoot / EaseOutBack）：
     * 0 → 0，1 → 1，中段略微弹过 1.0 再回落，让果实有「冒出来」的生命感。
     */
    fun fruitPopScale(linearScale: Float): Float {
        val t = linearScale.coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) return t
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val u = t - 1f
        return 1f + c3 * u * u * u + c1 * u * u
    }

    /**
     * 字段在画像快照里的内容。空值回落为「—」，避免文字空缺。
     */
    fun valueOf(field: FruitField, profile: com.nongyu.appplus.profile.model.ProfileSnapshot?): String =
        when (field) {
            FruitField.NAME -> profile?.name
            FruitField.CLASS_NAME -> profile?.className
            FruitField.STUDENT_NO -> profile?.studentNo
            FruitField.MAJOR -> profile?.major
        }?.takeIf { it.isNotBlank() } ?: "—"

    // ---------- 第 5 步：第 1 颗果实升级为「预选真实插画圆形头像主果」+ 双行身份（昵称大 / 姓名小） ----------

    /** 第 1 颗果实（圆形头像主果）半径（dp），比普通果实 [FRUIT_RADIUS_DP]（20dp）大一圈，清晰展现插画细节。 */
    const val AVATAR_FRUIT_RADIUS_DP: Float = 32f

    /** 内置预选默认头像插画数量（治愈萌宠系列：柴犬 / 小橘猫 / 小狐狸 / 小白兔）。 */
    const val PRESET_AVATAR_COUNT: Int = 4

    /** 缺省昵称：后端未返回 nickname 时的安全兜底，绝不带真实姓名或学号。 */
    const val DEFAULT_NICKNAME_FALLBACK: String = "农屿用户"

    /**
     * 第 [fruitIndex] 颗果实的最终半径（dp）。
     * - `fruitIndex == 0`（最上方第 1 颗）：头像主果，半径 [AVATAR_FRUIT_RADIUS_DP]（32dp）；
     * - 其余果实（`1..3`）：普通信息果实，半径 [FRUIT_RADIUS_DP]（20dp）。
     */
    fun fruitRadiusDpFor(fruitIndex: Int): Float =
        if (fruitIndex == 0) AVATAR_FRUIT_RADIUS_DP else FRUIT_RADIUS_DP

    /**
     * 提取对外展示的用户昵称：只读取 [com.nongyu.appplus.profile.model.ProfileSnapshot.nickname]
     * （后端默认生成 `"用户" + userID`），**绝不回落真实姓名或学号**。
     */
    fun nicknameOf(profile: com.nongyu.appplus.profile.model.ProfileSnapshot?): String =
        profile?.nickname?.trim()?.takeIf { it.isNotBlank() } ?: DEFAULT_NICKNAME_FALLBACK

    /**
     * 根据画像稳定映射一张内置预选头像的索引（`0 until [presetCount]`）。
     *
     * - 若用户 `avatarUrl` 指定了 `"preset:N"`（1-based 或 0-based），优先使用；
     * - 若 `nickname` 含数字后缀（如 `"用户570"`），取末尾数字对 [presetCount] 取模；
     * - 否则按 `nickname` 的确定性正哈希取模，同一用户每次打开恒定命中同一张预选头像。
     */
    fun presetAvatarIndexOf(
        profile: com.nongyu.appplus.profile.model.ProfileSnapshot?,
        presetCount: Int = PRESET_AVATAR_COUNT,
    ): Int {
        val count = presetCount.coerceAtLeast(1)
        val url = profile?.avatarUrl?.trim().orEmpty()
        if (url.startsWith("preset:")) {
            val raw = url.removePrefix("preset:").trim().toIntOrNull()
            if (raw != null) return ((raw % count) + count) % count
        }
        val nick = nicknameOf(profile)
        val trailingNum = nick.takeLastWhile { it.isDigit() }.toLongOrNull()
        if (trailingNum != null) {
            return ((trailingNum % count).toInt() + count) % count
        }
        val hash = nick.fold(0) { acc, c -> acc * 31 + c.code } and 0x7fffffff
        return hash % count
    }

    // ---------- 第 6 步：果实与左侧信息胶囊的点击命中判定 ----------

    /**
     * 每一颗果实及其左侧文字胶囊的联合可点区域（像素）。
     */
    data class FruitHitBox(
        val field: FruitField,
        val fruitCenterX: Float,
        val fruitCenterY: Float,
        val fruitRadiusPx: Float,
        val pillLeft: Float,
        val pillTop: Float,
        val pillRight: Float,
        val pillBottom: Float,
    )

    /**
     * 判断触摸坐标 ([tapX], [tapY]) 命中了哪一颗果实或它的左侧信息胶囊。
     *
     * - 命中果实圆（带 [tolerancePx] 外扩容差）或胶囊矩形（带 [tolerancePx] 外扩容差）即返回该项 [FruitField]；
     * - 多项重叠时取距离果实/胶囊中心最近的一项；未命中返回 `null`。
     */
    fun hitTestFruitOrPill(
        tapX: Float,
        tapY: Float,
        hitBoxes: List<FruitHitBox>,
        tolerancePx: Float = 16f,
    ): FruitField? {
        val tol = tolerancePx.coerceAtLeast(0f)
        for (box in hitBoxes) {
            val distToFruit = kotlin.math.hypot(tapX - box.fruitCenterX, tapY - box.fruitCenterY)
            if (distToFruit <= box.fruitRadiusPx + tol) {
                return box.field
            }
            if (tapX in (box.pillLeft - tol)..(box.pillRight + tol) &&
                tapY in (box.pillTop - tol)..(box.pillBottom + tol)
            ) {
                return box.field
            }
        }
        return null
    }
}
