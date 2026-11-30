package com.nongyu.appplus.profile.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.nongyu.appplus.net.NetConfig
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.logic.ProfileLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * 头像图片拉取与两级缓存（内存 + 本地磁盘）。
 *
 * - 复用 [NetHolder.sharedOkHttpClient]，自动携带 NY1 签名与 Bearer 鉴权头；
 * - 后端返回的相对路径（如 `"/identity/avatars/default/3.png"`，底层由后端从 MinIO 流式读取下发）
 *   或外部绝对 URL 均统一经此加载为 [Bitmap]，供 `ProfileStem` 在第 1 颗圆形头像相框内渲染。
 */
object AvatarImageLoader {

    private val memoryCache = ConcurrentHashMap<String, Bitmap>()

    /**
     * 加载 [avatarUrl] 对应的位图；空地址或请求失败时返回 `null`。
     */
    suspend fun load(context: Context, avatarUrl: String?): Bitmap? {
        val fullUrl = ProfileLogic.resolveAvatarHttpUrl(avatarUrl, NetConfig.BASE_URL)
            ?: return null
        memoryCache[fullUrl]?.let { return it }

        return withContext(Dispatchers.IO) {
            memoryCache[fullUrl]?.let { return@withContext it }

            val cacheDir = File(context.applicationContext.cacheDir, "profile_avatars").apply {
                if (!exists()) mkdirs()
            }
            val diskFile = File(cacheDir, sha256Hex(fullUrl) + ".png")

            // 1) 先试本地磁盘缓存
            if (diskFile.exists() && diskFile.length() > 0L) {
                BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                    memoryCache[fullUrl] = bmp
                    return@withContext bmp
                }
            }

            // 2) 走共享 OkHttpClient（带 NY1 签名 + Bearer）从后端/MinIO 拉取图片字节
            runCatching {
                val client = NetHolder.sharedOkHttpClient(context.applicationContext)
                val req = Request.Builder().url(fullUrl).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val bytes = resp.body?.bytes() ?: return@runCatching null
                    if (bytes.isEmpty()) return@runCatching null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: return@runCatching null
                    runCatching { diskFile.writeBytes(bytes) }
                    memoryCache[fullUrl] = bmp
                    bmp
                }
            }.getOrNull()
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }
}
