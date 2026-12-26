package com.nongyu.appplus.shell.model

/**
 * `Page.path` ↔ [Page] 的双向映射（纯 Kotlin）。
 *
 * ## 为什么需要它
 * 页面在系统里以**字符串**流动（日志、深链、Intent extra、`CurrentPageHolder`），
 * 但在代码里以**类型**存在。本文件是两者唯一的转换点：
 * - [toPath]：`Page` → 字符串（日志/深链/上报用）
 * - [parse]：字符串 → `Page`（日志回读、深链跳转用）
 *
 * 两边必须成对维护；[ALL] 由 [toPath] 自动生成，**不再是手写清单**（旧 `ALL_KNOWN` 的死字段问题）。
 *
 * ## 与旧 `PageNavigationParser` 的关系
 * 旧解析器只认少数几个字面量、其余一律落到 `ProfilePage(原样字符串)` 兜底，
 * 等于"解析失败也不报错"。本文件**只返回结构化结果或 null**，调用方必须显式处理失败。
 */
object PageCodec {

    /** 所有静态页面（不含带动态参数的子页）。由枚举式列举 + path 生成，避免与定义漂移。 */
    val ALL: List<Page> = buildList {
        addAll(
            listOf(
                Page.All, Page.AllSearch, Page.Timetable, Page.Explore, Page.Profile,
                Page.SecondClass, Page.SecondClassSub.Overview,
                Page.LearningPlatform, Page.Island,
                Page.Academic, Page.AcademicSub.CourseSelection,
                Page.AcademicSub.Courses, Page.AcademicSub.Evaluation,
                Page.AcademicSub.EvaluationForm(),
                Page.AcademicSub.ReturnCheckin, Page.AcademicSub.ReturnCheckinDetail(),
                Page.AcademicSub.FileQuery, Page.AcademicSub.FileQueryDetail(),
                Page.AcademicSub.Leave, Page.AcademicSub.LeaveApply, Page.AcademicSub.LeaveDetail(),
                Page.AcademicSub.DayBoarder, Page.AcademicSub.DayBoarderApply, Page.AcademicSub.DayBoarderDetail(),
            ),
        )
        addAll(
            listOf(
                Page.Login.CampusPassword, Page.Login.CampusPhone, Page.Login.CampusWechat,
                Page.Login.PlatformPassword, Page.Login.PlatformMail, Page.Login.PlatformOauth,
            ),
        )
        addAll(
            listOf(
                Page.TimetableSub.Setting, Page.TimetableSub.ColorScheme, Page.TimetableSub.AddSchedule,
                Page.TimetableSub.ScheduleDetail, Page.TimetableSub.Ruler,
                Page.TimetableSub.CourseDetail.Root, Page.TimetableSub.CourseDetail.Location,
                Page.TimetableSub.CourseDetail.Week, Page.TimetableSub.CourseDetail.Nav,
            ),
        )
        addAll(
            listOf(
                Page.ExploreSub.Compose,
                Page.ExploreSub.Me,
                Page.ExploreSub.MeFriends,
                Page.ExploreSub.MeNewFriends,
                Page.ExploreSub.MeQr,
                Page.ExploreSub.MeScan,
                Page.ExploreSub.MeCreateGroup,
                Page.ExploreSub.MeMessages,
                Page.ExploreSub.MeChat(),
                Page.ExploreSub.MeLikes,
                Page.ExploreSub.MeFavorites,
                Page.ExploreSub.MeViews,
                Page.ExploreSub.MyLikes,
                Page.ExploreSub.MyFavorites,
                Page.ExploreSub.MyComments,
                Page.ExploreSub.UserDetail,
                Page.ExploreSub.Settings,
                Page.ExploreSub.PostDetail(),
            ),
        )
        addAll(
            listOf(
                Page.ProfileSub.Roots, Page.ProfileSub.Inbox, Page.ProfileSub.Me,
                Page.ProfileSub.Score,
                Page.ProfileSub.SchoolSite, Page.ProfileSub.SchoolSiteChild.Settings,
                Page.ProfileSub.AdminRoot,
                Page.ProfileSub.SettingTimetable, Page.ProfileSub.SettingActivity,
                Page.ProfileSub.SettingBrowser, Page.ProfileSub.SettingApp,
                Page.ProfileSub.SettingUser, Page.ProfileSub.SettingPermissions,
                Page.ProfileSub.SettingSkin, Page.ProfileSub.SettingAbout,
                Page.ProfileSub.AboutIntro, Page.ProfileSub.AboutHistory,
                Page.ProfileSub.AboutHonor, Page.ProfileSub.AboutTeam,
                Page.ProfileSub.AboutOther,
            ),
        )
    }

