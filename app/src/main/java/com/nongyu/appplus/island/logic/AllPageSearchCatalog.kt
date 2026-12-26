package com.nongyu.appplus.island.logic

import com.nongyu.appplus.shell.model.AppPageId

/**
 * 「全部搜索」页面可检索条目（纯 Kotlin，无 Android / Compose 依赖）。
 */
data class SearchablePageItem(
    val pageId: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val keywords: List<String> = emptyList(),
)

/**
 * 应用内全页面搜索索引与匹配逻辑。
 *
 * 所有 `pageId` 均对应 `AppPageId` / `PageNavigationParser` 中真实存在的路由，不含占位或假页面。
 */
object AllPageSearchCatalog {

    val items: List<SearchablePageItem> = listOf(
        // 核心页面
        SearchablePageItem(AppPageId.TIMETABLE, "课程表", "查看每周课程、日程与提醒", "核心", listOf("课表", "上课", "日程", "timetable")),
        SearchablePageItem(AppPageId.EXPLORE, "探索", "校园动态、地图与实时聊天", "核心", listOf("动态", "帖子", "地图", "explore")),
        SearchablePageItem(AppPageId.PROFILE, "个人中心", "学籍、成绩、二课与常用入口", "核心", listOf("我的", "个人", "profile")),
        SearchablePageItem(AppPageId.PROFILE_ME, "我的资料", "个人信息、绩点与综测卡片", "核心", listOf("我", "资料", "绩点", "综测")),
        SearchablePageItem(AppPageId.PROFILE_SCORE, "成绩查询", "按学期查看各科成绩与绩点", "核心", listOf("分数", "成绩", "绩点", "gpa", "score")),
        SearchablePageItem(AppPageId.PROFILE_INBOX, "收件箱", "查看系统通知与消息提醒", "核心", listOf("通知", "消息", "inbox")),
        SearchablePageItem(AppPageId.ISLAND, "农屿浮岛", "回到 3D 生态浮岛主视图", "核心", listOf("浮岛", "全部", "island")),

        // 二课活动
        SearchablePageItem(AppPageId.SECOND_CLASS, "二课工作台", "浏览二课活动、报名与签到", "二课", listOf("第二课堂", "i川农", "活动", "second")),
        SearchablePageItem(AppPageId.SECOND_CLASS_MY_ACTIVITIES, "我的二课活动", "查看已报名与已参加的二课", "二课", listOf("已报名", "参加", "签到")),
        SearchablePageItem(AppPageId.SECOND_CLASS_CREDITS, "二课学分", "查看各模块二课学分进度", "二课", listOf("学分", "模块", "credits")),
        SearchablePageItem(AppPageId.SECOND_CLASS_COLLECT, "二课收藏", "已收藏的二课活动列表", "二课", listOf("收藏", "collect")),
        SearchablePageItem(AppPageId.SECOND_CLASS_HONESTY, "二课诚信记录", "查看诚信分与违约明细", "二课", listOf("诚信", "违约", "honesty")),
        SearchablePageItem(AppPageId.SECOND_CLASS_OVERVIEW, "二课数据总览", "二课统计与汇总信息", "二课", listOf("总览", "统计", "overview")),
        SearchablePageItem(AppPageId.SECOND_CLASS_ACTIONS, "二课操作记录", "查看二课相关操作历史", "二课", listOf("记录", "历史", "actions")),

        // 学务与校园
        SearchablePageItem(AppPageId.ACADEMIC, "学务工作台", "选课、课程、评教与学工事务", "学务", listOf("教务", "学工", "academic")),
        SearchablePageItem(AppPageId.ACADEMIC_COURSE_SELECTION, "选课 / 抢课", "查看可选课程与选课操作", "学务", listOf("选课", "抢课", "course")),
        SearchablePageItem(AppPageId.ACADEMIC_COURSES, "课程列表", "查看当前学期已选课程", "学务", listOf("课程", "列表", "courses")),
        SearchablePageItem(AppPageId.ACADEMIC_EVALUATION, "教学评教", "查看待评教课程与提交评教", "学务", listOf("评教", "评价", "evaluation")),
        SearchablePageItem(AppPageId.ACADEMIC_RETURN_CHECKIN, "回校签到", "查看与完成回校签到任务", "学务", listOf("返校", "签到", "checkin")),
        SearchablePageItem(AppPageId.ACADEMIC_FILE_QUERY, "学工文件查询", "浏览与下载学校通知文件", "学务", listOf("文件", "公告", "通知", "file")),
        SearchablePageItem(AppPageId.ACADEMIC_LEAVE, "请假管理", "查看假条记录与发起请假", "学务", listOf("请假", "假条", "销假", "leave")),
        SearchablePageItem(AppPageId.ACADEMIC_DAY_BOARDER, "校外住宿 / 走读", "查看与申请校外住宿批次", "学务", listOf("走读", "校外", "住宿", "boarder")),
        SearchablePageItem(AppPageId.LEARNING_PLATFORM, "课程学习平台", "查看学校学习平台任务看板", "学务", listOf("作业", "学习", "看板", "tasks")),
        SearchablePageItem(AppPageId.PROFILE_SCHOOL_SITE, "学校网站", "内嵌浏览器访问校内常用网站", "学务", listOf("网页", "浏览器", "教务网", "官网")),

        // 社交与探索
        SearchablePageItem(AppPageId.EXPLORE_COMPOSE, "发布动态", "发帖分享校园生活", "社交", listOf("发帖", "发布", "动态", "compose")),
        SearchablePageItem(AppPageId.EXPLORE_ME, "探索个人主页", "查看互动数据与社交功能", "社交", listOf("主页", "互动")),
        SearchablePageItem(AppPageId.EXPLORE_ME_FRIENDS, "好友列表", "查看与管理我的好友", "社交", listOf("好友", "朋友", "friends")),
        SearchablePageItem(AppPageId.EXPLORE_ME_NEW_FRIENDS, "新朋友", "查看好友申请与添加请求", "社交", listOf("申请", "添加好友")),
        SearchablePageItem(AppPageId.EXPLORE_ME_QR, "我的二维码", "展示好友名片二维码", "社交", listOf("二维码", "名片", "qr")),
        SearchablePageItem(AppPageId.EXPLORE_ME_SCAN, "智能扫码", "识别签到码、签退码与好友码", "社交", listOf("扫码", "扫一扫", "签到", "签退", "scan")),
        SearchablePageItem(AppPageId.EXPLORE_ME_CREATE_GROUP, "创建群聊", "邀请好友新建校园群聊", "社交", listOf("群聊", "建群", "group")),
        SearchablePageItem(AppPageId.EXPLORE_ME_MESSAGES, "消息列表", "查看私信与群聊会话", "社交", listOf("聊天", "私信", "消息", "messages")),
        SearchablePageItem(AppPageId.EXPLORE_ME_LIKES, "我的点赞", "查看点赞过的帖子", "社交", listOf("点赞", "喜欢", "likes")),
        SearchablePageItem(AppPageId.EXPLORE_ME_FAVORITES, "我的收藏", "查看收藏的帖子内容", "社交", listOf("收藏", "favorites")),
        SearchablePageItem(AppPageId.EXPLORE_ME_VIEWS, "浏览历史", "查看最近浏览的帖子", "社交", listOf("历史", "足迹", "views")),
        SearchablePageItem(AppPageId.EXPLORE_MY_LIKES, "我点赞的帖子", "查看我发起的点赞记录", "社交", listOf("点赞", "喜欢", "likes", "我的互动")),
        SearchablePageItem(AppPageId.EXPLORE_MY_FAVORITES, "我收藏的帖子", "查看我发起的收藏记录", "社交", listOf("收藏", "favorites", "我的互动")),
        SearchablePageItem(AppPageId.EXPLORE_MY_COMMENTS, "我的评论", "查看我发表的评论与回复", "社交", listOf("评论", "回复", "comments", "我的互动")),

        // 设置与关于
        SearchablePageItem(AppPageId.TIMETABLE_SETTING, "课表设置", "调整周次、时间与提醒偏好", "设置", listOf("课表", "设置", "提醒")),
        SearchablePageItem(AppPageId.TIMETABLE_COLOR_SCHEME, "课表配色", "切换课程卡片配色方案", "设置", listOf("颜色", "配色", "主题")),
        SearchablePageItem(AppPageId.PROFILE_SETTING_APP, "应用设置", "通用选项与缓存清理", "设置", listOf("设置", "清理", "缓存", "setting")),
        SearchablePageItem(AppPageId.PROFILE_SETTING_SKIN, "皮肤主题", "切换应用皮肤与外观风格", "设置", listOf("皮肤", "主题", "外观", "skin")),
        SearchablePageItem(AppPageId.PROFILE_SETTING_PERMISSIONS, "权限设置", "查看定位、相机与通知权限", "设置", listOf("权限", "相机", "定位")),
        SearchablePageItem(AppPageId.PROFILE_SETTING_USER, "账号与安全", "管理登录状态与账号信息", "设置", listOf("账号", "安全", "退出", "登录")),
        SearchablePageItem(AppPageId.PROFILE_ABOUT_INTRO, "关于农屿", "了解农屿与 IoT 工作室", "关于", listOf("关于", "工作室", "iot", "about")),
        SearchablePageItem(AppPageId.PROFILE_ABOUT_HISTORY, "发展历程", "查看农屿迭代与历史节点", "关于", listOf("历史", "历程", "更新")),
        SearchablePageItem(AppPageId.PROFILE_ABOUT_TEAM, "团队成员", "认识农屿背后的开发团队", "关于", listOf("团队", "成员", "加入")),
    )

    fun filter(query: String): List<SearchablePageItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return items
        return items.filter { item ->
            item.title.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.pageId.lowercase().contains(q) ||
                item.keywords.any { it.lowercase().contains(q) }
        }
    }
}
