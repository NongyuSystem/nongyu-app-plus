package com.nongyu.appplus.timetable.ui

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.nongyu.appplus.MainActivity
import com.nongyu.appplus.R
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.timetable.data.LocalCourseReader
import com.nongyu.appplus.timetable.data.weekOfTerm
import com.nongyu.appplus.timetable.logic.TimetableWidgetLogic
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import java.time.LocalDate
import java.time.LocalTime

/**
 * 桌面小组件枚举：提供「下一节课（2×1）」「今日课表（4×2）」「完整课表（4×4）」三种尺寸。
 */
enum class TimetableWidgetKind(
    val title: String,
    val sizeLabel: String,
    val description: String,
    val providerClass: Class<out AppWidgetProvider>,
) {
    NEXT_COURSE(
        title = "下一节课",
        sizeLabel = "2×1 小尺寸",
        description = "展示即将开课的课程名称、节次时间与教室",
        providerClass = NextCourseWidgetProvider::class.java,
    ),
    TODAY_TIMETABLE(
        title = "今日课表",
        sizeLabel = "4×2 中尺寸",
        description = "展示今日全部课程安排与地点",
        providerClass = TodayTimetableWidgetProvider::class.java,
    ),
    FULL_TIMETABLE(
        title = "完整课表",
        sizeLabel = "4×4 大尺寸",
        description = "展示本周每天课程总览，点击直达课表",
        providerClass = FullTimetableWidgetProvider::class.java,
    ),
}

object TimetableWidgetHost {
    fun requestPin(context: Context, kind: TimetableWidgetKind): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, kind.providerClass)
        return manager.requestPinAppWidget(provider, null, null)
    }

    internal fun launchAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

class NextCourseWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val today = LocalDate.now()
        val week = weekOfTerm(today)
        val dayIndex = today.dayOfWeek.value - 1
        val now = LocalTime.now()
        val nowMinutes = now.hour * 60 + now.minute
        val next = TimetableWidgetLogic.selectNextCourse(
            courses = LocalCourseReader.read(context),
            week = week,
            dayIndex = dayIndex,
            nowMinutes = nowMinutes,
        )
        val launchPi = TimetableWidgetHost.launchAppPendingIntent(context)
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_next_course)
            views.setTextViewText(R.id.tv_badge, if (next.isToday) "下一节课" else "下节预告")
            views.setTextViewText(R.id.tv_course_name, next.title)
            views.setTextViewText(R.id.tv_course_meta, next.subtitle)
            views.setOnClickPendingIntent(R.id.widget_root, launchPi)
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}

class TodayTimetableWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val today = LocalDate.now()
        val week = weekOfTerm(today)
        val dayIndex = today.dayOfWeek.value - 1
        val dayLabel = WEEKDAY_LABELS.getOrNull(dayIndex) ?: ""
        val items = TimetableWidgetLogic.selectTodayCourses(LocalCourseReader.read(context), week, dayIndex)
        val launchPi = TimetableWidgetHost.launchAppPendingIntent(context)
        val lineIds = intArrayOf(
            R.id.tv_today_line_1,
            R.id.tv_today_line_2,
            R.id.tv_today_line_3,
            R.id.tv_today_line_4,
        )

        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_today_timetable)
            views.setTextViewText(R.id.tv_today_header, "今日课表 · 第${week}周 $dayLabel")
            if (items.isEmpty()) {
                views.setTextViewText(lineIds[0], "今日暂无排课，好好休息")
                views.setViewVisibility(lineIds[0], View.VISIBLE)
                for (i in 1 until lineIds.size) {
                    views.setViewVisibility(lineIds[i], View.GONE)
                }
            } else {
                for (i in lineIds.indices) {
                    val item = items.getOrNull(i)
                    if (item != null) {
                        views.setTextViewText(
                            lineIds[i],
                            "${item.periodRange}  ${item.name} · ${item.room}",
                        )
                        views.setViewVisibility(lineIds[i], View.VISIBLE)
                    } else {
                        views.setViewVisibility(lineIds[i], View.GONE)
                    }
                }
            }
            views.setOnClickPendingIntent(R.id.widget_root, launchPi)
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}

class FullTimetableWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val today = LocalDate.now()
        val week = weekOfTerm(today)
        val includeWeekends = SettingsStore(context).read().showWeekends
        val summaries = TimetableWidgetLogic.summarizeWeekByDay(
            courses = LocalCourseReader.read(context),
            week = week,
            includeWeekends = includeWeekends,
        )
        val launchPi = TimetableWidgetHost.launchAppPendingIntent(context)
        val rowIds = intArrayOf(
            R.id.tv_full_day_0,
            R.id.tv_full_day_1,
            R.id.tv_full_day_2,
            R.id.tv_full_day_3,
            R.id.tv_full_day_4,
            R.id.tv_full_day_5,
            R.id.tv_full_day_6,
        )

        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_full_timetable)
            views.setTextViewText(R.id.tv_full_header, "完整课表 · 第${week}周")
            for (i in rowIds.indices) {
                val pair = summaries.getOrNull(i)
                if (pair != null) {
                    views.setTextViewText(rowIds[i], "${pair.first}：${pair.second}")
                    views.setViewVisibility(rowIds[i], View.VISIBLE)
                } else {
                    views.setViewVisibility(rowIds[i], View.GONE)
                }
            }
            views.setOnClickPendingIntent(R.id.widget_root, launchPi)
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
