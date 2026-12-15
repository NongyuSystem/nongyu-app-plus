package com.nongyu.appplus.timetable.data

import android.content.Context
import com.nongyu.appplus.timetable.model.ScheduleEntry
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * 自定义日程与已导入考试的本地持久化存储（SharedPreferences + JSON）。
 */
class ScheduleLocalStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("nongyu_schedule_store", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): List<ScheduleEntry> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ScheduleEntry.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun save(items: List<ScheduleEntry>) {
        val encoded = json.encodeToString(ListSerializer(ScheduleEntry.serializer()), items)
        prefs.edit().putString(KEY_ITEMS, encoded).apply()
    }

    private companion object {
        const val KEY_ITEMS = "schedule_entries_v1"
    }
}
