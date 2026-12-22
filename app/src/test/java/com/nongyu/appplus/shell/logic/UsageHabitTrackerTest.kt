package com.nongyu.appplus.shell.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageHabitTrackerTest {

    private fun newTracker(initial: UsageHabitSnapshot = UsageHabitSnapshot()): UsageHabitTracker {
        var seq = 0
        return UsageHabitTracker(
            sessionId = "sess-test",
            idGenerator = { "ev-${++seq}" },
            initialSnapshot = initial,
        )
    }

    @Test
    fun `records open count and dwell time on transitions`() {
        val tracker = newTracker()
        tracker.onPageTransition("timetable", nowMs = 1_000L)
        tracker.onPageTransition("second_class", nowMs = 11_000L)
        tracker.onPageTransition("timetable", nowMs = 26_000L)
        tracker.flushActiveDwell(nowMs = 31_000L)

        val stats = tracker.allStats()
        assertEquals(2, stats["timetable"]?.openCount)
        assertEquals(15_000L, stats["timetable"]?.totalDurationMs)
        assertEquals(1, stats["second_class"]?.openCount)
        assertEquals(15_000L, stats["second_class"]?.totalDurationMs)
        assertEquals(3, tracker.pendingCount())
    }

    @Test
    fun `ignores login search dialog orb and guide pages`() {
        val tracker = newTracker()
        tracker.onPageTransition("login:campus:password", nowMs = 1_000L)
        tracker.onPageTransition("all:search", nowMs = 5_000L)
        tracker.onPageTransition("orb:input", nowMs = 8_000L)
        tracker.onPageTransition("profile@dialog:logout", nowMs = 12_000L)
        tracker.onPageTransition("timetable@guide:intro", nowMs = 15_000L)

        assertTrue(tracker.allStats().isEmpty())
        assertEquals(0, tracker.pendingCount())
    }

    @Test
    fun `topFrequentPages ranks by frequency and dwell time and returns at most 4`() {
        val tracker = newTracker()
        // 5 different functional pages
        tracker.onPageTransition("timetable", nowMs = 0L)
        tracker.onPageTransition("second_class", nowMs = 120_000L) // timetable: 1 open + 120s (score=5.0)
        tracker.onPageTransition("academic", nowMs = 125_000L)     // second_class: 1 open + 5s
        tracker.onPageTransition("explore", nowMs = 126_000L)
        tracker.onPageTransition("profile", nowMs = 127_000L)
        tracker.onPageTransition("second_class", nowMs = 128_000L)
        tracker.onPageTransition("academic", nowMs = 129_000L)
        tracker.onPageTransition("second_class", nowMs = 130_000L) // second_class: 3 opens
        tracker.onPageTransition("all", nowMs = 131_000L)          // excluded from top 4

        val top4 = tracker.topFrequentPages(limit = 4)
        assertEquals(4, top4.size)
        assertEquals("timetable", top4[0].pageId)
        assertEquals("second_class", top4[1].pageId)
        assertTrue(top4.none { it.pageId == "all" })
    }

    @Test
    fun `peekBatch caps at 100 and ackUploaded removes only acked items`() {
        val tracker = newTracker()
        var now = 0L
        repeat(120) { i ->
            val p = if (i % 2 == 0) "timetable" else "explore"
            tracker.onPageTransition(p, nowMs = now)
            now += 2_000L
        }
        val batch = tracker.peekBatch(maxBatch = 100)
        assertEquals(100, batch.size)
        tracker.ackUploaded(batch.map { it.eventId }.toSet())
        assertEquals(19, tracker.pendingCount())
    }
}
