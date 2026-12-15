package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.SettingsActionEntry
import com.nongyu.appplus.settings.model.SettingsChoiceEntry
import com.nongyu.appplus.settings.model.SettingsContent
import com.nongyu.appplus.settings.model.SettingsEntry
import com.nongyu.appplus.settings.model.SettingsEntryKey
import com.nongyu.appplus.settings.model.SettingsGroupHeader
import com.nongyu.appplus.settings.model.SettingsInfoEntry
import com.nongyu.appplus.settings.model.SettingsSection
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.model.SettingsSwitchEntry
import com.nongyu.appplus.settings.model.TimetableAlertMode
import com.nongyu.appplus.settings.model.BrowserUaMode

/**
 * 1. 课程表设置（分 4 小类：显示与背景 / 考勤与提醒 / 数据与视图 / 扩展与帮助）。
 */
object TimetableSettings {

    object Keys {
        val GroupDisplay = SettingsEntryKey("timetable.group.display")
        val DayWeekView = SettingsEntryKey("timetable.dayWeekView")
        val ShowWeekends = SettingsEntryKey("timetable.showWeekends")
        val StartupAsTimetable = SettingsEntryKey("timetable.startupAsTimetable")
        val BackgroundImage = SettingsEntryKey("timetable.backgroundImage")

        val GroupReminder = SettingsEntryKey("timetable.group.reminder")
        val AutoPastAttendance = SettingsEntryKey("timetable.autoPastAttendance")
        val NotifyBeforeEvent = SettingsEntryKey("timetable.notifyBeforeEvent")
        val AlertMode = SettingsEntryKey("timetable.alertMode")
        val SyncSystemCalendar = SettingsEntryKey("timetable.syncSystemCalendar")

        val GroupData = SettingsEntryKey("timetable.group.data")
        val ViewSchedules = SettingsEntryKey("timetable.viewSchedules")
        val ImportExams = SettingsEntryKey("timetable.importExams")
        val ViewCourses = SettingsEntryKey("timetable.viewCourses")
        val ViewOriginalWebTimetable = SettingsEntryKey("timetable.viewOriginalWeb")
        val TermStartDate = SettingsEntryKey("timetable.termStartDate")
        val LastSyncTime = SettingsEntryKey("timetable.lastSyncTime")
        val UpdateSchedule = SettingsEntryKey("timetable.updateSchedule")
        val QuietRefresh = SettingsEntryKey("timetable.quietRefresh")

        val GroupHelp = SettingsEntryKey("timetable.group.help")
        val AddDesktopWidget = SettingsEntryKey("timetable.addWidget")
        val FullTutorial = SettingsEntryKey("timetable.fullTutorial")
        val Feedback = SettingsEntryKey("timetable.feedback")
    }

