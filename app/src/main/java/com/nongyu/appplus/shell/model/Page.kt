package com.nongyu.appplus.shell.model

/**
 * 全局「当前页面」真源（SSOT，纯 Kotlin，无 Android / Compose 依赖）。
 *
 * ## 为什么用密封类层级而不是一堆字符串常量
 *
 * 旧实现是 `object AppPageId { const val PROFILE = "profile"; const val PROFILE_INBOX = "profile:inbox" ... }`：
 * - `"profile"` 在 8 个常量里重复，改一次要改多处，漏一处就是**运行时静默不匹配**；
 * - 二级/三级与一级在**类型上无关**，判断层级只能靠 `startsWith("profile:")`，写错一个字符编译器不管；
 * - 新增页面不会被编译器提醒"你还没处理父级"。
 *
 * 本文件把页面建成**一棵树**：谁的父级是谁由嵌套结构表达，`path` 由结构推导而非手写。
 * 新增页面必须给出父级，`when (page)` 天然可按 `is Page.ProfileSub` 判层级。
 *
 * ## path 格式（保持与旧实现完全一致，避免破坏已有跳转/日志）
 * - 根：`all` / `timetable` / `explore` / `profile` / `login`
 * - 子：`<父>:<子>`，如 `profile:inbox`、`profile:setting:browser`
 * - 动态：`profile:school_site:site:7`、`profile:field_detail:studentNo`
 * - 弹窗叠加：`<所在页面>@dialog:<名>`
 */
sealed interface Page {
    /** 完整页面标识（含父级前缀）。 */
    val path: String

    // ── 根节点 ──────────────────────────────────────────────

    /** 登录域（其子页是登录方式）。 */
    sealed interface Login : Page {
        data object CampusPassword : Login { override val path = "login:campus:password" }
        data object CampusPhone : Login { override val path = "login:campus:phone" }
        data object CampusWechat : Login { override val path = "login:campus:wechat" }
        data object PlatformPassword : Login { override val path = "login:platform:password" }
        data object PlatformMail : Login { override val path = "login:platform:mail" }
        data object PlatformOauth : Login { override val path = "login:platform:oauth" }
    }

    data object All : Page { override val path = "all" }

    data object Timetable : Page { override val path = "timetable" }

    data object Explore : Page { override val path = "explore" }

    // ── 探索页子页 ──────────────────────────────────────────

    sealed interface ExploreSub : Page {
        val childPath: String
        override val path: String get() = "${Explore.path}:$childPath"

        data object Compose : ExploreSub { override val childPath = "compose" }
        data object Me : ExploreSub { override val childPath = "me" }
        data object MeFriends : ExploreSub { override val childPath = "me:friends" }
        data object MeNewFriends : ExploreSub { override val childPath = "me:friends:new" }
        data object MeQr : ExploreSub { override val childPath = "me:qr" }
        data object MeScan : ExploreSub { override val childPath = "me:scan" }
        data object MeCreateGroup : ExploreSub { override val childPath = "me:create-group" }
        data object MeMessages : ExploreSub { override val childPath = "me:messages" }
        data object MeLikes : ExploreSub { override val childPath = "me:likes" }
        data object MeFavorites : ExploreSub { override val childPath = "me:favorites" }
        data object MeViews : ExploreSub { override val childPath = "me:views" }
        data object UserDetail : ExploreSub { override val childPath = "user" }
        data object Settings : ExploreSub { override val childPath = "settings" }
    }

    data object Profile : Page { override val path = "profile" }

    // ── 课程表子页 ──────────────────────────────────────────

    sealed interface TimetableSub : Page {
        val childPath: String
        override val path: String get() = "${Timetable.path}:$childPath"

        data object Setting : TimetableSub { override val childPath = "setting" }
        data object AddSchedule : TimetableSub { override val childPath = "add_schedule" }
        data object ScheduleDetail : TimetableSub { override val childPath = "schedule_detail" }
        data object Ruler : TimetableSub { override val childPath = "ruler" }

        sealed interface CourseDetail : TimetableSub {
            override val childPath: String get() = "course_detail"
            data object Root : CourseDetail
            data object Location : TimetableSub {
                override val childPath: String get() = "course_detail:location"
            }
            data object Week : TimetableSub {
                override val childPath: String get() = "course_detail:week"
            }
            data object Nav : TimetableSub {
                override val childPath: String get() = "course_detail:nav"
            }
        }
    }

    // ── 个人页子页 ──────────────────────────────────────────

    sealed interface ProfileSub : Page {
        val childPath: String
        override val path: String get() = "${Profile.path}:$childPath"

        data object Roots : ProfileSub { override val childPath = "roots" }
        data object Inbox : ProfileSub { override val childPath = "inbox" }
        data object Me : ProfileSub { override val childPath = "me" }

