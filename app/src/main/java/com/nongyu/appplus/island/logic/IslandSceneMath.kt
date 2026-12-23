package com.nongyu.appplus.island.logic

import kotlin.math.cos
import kotlin.math.sin

/**
 * 农屿 3D 星球相机与坐标纯数学工具（纯 JVM，无 Android 依赖）。
 */
object IslandSceneMath {

    fun clampPitch(pitchRad: Float): Float =
        pitchRad.coerceIn(0.12f, 1.15f)

    fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun computeGodEye(
        yawRad: Float,
        pitchRad: Float,
        distance: Float,
        targetY: Float = 0f,
    ): FloatArray {
        val p = clampPitch(pitchRad)
        val cosP = cos(p)
        return floatArrayOf(
            sin(yawRad) * cosP * distance,
            sin(p) * distance + targetY,
            cos(yawRad) * cosP * distance,
        )
    }

    /**
     * 计算「外部浮岛 → 旋转放大 → 俯视 → 拉近到岛内地面」四段式进入动画的相机参数。
     *
     * 返回长度为 6 的数组：`[eyeX, eyeY, eyeZ, targetX, targetY, targetZ]`。
     * - 0.00 ~ 0.45：岛屿旋转（yaw 递增）并拉近放大（26f -> 13.5f）
     * - 0.20 ~ 0.72：视角逐渐转为高角度俯视（pitch 0.24f -> 1.08f）
     * - 0.45 ~ 1.00：继续拉近并落到地面（dist -> 6.8f）
     */
    fun computeDiveCamera(
        yawRad: Float,
        godPitchRad: Float,
        enterProgress: Float,
        godDist: Float = 26.0f,
        tpsDist: Float = 6.8f,
        godTargetY: Float = -0.8f,
        tpsTargetY: Float = 0.55f,
    ): FloatArray {
        val t = enterProgress.coerceIn(0f, 1f)
        val spinT = smoothStep((t / 0.65f).coerceIn(0f, 1f))
        val topDownT = smoothStep(((t - 0.20f) / 0.52f).coerceIn(0f, 1f))
        val zoom1T = smoothStep((t / 0.50f).coerceIn(0f, 1f))
        val zoom2T = smoothStep(((t - 0.45f) / 0.55f).coerceIn(0f, 1f))

        val midDist = 13.5f
        val dist = if (t < 0.45f) {
            godDist + (midDist - godDist) * zoom1T
        } else {
            midDist + (tpsDist - midDist) * zoom2T
        }
        val yaw = yawRad + spinT * 1.65f
        val pitch = clampPitch(godPitchRad + (1.08f - godPitchRad) * topDownT)
        val targetY = godTargetY + (tpsTargetY - godTargetY) * smoothStep(t)
        val eye = computeGodEye(yaw, pitch, dist, targetY = targetY)
        return floatArrayOf(eye[0], eye[1], eye[2], 0f, targetY, 0f)
    }
}
