package com.nongyu.appplus.update.data

import android.content.Context
import android.util.Log
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.update.logic.ResumePolicy
import com.nongyu.appplus.update.model.ApkArtifact
import com.nongyu.appplus.update.model.RangeDecision
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest

/**
 * 安装包下载器：**流式写盘 + 断点续传 + 完整性校验**。
 *
 * ## 与皮肤包下载器的关键差异
 * 皮肤包用 `bytes()` 把整包读进内存（几十 KB，可接受）。
 * APK 可达数十 MB 到 300 MiB，**绝不能**进内存：这里一律
 * `ResponseBody.byteStream()` + 分块写 `FileOutputStream`，边下边算 sha256。
 *
 * ## 落盘策略
 * - 下载中写 `{versionCode}.apk.part`（残片）；
 * - 校验通过后 rename 成 `{versionCode}.apk`；
 * - 校验失败**删除残片**，绝不把坏文件交给安装器。
 *
 * ## 为什么不用 ReleaseApi 的 `latestPack`
 * 那个方法不带 Range 参数。续传需要动态 `Range` 头，所以这里直接用
 * OkHttp（复用 `NetHolder` 的同一套拦截器，NY1 签名与 Bearer 都照常生效）。
 *
 * @param dir 下载目录（`filesDir/update`，需与 FileProvider 的 `<paths>` 一致）
 */
class ApkDownloader(
    private val context: Context,
    private val dir: File,
    private val log: (String) -> Unit = { Log.i(TAG, it) },
) {

    /** 一次下载的结果。 */
    sealed interface Outcome {
        data class Success(val artifact: ApkArtifact, val file: File) : Outcome
        data class Failed(val reason: String, val retryable: Boolean) : Outcome
        data object Cancelled : Outcome
    }

    fun partFile(versionCode: Long): File = File(dir, "$versionCode.apk.part")

    fun apkFile(versionCode: Long): File = File(dir, "$versionCode.apk")

    /**
     * 下载并校验一个版本。
     *
     * 永不抛异常（协程取消除外）：失败一律转成 [Outcome.Failed]。
     *
     * @param expectedSha256 服务端声明的整包 sha256（小写 hex），空串表示不校验摘要
     * @param expectedSize 服务端声明的字节数，0 表示未知
     * @param onProgress (已下载, 总长)，每写一块回调一次
     */
    suspend fun download(
        versionCode: Long,
        expectedSha256: String,
        expectedSize: Long,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): Outcome {
        dir.mkdirs()
        val part = partFile(versionCode)
        val target = apkFile(versionCode)

        // 已有成品且长度吻合：直接复用（同一版本不可变，见契约 §3.2）
        if (target.isFile && expectedSize > 0L && target.length() == expectedSize) {
            log("已存在成品 ${target.name}（${target.length()} B），直接复用")
            return Outcome.Success(
                ApkArtifact(versionCode, expectedSha256, target.length()),
                target,
            )
        }

        var attempt = 0
        while (true) {
            attempt++
            val result = tryOnce(versionCode, part, expectedSha256, expectedSize, onProgress)
            when (result) {
                is Outcome.Success -> {
                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) {
                        return Outcome.Failed("重命名失败：${part.name} → ${target.name}", retryable = false)
                    }
                    return Outcome.Success(result.artifact.copy(size = target.length()), target)
                }
                is Outcome.Failed -> {
                    if (!result.retryable || attempt > ResumePolicy.MAX_RETRIES) return result
                    val wait = ResumePolicy.backoffMillis(attempt)
                    log("第 $attempt 次失败（${result.reason}），${wait}ms 后重试")
                    delay(wait)
                }
                Outcome.Cancelled -> return Outcome.Cancelled
            }
        }
    }

    /** 一次下载尝试。 */
    private suspend fun tryOnce(
        versionCode: Long,
        part: File,
        expectedSha256: String,
        expectedSize: Long,
        onProgress: (Long, Long) -> Unit,
    ): Outcome {
        val localBytes = if (part.isFile) part.length() else 0L
        val rangeHeader = ResumePolicy.rangeHeader(localBytes, expectedSize)

        val resp = try {
            UpdateHttp.fetchPack(
                context = context,
                applicationId = BuildConfig.APPLICATION_ID,
                versionCode = versionCode,
                rangeHeader = rangeHeader,
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            return Outcome.Failed("网络异常：${t.message}", retryable = true)
        }

        resp.use { r ->
            val body = r.body
            // 416 需要走 decide 分支，不能当普通失败
            if (!r.isSuccessful && r.code != 416) {
                return Outcome.Failed(
                    "下载失败（HTTP ${r.code}）",
                    retryable = ResumePolicy.isRetryable(r.code),
                )
            }

            val contentRange = r.header("Content-Range")
            val decision = ResumePolicy.decide(
                status = r.code,
                contentRange = contentRange,
                localBytes = localBytes,
                totalBytes = expectedSize,
            )
            when (decision) {
                is RangeDecision.Failed ->
                    return Outcome.Failed(decision.reason, retryable = false)
                RangeDecision.DiscardAndRestart -> {
                    part.delete()
                    return Outcome.Failed("残片越界，已丢弃重下", retryable = true)
                }
                else -> Unit
            }

            val append = decision == RangeDecision.Append && localBytes > 0L
            val total = if (expectedSize > 0L) expectedSize else (body?.contentLength() ?: 0L)
            return writeStream(body?.byteStream(), part, versionCode, append, total, expectedSha256, onProgress)
        }
    }

    /** 把流写进残片，边写边算 sha256；完成后校验长度与摘要。 */
    private fun writeStream(
        input: InputStream?,
        part: File,
        versionCode: Long,
        append: Boolean,
        total: Long,
        expectedSha256: String,
        onProgress: (Long, Long) -> Unit,
    ): Outcome {
        if (input == null) return Outcome.Failed("响应没有 body", retryable = true)

        val digest = MessageDigest.getInstance("SHA-256")
        var written = 0L

        // 追加模式：先把已有残片喂进 digest，保证最终摘要是整包的
        if (append && part.isFile) {
            part.inputStream().use { existing ->
                val buf = ByteArray(BUFFER)
                while (true) {
                    val n = existing.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                    written += n
                }
            }
        } else {
            part.delete()
        }

        try {
            FileOutputStream(part, append).use { out ->
                input.use { ins ->
                    val buf = ByteArray(BUFFER)
                    while (true) {
                        val n = ins.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        written += n
                        onProgress(written, total)
                    }
                }
                out.flush()
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            // 写盘中断：残片保留，下次续传
            return Outcome.Failed("写入失败：${t.message}", retryable = true)
        }

        if (total > 0L && written != total) {
            return Outcome.Failed("长度不符（收到 $written，期望 $total）", retryable = true)
        }

        if (expectedSha256.isNotBlank()) {
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                part.delete()
                return Outcome.Failed(
                    "sha256 不符（期望 ${expectedSha256.take(12)}…，实际 ${actual.take(12)}…）",
                    retryable = false,
                )
            }
        }

        return Outcome.Success(
            ApkArtifact(versionCode = versionCode, sha256 = expectedSha256, size = written),
            part,
        )
    }

    companion object {
        private const val TAG = "NongyuUpdate"
        private const val BUFFER = 64 * 1024
    }
}
