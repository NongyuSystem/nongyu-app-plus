package com.nongyu.appplus.shell.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.island.logic.AllPageSearchCatalog
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.api.TrackApi
import com.nongyu.appplus.net.api.TrackEventDto
import com.nongyu.appplus.net.api.TrackReportRequestDto
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.shell.logic.PageUsageStats
import com.nongyu.appplus.shell.logic.UsageHabitSnapshot
import com.nongyu.appplus.shell.logic.UsageHabitTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID

/**
 * 用户使用习惯本地持久化与定期上报宿主。
 *
 * - 记录打开频率与停留时间至 `SharedPreferences("nongyu_usage_habits")`；
 * - 复用后端既有的 `POST /track/events` 埋点接口定期批量上报（需已登录）；
 * - 对外暴露响应式的 [topFourPages]（最多 4 个最常用且存在于搜索目录内的真实页面）。
 */
object UsageHabitStore {
    private const val TAG = "UsageHabitStore"
    private const val PREF_NAME = "nongyu_usage_habits"
    private const val KEY_SNAPSHOT = "snapshot_json"
    private const val KEY_LAST_UPLOAD_MS = "last_upload_ms"
    const val UPLOAD_INTERVAL_MS = 60_000L
    const val UPLOAD_BATCH_TRIGGER = 10

    private val lock = Any()
    private var prefs: SharedPreferences? = null
    private var appContext: Context? = null
    private var tracker: UsageHabitTracker? = null
    private var trackApi: TrackApi? = null

    private val _topFourPages = mutableStateOf<List<PageUsageStats>>(emptyList())
    val topFourPages: State<List<PageUsageStats>> get() = _topFourPages

    private val searchablePageIds: Set<String> by lazy {
        AllPageSearchCatalog.items.map { it.pageId }.toSet()
    }

    /** 绑定 Application Context 并恢复本地习惯快照（幂等）。 */
    fun attach(context: Context) {
        synchronized(lock) {
            if (prefs != null) return
            val ctx = context.applicationContext
            appContext = ctx
            val sp = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs = sp
            val restored = runCatching {
                val raw = sp.getString(KEY_SNAPSHOT, null)
                if (raw.isNullOrBlank()) {
                    UsageHabitSnapshot()
                } else {
                    NetJson.instance.decodeFromString<UsageHabitSnapshot>(raw)
                }
            }.getOrElse { UsageHabitSnapshot() }
            tracker = UsageHabitTracker(
                sessionId = UUID.randomUUID().toString(),
                idGenerator = { UUID.randomUUID().toString() },
                initialSnapshot = restored,
            )
            refreshTopFourLocked()
        }
    }

    /** 由 [com.nongyu.appplus.shell.state.CurrentPageHolder] 在页面变化时自动回调。 */
    fun onPageChanged(pageId: String, nowMs: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            val t = tracker ?: return
            t.onPageTransition(pageId, nowMs)
            persistLocked(t)
            refreshTopFourLocked()
        }
    }

    /** 定期批量上报待上传事件至后端 `POST /track/events`（失败时保留队列，不抛异常）。 */
    suspend fun uploadPendingIfDue(
        force: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = withContext(Dispatchers.IO) {
        val batch = synchronized(lock) {
            val t = tracker ?: return@withContext false
            val sp = prefs ?: return@withContext false
            t.flushActiveDwell(nowMs)
            persistLocked(t)
            refreshTopFourLocked()

            val pending = t.pendingCount()
            if (pending == 0) return@withContext false
            val lastUpload = sp.getLong(KEY_LAST_UPLOAD_MS, 0L)
            val due = force || pending >= UPLOAD_BATCH_TRIGGER || (nowMs - lastUpload) >= UPLOAD_INTERVAL_MS
            if (!due) return@withContext false
            t.peekBatch(UsageHabitTracker.BACKEND_MAX_BATCH)
        }
        if (batch.isEmpty()) return@withContext false

        val ctx = appContext ?: return@withContext false
        val sessionToken = runCatching {
            NetHolder.sessionStore(ctx).readToken()
        }.getOrNull()
        if (sessionToken.isNullOrBlank()) return@withContext false

        val api = synchronized(lock) {
            trackApi ?: NetHolder.retrofitFor(ctx).create(TrackApi::class.java).also {
                trackApi = it
            }
        }

        val dtoEvents = batch.map { ev ->
            val props = mutableMapOf<String, kotlinx.serialization.json.JsonElement>(
                "durationMs" to JsonPrimitive(ev.durationMs),
            )
            if (ev.prevPage.isNotBlank()) {
                props["prevPage"] = JsonPrimitive(ev.prevPage)
            }
            TrackEventDto(
                eventId = ev.eventId,
                eventType = ev.eventType,
                eventName = ev.eventName,
                clientTsMs = ev.clientTsMs,
                sessionId = ev.sessionId,
                appVersion = BuildConfig.VERSION_NAME,
                platform = "android",
                props = props,
            )
        }

        val ok = runCatching {
            val resp = api.reportEvents(TrackReportRequestDto(events = dtoEvents))
            if (resp.isSuccessful) {
                val body = resp.body()
                Log.i(
                    TAG,
                    "track uploaded: count=${batch.size} accepted=${body?.accepted ?: 0} dropped=${body?.dropped ?: 0}",
                )
                true
            } else {
                Log.w(TAG, "track upload failed: http=${resp.code()}")
                false
            }
        }.getOrElse { e ->
            Log.w(TAG, "track upload error: ${e.message}")
            false
        }

        if (ok) {
            synchronized(lock) {
                val t = tracker ?: return@synchronized
                t.ackUploaded(batch.map { it.eventId }.toSet())
                prefs?.edit()?.putLong(KEY_LAST_UPLOAD_MS, nowMs)?.apply()
                persistLocked(t)
            }
        }
        ok
    }

    private fun refreshTopFourLocked() {
        val t = tracker ?: return
        _topFourPages.value = t.topFrequentPages(
            limit = UsageHabitTracker.DEFAULT_TOP_LIMIT,
            allowed = searchablePageIds,
        )
    }

    private fun persistLocked(t: UsageHabitTracker) {
        val sp = prefs ?: return
        runCatching {
            val encoded = NetJson.instance.encodeToString(t.snapshot())
            sp.edit().putString(KEY_SNAPSHOT, encoded).apply()
        }
    }
}
