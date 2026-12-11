package com.nongyu.appplus.explore.data

import android.content.Context
import android.net.Uri
import com.nongyu.appplus.explore.model.ExplorePostBoard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class ExplorePostDraft(
    val boardWire: String = ExplorePostBoard.COURTYARD.wireCode,
    val title: String = "",
    val body: String = "",
    val coverLocalPath: String? = null,
    val localImagePaths: List<String> = emptyList(),
    val detailValues: Map<String, String> = emptyMap(),
    val savedAtMs: Long = 0L,
)

/**
 * 发帖草稿本地持久化（保存在 `filesDir/explore_drafts/`，支持多张本地图片副本）。
 */
object ExplorePostDraftStore {

    private const val DRAFT_DIR = "explore_drafts"
    private const val IMAGES_DIR = "images"
    private const val DRAFT_FILE = "draft.json"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun load(context: Context): ExplorePostDraft? = withContext(Dispatchers.IO) {
        val file = File(File(context.applicationContext.filesDir, DRAFT_DIR), DRAFT_FILE)
        if (!file.isFile || file.length() <= 0L) return@withContext null
        runCatching { json.decodeFromString<ExplorePostDraft>(file.readText()) }.getOrNull()
    }

    suspend fun save(context: Context, draft: ExplorePostDraft): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.applicationContext.filesDir, DRAFT_DIR)
            dir.mkdirs()
            val file = File(dir, DRAFT_FILE)
            val tmp = File(dir, "$DRAFT_FILE.tmp")
            tmp.writeText(json.encodeToString(draft.copy(savedAtMs = System.currentTimeMillis())))
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        }.getOrDefault(false)
    }

    suspend fun copyPickedImageToLocal(context: Context, uri: Uri, prefix: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val appCtx = context.applicationContext
                val imgDir = File(File(appCtx.filesDir, DRAFT_DIR), IMAGES_DIR)
                imgDir.mkdirs()
                val target = File(imgDir, "${prefix}_${System.currentTimeMillis()}.jpg")
                appCtx.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching null
                if (target.length() > 0L) target.absolutePath else null
            }.getOrNull()
        }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.applicationContext.filesDir, DRAFT_DIR)
            File(dir, DRAFT_FILE).delete()
        }
    }
}