        /** 成绩详情子窗体（从「我」页成绩卡片进入，可按学期查看具体课程）。 */
        data object Score : ProfileSub { override val childPath = "score" }

        /** 二课活动子窗体（从「我」页二课分卡片进入，查看参与过的二课与详情）。 */
        data object SecondClass : ProfileSub { override val childPath = "second_class" }

        /** 画像字段详情（子键动态）。 */
        data class FieldDetail(val fieldKey: String? = null) : ProfileSub {
            override val childPath: String
                get() = if (fieldKey.isNullOrBlank()) "field_detail" else "field_detail:$fieldKey"
        }

        // ── 学校网站浏览器（三级） ─────────────────────────

        /** 浏览器页本身。 */
        data object SchoolSite : ProfileSub { override val childPath = "school_site" }

        /** 浏览器页内的子页（四级）。它**仍是个人页子页**，因此继承 [ProfileSub]。 */
        sealed interface SchoolSiteChild : ProfileSub {
            val subPath: String
            override val childPath: String get() = "school_site:$subPath"

            /** 浏览器页内的专属设置子窗体。 */
            data object Settings : SchoolSiteChild { override val subPath = "settings" }

            /**
             * 浏览器页内打开的某个站点。
             *
             * [siteId] 来自后端清单；0 表示用户手输 URL（无后端 id）。
             */
            data class Site(val siteId: Long) : SchoolSiteChild {
                override val subPath: String
                    get() = "site:${if (siteId > 0) siteId.toString() else "manual"}"
            }
        }

        // ── 管理台（三级） ────────────────────────────────
        //
        // main 侧只知道「进了管理台」这一层；管理台内部的模块/子页由
        // `src/admin` 自己的 AdminPage 层级负责（那边不进 main，main 不 import）。
        //
        // 为什么要这个占位：管理台原先完全不在 Page SSOT 里，`NongyuPage` 日志
        // 因此永远看不到管理台，排查时无法确认「当时在管理台哪一层」。
        // 有了它，日志与深链至少能落到 `profile:admin`。

        /** 管理台根（三级）。 */
        data object AdminRoot : ProfileSub { override val childPath = "admin" }

        /**
         * 管理台内的具体页面（四级）。
         *
         * [subPath] 由 admin 源集上报的模块路径给出（如 `users`、`about/honors`）。
         * **main 不认识那些取值**，只负责原样拼进 path 并写日志——
         * 因此这里用 String 而不是枚举，避免 main 反向依赖 admin 的模块清单。
         */
        data class AdminPage(val subPath: String) : ProfileSub {
            override val childPath: String
                get() = if (subPath.isBlank()) "admin" else "admin:$subPath"
        }

        // ── 设置（三级 + 四级） ────────────────────────────

        sealed interface Setting : ProfileSub {
            override val childPath: String get() = "setting:$sectionName"

            /** 分区名，与后端/设置面板的 `SettingsSectionKey.name` 对应。 */
            val sectionName: String
        }

        data object SettingTimetable : Setting { override val sectionName = "timetable" }
        data object SettingActivity : Setting { override val sectionName = "activity" }
        data object SettingBrowser : Setting { override val sectionName = "browser" }
        data object SettingApp : Setting { override val sectionName = "app" }
        data object SettingUser : Setting { override val sectionName = "user" }
        data object SettingPermissions : Setting { override val sectionName = "permissions" }
        data object SettingSkin : Setting { override val sectionName = "skin" }
        data object SettingAbout : Setting { override val sectionName = "about" }

        // ── 关于农屿（三级 + 四级） ────────────────────────

        sealed interface About : ProfileSub {
            override val childPath: String get() = "about:$sectionName"
            val sectionName: String
        }

        data object AboutIntro : About { override val sectionName = "intro" }
        data object AboutHistory : About { override val sectionName = "history" }
        data object AboutHonor : About { override val sectionName = "honor" }
        data object AboutTeam : About { override val sectionName = "team" }
        data object AboutOther : About { override val sectionName = "other" }

        data class AboutAgreement(val agreementKey: String? = null) : About {
            override val sectionName: String
                get() = "agreement" + (agreementKey?.takeIf { it.isNotBlank() }?.let { ":$it" } ?: "")
        }
    }
}

/**
 * 全局弹窗（叠加在当前页之上，用 `@dialog:<名>` 后缀）。
 */
enum class GlobalDialog(val id: String) {
    WebVpn("dialog:webvpn"),
    Update("dialog:update"),
    Logout("dialog:logout"),
}

/** 星云球交互层（不是普通页面，单独列出）。 */
enum class OrbLayer(val path: String) {
    Listening("orb:listening"),
    Input("orb:input"),
}
