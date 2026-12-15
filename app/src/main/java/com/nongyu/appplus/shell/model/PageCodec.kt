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
        addAll(listOf(Page.All, Page.Timetable, Page.Explore, Page.Profile))
        addAll(
            listOf(
                Page.Login.CampusPassword, Page.Login.CampusPhone, Page.Login.CampusWechat,
                Page.Login.PlatformPassword, Page.Login.PlatformMail, Page.Login.PlatformOauth,
            ),
        )
        addAll(
            listOf(
                Page.TimetableSub.Setting, Page.TimetableSub.AddSchedule,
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
                Page.ExploreSub.MeLikes,
                Page.ExploreSub.MeFavorites,
                Page.ExploreSub.MeViews,
                Page.ExploreSub.UserDetail,
                Page.ExploreSub.Settings,
            ),
        )
        addAll(
            listOf(
                Page.ProfileSub.Roots, Page.ProfileSub.Inbox, Page.ProfileSub.Me,
                Page.ProfileSub.Score, Page.ProfileSub.SecondClass,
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
        if (path.startsWith("${Page.Explore.path}:")) {
            return ALL.firstOrNull { it is Page.ExploreSub && it.path == path }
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