    fun build(
        snapshot: SettingsSnapshot,
        lastSyncSummary: String,
        termStartSummary: String = "",
    ): SettingsSection = SettingsSection(
        key = SettingsSectionKey.Timetable,
        title = "课程表设置",
        entries = listOf(
            SettingsGroupHeader(Keys.GroupDisplay, "显示与背景"),
            SettingsChoiceEntry(
                key = Keys.DayWeekView,
                title = "默认视图",
                subtitle = "打开课表时先显示哪一种",
                options = listOf("周视图", "日视图"),
                selectedIndex = if (snapshot.dayMode) 1 else 0,
            ),
            SettingsSwitchEntry(
                key = Keys.ShowWeekends,
                title = "显示周末",
                subtitle = "关闭后只显示工作日",
                isOn = snapshot.showWeekends,
            ),
            SettingsSwitchEntry(
                key = Keys.StartupAsTimetable,
                title = "启动时页面为课程表",
                subtitle = "打开应用时默认直接进入课程表",
                isOn = snapshot.startupTab == SettingsLinkage.TAB_TIMETABLE,
            ),
            SettingsActionEntry(
                key = Keys.BackgroundImage,
                title = "课程表背景图片",
                subtitle = "自定义课表背景图与遮罩透明度",
            ),

            SettingsGroupHeader(Keys.GroupReminder, "考勤与提醒"),
            SettingsSwitchEntry(
                key = Keys.AutoPastAttendance,
                title = "过去的课程自动完成考勤",
                subtitle = "已结束课程自动标记为已考勤",
                isOn = snapshot.autoCompletePastAttendance,
            ),
            SettingsSwitchEntry(
                key = Keys.NotifyBeforeEvent,
                title = "课程/日程开始用通知提醒",
                subtitle = "开课或日程前发送系统通知",
                isOn = snapshot.notifyBeforeEvent,
            ),
            SettingsActionEntry(
                key = Keys.AlertMode,
                title = "开始前震动或闹钟提醒",
                subtitle = if (snapshot.alertMode == TimetableAlertMode.NONE) {
                    "当前：关闭（点击配置震动、铃声与单课提醒）"
                } else {
                    "当前：${snapshot.alertMode.label} · 提前 ${snapshot.reminderLeadMinutes} 分钟"
                },
            ),
            SettingsSwitchEntry(
                key = Keys.SyncSystemCalendar,
                title = "将课程/日程同步到系统日程",
                subtitle = "写入手机日历便于系统级提醒",
                isOn = snapshot.syncToSystemCalendar,
            ),

            SettingsGroupHeader(Keys.GroupData, "数据与视图"),
            SettingsActionEntry(
                key = Keys.ViewSchedules,
                title = "查看日程",
                subtitle = "查看并管理全部自定义日程",
            ),
            SettingsActionEntry(
                key = Keys.ImportExams,
                title = "考试安排加入课程表",
                subtitle = "拉取教务考试安排并导入为课表日程",
            ),
            SettingsActionEntry(
                key = Keys.ViewCourses,
                title = "查看课程",
                subtitle = "浏览本学期全部课程清单",
            ),
            SettingsActionEntry(
                key = Keys.ViewOriginalWebTimetable,
                title = "查看原先课表页",
                subtitle = "弹窗打开教务原始课表网页",
            ),
            SettingsActionEntry(
                key = Keys.TermStartDate,
                title = "修改开学日期",
                subtitle = if (termStartSummary.isBlank()) {
                    "开学第一天（会自动对齐到当周周一）"
                } else {
                    "当前：$termStartSummary（点选新日期，自动对齐周一）"
                },
            ),
            SettingsInfoEntry(
                key = Keys.LastSyncTime,
                title = "上次同步课表时间",
                subtitle = lastSyncSummary,
            ),
            SettingsActionEntry(
                key = Keys.UpdateSchedule,
                title = "更新课表",
                subtitle = "从教务重新拉取（60 秒内只能一次）",
            ),
            SettingsSwitchEntry(
                key = Keys.QuietRefresh,
                title = "静默刷新",
                subtitle = "更新课表成功后不弹提示",
                isOn = snapshot.quietRefresh,
            ),

            SettingsGroupHeader(Keys.GroupHelp, "扩展与帮助"),
            SettingsActionEntry(
                key = Keys.AddDesktopWidget,
                title = "在桌面添加小组件",
                subtitle = "将今日课表固定到系统桌面",
            ),
            SettingsActionEntry(
                key = Keys.FullTutorial,
                title = "课程表完整教程",
                subtitle = "日/周视图、日程添加、标尺与手势说明",
            ),
            SettingsActionEntry(
                key = Keys.Feedback,
                title = "课程表问题反馈",
                subtitle = "反馈排课、时间或同步异常",
            ),
        ),
    )
}

/**
 * 2. 活动设置（含第二课堂入口与后续活动偏好）。
 */
object ActivitySettings {
    object Keys {
        val GroupSecondClass = SettingsEntryKey("activity.group.secondClass")
        val PuLogin = SettingsEntryKey("activity.puLogin")
        val Placeholder = SettingsEntryKey("activity.placeholder")
    }

    fun build(): SettingsSection = SettingsSection(
        key = SettingsSectionKey.Activity,
        title = "活动设置",
        entries = listOf(
            SettingsGroupHeader(Keys.GroupSecondClass, "第二课堂"),
            SettingsActionEntry(
                key = Keys.PuLogin,
                title = "登录爱川农",
                subtitle = "绑定或刷新 i川农 账号，同步第二课堂学分与活动",
            ),
            SettingsInfoEntry(
                key = Keys.Placeholder,
                title = "更多活动偏好即将上线",
                subtitle = "后续版本将补充活动订阅、提醒与展示设置",
            ),
        ),
    )
}

/**
 * 3. 浏览器设置（分 3 小类：WebVPN 与网关 / 浏览与隐私 / 官网与反馈）。
 */
