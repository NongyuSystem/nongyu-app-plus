package com.nongyu.appplus.timetable.data

import java.time.LocalDate

/**
 * 学期首日的**默认锚点**。
 *
 * ## 为什么需要默认值
 * 学期首日是周次计算、日历标色、考勤统计的共同基准。用户在设置里没填过之前，
 * 必须有一个确定的起点，否则 `weekOfTerm` 无处可算。
 *
 * ## 它不是 mock 业务数据
 * 这是**配置的初始值**，运行时由 [TermStartHolder.initialize] 用用户持久化的
 * 真实值覆盖。默认值只在「用户从未设置过」时短暂生效。
 *
 * 名字里刻意**不带 MOCK**：按仓库契约纪律（AGENTS.md「契约纪律」节），
 * `src/main` 里不允许出现 mock 数据；本常量是真实业务配置的默认值，不是假数据。
 *
 * ## 为什么取周一
 * 周次算法按 7 天整数天计算，取明确的周一可避免「首日不是周一」时
 * 算周次还要先对齐（[TermStartHolder.resolveToMonday] 仍会兜底对齐）。
 */
val DEFAULT_TERM_START: LocalDate = LocalDate.of(2026, 9, 7)
