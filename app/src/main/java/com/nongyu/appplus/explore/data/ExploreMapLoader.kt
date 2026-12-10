package com.nongyu.appplus.explore.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.nongyu.appplus.explore.logic.ExploreMapLogic
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.data.CampusLocationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

data class LoadedCampusMap(
    val bitmap: Bitmap,
    val maskCols: Int,
    val maskRows: Int,
    val occupiedMask: BooleanArray,
)

/**
 * 探索页校园底图加载器：
 * 1. 通过 [CampusLocationProvider] 识别当前校区（雅安 / 成都 / 都江堰 / 校外回落雅安）；
 * 2. 优先读取持久化目录 `filesDir/explore_maps/` 中已保存的底图，命中后不再重复请求服务器；
 * 3. 本地不存在时才请求 `GET /files/publish/map_model-{campus}.jpeg` 下载并永久保存到本地；
 * 4. 提取底图建筑轮廓掩码，使雷达选点只落在真实校区轮廓内。
 */
object ExploreMapLoader {

    private const val STORAGE_DIR_NAME = "explore_maps"
    private const val MASK_COLS = 24
    private const val MASK_ROWS = 12

    suspend fun loadOrFetch(context: Context): LoadedCampusMap? = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val path = resolvePublishPath(appCtx)
        val localFile = mapFile(appCtx, path)

        decodeFileSafely(localFile)?.let { cached ->
            return@withContext LoadedCampusMap(
                bitmap = cached,
                maskCols = MASK_COLS,
                maskRows = MASK_ROWS,
                occupiedMask = extractCampusMask(cached),
            )
        }

        val bytes = runCatching {
            val resp = NetHolder.publish(appCtx).getFile(path)
            if (resp.isSuccessful) resp.body()?.bytes() else null
        }.getOrNull() ?: return@withContext null

        if (bytes.isEmpty()) return@withContext null
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
        writeAtomically(localFile, bytes)
        LoadedCampusMap(
            bitmap = bmp,
            maskCols = MASK_COLS,
            maskRows = MASK_ROWS,
            occupiedMask = extractCampusMask(bmp),
        )
    }

    /**
     * 扫描底图像素亮度，标记存在建筑/道路线条的网格，并按列填充上下边界内部，
     * 保证选点落在校区轮廓内部而不飘到空白边距。
     */
    private fun extractCampusMask(bitmap: Bitmap): BooleanArray {
        val w = bitmap.width
        val h = bitmap.height
        val mask = BooleanArray(MASK_COLS * MASK_ROWS)
        if (w <= 0 || h <= 0) return mask

        val hasLine = BooleanArray(MASK_COLS * MASK_ROWS)
        for (r in 0 until MASK_ROWS) {
            val yStart = (r * h) / MASK_ROWS
            val yEnd = max(yStart + 1, ((r + 1) * h) / MASK_ROWS)
            val yStep = max(1, (yEnd - yStart) / 6)
            for (c in 0 until MASK_COLS) {
                val xStart = (c * w) / MASK_COLS
                val xEnd = max(xStart + 1, ((c + 1) * w) / MASK_COLS)
                val xStep = max(1, (xEnd - xStart) / 6)

                var brightCount = 0
                var y = yStart
                while (y < yEnd) {
                    var x = xStart
                    while (x < xEnd) {
                        val px = bitmap.getPixel(x, y)
                        val lum = max(Color.red(px), max(Color.green(px), Color.blue(px)))
                        if (lum > 52) brightCount++
                        x += xStep
                    }
                    y += yStep
                }
                if (brightCount >= 2) {
                    hasLine[r * MASK_COLS + c] = true
                }
            }
        }

        // 按列填充校区上下轮廓之间的内部网格
        for (c in 0 until MASK_COLS) {
            var minR = MASK_ROWS
            var maxR = -1
            for (r in 0 until MASK_ROWS) {
                if (hasLine[r * MASK_COLS + c]) {
                    if (r < minR) minR = r
                    if (r > maxR) maxR = r
                }
            }
            if (maxR >= minR) {
                for (r in minR..maxR) {
                    mask[r * MASK_COLS + c] = true
                }
            }
        }
        return mask
    }

    private fun resolvePublishPath(appCtx: Context): String {
        val campus = CampusLocationProvider.detectCampus(appCtx)
        return ExploreMapLogic.publishPathForCampus(campus)
    }

    private fun mapFile(appCtx: Context, publishPath: String): File {
        val dir = File(appCtx.filesDir, STORAGE_DIR_NAME)
        return File(dir, publishPath.replace('/', '_'))
    }

    private fun decodeFileSafely(file: File): Bitmap? {
        if (!file.isFile || file.length() <= 0L) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        runCatching {
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeBytes(bytes)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }
}