object BrowserSettings {
    object Keys {
        val GroupWebVpn = SettingsEntryKey("browser.group.webvpn")
        val DisableWebVpn = SettingsEntryKey("browser.disableWebVpn")
        val AlwaysUseWebVpn = SettingsEntryKey("browser.alwaysUseWebVpn")
        val SaveWebVpnCredentials = SettingsEntryKey("browser.saveWebVpnCredentials")
        val WebVpnLogin = SettingsEntryKey("browser.webVpnLogin")

        val GroupPrivacy = SettingsEntryKey("browser.group.privacy")
        val ClearOnClose = SettingsEntryKey("browser.clearOnClose")
        val BrowserUa = SettingsEntryKey("browser.ua")
        val UseSystemBrowser = SettingsEntryKey("browser.useSystemBrowser")
        val ClearWebData = SettingsEntryKey("browser.clearWebData")
        val AllowlistPolicy = SettingsEntryKey("browser.allowlistPolicy")

        val GroupMore = SettingsEntryKey("browser.group.more")
        val OfficialSite = SettingsEntryKey("browser.officialSite")
        val Feedback = SettingsEntryKey("browser.feedback")
    }

    fun build(snapshot: SettingsSnapshot): SettingsSection {
        val vpnEnabled = !snapshot.disableWebVpn
        return SettingsSection(
            key = SettingsSectionKey.Browser,
            title = "浏览器设置",
            entries = listOf(
                SettingsGroupHeader(Keys.GroupWebVpn, "WebVPN 与网关"),
                SettingsSwitchEntry(
                    key = Keys.DisableWebVpn,
                    title = "完全禁止 WebVPN",
                    subtitle = "开启后将关闭校园网关代理，不再通过 WebVPN 访问",
                    isOn = snapshot.disableWebVpn,
                ),
                SettingsSwitchEntry(
                    key = Keys.AlwaysUseWebVpn,
                    title = "访问校内网站始终使用 WebVPN",
                    subtitle = if (vpnEnabled) "校内链接自动经 WebVPN 网关访问" else "已关闭 WebVPN，当前不可用",
                    isOn = snapshot.alwaysUseWebVpnInBrowser,
                    enabled = vpnEnabled,
                ),
                SettingsSwitchEntry(
                    key = Keys.SaveWebVpnCredentials,
                    title = "保存 WebVPN 账号和密码",
                    subtitle = if (vpnEnabled) "登录后自动保存并在下次自动填充" else "已关闭 WebVPN，当前不可用",
                    isOn = snapshot.saveWebVpnCredentials,
                    enabled = vpnEnabled,
                ),
                SettingsActionEntry(
                    key = Keys.WebVpnLogin,
                    title = "登录 / 刷新 WebVPN",
                    subtitle = if (vpnEnabled) "校外访问教务与校内服务需要连接学校网关" else "已关闭 WebVPN，当前不可用",
                    enabled = vpnEnabled,
                ),

                SettingsGroupHeader(Keys.GroupPrivacy, "浏览与隐私"),
                SettingsSwitchEntry(
                    key = Keys.ClearOnClose,
                    title = "关闭浏览器时清理所有缓存和 Cookie",
                    subtitle = if (snapshot.useSystemBrowserForPartialOps) {
                        "仅清理内置浏览器数据（系统浏览器由系统管理）"
                    } else {
                        "退出内置浏览页时自动清理会话"
                    },
                    isOn = snapshot.clearBrowserOnClose,
                ),
                SettingsChoiceEntry(
                    key = Keys.BrowserUa,
                    title = "浏览器默认标识 (UA)",
                    subtitle = "切换网页请求使用的设备标识",
                    options = BrowserUaMode.entries.map { it.label },
                    selectedIndex = snapshot.browserUaMode.index,
                ),
                SettingsSwitchEntry(
                    key = Keys.UseSystemBrowser,
                    title = "部分打开浏览器操作使用系统浏览器",
                    subtitle = "外部链接与下载优先交由系统浏览器处理",
                    isOn = snapshot.useSystemBrowserForPartialOps,
                ),
                SettingsActionEntry(
                    key = Keys.ClearWebData,
                    title = "立即清理网页缓存与 Cookie",
                    subtitle = "清除内置浏览器残留的站点缓存与登录态",
                ),
                SettingsInfoEntry(
                    key = Keys.AllowlistPolicy,
                    title = "校园站点访问策略",
                    subtitle = "仅放行校内及已授权校园服务域名",
                ),

                SettingsGroupHeader(Keys.GroupMore, "官网与反馈"),
                SettingsActionEntry(
                    key = Keys.OfficialSite,
                    title = "查看农屿官网",
                    subtitle = "访问农屿项目主页与发布信息",
                ),
                SettingsActionEntry(
                    key = Keys.Feedback,
                    title = "浏览器问题反馈",
                    subtitle = "反馈网页加载、适配或自动填充问题",
                ),
            ),
        )
    }
}