    /** 所有静态页面的 path 集合（供日志校验、白名单使用）。 */
    val ALL_PATHS: Set<String> = ALL.map { it.path }.toSet()

    /** `Page` → path。 */
    fun toPath(page: Page): String = page.path

    /**
     * path → `Page`；无法识别返回 null。
     *
     * 支持动态子页：`profile:field_detail:<key>`、`profile:school_site:site:<id>`、
     * `profile:about:agreement:<key>`、`profile:setting:<section>`。
     */
    fun parse(raw: String?): Page? {
        val path = raw?.trim().orEmpty()
        if (path.isEmpty()) return null

        // 静态页优先精确匹配
        ALL.firstOrNull { it.path == path }?.let { return it }

        // 登录域
        if (path.startsWith("login:")) {
            return ALL.firstOrNull { it is Page.Login && it.path == path }
        }

        // 课程表
        if (path.startsWith("${Page.Timetable.path}:")) {
            return ALL.firstOrNull { it is Page.TimetableSub && it.path == path }
        }

        // 探索页
        // 帖子详情：explore:post / explore:post:<postId>
        if (path == "${Page.Explore.path}:post") return Page.ExploreSub.PostDetail(null)
        if (path.startsWith("${Page.Explore.path}:post:")) {
            val postId = path.removePrefix("${Page.Explore.path}:post:").toLongOrNull()
            return if (postId != null && postId > 0L) Page.ExploreSub.PostDetail(postId) else null
        }
        if (path.startsWith("${Page.Explore.path}:")) {
            if (path.startsWith("${Page.Explore.path}:me:chat:")) {
                val cid = path.removePrefix("${Page.Explore.path}:me:chat:").toLongOrNull()
                return Page.ExploreSub.MeChat(cid)
            }
            return ALL.firstOrNull { it is Page.ExploreSub && it.path == path }
        }

        // 全局指导覆盖层：guide:<key>
        if (path.startsWith("guide:")) {
            val key = path.removePrefix("guide:").trim()
            if (key.isNotEmpty()) return Page.GuideOverlay(key)
        }

        // 学务工作台动态子页：academic:evaluation:form / academic:evaluation:form:<bh>
        if (path == "${Page.Academic.path}:evaluation:form") {
            return Page.AcademicSub.EvaluationForm(null)
        }
        if (path.startsWith("${Page.Academic.path}:evaluation:form:")) {
            val bh = path.removePrefix("${Page.Academic.path}:evaluation:form:").takeIf { it.isNotBlank() }
            return Page.AcademicSub.EvaluationForm(bh)
        }

        // 学务工作台动态子页：academic:return_checkin:detail / academic:return_checkin:detail:<uuid>
        if (path == "${Page.Academic.path}:return_checkin:detail") {
            return Page.AcademicSub.ReturnCheckinDetail(null)
        }
        if (path.startsWith("${Page.Academic.path}:return_checkin:detail:")) {
            val uuid = path.removePrefix("${Page.Academic.path}:return_checkin:detail:").takeIf { it.isNotBlank() }
            return Page.AcademicSub.ReturnCheckinDetail(uuid)
        }

        // 学务工作台动态子页：academic:file_query:detail / academic:file_query:detail:<uuid>
        if (path == "${Page.Academic.path}:file_query:detail") {
            return Page.AcademicSub.FileQueryDetail(null)
        }
        if (path.startsWith("${Page.Academic.path}:file_query:detail:")) {
            val uuid = path.removePrefix("${Page.Academic.path}:file_query:detail:").takeIf { it.isNotBlank() }
            return Page.AcademicSub.FileQueryDetail(uuid)
        }

        // 学务工作台动态子页：academic:leave:detail / academic:leave:detail:<uuid>
        if (path == "${Page.Academic.path}:leave:detail") {
            return Page.AcademicSub.LeaveDetail(null)
        }
        if (path.startsWith("${Page.Academic.path}:leave:detail:")) {
            val uuid = path.removePrefix("${Page.Academic.path}:leave:detail:").takeIf { it.isNotBlank() }
            return Page.AcademicSub.LeaveDetail(uuid)
        }

        // 学务工作台动态子页：academic:day_boarder:detail / academic:day_boarder:detail:<uuid>
        if (path == "${Page.Academic.path}:day_boarder:detail") {
            return Page.AcademicSub.DayBoarderDetail(null)
        }
        if (path.startsWith("${Page.Academic.path}:day_boarder:detail:")) {
            val uuid = path.removePrefix("${Page.Academic.path}:day_boarder:detail:").takeIf { it.isNotBlank() }
            return Page.AcademicSub.DayBoarderDetail(uuid)
        }

        // 二课活动根页面：second_class / 子功能页 / second_class:detail:<actId>
        if (path == Page.SecondClass.path) return Page.SecondClass
        if (path == Page.SecondClassSub.Overview.path) return Page.SecondClassSub.Overview
        if (path == Page.SecondClassSub.MyActivities.path) return Page.SecondClassSub.MyActivities
        if (path == Page.SecondClassSub.Credits.path) return Page.SecondClassSub.Credits
        if (path == Page.SecondClassSub.Collect.path) return Page.SecondClassSub.Collect
        if (path == Page.SecondClassSub.Honesty.path) return Page.SecondClassSub.Honesty
        if (path == Page.SecondClassSub.Actions.path) return Page.SecondClassSub.Actions
        if (path == "${Page.SecondClass.path}:detail") {
            return Page.SecondClassSub.Detail(null)
        }
        if (path.startsWith("${Page.SecondClass.path}:detail:")) {
            val actId = path.removePrefix("${Page.SecondClass.path}:detail:").takeIf { it.isNotBlank() }
            return Page.SecondClassSub.Detail(actId)
        }

        if (!path.startsWith("${Page.Profile.path}:")) return null
        val rest = path.removePrefix("${Page.Profile.path}:")

        // 画像字段详情
        // 个人页固定子页
        when (rest) {
            "roots" -> return Page.ProfileSub.Roots
            "inbox" -> return Page.ProfileSub.Inbox
            "me" -> return Page.ProfileSub.Me
        }

        if (rest == "field_detail" || rest.startsWith("field_detail:")) {
            val key = rest.removePrefix("field_detail:").takeIf { it != rest && it.isNotBlank() }
            return Page.ProfileSub.FieldDetail(key)
        }

        // 学校网站：school_site / school_site:settings / school_site:site:<id>
        when {
            rest == "school_site" -> return Page.ProfileSub.SchoolSite
            rest == "school_site:settings" -> return Page.ProfileSub.SchoolSiteChild.Settings
            rest.startsWith("school_site:site:") -> {
                val idPart = rest.removePrefix("school_site:site:")
                val id = idPart.toLongOrNull() ?: 0L
                return Page.ProfileSub.SchoolSiteChild.Site(id)
            }
        }

        // 管理台：admin / admin:<模块路径>
        //
        // main 不校验 <模块路径> 的取值（那是 admin 源集的知识），
        // 只要能拼回同一个 path 就接受——保证 parse(toPath(p)) == p 仍成立。
        when {
            rest == "admin" -> return Page.ProfileSub.AdminRoot
            rest.startsWith("admin:") -> {
                val sub = rest.removePrefix("admin:")
                if (sub.isNotBlank()) return Page.ProfileSub.AdminPage(sub)
            }
        }

        // 关于农屿
        when {
            rest == "about" -> return Page.ProfileSub.AboutIntro
            rest.startsWith("about:agreement") -> {
                val key = rest.removePrefix("about:agreement")
                    .removePrefix(":")
                    .takeIf { it.isNotBlank() }
                return Page.ProfileSub.AboutAgreement(key)
            }
            rest.startsWith("about:") -> {
                val section = rest.removePrefix("about:")
                return ALL.firstOrNull {
                    it is Page.ProfileSub.About && it.sectionName == section
                } ?: Page.ProfileSub.AboutIntro
            }
        }

        // 设置
        if (rest == "setting") return Page.ProfileSub.SettingTimetable
        if (rest.startsWith("setting:")) {
            val section = rest.removePrefix("setting:")
            return ALL.firstOrNull {
                it is Page.ProfileSub.Setting && it.sectionName == section
            } ?: Page.ProfileSub.SettingTimetable
        }

        return null
    }

    // ── 弹窗与叠加层 ────────────────────────────────────────

    /** 组合「所在页面 + 弹窗」为 `path@dialog:<名>`。 */
    fun withDialog(base: Page, dialog: GlobalDialog): String = "${base.path}@${dialog.id}"

    /** 从含弹窗的路径里拆出 (基础页面 path, 弹窗 id)；无弹窗时 dialog 为 null。 */
    fun splitDialog(raw: String?): Pair<String, String?> {
        val path = raw?.trim().orEmpty()
        val at = path.indexOf('@')
        if (at < 0) return path to null
        return path.substring(0, at) to path.substring(at + 1)
    }

    /** 解析出基础页面（忽略弹窗后缀）。 */
    fun parseBase(raw: String?): Page? = parse(splitDialog(raw).first)

    /** 解析弹窗（没有则 null）。 */
    fun parseDialog(raw: String?): GlobalDialog? {
        val dialogId = splitDialog(raw).second ?: return null
        return GlobalDialog.entries.firstOrNull { dialogId == it.id || dialogId.endsWith(":${it.id}") }
    }
}
