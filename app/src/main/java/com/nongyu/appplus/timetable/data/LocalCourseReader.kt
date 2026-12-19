package com.nongyu.appplus.timetable.data

import android.content.Context
import com.nongyu.appplus.timetable.logic.CourseScheduleParser
import com.nongyu.appplus.timetable.model.CourseEntry

/**
 * 桌面小组件与底栏详情卡用的**真实课表读取器**。
 *
 * ## 为什么需要它
 * `AppWidgetProvider.onUpdate` 不是协程环境，不能 `suspend` 调 [CourseRepository.load]；
 * 而课表数据本身已经落在本地 [CourseCache]（SharedPreferences）。
 * 小组件只读**本地缓存**，不发网络 —— 与维护者「本地优先，有数据就完全不请求后端」的策略一致
 * （见 [CourseCache] 类注释）。
 *
 * ## 为什么放在 main 而不是 debug
 * 这是**真实数据读取**，不是 mock：读的是 [CourseCache] 里的真实教务回传数据，
 * 经 [CourseScheduleParser] 解析成课表模型。空缓存返回空列表，不造假数据。
 *
 * ## 空列表的语义
 * 返回空表示「用户还没更新过课表」或「缓存为空」。
 * 调用方（小组件）应展示「暂无课表」类空态，**不得用样本数据兜底**。
 */
object LocalCourseReader {

    /**
     * 同步读取本地缓存的真实课表。
     *
     * @return 可落格的课程；本地无缓存时返回空列表（不是错误）
     */
    fun read(context: Context): List<CourseEntry> = read(CourseCache(context))

    internal fun read(cache: CourseCache): List<CourseEntry> {
        val items = cache.load()
        if (items.isEmpty()) return emptyList()
        return CourseScheduleParser.parse(items).entries
    }
}