/**
 * 4. 软件设置（分 3 小类：启动与检测 / 存储与版本 / 分享与共创）。
 */
object AppSettings {
    object Keys {
        val GroupStartup = SettingsEntryKey("app.group.startup")
        val StartupTab = SettingsEntryKey("app.startupTab")
        val CheckBackend = SettingsEntryKey("app.checkBackend")
        val CheckPermissions = SettingsEntryKey("app.checkPermissions")

        val GroupStorage = SettingsEntryKey("app.group.storage")
        val ClearCache = SettingsEntryKey("app.clearCache")
        val CheckUpdate = SettingsEntryKey("app.checkUpdate")
        val ResetSettings = SettingsEntryKey("app.resetSettings")

        val GroupCommunity = SettingsEntryKey("app.group.community")
        val ShareApp = SettingsEntryKey("app.shareApp")
        val BecomeDeveloper = SettingsEntryKey("app.becomeDeveloper")
        val Feedback = SettingsEntryKey("app.feedback")
    }

    fun build(
        snapshot: SettingsSnapshot,
        cacheSizeText: String,
        versionSummary: String,
    ): SettingsSection = SettingsSection(
        key = SettingsSectionKey.App,
        title = "软件设置",
        entries = listOf(
            SettingsGroupHeader(Keys.GroupStartup, "启动与检测"),
            SettingsActionEntry(
                key = Keys.StartupTab,
                title = "启动时的页面",
                subtitle = "当前：${listOf("全部", "课表", "探索", "个人").getOrElse(snapshot.startupTab) { "全部" }}",
            ),
            SettingsActionEntry(
                key = Keys.CheckBackend,
                title = "检测后端连接",
                subtitle = "检测服务器连接状态与响应延迟",
            ),
            SettingsActionEntry(
                key = Keys.CheckPermissions,
                title = "检测软件权限",
                subtitle = "查看定位、通知与日历权限状态",
            ),

            SettingsGroupHeader(Keys.GroupStorage, "存储与版本"),
            SettingsActionEntry(
                key = Keys.ClearCache,
                title = "清理本地缓存",
                subtitle = "当前缓存占用 $cacheSizeText",
            ),
            SettingsActionEntry(
                key = Keys.CheckUpdate,
                title = "版本与更新",
                subtitle = versionSummary,
            ),
            SettingsActionEntry(
                key = Keys.ResetSettings,
                title = "恢复默认设置",
                subtitle = "恢复全部默认设置，或按分类重置部分选项",
            ),

            SettingsGroupHeader(Keys.GroupCommunity, "分享与共创"),
            SettingsActionEntry(
                key = Keys.ShareApp,
                title = "分享给朋友",
                subtitle = "分享农屿 App 给校内同学",
            ),
            SettingsActionEntry(
                key = Keys.BecomeDeveloper,
                title = "成为开发者",
                subtitle = "加入农屿开源与校园共创团队",
            ),
            SettingsActionEntry(
                key = Keys.Feedback,
                title = "软件反馈",
                subtitle = "提交功能建议或异常报告",
            ),
        ),
    )
}

/**
 * 5. 用户设置（分 3 小类：账号与凭证 / 内容与消息 / 账号安全操作）。
 */
object UserSettings {
    object Keys {
        val GroupAccount = SettingsEntryKey("user.group.account")
        val CurrentAccount = SettingsEntryKey("user.currentAccount")
        val TokenValidity = SettingsEntryKey("user.tokenValidity")
        val LoginDevices = SettingsEntryKey("user.loginDevices")
        val BindEmail = SettingsEntryKey("user.bindEmail")
        val ChangePassword = SettingsEntryKey("user.changePassword")
        val WebVpnLogin = SettingsEntryKey("user.webVpnLogin")

