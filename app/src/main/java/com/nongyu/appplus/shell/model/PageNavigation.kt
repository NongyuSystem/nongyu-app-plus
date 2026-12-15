package com.nongyu.appplus.shell.model

/**
 * 页面跳转请求：携带目标页面标识与来源页面标识（来自哪个页面）。
 */
data class PageNavigationRequest(
    val targetPage: String,
    val sourcePage: String,
    val id: Long = 0L,
)

/**
 * 将字符串形式的 [targetPage] 解析为结构化的路由指令（纯 Kotlin，无 Android / Compose 依赖）。
 */
sealed interface ParsedPageTarget {
    data class Tab(val tabIndex: Int) : ParsedPageTarget
    data class TimetableSettings(val sectionName: String = "timetable") : ParsedPageTarget
    data class ExplorePage(val fullPageId: String) : ParsedPageTarget
    data class ProfilePage(val fullPageId: String) : ParsedPageTarget
    data class GlobalDialog(val dialogId: String) : ParsedPageTarget
}

object PageNavigationParser {

    fun parse(targetPage: String): ParsedPageTarget? {
        val trimmed = targetPage.trim()
        if (trimmed.isEmpty()) return null

        val dialogIdx = trimmed.indexOf('@')
        if (dialogIdx >= 0) {
            val dialogPart = trimmed.substring(dialogIdx + 1)
            if (dialogPart.startsWith("dialog:")) {
                return ParsedPageTarget.GlobalDialog(dialogPart)
            }
        }
        if (trimmed.startsWith("dialog:")) {
            return ParsedPageTarget.GlobalDialog(trimmed)
        }

        return when {
            trimmed == AppPageId.ALL -> ParsedPageTarget.Tab(0)
            trimmed == AppPageId.TIMETABLE -> ParsedPageTarget.Tab(1)
            trimmed == AppPageId.TIMETABLE_SETTING -> ParsedPageTarget.TimetableSettings("timetable")
            trimmed == AppPageId.EXPLORE -> ParsedPageTarget.Tab(2)
            trimmed.startsWith("explore:") ->
                ParsedPageTarget.ExplorePage(trimmed)
            trimmed == AppPageId.PROFILE || trimmed.startsWith("profile:") ->
                ParsedPageTarget.ProfilePage(trimmed)
            else -> null
        }
    }
}
