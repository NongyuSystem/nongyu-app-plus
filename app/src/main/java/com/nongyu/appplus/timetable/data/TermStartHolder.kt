package com.nongyu.appplus.timetable.data

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 学期首日（开学日期）的**全局 SSOT**（运行时容器）。
 *
 * ## 为什么放在 timetable/data 而不是 settings
 * 分层规则是 `timetable ← shell/settings`（timetable 不能反向依赖上层）。
 * 开学日是课表领域的核心锚点，被周次计算、日历标色、考勤统计等 timetable 内部
 * 多处消费；因此 SSOT 必须住在 timetable 层，settings 只负责**写入**它。
 *
 * ## 周一对齐（维护者拍板）
 * 现有算法假设开学日就是周一（`weekOfTerm` 按 7 天取整、`AttendanceStats`
 * 按 `termStart + 周偏移 + 星期几` 定位）。若用户选了非周一，统一用
 * [resolveToMonday] 对齐到**所在周的周一**，避免改动多处算法。
 *
 * 持久化由 settings 侧的 `SettingsStore` 负责（存 epochDay），
 * 启动时经 [initialize] 灌入；设置页改日期时经 [setTermStart] 写回并自动落盘。
 */
object TermStartHolder {
    private val _termStart = mutableStateOf(DEFAULT_TERM_START)

    /** 当前学期首日（Compose 可观察）。 */
    val termStart: State<LocalDate> get() = _termStart

    /** 当前学期首日（即时值）。 */
    val current: LocalDate get() = _termStart.value

    /** 启动时用持久化值初始化。 */
    fun initialize(value: LocalDate) {
        val monday = resolveToMonday(value)
        if (_termStart.value != monday) _termStart.value = monday
    }

    /** 设置页修改开学日期；内部自动对齐到周一。 */
    fun setTermStart(value: LocalDate) {
        initialize(value)
    }

    /** 把任意日期对齐到它所在周的周一（ISO：周一=1）。 */
    fun resolveToMonday(value: LocalDate): LocalDate =
        value.minusDays((value.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

    /** 恢复默认（测试用）。 */
    internal fun reset() {
        _termStart.value = DEFAULT_TERM_START
    }
}