        val GroupContent = SettingsEntryKey("user.group.content")
        val PostManage = SettingsEntryKey("user.postManage")
        val MessageManage = SettingsEntryKey("user.messageManage")

        val GroupJump = SettingsEntryKey("user.group.jump")
        val GoProfileMe = SettingsEntryKey("user.goProfileMe")
        val GoExploreMe = SettingsEntryKey("user.goExploreMe")
        val GoExploreFriends = SettingsEntryKey("user.goExploreFriends")
        val GoExploreMessages = SettingsEntryKey("user.goExploreMessages")
        val GoExploreQr = SettingsEntryKey("user.goExploreQr")

        val GroupSecurity = SettingsEntryKey("user.group.security")
        val Logout = SettingsEntryKey("user.logout")
        val FreezeAccount = SettingsEntryKey("user.freezeAccount")
        val DeleteAccount = SettingsEntryKey("user.deleteAccount")
    }

    fun build(
        snapshot: SettingsSnapshot,
        accountSummary: String,
        tokenValiditySummary: String,
        isSignedIn: Boolean,
    ): SettingsSection {
        val accountEntries = mutableListOf<SettingsEntry>(
            SettingsGroupHeader(Keys.GroupAccount, "账号与凭证"),
            SettingsInfoEntry(
                key = Keys.CurrentAccount,
                title = "当前登录账号",
                subtitle = accountSummary,
            ),
            SettingsActionEntry(
                key = Keys.TokenValidity,
                title = "凭证有效期",
                subtitle = tokenValiditySummary,
                enabled = isSignedIn,
            ),
            SettingsActionEntry(
                key = Keys.LoginDevices,
                title = "登录设备",
                subtitle = "查看当前设备标识与登录会话信息",
            ),
            SettingsActionEntry(
                key = Keys.BindEmail,
                title = "绑定邮箱",
                subtitle = "用于平台登录与安全找回",
            ),
            SettingsActionEntry(
                key = Keys.ChangePassword,
                title = "修改密码",
                subtitle = "查看或更改账号密码指引",
            ),
            SettingsActionEntry(
                key = Keys.WebVpnLogin,
                title = "登录 / 刷新 WebVPN",
                subtitle = if (snapshot.disableWebVpn) {
                    "已关闭 WebVPN，当前不可用"
                } else {
                    "校外访问教务与校内服务需要连接学校网关"
                },
                enabled = !snapshot.disableWebVpn,
            ),

            SettingsGroupHeader(Keys.GroupContent, "内容与消息"),
            SettingsActionEntry(
                key = Keys.PostManage,
                title = "帖子管理",
                subtitle = "查看与管理自己发布的帖子",
            ),
            SettingsActionEntry(
                key = Keys.MessageManage,
                title = "信息管理",
                subtitle = "查看校内通知与系统消息",
            ),

            SettingsGroupHeader(Keys.GroupJump, "快捷跳转"),
            SettingsActionEntry(
                key = Keys.GoProfileMe,
                title = "个人中心（我）",
                subtitle = "查看学校档案、农屿信息与公开资料配置",
            ),
            SettingsActionEntry(
                key = Keys.GoExploreMe,
                title = "探索 · 我的主页",
                subtitle = "查看发帖、点赞、收藏与浏览记录",
            ),
            SettingsActionEntry(
                key = Keys.GoExploreFriends,
                title = "朋友与群聊",
                subtitle = "搜索好友、管理新朋友申请与群聊",
            ),
            SettingsActionEntry(
                key = Keys.GoExploreMessages,
                title = "社交信息",
                subtitle = "查看农屿社区互动与系统通知",
            ),
            SettingsActionEntry(
                key = Keys.GoExploreQr,
                title = "我的二维码",
                subtitle = "展示或刷新加好友二维码",
            ),
        )

        if (isSignedIn) {
            accountEntries += listOf(
                SettingsGroupHeader(Keys.GroupSecurity, "账号安全操作"),
                SettingsActionEntry(
                    key = Keys.Logout,
                    title = "退出当前登录",
                    subtitle = "清除本机凭证并返回登录页面",
                    emphasis = true,
                ),
                SettingsActionEntry(
                    key = Keys.FreezeAccount,
                    title = "冻结账号",
                    subtitle = "临时锁定账号登录权限",
                ),
                SettingsActionEntry(
                    key = Keys.DeleteAccount,
                    title = "注销账号",
                    subtitle = "永久移除账号与关联个人数据",
                    emphasis = true,
                ),
            )
        }

        return SettingsSection(
            key = SettingsSectionKey.User,
            title = "用户设置",
            entries = accountEntries,
        )
    }
}

