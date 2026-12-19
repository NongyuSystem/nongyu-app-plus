package com.nongyu.appplus.timetable.ui

import android.app.PendingIntent
import com.nongyu.appplus.timetable.data.CourseUserStore
import com.nongyu.appplus.timetable.data.DEFAULT_TERM_START
import com.nongyu.appplus.timetable.logic.TimetableColorConfig
import com.nongyu.appplus.timetable.logic.TimetableColorPreset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.nongyu.appplus.timetable.model.coursesInWeek
import com.nongyu.appplus.timetable.model.mergeAdjacent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.nongyu.appplus.shell.model.AppPageId
import android.view.View
import android.widget.RemoteViews
import com.nongyu.appplus.MainActivity
import com.nongyu.appplus.R
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.timetable.data.CourseCache
import com.nongyu.appplus.timetable.data.LocalCourseReader
import com.nongyu.appplus.timetable.model.CourseEntry
import java.util.concurrent.Executors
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
            action = Intent.ACTION_VIEW
            data = Uri.parse("nongyu://page/${AppPageId.TIMETABLE}")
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

abstract class CourseWidgetProvider : AppWidgetProvider() {
    final override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        val app = context.applicationContext
        executor.execute {
            try {
                val cache = CourseCache(app)
                val raw = LocalCourseReader.read(cache)
                val deleted = if (raw.isEmpty()) emptySet() else runBlocking {
                    CourseUserStore(app).deletedIds().first()
                }
                val courses = raw.filterNot { it.id in deleted }
                render(app, manager, ids, cache.signedIn, courses)
                if (cache.signedIn && raw.isEmpty()) WidgetSyncJob.schedule(app)
            } finally {
                pending?.finish()
            }
        }
    }

    protected abstract fun render(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        signedIn: Boolean,
        courses: List<CourseEntry>,
    )

    private companion object {
        val executor = Executors.newSingleThreadExecutor()
    }
}

class NextCourseWidgetProvider : CourseWidgetProvider() {
    override fun render(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        signedIn: Boolean,
        courses: List<CourseEntry>,
    ) {
        val today = LocalDate.now()
        val settings = SettingsStore(context).read()
        val start = settings.termStartEpochDay
        val week = weekOfTerm(today, if (start == 0L) DEFAULT_TERM_START else LocalDate.ofEpochDay(start))
        val dayIndex = today.dayOfWeek.value - 1
        val now = LocalTime.now()
        val nowMinutes = now.hour * 60 + now.minute
        val next = TimetableWidgetLogic.selectNextCourse(
            courses = courses,
            week = week,
            dayIndex = dayIndex,
            nowMinutes = nowMinutes,
        )
        val launchPi = TimetableWidgetHost.launchAppPendingIntent(context)
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_next_course)
            views.setTextViewText(R.id.tv_badge, if (next.isToday) "下一节课" else "下节预告")
            views.setTextViewText(R.id.tv_course_name, if (!signedIn) "请先登录" else if (courses.isEmpty()) "暂无课表" else next.title)
            views.setTextViewText(R.id.tv_course_meta, if (!signedIn) "登录农屿后自动同步" else if (courses.isEmpty()) "点击查看课表" else next.subtitle)
            views.setOnClickPendingIntent(R.id.widget_root, launchPi)
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}

class TodayTimetableWidgetProvider : CourseWidgetProvider() {
    override fun render(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        signedIn: Boolean,
        courses: List<CourseEntry>,
    ) {
        val today = LocalDate.now()
        val settings = SettingsStore(context).read()
        val start = settings.termStartEpochDay
        val week = weekOfTerm(today, if (start == 0L) DEFAULT_TERM_START else LocalDate.ofEpochDay(start))
        val dayIndex = today.dayOfWeek.value - 1
        val dayLabel = WEEKDAY_LABELS.getOrNull(dayIndex) ?: ""
        val items = TimetableWidgetLogic.selectTodayCourses(courses, week, dayIndex)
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
                views.setTextViewText(lineIds[0], if (courses.isEmpty()) (if (signedIn) "暂无课表，点击查看" else "请先登录农屿") else "今日暂无排课，好好休息")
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

class FullTimetableWidgetProvider : CourseWidgetProvider() {
    override fun render(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        signedIn: Boolean,
        courses: List<CourseEntry>,
    ) {
        val today = LocalDate.now()
        val settings = SettingsStore(context).read()
        val start = settings.termStartEpochDay
        val week = weekOfTerm(today, if (start == 0L) DEFAULT_TERM_START else LocalDate.ofEpochDay(start))
        val days = if (settings.showWeekends) 7 else 5
        val entries = courses.coursesInWeek(week).mergeAdjacent()
        val config = TimetableColorConfig(
            preset = TimetableColorPreset.fromIndex(settings.cardColorPreset),
            customColorsArgb = settings.cardCustomColors,
        )
        val visible = entries.filter { it.day in 0 until days }
        val status = when {
            !signedIn -> "请先登录农屿"
            courses.isEmpty() -> "暂无课表"
            visible.isEmpty() -> "暂无课程"
            else -> "${visible.size}次课"
        }
        val views = RemoteViews(context.packageName, R.layout.widget_full_timetable)
        views.setTextViewText(R.id.tv_full_header, "第${week}周  ·  $status")
        views.setImageViewBitmap(R.id.full_grid, WeekWidgetGrid.draw(today, days, entries, config))
        views.setContentDescription(R.id.full_grid, visible.joinToString("，") {
            "${WEEKDAY_LABELS[it.day]}第${it.startPeriod}至${it.endPeriod}节 ${it.name} ${it.room}"
        })
        views.setOnClickPendingIntent(R.id.widget_root, TimetableWidgetHost.launchAppPendingIntent(context))
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }
}
