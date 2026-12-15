package com.nongyu.appplus.update.logic

import com.nongyu.appplus.update.model.RangeDecision

/**
 * 断点续传的纯判定（零 Android 依赖，可纯 JVM 测）。
 *
 * 与后端契约 `安卓包发布下载服务契约.md` §3.1.1 一一对应：
 * - 本地已有 `N` 字节且 `N < size` → 发 `Range: bytes=N-`；
 * - 服务端回 `206` → 追加；
 * - 服务端回 `200` → **丢弃残片从头写**（服务端忽略了 Range）；
 * - 服务端回 `416` → 残片已 ≥ 总长，删残片重来并记一次异常；
 * - 其它状态 → 失败。
 *
 * 这些分支错一个就会产生「装上一个字节错乱的 APK」，所以全部做成纯函数。
 */
object ResumePolicy {

    /**
     * 决定本次请求要不要带 Range。
     *
     * @param localBytes 已落盘的残片字节数
     * @param totalBytes 期望总长（0 = 未知，来自 `size` 字段）
     * @return 要带的 Range 头字符串；null = 发普通 GET
     */
    fun rangeHeader(localBytes: Long, totalBytes: Long): String? {
        if (localBytes <= 0L) return null
        if (totalBytes > 0L && localBytes >= totalBytes) {
            // 残片已有总长那么多：可能是上次已下完但没 rename，交给校验判定
            return null
        }
        return "bytes=$localBytes-"
    }

    /**
     * 依据响应状态码与头判定如何消费本次响应。
     *
     * @param status HTTP 状态码
     * @param contentRange `Content-Range` 头（可能为空）
     * @param localBytes 请求前本地残片字节数
     * @param totalBytes 期望总长
     */
    fun decide(
        status: Int,
        contentRange: String?,
        localBytes: Long,
        totalBytes: Long,
    ): RangeDecision = when (status) {
        200 -> if (localBytes > 0L) {
            // 服务端忽略了 Range：必须从头写，否则文件前 N 字节会重复/错位
            RangeDecision.RestartFromZero
        } else {
            RangeDecision.Append
        }

        206 -> {
            val start = parseContentRangeStart(contentRange)
            val total = parseContentRangeTotal(contentRange)
            when {
                start == null -> RangeDecision.Failed("服务端 206 缺少合法 Content-Range")
                start != localBytes -> RangeDecision.RestartFromZero
                total > 0L && totalBytes > 0L && total != totalBytes ->
                    RangeDecision.Failed("总长不一致（响应 $total，期望 $totalBytes）")
                else -> RangeDecision.Append
            }
        }

        416 -> {
            // 残片已超过（或等于）服务端总长：删掉重来
            RangeDecision.DiscardAndRestart
        }

        else -> RangeDecision.Failed("下载失败（HTTP $status）")
    }

    /**
     * 是否是「该重试」的失败。
     *
     * 5xx / 429 / 408 / 网络异常（无状态码，用 0 表示）值得重试；
     * 4xx（除 408/429）是请求本身有问题，重试也不会成功。
     */
    fun isRetryable(status: Int): Boolean = when {
        status == 0 -> true          // 网络层异常
        status == 408 || status == 429 -> true
        status in 500..599 -> true
        else -> false
    }

    /**
     * 第 [attempt] 次重试前的退避时长（毫秒）。
     *
     * 1s / 2s / 4s / 8s 封顶 8s。用指数而非固定值：移动网络瞬时抖动占多数，
     * 立刻重试往往还是失败，反而加快耗电。
     */
    fun backoffMillis(attempt: Int): Long {
        val a = attempt.coerceAtLeast(1)
        val raw = 1000L shl (a - 1).coerceAtMost(3)
        return raw.coerceAtMost(8000L)
    }

    /** 最多重试次数。 */
    const val MAX_RETRIES = 5

    /** 从 `bytes a-b/size` 里取起点的 a。 */
    fun parseContentRangeStart(header: String?): Long? {
        val body = headerPrefix(header) ?: return null
        val dash = body.indexOf('-')
        if (dash <= 0) return null
        return body.substring(0, dash).trim().toLongOrNull()
    }

    /** 从 `bytes a-b/size` 里取总长 size；`*` 或缺失返回 0。 */
    fun parseContentRangeTotal(header: String?): Long {
        val body = headerPrefix(header) ?: return 0L
        val slash = body.indexOf('/')
        if (slash < 0 || slash == body.lastIndex) return 0L
        return body.substring(slash + 1).trim().toLongOrNull() ?: 0L
    }

    /** 取出 `bytes ` 之后的部分；格式不符返回 null。 */
    private fun headerPrefix(header: String?): String? {
        val h = header?.trim().orEmpty()
        if (h.isEmpty()) return null
        val unit = "bytes "
        if (!h.startsWith(unit)) return null
        return h.removePrefix(unit).trim().ifEmpty { null }
    }
}
