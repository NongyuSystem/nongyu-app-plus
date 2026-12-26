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

    // 全局指导覆盖层前缀（支持 `guide:<key>` 与 `<basePage>@guide:<key>`）
    const val GUIDE_PREFIX = "guide:"
    fun guide(guideKey: String): String = "$GUIDE_PREFIX${guideKey.trim()}"

    // 星云球交互层
    const val ORB_LISTENING = "orb:listening"
    const val ORB_INPUT = "orb:input"

    // Tab 0：全部页
    const val ALL = "all"
    /** 全部搜索子页（从「全部」页顶部搜索栏进入）：`all:search`。 */
    const val ALL_SEARCH = "all:search"

    // Tab 1：课程表
    const val TIMETABLE = "timetable"
    const val TIMETABLE_SETTING = "timetable:setting"
    const val TIMETABLE_COLOR_SCHEME = "timetable:color_scheme"
    const val TIMETABLE_ADD_SCHEDULE = "timetable:add_schedule"
    const val TIMETABLE_SCHEDULE_DETAIL = "timetable:schedule_detail"
    const val TIMETABLE_COURSE_DETAIL = "timetable:course_detail"
    const val TIMETABLE_COURSE_LOCATION = "timetable:course_detail:location"
    const val TIMETABLE_COURSE_WEEK = "timetable:course_detail:week"
    const val TIMETABLE_COURSE_NAV = "timetable:course_detail:nav"
    const val TIMETABLE_RULER = "timetable:ruler"

    // Tab 2：探索页
    const val EXPLORE = "explore"
    const val EXPLORE_COMPOSE = "explore:compose"
    const val EXPLORE_ME = "explore:me"
    const val EXPLORE_ME_FRIENDS = "explore:me:friends"
    const val EXPLORE_ME_NEW_FRIENDS = "explore:me:friends:new"
    const val EXPLORE_ME_QR = "explore:me:qr"
    const val EXPLORE_ME_SCAN = "explore:me:scan"
    const val EXPLORE_ME_CREATE_GROUP = "explore:me:create-group"
    const val EXPLORE_ME_MESSAGES = "explore:me:messages"
    const val EXPLORE_ME_CHAT = "explore:me:chat"
    fun exploreMeChat(conversationId: Long? = null): String =
        if (conversationId != null && conversationId > 0L) "$EXPLORE_ME_CHAT:$conversationId" else EXPLORE_ME_CHAT
    const val EXPLORE_ME_LIKES = "explore:me:likes"
    const val EXPLORE_ME_FAVORITES = "explore:me:favorites"
    const val EXPLORE_ME_VIEWS = "explore:me:views"
    // 发起侧「我的互动」三个模式（与接收侧作品工作台 EXPLORE_ME_* 区分）
    const val EXPLORE_MY_LIKES = "explore:my:likes"
    const val EXPLORE_MY_FAVORITES = "explore:my:favorites"
    const val EXPLORE_MY_COMMENTS = "explore:my:comments"
    const val EXPLORE_USER = "explore:user"
    const val EXPLORE_SETTINGS = "explore:settings"

    /** 帖子详情页（带动态 postId）：`explore:post:<id>`。 */
    const val EXPLORE_POST = "explore:post"

    /** 拼出某个帖子详情页的 path。 */
    fun explorePostDetail(postId: Long): String =
        if (postId > 0L) "$EXPLORE_POST:$postId" else EXPLORE_POST

    // Tab 3：个人页
    const val PROFILE = "profile"
    const val PROFILE_ROOTS = "profile:roots"
    const val PROFILE_FIELD_DETAIL = "profile:field_detail"
    const val PROFILE_INBOX = "profile:inbox"
    /** 「我」页面。 */
    const val PROFILE_ME = "profile:me"
    /** 成绩详情子窗体（从「我」页成绩卡片进入）。 */
    const val PROFILE_SCORE = "profile:score"
    /** 课程学习平台根页面（独立页面根，深链进入）：`learning_platform`。 */
    const val LEARNING_PLATFORM = "learning_platform"

    /** 农屿迷你生态星球根页面（独立页面根，深链进入）：`island`。 */
    const val ISLAND = "island"

    /** 学务工作台根页面及子页（独立页面根，深链进入）：`academic`。 */
    const val ACADEMIC = "academic"
    const val ACADEMIC_COURSE_SELECTION = "academic:course_selection"
    const val ACADEMIC_COURSES = "academic:courses"
    const val ACADEMIC_EVALUATION = "academic:evaluation"
    const val ACADEMIC_EVALUATION_FORM = "academic:evaluation:form"

    /** 拼出某门课程的评教表单子页 path：`academic:evaluation:form:<bh>`。 */
    fun academicEvaluationForm(bh: String?): String =
        if (bh.isNullOrBlank()) ACADEMIC_EVALUATION_FORM else "$ACADEMIC_EVALUATION_FORM:$bh"

    const val ACADEMIC_RETURN_CHECKIN = "academic:return_checkin"
    const val ACADEMIC_RETURN_CHECKIN_DETAIL = "academic:return_checkin:detail"

    /** 拼出某条回校签到任务的详情页 path：`academic:return_checkin:detail:<uuid>`。 */
    fun academicReturnCheckinDetail(uuid: String?): String =
        if (uuid.isNullOrBlank()) ACADEMIC_RETURN_CHECKIN_DETAIL else "$ACADEMIC_RETURN_CHECKIN_DETAIL:$uuid"

    const val ACADEMIC_FILE_QUERY = "academic:file_query"
    const val ACADEMIC_FILE_QUERY_DETAIL = "academic:file_query:detail"

    /** 拼出某个文件详情页 path：`academic:file_query:detail:<uuid>`。 */
    fun academicFileQueryDetail(uuid: String?): String =
        if (uuid.isNullOrBlank()) ACADEMIC_FILE_QUERY_DETAIL else "$ACADEMIC_FILE_QUERY_DETAIL:$uuid"

    const val ACADEMIC_LEAVE = "academic:leave"
    const val ACADEMIC_LEAVE_APPLY = "academic:leave:apply"
    const val ACADEMIC_LEAVE_DETAIL = "academic:leave:detail"

    /** 拼出某张假条详情页 path：`academic:leave:detail:<uuid>`。 */
    fun academicLeaveDetail(uuid: String?): String =
        if (uuid.isNullOrBlank()) ACADEMIC_LEAVE_DETAIL else "$ACADEMIC_LEAVE_DETAIL:$uuid"

    const val ACADEMIC_DAY_BOARDER = "academic:day_boarder"
    const val ACADEMIC_DAY_BOARDER_APPLY = "academic:day_boarder:apply"
    const val ACADEMIC_DAY_BOARDER_DETAIL = "academic:day_boarder:detail"

    /** 拼出某条校外住宿申请详情页 path：`academic:day_boarder:detail:<uuid>`。 */
    fun academicDayBoarderDetail(uuid: String?): String =
        if (uuid.isNullOrBlank()) ACADEMIC_DAY_BOARDER_DETAIL else "$ACADEMIC_DAY_BOARDER_DETAIL:$uuid"

    /** 二课活动根页面（独立页面根，列表页）：`second_class`。 */
    const val SECOND_CLASS = "second_class"
    const val SECOND_CLASS_MY_ACTIVITIES = "second_class:my_activities"
    const val SECOND_CLASS_CREDITS = "second_class:credits"
    const val SECOND_CLASS_COLLECT = "second_class:collect"
    const val SECOND_CLASS_HONESTY = "second_class:honesty"
    const val SECOND_CLASS_ACTIONS = "second_class:actions"

    /** 二课汇总展示页（独立深链进入，只读展示未接入 UI 的二课读接口）：`second_class:overview`。 */
    const val SECOND_CLASS_OVERVIEW = "second_class:overview"

    /** 二课活动详情页（带动态 actId）：`second_class:detail:<id>`。 */
    const val SECOND_CLASS_DETAIL = "second_class:detail"

    /** 拼出某个二课活动详情页的 path。 */
    fun secondClassActivityDetail(actId: String?): String =
        if (actId.isNullOrBlank()) SECOND_CLASS_DETAIL else "$SECOND_CLASS_DETAIL:$actId"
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
        ALL_SEARCH,
        TIMETABLE,
        TIMETABLE_SETTING,
        TIMETABLE_COLOR_SCHEME,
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
        SECOND_CLASS,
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

    /**
     * 主壳当前页推导的**输入**（把原来的 13 个散参数聚成一个不可变值）。
     *
     * 这样调用方新增一个页面状态时，只需在本类加字段；推导函数签名不变，
     * 测试也可以直接构造输入而不必摆 13 个具名实参。
     */
    data class ShellPageInput(
        val selectedTab: Int,
        val orbMode: OrbMode = OrbMode.Idle,
        val settingsOpen: Boolean = false,
        val settingsSectionName: String? = null,
        val rulerDragging: Boolean = false,
        val locationEditOpen: Boolean = false,
        val weekEditOpen: Boolean = false,
        val locationNavOpen: Boolean = false,
        val addingSchedule: Boolean = false,
        val scheduleDetailOpen: Boolean = false,
        val courseDetailOpen: Boolean = false,
        val profileFieldDetailOpen: Boolean = false,
        val profileFieldKey: String? = null,
        /** 个人页当前二级/三级子页（结构化，来自 ProfileHome）。 */
        val profileSubpage: Page? = null,
        /** 探索页当前子页（结构化，来自 ExploreHome）。 */
        val exploreSubpage: Page? = null,
        /** 二课根页面的当前子页（列表、总览或详情，结构化，来自 MainShell）。 */
        val secondClassSubpage: Page? = null,
        /** 课程学习平台根页面是否打开（独立全屏页，来自 MainShell）。 */
        val learningPlatformOpen: Boolean = false,
        /** 农屿迷你生态星球根页面是否打开（独立全屏页，来自 MainShell）。 */
        val islandOpen: Boolean = false,
        /** 全部搜索子页是否打开（覆盖全屏，来自 MainShell）。 */
        val allSearchOpen: Boolean = false,
        /** 学务工作台根页面的当前子页（结构化，来自 MainShell）。 */
        val academicSubpage: Page? = null,
    )

    /**
     * 由主壳状态推导当前页面（**结构化**返回，不再返回裸字符串）。
     *
     * 页面之间是层级关系，因此用 `is Page.ProfileSub` 判层级，不再靠 `startsWith`。
     */
    fun resolveMainShellPage(input: ShellPageInput): Page {
        if (input.rulerDragging && input.selectedTab == TAB_TIMETABLE) {
            return Page.TimetableSub.Ruler
        }
        // 星云球层由 CurrentPageHolder 单独叠加，这里只推导基础页
        if (input.settingsOpen) {
            return when (val section = input.settingsSectionName) {
                "timetable", null -> Page.TimetableSub.Setting
                "activity" -> Page.ExploreSub.Settings
                else -> settingPageOf(section) ?: Page.ProfileSub.SettingTimetable
            }
        }
        // 全部搜索子页：全屏蒙版搜索覆盖层
        if (input.allSearchOpen) {
            return Page.AllSearch
        }
        // 农屿迷你生态星球根页面：全屏独立页面
        if (input.islandOpen) {
            return Page.Island
        }
        // 学务工作台根页面：全屏独立页面
        if (input.academicSubpage is Page.Academic ||
            input.academicSubpage is Page.AcademicSub
        ) {
            return input.academicSubpage
        }
        // 课程学习平台根页面是独立于 Tab 的全屏页面：它开着时优先报它
        if (input.learningPlatformOpen) {
            return Page.LearningPlatform
        }
        // 二课活动根页面是独立于 Tab 的全屏页面：它开着时优先报它
        // 只接受二课域内的页面，跨域传入视为无效（与 profileSubpage 一致）
        if (input.secondClassSubpage is Page.SecondClass ||
            input.secondClassSubpage is Page.SecondClassSub
        ) {
            return input.secondClassSubpage
        }
        if (input.selectedTab == TAB_TIMETABLE) {
            return when {
                input.locationEditOpen -> Page.TimetableSub.CourseDetail.Location
                input.weekEditOpen -> Page.TimetableSub.CourseDetail.Week
                input.locationNavOpen -> Page.TimetableSub.CourseDetail.Nav
                input.addingSchedule -> Page.TimetableSub.AddSchedule
                input.scheduleDetailOpen -> Page.TimetableSub.ScheduleDetail
                input.courseDetailOpen -> Page.TimetableSub.CourseDetail.Root
                else -> Page.Timetable
            }
        }
        if (input.selectedTab == TAB_EXPLORE) {
            input.exploreSubpage?.let { sub ->
                if (sub is Page.ExploreSub) return sub
            }
            return Page.Explore
        }
        if (input.selectedTab == TAB_PROFILE) {
            input.profileSubpage?.let { sub ->
                // 只接受个人页域内的子页；跨域传入视为无效，回落到 Profile
                if (sub is Page.ProfileSub) return sub
            }
            if (input.profileFieldDetailOpen) return Page.ProfileSub.FieldDetail(input.profileFieldKey)
            return Page.Profile
        }
        return tabRoot(input.selectedTab)
    }

    /** 兼容旧调用：返回 path 字符串。新代码请用 [resolveMainShellPage]。 */
    fun resolveMainShellPagePath(input: ShellPageInput): String =
        resolveMainShellPage(input).path

    /**
     * 根节点叠层：弹窗叠加时保留所在页面前缀（`<页面>@dialog:<名>`）。
     *
     * 全局弹窗同一时刻只会有一个（见 [GlobalDialog]），按固定优先级取。
     */
    fun resolveRootPage(
        isLoginScreen: Boolean,
        loginSubpage: Page.Login = Page.Login.CampusPassword,
        webVpnDialogOpen: Boolean = false,
        updateDialogOpen: Boolean = false,
        logoutDialogOpen: Boolean = false,
        shellPage: Page,
    ): Page {
        val basePage: Page = if (isLoginScreen) loginSubpage else shellPage
        // 这里返回「基础页」，弹窗由 CurrentPageHolder 叠加成 path
        return basePage
    }

    /** 当前生效的全局弹窗（多选时按固定优先级）。 */
    fun activeDialog(
        webVpnDialogOpen: Boolean,
        updateDialogOpen: Boolean,
        logoutDialogOpen: Boolean,
    ): GlobalDialog? = when {
        webVpnDialogOpen -> GlobalDialog.WebVpn
        updateDialogOpen -> GlobalDialog.Update
        logoutDialogOpen -> GlobalDialog.Logout
        else -> null
    }

    /** 设置分区名 → 结构化设置页。 */
    fun settingPageOf(sectionName: String?): Page? {
        val name = sectionName?.trim()?.lowercase().orEmpty()
        if (name.isEmpty()) return null
        return when (name) {
            "timetable" -> Page.ProfileSub.SettingTimetable
            "activity" -> Page.ProfileSub.SettingActivity
            "browser" -> Page.ProfileSub.SettingBrowser
            "app" -> Page.ProfileSub.SettingApp
            "user" -> Page.ProfileSub.SettingUser
            "permissions" -> Page.ProfileSub.SettingPermissions
            "skin" -> Page.ProfileSub.SettingSkin
            "about" -> Page.ProfileSub.SettingAbout
            else -> null
        }
    }

    /** Tab 序号常量（避免散落的魔法数字）。 */
    const val TAB_ALL = 0
    const val TAB_TIMETABLE = 1
    const val TAB_EXPLORE = 2
    const val TAB_PROFILE = 3

    private fun tabRoot(selectedTab: Int): Page = when (selectedTab) {
        TAB_ALL -> Page.All
        TAB_TIMETABLE -> Page.Timetable
        TAB_EXPLORE -> Page.Explore
        TAB_PROFILE -> Page.Profile
        else -> Page.All
    }
}
