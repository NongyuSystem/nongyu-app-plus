package com.nongyu.appplus.update.model

/**
 * 续传响应的消费方式（`update/logic/ResumePolicy.decide` 的返回值）。
 *
 * 零 Android 依赖：`update/model` 只放纯数据类型，便于纯 JVM 单测。
 */
sealed interface RangeDecision {
    /** 追加到残片末尾（200 且本地无残片，或 206 且起点吻合）。 */
    data object Append : RangeDecision

    /** 服务端忽略了 Range（回 200）：删除残片，从头写。 */
    data object RestartFromZero : RangeDecision

    /** 残片已越界（416）：删残片，从头写，并记一次异常。 */
    data object DiscardAndRestart : RangeDecision

    /** 不可恢复，携带原因文案。 */
    data class Failed(val reason: String) : RangeDecision
}

/**
 * 下载阶段（状态机）。
 *
 * 顺序即生命周期；[FAILED] / [CANCELLED] / [INSTALLING] 为终态或准终态。
 */
enum class UpdatePhase {
    /** 尚未开始。 */
    IDLE,

    /** 正在查 `/latest`，比对版本。 */
    CHECKING,

    /** 正在下载（含续传重试）。 */
    DOWNLOADING,

    /** 下载完成，正在校验长度与 sha256。 */
    VERIFYING,

    /** 校验通过，已就绪待安装。 */
    READY_TO_INSTALL,

    /** 已拉起系统安装器。 */
    INSTALLING,

    /** 失败（可重试）。 */
    FAILED,

    /** 用户取消。 */
    CANCELLED,
}

/**
 * 一次下载的可观察状态（前台服务与 UI 共用）。
 *
 * @param bytesDownloaded 已落盘字节（含续传前已有的部分）
 * @param totalBytes 期望总长；0 = 未知
 * @param phase 当前阶段
 * @param message 失败原因 / 阶段说明（UI 直接展示）
 * @param versionCode 正在下载的目标版本码
 */
data class UpdateState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val versionCode: Long = 0L,
    val message: String? = null,
) {
    /** 进度百分比 0..100；总长未知时为 -1（通知用 indeterminate）。 */
    val percent: Int
        get() {
            if (totalBytes <= 0L) return -1
            if (bytesDownloaded <= 0L) return 0
            val raw = (bytesDownloaded * 100L / totalBytes).toInt()
            return raw.coerceIn(0, 100)
        }

    /** 是否处于可展示进度的进行中态。 */
    val isActive: Boolean
        get() = phase == UpdatePhase.CHECKING ||
            phase == UpdatePhase.DOWNLOADING ||
            phase == UpdatePhase.VERIFYING
}

/**
 * 已下载并校验过的安装包。
 *
 * @param versionCode 目标版本码（文件按它命名）
 * @param sha256 服务端声明的整包摘要（小写 hex）
 * @param size 字节数
 */
data class ApkArtifact(
    val versionCode: Long,
    val sha256: String,
    val size: Long,
)
