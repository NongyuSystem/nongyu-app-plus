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

    /** 全部搜索子页（从「全部」浮岛页顶部搜索栏进入，深链 `nongyu://page/all:search`）。 */
    data object AllSearch : Page { override val path = "all:search" }

    data object Timetable : Page { override val path = "timetable" }

    data object Explore : Page { override val path = "explore" }

    /**
     * 全局指导覆盖层（根级深链 `nongyu://page/guide:<key>`）。
     */
    data class GuideOverlay(val guideKey: String) : Page {
        override val path: String = "guide:$guideKey"
    }

    /**
     * 课程学习平台根页面（独立于 Tab 的页面根，深链 `nongyu://page/learning_platform`）。
     *
     * 当前仅通过深链进入（不接入可见 UI 入口），展示后端 `/school/tasks/board` 任务板数据。
     */
    data object LearningPlatform : Page { override val path = "learning_platform" }

    /**
     * 农屿迷你生态星球根页面（独立于 Tab 的页面根，深链 `nongyu://page/island`）。
     */
    data object Island : Page { override val path = "island" }

    /**
     * 学务工作台根页面（独立于 Tab 的页面根，深链 `nongyu://page/academic`）。
     */
    data object Academic : Page { override val path = "academic" }

    /** 学务工作台子页（挂在根 [Academic] 下）。 */
    sealed interface AcademicSub : Page {
        val childPath: String
        override val path: String get() = "${Academic.path}:$childPath"

        data object CourseSelection : AcademicSub { override val childPath = "course_selection" }
        data object Courses : AcademicSub { override val childPath = "courses" }
        data object Evaluation : AcademicSub { override val childPath = "evaluation" }

        /** 评教表单子页（支持深链 `nongyu://page/academic:evaluation:form:<bh>`）。 */
        data class EvaluationForm(val bh: String? = null) : AcademicSub {
            override val childPath: String
                get() = if (bh.isNullOrBlank()) "evaluation:form" else "evaluation:form:$bh"
        }

        /** 回校签到任务列表子页（深链 `nongyu://page/academic:return_checkin`）。 */
        data object ReturnCheckin : AcademicSub { override val childPath = "return_checkin" }

        /** 回校签到任务详情/签到页（深链 `nongyu://page/academic:return_checkin:detail:<uuid>`）。 */
        data class ReturnCheckinDetail(val uuid: String? = null) : AcademicSub {
            override val childPath: String
                get() = if (uuid.isNullOrBlank()) "return_checkin:detail" else "return_checkin:detail:$uuid"
        }

        /** 学工文件查询列表页（深链 `nongyu://page/academic:file_query`）。 */
        data object FileQuery : AcademicSub { override val childPath = "file_query" }

        /** 学工文件查询详情/预览页（深链 `nongyu://page/academic:file_query:detail:<uuid>`）。 */
        data class FileQueryDetail(val uuid: String? = null) : AcademicSub {
            override val childPath: String
                get() = if (uuid.isNullOrBlank()) "file_query:detail" else "file_query:detail:$uuid"
        }

        /** 学工请假列表页（深链 `nongyu://page/academic:leave`）。 */
        data object Leave : AcademicSub { override val childPath = "leave" }

        /** 学工请假申请表单页（深链 `nongyu://page/academic:leave:apply`）。 */
        data object LeaveApply : AcademicSub { override val childPath = "leave:apply" }

        /** 学工假条详情/销假撤假页（深链 `nongyu://page/academic:leave:detail:<uuid>`）。 */
        data class LeaveDetail(val uuid: String? = null) : AcademicSub {
            override val childPath: String
                get() = if (uuid.isNullOrBlank()) "leave:detail" else "leave:detail:$uuid"
        }

        /** 学工校外住宿（走读）列表与批次页（深链 `nongyu://page/academic:day_boarder`）。 */
        data object DayBoarder : AcademicSub { override val childPath = "day_boarder" }

        /** 学工校外住宿（走读）申请页（深链 `nongyu://page/academic:day_boarder:apply`）。 */
        data object DayBoarderApply : AcademicSub { override val childPath = "day_boarder:apply" }

        /** 学工校外住宿（走读）详情页（深链 `nongyu://page/academic:day_boarder:detail:<uuid>`）。 */
        data class DayBoarderDetail(val uuid: String? = null) : AcademicSub {
            override val childPath: String
                get() = if (uuid.isNullOrBlank()) "day_boarder:detail" else "day_boarder:detail:$uuid"
        }
    }

    /**
     * 二课活动根页面（独立于 Tab 的页面根，深链 `nongyu://page/second_class`）。
     *
     * 二课活动不再挂在个人页下：列表与详情同属一个页面根，
     * 从探索直达详情时不必先经过个人页的「我的二课」列表。
     */
    data object SecondClass : Page { override val path = "second_class" }

    /** 二课活动子页（挂在根 [SecondClass] 下）。 */
    sealed interface SecondClassSub : Page {
        val childPath: String
        override val path: String get() = "${SecondClass.path}:$childPath"

        /**
         * 二课活动总览页（只读展示此前未接入 UI 的二课读接口，深链 `nongyu://page/second_class:overview`）。
         */
        data object Overview : SecondClassSub { override val childPath = "overview" }
        data object MyActivities : SecondClassSub { override val childPath = "my_activities" }
        data object Credits : SecondClassSub { override val childPath = "credits" }
        data object Collect : SecondClassSub { override val childPath = "collect" }
        data object Honesty : SecondClassSub { override val childPath = "honesty" }
        data object Actions : SecondClassSub { override val childPath = "actions" }

        /**
         * 二课活动详情页（动态 actId）。
         *
         * [actId] 是上游活动 id；空 actId 落到 `second_class:detail`（无具体活动），
         * 便于日志里识别。
         */
        data class Detail(val actId: String? = null) : SecondClassSub {
            override val childPath: String
                get() = if (actId.isNullOrBlank()) "detail" else "detail:$actId"
        }
    }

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
        data class MeChat(val conversationId: Long? = null) : ExploreSub {
            override val childPath: String
                get() = if (conversationId != null && conversationId > 0L) {
                    "me:chat:$conversationId"
                } else {
                    "me:chat"
                }
        }
        data object MeLikes : ExploreSub { override val childPath = "me:likes" }
        data object MeFavorites : ExploreSub { override val childPath = "me:favorites" }
        data object MeViews : ExploreSub { override val childPath = "me:views" }
        /** 发起侧「我的互动」三个模式（与接收侧作品工作台 me:* 区分）。 */
        data object MyLikes : ExploreSub { override val childPath = "my:likes" }
        data object MyFavorites : ExploreSub { override val childPath = "my:favorites" }
        data object MyComments : ExploreSub { override val childPath = "my:comments" }
        data object UserDetail : ExploreSub { override val childPath = "user" }
        data object Settings : ExploreSub { override val childPath = "settings" }

        /**
         * 帖子详情页（动态 postId）。
         *
         * [postId] 为空或非正数时落到 `explore:post`（无具体帖子），便于日志里识别。
         */
        data class PostDetail(val postId: Long? = null) : ExploreSub {
            override val childPath: String
                get() = if (postId == null || postId <= 0L) "post" else "post:$postId"
        }
    }

    data object Profile : Page { override val path = "profile" }

    // ── 课程表子页 ──────────────────────────────────────────

    sealed interface TimetableSub : Page {
        val childPath: String
        override val path: String get() = "${Timetable.path}:$childPath"

        data object Setting : TimetableSub { override val childPath = "setting" }
        data object ColorScheme : TimetableSub { override val childPath = "color_scheme" }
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
