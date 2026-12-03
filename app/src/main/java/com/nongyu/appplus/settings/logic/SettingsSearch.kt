package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.SettingsContent
import com.nongyu.appplus.settings.model.SettingsEntry
import com.nongyu.appplus.settings.model.SettingsGroupHeader
import com.nongyu.appplus.settings.model.SettingsSectionKey

data class SettingsSearchHit(
    val sectionKey: SettingsSectionKey,
    val sectionTitle: String,
    val groupTitle: String?,
    val entry: SettingsEntry,
)

/**
 * 设置页搜索纯逻辑（无 Android / Compose 依赖，可纯 JVM 单测）。
 */
object SettingsSearch {

    fun search(content: SettingsContent, rawQuery: String): List<SettingsSearchHit> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return emptyList()

        val hits = mutableListOf<SettingsSearchHit>()
        for (section in content.sections) {
            var currentGroup: String? = null
            for (entry in section.entries) {
                if (entry is SettingsGroupHeader) {
                    currentGroup = entry.title
                    continue
                }
                val matched = entry.title.lowercase().contains(q) ||
                    (entry.subtitle?.lowercase()?.contains(q) == true) ||
                    section.title.lowercase().contains(q) ||
                    (currentGroup?.lowercase()?.contains(q) == true)
                if (matched) {
                    hits += SettingsSearchHit(
                        sectionKey = section.key,
                        sectionTitle = section.title,
                        groupTitle = currentGroup,
                        entry = entry,
                    )
                }
            }
        }
        return hits
    }
}
