package com.nongyu.appplus.shell.model

/**
 * 全局「当前页面」标识真源（纯 Kotlin，无 Android / Compose 依赖）。
 *
 * 约定格式：
 * - 普通页面：`<主域>` / `<主域>:<二级页>` / `<主域>:<二级页>:<三级页>` / `<主域>:<二级页>:<三级页>:<四级页>`
 * - 弹窗叠加：`<所在页面>@dialog:<弹窗名>`（如 `profile:about:agreement:privacy@dialog:update`）
 */
object AppPageId {
    // 认证域与登录方式（三级）
    const val LOGIN = "login"
    const val LOGIN_CAMPUS_PASSWORD = "login:campus:password"
    const val LOGIN_CAMPUS_PHONE = "login:campus:phone"
    const val LOGIN_CAMPUS_WECHAT = "login:campus:wechat"
    const val LOGIN_PLATFORM_PASSWORD = "login:platform:password"
    const val LOGIN_PLATFORM_MAIL = "login:platform:mail"
    const val LOGIN_PLATFORM_OAUTH = "login:platform:oauth"

    // 全局弹窗名
    const val DIALOG_WEBVPN = "dialog:webvpn"
    const val DIALOG_UPDATE = "dialog:update"
    const val DIALOG_LOGOUT = "dialog:logout"

    // 星云球交互层
    const val ORB_LISTENING = "orb:listening"
    const val ORB_INPUT = "orb:input"

    // Tab 0：全部页
    const val ALL = "all"

    // Tab 1：课程表
    const val TIMETABLE = "timetable"
    const val TIMETABLE_SETTING = "timetable:setting"
    const val TIMETABLE_ADD_SCHEDULE = "timetable:add_schedule"
    const val TIMETABLE_SCHEDULE_DETAIL = "timetable:schedule_detail"
    const val TIMETABLE_COURSE_DETAIL = "timetable:course_detail"
    const val TIMETABLE_COURSE_LOCATION = "timetable:course_detail:location"
    const val TIMETABLE_COURSE_WEEK = "timetable:course_detail:week"
    const val TIMETABLE_COURSE_NAV = "timetable:course_detail:nav"
    const val TIMETABLE_RULER = "timetable:ruler"

    // Tab 2：探索页
    const val EXPLORE = "explore"

    // Tab 3：个人页
    const val PROFILE = "profile"
    const val PROFILE_ROOTS = "profile:roots"
    const val PROFILE_FIELD_DETAIL = "profile:field_detail"
    const val PROFILE_INBOX = "profile:inbox"
    const val PROFILE_ME = "profile:me"
    const val PROFILE_SCHOOL_SITE = "profile:school_site"
    /** 学校网站浏览器页内的专属设置子窗体。 */
    const val PROFILE_SCHOOL_SITE_SETTINGS = "profile:school_site:settings"

    /** 浏览器页内某个具体站点的页面（动态拼 id）：`profile:school_site:site:<id>`。 */
    fun schoolSiteDetail(siteId: Long): String =
        "$PROFILE_SCHOOL_SITE:site:${if (siteId > 0) siteId else "manual"}"

    // 个人页 · 设置（二级与三级）
    const val PROFILE_SETTING = "profile:setting"
    const val PROFILE_SETTING_TIMETABLE = "profile:setting:timetable"
    const val PROFILE_SETTING_ACTIVITY = "profile:setting:activity"
    const val PROFILE_SETTING_BROWSER = "profile:setting:browser"
    const val PROFILE_SETTING_APP = "profile:setting:app"
    const val PROFILE_SETTING_USER = "profile:setting:user"
    const val PROFILE_SETTING_PERMISSIONS = "profile:setting:permissions"
    const val PROFILE_SETTING_SKIN = "profile:setting:skin"
    const val PROFILE_SETTING_ABOUT = "profile:setting:about"

    // 个人页 · 关于农屿（二级、三级与四级）
    const val PROFILE_ABOUT = "profile:about"
    const val PROFILE_ABOUT_INTRO = "profile:about:intro"
    const val PROFILE_ABOUT_HISTORY = "profile:about:history"
    const val PROFILE_ABOUT_HONOR = "profile:about:honor"
    const val PROFILE_ABOUT_TEAM = "profile:about:team"
    const val PROFILE_ABOUT_AGREEMENT = "profile:about:agreement"
    const val PROFILE_ABOUT_OTHER = "profile:about:other"

