package com.nongyu.appplus.shell.logic

import kotlinx.serialization.Serializable

/**
 * 单个页面的本地使用习惯统计（纯 Kotlin，无 Android / Compose 依赖）。
 */
@Serializable
data class PageUsageStats(
    val pageId: String,
    val openCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val lastOpenedAtMs: Long = 0L,
)

/**
 * 待上报到 `POST /track/events` 的单条页面浏览埋点记录。
 */
@Serializable
data class PendingTrackEvent(
    val eventId: String,
    val eventType: String,
    val eventName: String,
    val clientTsMs: Long,
    val sessionId: String,
    val prevPage: String = "",
    val durationMs: Long = 0L,
)

/**
 * 用户使用习惯状态快照（用于本地持久化）。
 */
@Serializable
data class UsageHabitSnapshot(
    val stats: Map<String, PageUsageStats> = emptyMap(),
    val pendingEvents: List<PendingTrackEvent> = emptyList(),
)

/**
 * 用户页面使用习惯记录与「常用 4 个页面」纯逻辑计算器。
 *
 * 指标：
 * - 打开频率（`openCount`）
 * - 停留时间（`totalDurationMs`）
 *
 * 综合评分公式：`score = openCount + (totalDurationMs / 30_000.0)`
 * （每有效停留 30 秒等价于多打开 1 次，兼顾高频短查与深度停留）。
 */
