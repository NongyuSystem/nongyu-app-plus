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
    data object ExploreSettings : ParsedPageTarget
    data object TimetableColorScheme : ParsedPageTarget
    data class ExplorePage(val fullPageId: String) : ParsedPageTarget
    data class ProfilePage(val fullPageId: String) : ParsedPageTarget
    /** 二课活动根页面（列表 / 总览 / 详情），独立于 Tab，直接由主壳渲染。 */
    data class SecondClassPage(val fullPageId: String) : ParsedPageTarget
    /** 课程学习平台根页面，独立于 Tab，直接由主壳渲染（当前仅深链进入）。 */
    data object LearningPlatformPage : ParsedPageTarget
    /** 全部搜索子页（从「全部」浮岛页顶部搜索栏进入）。 */
    data object AllSearchPage : ParsedPageTarget
    /** 农屿迷你生态星球根页面，独立于 Tab，直接由主壳渲染。 */
    data object IslandPage : ParsedPageTarget
    /** 学务工作台根页面及其子页，独立于 Tab，直接由主壳渲染。 */
    data class AcademicPage(val fullPageId: String) : ParsedPageTarget
    data class GlobalDialog(val dialogId: String) : ParsedPageTarget
    data class Guide(val guideKey: String, val hostPage: String? = null) : ParsedPageTarget
}

object PageNavigationParser {

    fun parse(targetPage: String): ParsedPageTarget? {
        val trimmed = targetPage.trim()
        if (trimmed.isEmpty()) return null

        val guideIdx = trimmed.indexOf("@guide:")
        if (guideIdx >= 0) {
            val host = trimmed.substring(0, guideIdx).trim().takeIf { it.isNotEmpty() }
            val key = trimmed.substring(guideIdx + "@guide:".length).trim()
            if (key.isNotEmpty()) {
                return ParsedPageTarget.Guide(guideKey = key, hostPage = host)
            }
        }
        if (trimmed.startsWith(AppPageId.GUIDE_PREFIX)) {
            val key = trimmed.removePrefix(AppPageId.GUIDE_PREFIX).trim()
            if (key.isNotEmpty()) {
                return ParsedPageTarget.Guide(guideKey = key, hostPage = null)
            }
        }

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
            trimmed == AppPageId.ALL_SEARCH -> ParsedPageTarget.AllSearchPage
            trimmed == AppPageId.TIMETABLE -> ParsedPageTarget.Tab(1)
            trimmed == AppPageId.TIMETABLE_SETTING -> ParsedPageTarget.TimetableSettings("timetable")
            trimmed == AppPageId.TIMETABLE_COLOR_SCHEME -> ParsedPageTarget.TimetableColorScheme
            trimmed == AppPageId.EXPLORE -> ParsedPageTarget.Tab(2)
            trimmed == AppPageId.EXPLORE_SETTINGS -> ParsedPageTarget.ExploreSettings
            trimmed == AppPageId.EXPLORE_MY_LIKES ||
                trimmed == AppPageId.EXPLORE_MY_FAVORITES ||
                trimmed == AppPageId.EXPLORE_MY_COMMENTS ||
                trimmed.startsWith("explore:") ->
                ParsedPageTarget.ExplorePage(trimmed)
            trimmed == AppPageId.PROFILE || trimmed.startsWith("profile:") ->
                ParsedPageTarget.ProfilePage(trimmed)
            trimmed == AppPageId.SECOND_CLASS || trimmed.startsWith("${AppPageId.SECOND_CLASS}:") ->
                ParsedPageTarget.SecondClassPage(trimmed)
            trimmed == AppPageId.LEARNING_PLATFORM ->
                ParsedPageTarget.LearningPlatformPage
            trimmed == AppPageId.ISLAND ->
                ParsedPageTarget.IslandPage
            trimmed == AppPageId.ACADEMIC || trimmed.startsWith("${AppPageId.ACADEMIC}:") ->
                ParsedPageTarget.AcademicPage(trimmed)
            else -> null
        }
    }
}
