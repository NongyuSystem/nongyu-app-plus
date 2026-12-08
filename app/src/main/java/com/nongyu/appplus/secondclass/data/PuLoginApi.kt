package com.nongyu.appplus.secondclass.data

import com.nongyu.appplus.net.core.NongyuLogger
import com.nongyu.appplus.secondclass.logic.PuLoginContract
import com.nongyu.appplus.secondclass.logic.PuLoginGateway
import com.nongyu.appplus.secondclass.model.PuLoginResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * i川农（PU）登录的真实实现：`POST /user/login/v1.0.0/snoLogin` 拿 `x-access-token`。
 *
 * ## 契约（2026-12-08 实网 + DEX 双向印证）
 * ```
 * POST https://jk.sicau.edu.cn/user/login/v1.0.0/snoLogin
 * Content-Type: application/x-www-form-urlencoded
 * loginName=<学号>&password=<二课密码>&sid=f1c97a0e81c24e98adb1ebdadca0699b
 * ```
 * 成功响应外层是 `code`(String) + `message` + `content`，**token 在 `content.loginInfo.token`**。
 *
 * ## 为什么用独立 OkHttpClient
 * 不复用 `NetHolder` 的 client：那个挂了农屿的 `Authorization` / `X-Nongyu-Signature`，
 * 发给 PU 平台既无意义也可能触发对方风控。PU 平台是公网直连，与教务/WebVPN 都无关。
 *
 * ## 安全边界
 * **绝不打印 password 与 token**；日志只写「成功/失败 + 错误码」。
 *
 * ## 线程
 * [login] 是同步阻塞的裸 OkHttp 调用，内部已切到 IO 线程。
 */
class PuLoginApi(
    private val logger: NongyuLogger = NongyuLogger.Noop,
) : PuLoginGateway {

    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun login(loginName: String, password: String): PuLoginGateway.Result =
        withContext(Dispatchers.IO) {
            val body = FormBody.Builder()
                .add(PuLoginContract.FIELD_LOGIN_NAME, loginName)
                .add(PuLoginContract.FIELD_PASSWORD, password)
                .add(PuLoginContract.FIELD_SID, PuLoginContract.SID)
                .build()

            val request = Request.Builder()
                .url(PuLoginContract.BASE_URL + PuLoginContract.LOGIN_PATH)
                .post(body)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .build()

            val raw = runCatching {
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext PuLoginGateway.Result.Failure(
                            "登录请求失败：HTTP ${resp.code}",
                        )
                    }
                    resp.body?.string().orEmpty()
                }
            }.getOrElse { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                return@withContext PuLoginGateway.Result.Failure(
                    "登录请求失败：${e::class.simpleName ?: "网络异常"}",
                )
            }

            val parsed = runCatching {
                json.decodeFromString(PuLoginResponse.serializer(), raw)
            }.getOrNull()

            if (parsed == null) {
                // 响应不是预期 JSON：只记长度，不记内容（可能含敏感信息）
                logger.log(NongyuLogger.Level.INFO, "i川农登录响应无法解析，len=${raw.length}", null)
                return@withContext PuLoginGateway.Result.Failure("登录响应格式异常")
            }

            // ⚠️ code 是字符串，成功值是 "0"——不能用整数比较
            if (parsed.code != PuLoginContract.SUCCESS_CODE) {
                logger.log(
                    NongyuLogger.Level.INFO,
                    "i川农登录失败 code=${parsed.code}",
                    null,
                )
                return@withContext PuLoginGateway.Result.Failure(
                    PuLoginContract.messageForCode(parsed.code, parsed.message),
                )
            }

            val token = parsed.content?.loginInfo?.token?.takeIf { it.isNotBlank() }
                ?: return@withContext PuLoginGateway.Result.Failure(
                    "登录成功但未返回访问令牌，请联系管理员",
                )

            logger.log(NongyuLogger.Level.INFO, "i川农登录成功", null)
            PuLoginGateway.Result.Success(token)
        }

    private companion object {
        const val TIMEOUT_SECONDS = 20L
    }
}