/**
 * 6. 权限与协议管理。
 */
object PermissionsSettings {
    object Keys {
        val CheckPermissions = SettingsEntryKey("permissions.check")
        val SystemPermissions = SettingsEntryKey("permissions.system")
        val Agreements = SettingsEntryKey("permissions.agreements")
    }

    fun build(): SettingsSection = SettingsSection(
        key = SettingsSectionKey.Permissions,
        title = "权限与协议管理",
        entries = listOf(
            SettingsActionEntry(
                key = Keys.CheckPermissions,
                title = "检测权限",
                subtitle = "一键检查定位、通知、日历等运行时权限",
            ),
            SettingsActionEntry(
                key = Keys.SystemPermissions,
                title = "系统应用权限",
                subtitle = "前往系统设置管理全部应用权限",
            ),
            SettingsActionEntry(
                key = Keys.Agreements,
                title = "用户协议与隐私条款",
                subtitle = "前往「关于农屿」查看并管理协议授权",
            ),
        ),
    )
}

/**
 * 7. 皮肤设置。
 */
object SkinSettings {
    object Keys {
        val ProfileNightMode = SettingsEntryKey("skin.profileNightMode")
        val CurrentSkin = SettingsEntryKey("skin.currentSkin")
    }

    fun build(
        profileNightMode: Boolean,
        skinLabel: String,
    ): SettingsSection = SettingsSection(
        key = SettingsSectionKey.Skin,
        title = "皮肤设置",
        entries = listOf(
            SettingsSwitchEntry(
                key = Keys.ProfileNightMode,
                title = "个人页夜间氛围",
                subtitle = if (profileNightMode) "当前为星夜模式" else "当前为晴日模式",
                isOn = profileNightMode,
            ),
            SettingsInfoEntry(
                key = Keys.CurrentSkin,
                title = "当前主题皮肤",
                subtitle = skinLabel,
            ),
        ),
    )
}

/**
 * 8. 关于农屿快捷入口。
 */
object AboutShortcutSettings {
    object Keys {
        val OpenAbout = SettingsEntryKey("about.open")
    }

    fun build(): SettingsSection = SettingsSection(
        key = SettingsSectionKey.About,
        title = "关于农屿",
        entries = listOf(
            SettingsActionEntry(
                key = Keys.OpenAbout,
                title = "打开「关于农屿」",
                subtitle = "查看版本历史、开发团队、荣誉与协议信息",
            ),
        ),
    )
}

/**
 * 全部分区的注册表。
 */
object SettingsBuilders {

    fun buildContent(
        snapshot: SettingsSnapshot = SettingsSnapshot(),
        accountSummary: String = "未登录",
        tokenValiditySummary: String = "未登录",
        isSignedIn: Boolean = false,
        skinLabel: String = "内置默认皮肤",
        cacheSizeText: String = "0 B",
        versionSummary: String = "",
        lastSyncSummary: String = "尚未同步",
        termStartSummary: String = "",
    ): SettingsContent = SettingsContent(
        sections = listOf(
            TimetableSettings.build(
                snapshot = snapshot,
                lastSyncSummary = lastSyncSummary,
                termStartSummary = termStartSummary,
            ),
            ActivitySettings.build(),
            BrowserSettings.build(snapshot = snapshot),
            AppSettings.build(
                snapshot = snapshot,
                cacheSizeText = cacheSizeText,
                versionSummary = versionSummary,
            ),
            UserSettings.build(
                snapshot = snapshot,
                accountSummary = accountSummary,
                tokenValiditySummary = tokenValiditySummary,
                isSignedIn = isSignedIn,
            ),
            PermissionsSettings.build(),
            SkinSettings.build(
                profileNightMode = snapshot.profileNightMode,
                skinLabel = skinLabel,
            ),
            AboutShortcutSettings.build(),
        ) + SettingsExtensionPoint.sections(),
    )
}
