package com.nongyu.appplus.island.logic

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * 本地玩家在岛屿简单地面上的运动状态（纯 Kotlin，无 Android / Compose 依赖）。
 */
data class LocalAvatarState(
    val x: Double = 0.0,
    val z: Double = 0.0,
    val rotY: Double = 0.0,
    val moving: Boolean = false,
    val seq: Long = 0L,
) {
    val stateName: String get() = if (moving) "walking" else "idle"
}

/**
 * 元宇宙简单地面移动与远端实体平滑插值工具（纯函数，可纯 JVM 单测）。
 */
object MetaverseMovement {
    const val DEFAULT_WALK_SPEED = 4.2 // 单位/秒（远低于后端反作弊上限 12.0/s）
    const val DEFAULT_BOUND = 18.0
    const val MOVE_SEND_INTERVAL_MS = 100L // 10Hz，对齐后端 Tick 频率

    /** 依据摇杆归一化向量 `(joyX, joyY)` 推进本地坐标（屏幕向下为 +joyY，对应世界 +Z）。 */
    fun step(
        current: LocalAvatarState,
        joyX: Float,
        joyY: Float,
        dtSec: Float,
        speed: Double = DEFAULT_WALK_SPEED,
        bound: Double = DEFAULT_BOUND,
    ): LocalAvatarState {
        val clampedDt = dtSec.coerceIn(0f, 0.05f).toDouble()
        val mag = hypot(joyX.toDouble(), joyY.toDouble())
        if (mag < 0.08 || clampedDt <= 0.0) {
            return if (current.moving) current.copy(moving = false) else current
        }
        val nx = (joyX / mag).coerceIn(-1.0, 1.0)
        val nz = (joyY / mag).coerceIn(-1.0, 1.0)
        val scale = mag.coerceAtMost(1.0)
        val nextX = (current.x + nx * speed * scale * clampedDt).coerceIn(-bound, bound)
        val nextZ = (current.z + nz * speed * scale * clampedDt).coerceIn(-bound, bound)
        val rotY = atan2(nx, nz)
        return current.copy(
            x = nextX,
            z = nextZ,
            rotY = rotY,
            moving = true,
        )
    }

    /** 线性插值。 */
    fun lerp(a: Double, b: Double, t: Double): Double =
        a + (b - a) * t.coerceIn(0.0, 1.0)

    /** 最短路径角度插值（弧度）。 */
    fun lerpAngle(from: Double, to: Double, t: Double): Double {
        var diff = (to - from) % (2.0 * PI)
        if (diff > PI) diff -= 2.0 * PI
        if (diff < -PI) diff += 2.0 * PI
        return from + diff * t.coerceIn(0.0, 1.0)
    }
}