    /** 所有静态页面标识全集（动态四级如 `profile:about:agreement:<key>`、`profile:field_detail:<key>` 按需拼出）。 */
    val ALL_KNOWN: List<String> = listOf(
        LOGIN_CAMPUS_PASSWORD,
        LOGIN_CAMPUS_PHONE,
        LOGIN_CAMPUS_WECHAT,
        LOGIN_PLATFORM_PASSWORD,
        LOGIN_PLATFORM_MAIL,
        LOGIN_PLATFORM_OAUTH,
        ORB_LISTENING,
        ORB_INPUT,
        ALL,
        TIMETABLE,
        TIMETABLE_SETTING,
        TIMETABLE_ADD_SCHEDULE,
        TIMETABLE_SCHEDULE_DETAIL,
        TIMETABLE_COURSE_DETAIL,
        TIMETABLE_COURSE_LOCATION,
        TIMETABLE_COURSE_WEEK,
        TIMETABLE_COURSE_NAV,
        TIMETABLE_RULER,
        EXPLORE,
        PROFILE,
        PROFILE_ROOTS,
        PROFILE_FIELD_DETAIL,
        PROFILE_INBOX,
        PROFILE_ME,
        PROFILE_SCHOOL_SITE,
        PROFILE_SCHOOL_SITE_SETTINGS,
        PROFILE_SETTING_TIMETABLE,
        PROFILE_SETTING_ACTIVITY,
        PROFILE_SETTING_BROWSER,
        PROFILE_SETTING_APP,
        PROFILE_SETTING_USER,
        PROFILE_SETTING_PERMISSIONS,
        PROFILE_SETTING_SKIN,
        PROFILE_SETTING_ABOUT,
        PROFILE_ABOUT_INTRO,
        PROFILE_ABOUT_HISTORY,
        PROFILE_ABOUT_HONOR,
        PROFILE_ABOUT_TEAM,
        PROFILE_ABOUT_AGREEMENT,
        PROFILE_ABOUT_OTHER,
    )

    fun aboutAgreementDetail(agreementKey: String): String =
        "$PROFILE_ABOUT_AGREEMENT:${agreementKey.ifBlank { "detail" }}"

    fun profileFieldDetail(fieldKey: String?): String =
        if (fieldKey.isNullOrBlank()) PROFILE_FIELD_DETAIL else "$PROFILE_FIELD_DETAIL:$fieldKey"

    fun withDialog(basePage: String, dialogId: String): String = "$basePage@$dialogId"

    /** 由主壳内部状态推导当前页面标识。 */
    fun resolveMainShellPage(
        selectedTab: Int,
        orbMode: OrbMode,
        settingsOpen: Boolean,
        settingsSectionName: String?,
        rulerDragging: Boolean,
        locationEditOpen: Boolean,
        weekEditOpen: Boolean,
        locationNavOpen: Boolean,
        addingSchedule: Boolean,
        scheduleDetailOpen: Boolean,
        courseDetailOpen: Boolean,
        profileFieldDetailOpen: Boolean,
        profileFieldKey: String? = null,
        profileSubpage: String?,
    ): String {
        if (rulerDragging && selectedTab == 1) return TIMETABLE_RULER
        when (orbMode) {
            OrbMode.Listening -> return ORB_LISTENING
            OrbMode.Input -> return ORB_INPUT
            OrbMode.Idle -> Unit
        }
        if (settingsOpen) {
            return when (settingsSectionName) {
                "timetable", null -> TIMETABLE_SETTING
                else -> "${tabRoot(selectedTab)}:setting"
            }
        }
        if (selectedTab == 1) {
            if (locationEditOpen) return TIMETABLE_COURSE_LOCATION
            if (weekEditOpen) return TIMETABLE_COURSE_WEEK
            if (locationNavOpen) return TIMETABLE_COURSE_NAV
            if (addingSchedule) return TIMETABLE_ADD_SCHEDULE
            if (scheduleDetailOpen) return TIMETABLE_SCHEDULE_DETAIL
            if (courseDetailOpen) return TIMETABLE_COURSE_DETAIL
            return TIMETABLE
        }
        if (selectedTab == 3) {
            if (!profileSubpage.isNullOrBlank()) return profileSubpage
            if (profileFieldDetailOpen) return profileFieldDetail(profileFieldKey)
            return PROFILE
        }
        return tabRoot(selectedTab)
    }

    /** 根节点叠层：弹窗叠加时保留其所在的页面前缀（`<所在页面>@dialog:<弹窗名>`）。 */
    fun resolveRootPage(
        isLoginScreen: Boolean,
        loginSubpage: String = LOGIN_CAMPUS_PASSWORD,
        webVpnDialogOpen: Boolean,
        updateDialogOpen: Boolean,
        logoutDialogOpen: Boolean,
        shellPage: String,
    ): String {
        val basePage = if (isLoginScreen) loginSubpage else shellPage
        if (webVpnDialogOpen) return withDialog(basePage, DIALOG_WEBVPN)
        if (updateDialogOpen) return withDialog(basePage, DIALOG_UPDATE)
        if (logoutDialogOpen) return withDialog(basePage, DIALOG_LOGOUT)
        return basePage
    }

    private fun tabRoot(selectedTab: Int): String = when (selectedTab) {
        0 -> ALL
        1 -> TIMETABLE
        2 -> EXPLORE
        3 -> PROFILE
        else -> ALL
    }
}
