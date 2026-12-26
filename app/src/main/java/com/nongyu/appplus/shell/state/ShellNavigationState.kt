package com.nongyu.appplus.shell.state

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.OrbMode
import com.nongyu.appplus.shell.model.Page
import com.nongyu.appplus.shell.model.PageCodec
import com.nongyu.appplus.shell.model.PageNavigationParser
import com.nongyu.appplus.shell.model.PageNavigationRequest
import com.nongyu.appplus.shell.model.ParsedPageTarget

/**
 * `MainShell` 的路由与独立根页面状态持有者。
 *
 * 将原本散落在 `MainShell` 中的 11 个导航状态、统一的 `resetOverlays()`、
 * `rootOverlayOpen` 判定与 `applyNavigation()` 分发收拢到一处：
 * 以后新增独立根页面或深链时，只需同步更新本类与对应 Host，
 * 不会再漏清某个分支的 `allSearchOpen` / `academicPage` 等残留状态。
 */
@Stable
class ShellNavigationState {
    var activeUserDetail by mutableStateOf<Pair<Long, String?>?>(null)
    var profileSubpage by mutableStateOf<String?>(null)
    var pendingProfileNavigation by mutableStateOf<PageNavigationRequest?>(null)
    var exploreSubpage by mutableStateOf<String?>(null)
    var pendingExploreNavigation by mutableStateOf<PageNavigationRequest?>(null)

    /** 二课活动独立根页面（null = 未打开）。 */
    var secondClassPage by mutableStateOf<Page?>(null)

    /** 课程学习平台独立根页面。 */
    var learningPlatformOpen by mutableStateOf(false)

    /** 农屿迷你生态星球独立根页面。 */
    var islandOpen by mutableStateOf(false)

    /** 全部搜索浮层子页。 */
    var allSearchOpen by mutableStateOf(false)

    /** 学务工作台独立根页面及其子页。 */
    var academicPage by mutableStateOf<Page?>(null)

    /** 是否有任意独立根页面/全屏浮层正在覆盖主 Tab 内容（用于隐藏时间条等页面级浮层）。 */
    val rootOverlayOpen: Boolean
        get() = secondClassPage != null ||
            learningPlatformOpen ||
            islandOpen ||
            allSearchOpen ||
            academicPage != null

    /** 是否隐藏底部导航栏与星云球。 */
    fun shouldHideBottomBar(selectedTab: Int): Boolean =
        islandOpen ||
            (selectedTab == AppPageId.TAB_EXPLORE &&
                (exploreSubpage == AppPageId.EXPLORE_ME_SCAN ||
                    exploreSubpage == AppPageId.EXPLORE_POST ||
                    exploreSubpage?.startsWith("${AppPageId.EXPLORE_POST}:") == true))

    /** 统一清空所有独立根页面与待消费的页内导航请求。 */
    fun resetOverlays() {
        secondClassPage = null
        learningPlatformOpen = false
        islandOpen = false
        allSearchOpen = false
        academicPage = null
        pendingProfileNavigation = null
        pendingExploreNavigation = null
    }

    /** 处理底部 Tab 切换（同时收起设置面板与所有独立根页面）。 */
    fun onTabSelected(settingsState: SettingsPanelState) {
        settingsState.open = false
        resetOverlays()
    }

    /** 构建 SSOT 页面解析入参。 */
    fun toShellPageInput(
        selectedTab: Int,
        orbMode: OrbMode,
        settingsState: SettingsPanelState,
        rulerDragging: Boolean,
        dialogToggles: DialogToggles,
        scheduleForm: ScheduleFormState,
        courseDetailOpen: Boolean,
        profileFieldDetailOpen: Boolean,
        profileFieldKey: String?,
    ): AppPageId.ShellPageInput = AppPageId.ShellPageInput(
        selectedTab = selectedTab,
        orbMode = orbMode,
        settingsOpen = settingsState.open,
        settingsSectionName = settingsState.sectionKey.name,
        rulerDragging = rulerDragging,
        locationEditOpen = dialogToggles.locationEdit,
        weekEditOpen = dialogToggles.weekEdit,
        locationNavOpen = dialogToggles.locationNav,
        addingSchedule = scheduleForm.adding != null,
        scheduleDetailOpen = scheduleForm.detailId != null,
        courseDetailOpen = courseDetailOpen,
        profileFieldDetailOpen = profileFieldDetailOpen,
        profileFieldKey = profileFieldKey,
        profileSubpage = profileSubpage?.let { PageCodec.parse(it) },
        exploreSubpage = exploreSubpage?.let { PageCodec.parse(it) },
        secondClassSubpage = secondClassPage,
        learningPlatformOpen = learningPlatformOpen,
        islandOpen = islandOpen,
        allSearchOpen = allSearchOpen,
        academicSubpage = academicPage,
    )

