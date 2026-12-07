package com.nongyu.appplus.timetable.data

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.MOCK_STUDENT_ID
import com.nongyu.appplus.timetable.model.ScheduleEntry
import com.nongyu.appplus.timetable.model.WeekRange

/**
 * 课表相关的**测试夹具**（仅 `src/test`，不进 APK）。
 *
 * ## 为什么在这里而不是 src/main
 * 这些数据原本放在 `src/main/.../TimetableMock.kt`，被生产代码（桌面小组件、详情卡）
 * 直接引用，导致发布包显示假课表。按仓库契约纪律（AGENTS.md「契约纪律」节），
 * mock 数据只允许存在于 `src/test` 或 `src/debug`。
 *
 * 生产路径的真实数据来源是 [CourseRepository] / [CourseCache]。
 *
 * ## 覆盖的形态
 * 让「按周过滤 / 单双周 / 短课 / 连堂课」这些分支都有真实可测的样本：
 * - 全周课、单周课、双周课、短课（1-8 周）、不规则 weeksList、四节大课。
 */
val TEST_COURSES: List<CourseEntry> = listOf(
    // ---------- 周一 ----------
    CourseEntry(
        id = "c-mon-1", name = "高等数学", teacher = "刘勇", room = "1-101",
        day = 0, startPeriod = 1, endPeriod = 2, weeks = WeekRange(1, 16),
    ),
    CourseEntry(
        id = "c-mon-2", name = "大学英语", teacher = "王芳", room = "2-305",
        day = 0, startPeriod = 3, endPeriod = 4, weeks = WeekRange(1, 16),
    ),
    // 单周课：只有奇数周有
    CourseEntry(
        id = "c-mon-3", name = "体育（单周）", teacher = "陈刚", room = "东操场",
        day = 0, startPeriod = 7, endPeriod = 7, weeks = WeekRange(1, 16),
        odd = true, even = false,
    ),

    // ---------- 周二 ----------
    CourseEntry(
        id = "c-tue-1", name = "线性代数", teacher = "张伟", room = "1-204",
        day = 1, startPeriod = 1, endPeriod = 2, weeks = WeekRange(1, 16),
    ),
    CourseEntry(
        id = "c-tue-2", name = "程序设计基础", teacher = "李强", room = "机房 A",
        day = 1, startPeriod = 5, endPeriod = 6, weeks = WeekRange(1, 16),
    ),
    // 双周课
    CourseEntry(
        id = "c-tue-3", name = "形势与政策（双周）", teacher = "赵敏", room = "3-201",
        day = 1, startPeriod = 9, endPeriod = 10, weeks = WeekRange(1, 16),
        odd = false, even = true,
    ),

    // ---------- 周三：四节大课，验证跨节连成一块 ----------
    CourseEntry(
        id = "c-wed-1", name = "设计基础", teacher = "孙丽", room = "艺术楼 3F",
        day = 2, startPeriod = 1, endPeriod = 4, weeks = WeekRange(1, 16),
    ),
    // 短课：只上前 8 周
    CourseEntry(
        id = "c-wed-2", name = "数据结构", teacher = "周杰", room = "1-308",
        day = 2, startPeriod = 5, endPeriod = 6, weeks = WeekRange(1, 8),
    ),

    // ---------- 周四 ----------
    CourseEntry(
        id = "c-thu-1", name = "计算机网络", teacher = "吴涛", room = "2-410",
        day = 3, startPeriod = 3, endPeriod = 4, weeks = WeekRange(1, 16),
    ),
    CourseEntry(
        id = "c-thu-2", name = "心理健康", teacher = "郑爽", room = "3-102",
        day = 3, startPeriod = 6, endPeriod = 7, weeks = WeekRange(1, 16),
    ),

    // ---------- 周五 ----------
    CourseEntry(
        id = "c-fri-1", name = "操作系统", teacher = "冯雷", room = "1-502",
        day = 4, startPeriod = 1, endPeriod = 2, weeks = WeekRange(1, 16),
    ),
    // 用 weeksList 表达不规则周次（优先于 weeks 区间）
    CourseEntry(
        id = "c-fri-2", name = "概率论", teacher = "许静", room = "2-201",
        day = 4, startPeriod = 4, endPeriod = 5, weeks = WeekRange(1, 16),
        weeksList = listOf(1, 2, 3, 5, 8, 13),
    ),

    // ---------- 周六 ----------
    CourseEntry(
        id = "c-sat-1", name = "创新创业", teacher = "何明", room = "创客空间",
        day = 5, startPeriod = 2, endPeriod = 3, weeks = WeekRange(1, 16),
    ),

    // ---------- 周日：留空，验证空白区观感 ----------
)

/** 测试日程（验证空 weeksList = 全周）。 */
val TEST_SCHEDULES: List<ScheduleEntry> = listOf(
    ScheduleEntry(
        id = "s-1",
        studentId = MOCK_STUDENT_ID,
        title = "社团例会",
        content = "每周三晚例会",
        location = "学生活动中心 201",
        day = 2,
        startPeriod = 9,
        endPeriod = 10,
        weeksList = emptyList(),   // 空 = 全周
        createdAt = "2026-09-01T00:00:00Z",
        updatedAt = "2026-09-01T00:00:00Z",
    ),
)