class UsageHabitTracker(
    private val sessionId: String,
    private val idGenerator: () -> String,
    initialSnapshot: UsageHabitSnapshot = UsageHabitSnapshot(),
    private val maxPendingEvents: Int = MAX_PENDING_EVENTS,
    private val minDwellMs: Long = MIN_DWELL_MS,
) {
    private val statsMap: MutableMap<String, PageUsageStats> = initialSnapshot.stats.toMutableMap()
    private val queue: ArrayDeque<PendingTrackEvent> = ArrayDeque(initialSnapshot.pendingEvents)

    private var activePageId: String? = null
    private var activeEnterTsMs: Long = -1L

    /** 当前活跃页面。 */
    fun currentActivePage(): String? = activePageId

    /**
     * 记录一次页面切换。
     *
     * - 自动结算上一页面的停留时间并入队 `screen_view` 埋点（含 `durationMs`）；
     * - 为新页面累加打开次数 `openCount`；
     * - 忽略登录、星云球、弹窗、引导与临时搜索蒙版等非业务页面。
     */
    fun onPageTransition(rawPageId: String, nowMs: Long) {
        val nextPage = rawPageId.trim()
        val prev = activePageId
        if (prev == nextPage) return

        // 1. 结算上一页面的停留时间
        if (prev != null && activeEnterTsMs >= 0L) {
            val dwellMs = (nowMs - activeEnterTsMs).coerceAtLeast(0L)
            if (dwellMs >= minDwellMs) {
                val oldStats = statsMap[prev] ?: PageUsageStats(pageId = prev)
                statsMap[prev] = oldStats.copy(
                    totalDurationMs = oldStats.totalDurationMs + dwellMs,
                )
                enqueue(
                    PendingTrackEvent(
                        eventId = idGenerator(),
                        eventType = EVENT_TYPE_SCREEN_VIEW,
                        eventName = prev,
                        clientTsMs = nowMs,
                        sessionId = sessionId,
                        prevPage = "",
                        durationMs = dwellMs,
                    ),
                )
            }
        }

        // 2. 记录新页面打开频率
        if (shouldTrackPage(nextPage)) {
            val oldNext = statsMap[nextPage] ?: PageUsageStats(pageId = nextPage)
            statsMap[nextPage] = oldNext.copy(
                openCount = oldNext.openCount + 1,
                lastOpenedAtMs = nowMs,
            )
            activePageId = nextPage
            activeEnterTsMs = nowMs
        } else {
            activePageId = null
            activeEnterTsMs = -1L
        }
    }

    /**
     * App 退到后台或主动上报前，结算当前正在停留页面的时长（不额外增加打开次数）。
     */
    fun flushActiveDwell(nowMs: Long) {
        val active = activePageId ?: return
        if (activeEnterTsMs < 0L) return
        val dwellMs = (nowMs - activeEnterTsMs).coerceAtLeast(0L)
        if (dwellMs >= minDwellMs) {
            val oldStats = statsMap[active] ?: PageUsageStats(pageId = active)
            statsMap[active] = oldStats.copy(
                totalDurationMs = oldStats.totalDurationMs + dwellMs,
            )
            enqueue(
                PendingTrackEvent(
                    eventId = idGenerator(),
                    eventType = EVENT_TYPE_SCREEN_VIEW,
                    eventName = active,
                    clientTsMs = nowMs,
                    sessionId = sessionId,
                    durationMs = dwellMs,
                ),
            )
            activeEnterTsMs = nowMs
        }
    }

    /** 取出最多 [maxBatch] 条待上报事件（不移除，上传成功后再调用 [ackUploaded]）。 */
    fun peekBatch(maxBatch: Int = BACKEND_MAX_BATCH): List<PendingTrackEvent> =
        queue.take(maxBatch.coerceIn(1, BACKEND_MAX_BATCH))

    /** 确认一批事件已成功上报并从队列中移除。 */
    fun ackUploaded(eventIds: Set<String>) {
        if (eventIds.isEmpty()) return
        queue.removeAll { it.eventId in eventIds }
    }

    fun pendingCount(): Int = queue.size

    fun allStats(): Map<String, PageUsageStats> = statsMap.toMap()

    /**
     * 选出最常用的 [limit] 个页面（默认 4 个）。
     *
     * 综合考虑打开频率与累计停留时间，自动剔除不适合作为快捷入口的根壳/临时页。
     */
    fun topFrequentPages(
        limit: Int = DEFAULT_TOP_LIMIT,
        excluded: Set<String> = DEFAULT_EXCLUDED_FROM_TOP,
        allowed: Set<String>? = null,
    ): List<PageUsageStats> {
        if (limit <= 0) return emptyList()
        return statsMap.values
            .asSequence()
            .filter { it.openCount > 0 }
            .filter { it.pageId !in excluded }
            .filter { allowed == null || it.pageId in allowed }
            .sortedWith(
                compareByDescending<PageUsageStats> { scoreOf(it) }
                    .thenByDescending { it.lastOpenedAtMs },
            )
            .take(limit)
            .toList()
    }

    fun snapshot(): UsageHabitSnapshot = UsageHabitSnapshot(
        stats = statsMap.toMap(),
        pendingEvents = queue.toList(),
    )

    private fun enqueue(event: PendingTrackEvent) {
        if (queue.size >= maxPendingEvents) {
            queue.removeFirst()
        }
        queue.addLast(event)
    }

    companion object {
        const val EVENT_TYPE_SCREEN_VIEW = "screen_view"
        const val BACKEND_MAX_BATCH = 100
        const val MAX_PENDING_EVENTS = 200
        const val MIN_DWELL_MS = 500L
        const val DEFAULT_TOP_LIMIT = 4

        val DEFAULT_EXCLUDED_FROM_TOP: Set<String> = setOf(
            "all",
            "all:search",
            "island",
        )

        fun scoreOf(stats: PageUsageStats): Double =
            stats.openCount.toDouble() + (stats.totalDurationMs / 30_000.0)

        fun shouldTrackPage(pageId: String): Boolean {
            if (pageId.isBlank()) return false
            if (pageId.contains("@dialog:")) return false
            if (pageId.contains("@guide:")) return false
            if (pageId.startsWith("login:")) return false
            if (pageId.startsWith("orb:")) return false
            if (pageId == "all:search") return false
            return true
        }
    }
}
