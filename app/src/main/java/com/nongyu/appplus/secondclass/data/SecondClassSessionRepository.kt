package com.nongyu.appplus.secondclass.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.PuTokenSubmitRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 把 i川农（PU）`x-access-token` 交给后端保管的仓储。
 *
 * ## 只做「交 token」这一件事（照 WebVpnSessionRepository）
 * 后端 `POST /school/secondclass-session` 收 `{"token":"..."}`，按 userID 加密保管，
 * 之后代客户端取二课数据。查询端点只回 `present`/`expiresAt`，**永不回显 token 值**，
 * 所以这里没有「把 token 取回来」的方法 —— token 在客户端**只进不出**。
 *
 * ## 为什么 token 不落客户端
 * 与 WebVPN 票同一安全边界：token 只在内存参数里流动，不落盘、不进 SharedPreferences、
 * 不进埋点；失败信息只带 HTTP 状态码，**绝不带 token 或 errorBody**。
 *
 * ## 后端端点状态
 * 端点由维护者另行安排实现。端点未上线时 [submit] 会返回失败（HTTP 404），
 * 调用方应把它当作「暂时无法托管」而不是崩溃——UI 只提示、不阻断其它功能。
 */
class SecondClassSessionRepository(
    private val context: Context,
) {

    /** 提交结果。 */
    sealed interface SubmitResult {
        data class Success(val expiresAt: String?) : SubmitResult
        data class Failure(val message: String) : SubmitResult
    }

    /**
     * 把 PU token 提交给后端保管。
     *
     * @param token `x-access-token` 的值。**调用方不要把它记到任何日志里。**
     */
    suspend fun submit(token: String): SubmitResult = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            return@withContext SubmitResult.Failure("i川农 token 为空，请重新登录")
        }
        val result = runCatching {
            val api = NetHolder.secondClassSession(context.applicationContext)
            val response = api.submit(PuTokenSubmitRequest(token = token.trim()))
            if (response.isSuccessful) {
                cacheIsHeld(true)
                SubmitResult.Success(response.body()?.expiresAt)
            } else {
                // 只带状态码，绝不带 errorBody（可能回显请求上下文）
                SubmitResult.Failure(messageForHttp(response.code()))
            }
        }
        result.getOrElse { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            SubmitResult.Failure("提交 i川农 token 失败：${e::class.simpleName ?: "网络异常"}")
        }
    }

    /**
     * 后端是否已保管 token（`present=true`）。
     *
     * 使用全局短 TTL 缓存（30s）+ Mutex 单飞去重，避免进入活动详情页时
     * `actDetail` / `actMemberList` / `actEvalList` / `actTriviaList` 并发发出 4 次请求触发后端 429。
     */
    suspend fun isHeld(forceRefresh: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            cachedHeld?.let { value ->
                if (now - cachedHeldAtMs < HELD_CACHE_TTL_MS) return@withContext value
            }
        }
        heldMutex.withLock {
            val recheckNow = System.currentTimeMillis()
            if (!forceRefresh) {
                cachedHeld?.let { value ->
                    if (recheckNow - cachedHeldAtMs < HELD_CACHE_TTL_MS) return@withLock value
                }
            }
            val response = runCatching {
                NetHolder.secondClassSession(context.applicationContext).status()
            }.getOrNull() ?: return@withLock (cachedHeld ?: false)

            if (response.code() == 429) {
                // 被限流不代表 token 失效，保留已知状态，避免误弹 i川农重登弹窗
                return@withLock (cachedHeld ?: true)
            }
            val present = response.isSuccessful && response.body()?.present == true
            if (response.isSuccessful) {
                cacheIsHeld(present)
            } else if (response.code() == 401) {
                cacheIsHeld(false)
            }
            present
        }
    }

    /** 清除后端保管的 token（登出 / token 失效）。 */
    suspend fun clear(): Boolean = withContext(Dispatchers.IO) {
        val ok = runCatching {
            val api = NetHolder.secondClassSession(context.applicationContext)
            api.clear().isSuccessful
        }.getOrDefault(false)
        if (ok) cacheIsHeld(false)
        ok
    }

    private companion object {
        const val HELD_CACHE_TTL_MS = 30_000L
        val heldMutex = Mutex()
        @Volatile var cachedHeld: Boolean? = null
        @Volatile var cachedHeldAtMs: Long = 0L

        fun cacheIsHeld(value: Boolean) {
            cachedHeld = value
            cachedHeldAtMs = System.currentTimeMillis()
        }

        /**
         * 后端错误码 → 用户可读文案（对齐 `putokenhandler.writePUTokenError`）。
         *
         * | HTTP | 后端 code | 含义 |
         * | --- | --- | --- |
         * | 503 | `cache_unavailable` | 该部署未启用 token 托管 |
         * | 401 | `unauthorized` | 会话失效，需重新登录农屿 |
         * | 400 | `bad_request` | token 形态不合法 |
         */
        fun messageForHttp(code: Int): String = when (code) {
            503 -> "服务器未启用 i川农 token 托管，请联系管理员"
            401 -> "登录状态已失效，请重新登录农屿"
            400 -> "i川农 token 格式不合法，请重新登录 i川农"
            else -> "提交 i川农 token 失败：HTTP $code"
        }
    }
}