    /**
     * 执行一次深链/导航请求分发。
     *
     * 所有分支先走统一的 [resetOverlays]，再打开目标页，避免漏复位。
     */
    fun applyNavigation(
        nav: PageNavigationRequest,
        onSelectTab: (Int) -> Unit,
        onOpenSettings: (section: SettingsSectionKey, pendingColorScheme: Boolean) -> Unit,
        onCloseSettings: () -> Unit,
        onConsumePending: (Long) -> Unit,
        onNavigateHost: (hostPage: String, sourcePage: String) -> Unit,
        onForceGuide: (guideKey: String) -> Unit,
    ) {
        when (val parsed = PageNavigationParser.parse(nav.targetPage)) {
            is ParsedPageTarget.Tab -> {
                onSelectTab(parsed.tabIndex)
                onCloseSettings()
                resetOverlays()
                if (parsed.tabIndex == AppPageId.TAB_EXPLORE) {
                    pendingExploreNavigation = nav
                } else {
                    onConsumePending(nav.id)
                }
            }
            is ParsedPageTarget.TimetableSettings -> {
                onSelectTab(TIMETABLE_TAB)
                resetOverlays()
                onOpenSettings(SettingsSectionKey.Timetable, false)
                onConsumePending(nav.id)
            }
            ParsedPageTarget.TimetableColorScheme -> {
                onSelectTab(TIMETABLE_TAB)
                resetOverlays()
                onOpenSettings(SettingsSectionKey.Timetable, true)
                onConsumePending(nav.id)
            }
            ParsedPageTarget.ExploreSettings -> {
                onSelectTab(AppPageId.TAB_EXPLORE)
                resetOverlays()
                onOpenSettings(SettingsSectionKey.Activity, false)
                onConsumePending(nav.id)
            }
            is ParsedPageTarget.ExplorePage -> {
                onSelectTab(AppPageId.TAB_EXPLORE)
                onCloseSettings()
                resetOverlays()
                pendingExploreNavigation = nav
            }
            is ParsedPageTarget.ProfilePage -> {
                onSelectTab(PROFILE_TAB)
                onCloseSettings()
                resetOverlays()
                pendingProfileNavigation = nav
            }
            is ParsedPageTarget.SecondClassPage -> {
                onCloseSettings()
                resetOverlays()
                secondClassPage = PageCodec.parse(nav.targetPage)
                onConsumePending(nav.id)
            }
            ParsedPageTarget.LearningPlatformPage -> {
                onCloseSettings()
                resetOverlays()
                learningPlatformOpen = true
                onConsumePending(nav.id)
            }
            ParsedPageTarget.AllSearchPage -> {
                onSelectTab(AppPageId.TAB_ALL)
                onCloseSettings()
                resetOverlays()
                allSearchOpen = true
                onConsumePending(nav.id)
            }
            ParsedPageTarget.IslandPage -> {
                // 农屿迷你生态星球即「全部」Tab（Tab 0），统一单真源避免重复创建 Filament 引擎
                onSelectTab(AppPageId.TAB_ALL)
                onCloseSettings()
                resetOverlays()
                onConsumePending(nav.id)
            }
            is ParsedPageTarget.AcademicPage -> {
                onCloseSettings()
                resetOverlays()
                academicPage = PageCodec.parse(nav.targetPage)
                onConsumePending(nav.id)
            }
            is ParsedPageTarget.Guide -> {
                onConsumePending(nav.id)
                parsed.hostPage?.let { host ->
                    onNavigateHost(host, nav.sourcePage)
                }
                onForceGuide(parsed.guideKey)
            }
            else -> onConsumePending(nav.id)
        }
    }
}
