package com.nongyu.appplus.net.api.http

import com.nongyu.appplus.net.core.ApiErrorCode
import com.nongyu.appplus.net.core.NetworkOverlayState
import com.nongyu.appplus.net.core.RateLimitPolicy
import com.nongyu.appplus.net.core.RetryPolicy
import com.nongyu.appplus.net.core.UrlBuilder
import okhttp3.Interceptor
import okhttp3.Response
import okio.Buffer
import java.io.IOException

/**
 * 后端请求的集中处理拦截器（挂在共享 OkHttpClient 上，所有非学校系统后端请求都走这里）：
 *
 * 1. 前台 I/O 计数（驱动全屏遮板，300ms 防闪烁门槛在 UI 层）；
 * 2. 普通失败重试：GET/HEAD/OPTIONS 遇 IOException / 5xx 时按 [RetryPolicy] 重试一次
 *    （500ms 间隔）；写操作绝不重试；
 * 3. 429 退避重试：委托 [RateLimitPolicy.decide429] 判定（1s / 3s，之后提示「操作频繁」）；
 *    只对幂等方法重试，写操作与排除业务域（课表缓存刷新、登录）直接透传；
 * 4. WebSocket 升级（101 / Upgrade: websocket）直接放行，不读 body；
 * 5. 取消后不重试：调用方取消时 `chain.call().isCanceled()` 为真，直接抛出取消异常。
 *
 * 注意：拦截器是同步的，等待重试使用 [Thread.sleep]，只会阻塞调用方所在的后台线程。
 */
class BackendResponseInterceptor : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val safeUrl = UrlBuilder.stripQuery(request.url.toString())
        val trackedIo = NetworkOverlayState.beginForegroundIo(safeUrl)
        var normalRetries = 0
        var rateLimitRetries = 0
        try {
            while (true) {
                val response = try {
                    chain.proceed(request)
                } catch (e: IOException) {
                    if (shouldRetryNetworkFailure(chain, request.method, normalRetries)) {
                        normalRetries++
                        sleepBackoff(RetryPolicy.RETRY_DELAY_MS)
                        continue
                    }
                    throw e
                }

                // WebSocket 升级：不是 HTTP 响应体，不能读 body，直接还给调用方。
                if (response.code == 101 ||
                    response.header("Upgrade")?.equals("websocket", ignoreCase = true) == true
                ) {
                    return response
                }

                if (response.code == 429 && isRetryableMethod(request.method)) {
                    val code = peekErrorCode(response)
                    val decision = RateLimitPolicy.decide429(
                        url = safeUrl,
                        code = code,
                        rateLimitRetryCount = rateLimitRetries,
                    )
                    when (decision) {
                        RateLimitPolicy.Decision.PassThrough -> return response
                        is RateLimitPolicy.Decision.RetryAfterDelay -> {
                            response.close()
                            rateLimitRetries++
                            NetworkOverlayState.enterRetrying429()
                            try {
                                sleepBackoff(decision.delayMs)
                            } finally {
                                NetworkOverlayState.exitRetrying429()
                            }
                            continue
                        }
                        RateLimitPolicy.Decision.ExhaustedShowTooltip -> {
                            NetworkOverlayState.showRateLimitTooltip("操作频繁，请稍后再试")
                            return response
                        }
                    }
                }

                // 413 请求体过大：全局提示一次（区分 NY1 签名体超 1 MiB 与通用 payload_too_large），不重试。
                if (response.code == 413) {
                    val msg = when (peekErrorCode(response)) {
                        ApiErrorCode.APP_SIGN_TOO_LARGE -> "文件过大（超过 1 MiB 限制），请压缩后重试"
                        else -> "文件或请求体过大，请压缩后重试"
                    }
                    NetworkOverlayState.showRateLimitTooltip(msg)
                    return response
                }

                // 5xx 重试（仅幂等方法，量按 RetryPolicy）；4xx 一律不重试。
                if (response.code in 500..599 &&
                    isRetryableMethod(request.method) &&
                    normalRetries < RetryPolicy.MAX_RETRIES &&
                    !chain.call().isCanceled()
                ) {
                    response.close()
                    normalRetries++
                    sleepBackoff(RetryPolicy.RETRY_DELAY_MS)
                    continue
                }

                return response
            }
        } finally {
            NetworkOverlayState.endForegroundIo(trackedIo)
        }
    }

    private fun shouldRetryNetworkFailure(
        chain: Interceptor.Chain,
        method: String,
        normalRetries: Int,
    ): Boolean {
        if (!isRetryableMethod(method)) return false
        if (normalRetries >= RetryPolicy.MAX_RETRIES) return false
        return !chain.call().isCanceled()
    }

    private fun isRetryableMethod(method: String): Boolean = when (method.uppercase()) {
        "GET", "HEAD", "OPTIONS" -> true
        else -> false
    }

    /** 退避等待；测试可覆盖（默认 Thread.sleep，仅占用调用方后台线程）。 */
    internal var sleepBackoff: (Long) -> Unit = { millis ->
        if (millis > 0) Thread.sleep(millis)
    }

    /** 从 429 响应体里窥一眼业务 code（`{"code":"rate_limited"}`），不消费 body。 */
    private fun peekErrorCode(response: Response): String? {
        val contentType = response.body?.contentType()
        if (contentType == null || !contentType.toString().contains("json", ignoreCase = true)) {
            return null
        }
        val text = runCatching {
            val copy = response.peekBody(64 * 1024)
            val buffer = Buffer()
            buffer.write(copy.source(), copy.contentLength().coerceAtLeast(0L))
            buffer.readByteString().utf8()
        }.getOrNull().orEmpty()
        if (text.isBlank()) return null
        return Regex("\"code\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1)
    }
}
