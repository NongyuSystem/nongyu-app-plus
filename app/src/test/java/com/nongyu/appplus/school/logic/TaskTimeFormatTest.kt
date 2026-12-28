package com.nongyu.appplus.school.logic

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class TaskTimeFormatTest {

    @Test
    fun `带偏移的截止时间按目标时区格式化`() {
        assertEquals(
            "2026-12-31 23:59",
            TaskTimeFormat.format("2026-12-31T23:59:00+08:00", ZoneOffset.ofHours(8)),
        )
    }

    @Test
    fun `UTC 的同步时间转换为东八区`() {
        assertEquals(
            "2026-12-28 14:01",
            TaskTimeFormat.format("2026-12-28T06:01:36Z", ZoneOffset.ofHours(8)),
        )
    }

    @Test
    fun `空值与非法值原样返回`() {
        assertEquals("", TaskTimeFormat.format(null))
        assertEquals("", TaskTimeFormat.format("  "))
        assertEquals("not-a-date", TaskTimeFormat.format("not-a-date"))
    }
}
