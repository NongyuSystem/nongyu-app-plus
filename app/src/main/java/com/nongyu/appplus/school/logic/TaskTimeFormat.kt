package com.nongyu.appplus.school.logic

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 任务板时间展示格式化（纯 JVM）。
 *
 * 后端返回 RFC3339 字符串（如 `2026-12-31T23:59:00+08:00`、`2026-12-28T06:01:36Z`），
 * UI 不应把带 `T` / 时区偏移的原始串直接给用户看。
 */
object TaskTimeFormat {

    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    /**
     * 把 RFC3339 时间格式化为 `yyyy-MM-dd HH:mm`（转换到 [zone]）。
     *
     * 空串返回空串；无法解析时原样返回（不吞掉后端异常值，便于排查）。
     */
    fun format(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String {
        val raw = iso?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        return runCatching {
            OffsetDateTime.parse(raw).atZoneSameInstant(zone).format(formatter)
        }.getOrDefault(raw)
    }
}
