package com.nongyu.appplus.profile.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.nongyu.appplus.net.NetConfig
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.logic.ProfileLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

/**
 * 图片拉取与两级缓存（有上限 LruCache + 本地磁盘原图）。
 *
 * - 复用 [NetHolder.sharedOkHttpClient]，自动携带 NY1 签名与 Bearer 鉴权头；
 * - 磁盘始终保存原始字节，内存按 `fullUrl#maxPx` 分档缓存并经 [ProfileLogic.computeInSampleSize]
 *   降采样解码，避免聊天列表/帖子附件/发帖预览将多 MB 原图常驻内存引发 OOM。
 */
object AvatarImageLoader {

    /** 头像默认长边像素上限。 */
    const val DEFAULT_AVATAR_MAX_PX = 256

    /** 聊天消息气泡缩略图长边像素上限。 */
    const val CHAT_THUMB_MAX_PX = 512

    /** 帖子附件卡片缩略图长边像素上限。 */
    const val POST_ATTACHMENT_MAX_PX = 960

    /** 个人页 / 用户详情封面图长边像素上限。 */
    const val COVER_MAX_PX = 1080

    /** 全屏预览图长边像素上限。 */
    const val FULL_PREVIEW_MAX_PX = 1600

    private val maxCacheBytes: Int = minOf(
        (Runtime.getRuntime().maxMemory() / 8L).coerceAtLeast(4L * 1024L * 1024L).toInt(),
        24 * 1024 * 1024,
    )

    private val memoryCache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    /**
     * 按 [maxPx] 降采样解码本地图片文件；文件不存在或解码失败返回 `null`。
     */
    fun decodeSampledFile(path: String, maxPx: Int = DEFAULT_AVATAR_MAX_PX): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = ProfileLogic.computeInSampleSize(bounds.outWidth, bounds.outHeight, maxPx)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()
    }

    /**
     * 按 [maxPx] 降采样解码内存图片字节；数据无效返回 `null`。
     */
    fun decodeSampledBytes(bytes: ByteArray, maxPx: Int = DEFAULT_AVATAR_MAX_PX): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val sample = ProfileLogic.computeInSampleSize(bounds.outWidth, bounds.outHeight, maxPx)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull()
    }

    /**
     * 加载 [avatarUrl] 对应的位图；空地址或请求失败时返回 `null`。
     *
     * @param maxPx 内存解码长边上限（默认 [DEFAULT_AVATAR_MAX_PX]）；同一 URL 不同档位共用磁盘原图。
     */
    suspend fun load(
        context: Context,
        avatarUrl: String?,
        maxPx: Int = DEFAULT_AVATAR_MAX_PX,
    ): Bitmap? {
        val fullUrl = ProfileLogic.resolveAvatarHttpUrl(avatarUrl, NetConfig.BASE_URL)
            ?: return null
        val cacheKey = "$fullUrl#$maxPx"
        memoryCache.get(cacheKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            memoryCache.get(cacheKey)?.let { return@withContext it }

            val cacheDir = File(context.applicationContext.cacheDir, "profile_avatars").apply {
                if (!exists()) mkdirs()
            }
            val diskFile = File(cacheDir, sha256Hex(fullUrl) + ".png")

            // 1) 先试本地磁盘缓存（存的是原图字节，按本次 maxPx 降采样解码）
            if (diskFile.exists() && diskFile.length() > 0L) {
                decodeSampledFile(diskFile.absolutePath, maxPx)?.let { bmp ->
                    memoryCache.put(cacheKey, bmp)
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
                    val bmp = decodeSampledBytes(bytes, maxPx)
                        ?: return@runCatching null
                    runCatching { diskFile.writeBytes(bytes) }
                    memoryCache.put(cacheKey, bmp)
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
