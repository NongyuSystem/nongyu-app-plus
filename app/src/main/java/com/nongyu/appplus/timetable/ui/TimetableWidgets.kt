package com.nongyu.appplus.timetable.ui

import android.app.Activity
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
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.ViewTreeObserver
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.timetable.data.mondayOfTermWeek
import com.nongyu.appplus.timetable.model.TOTAL_WEEKS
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
    /**
     * 请求系统把小组件固定到桌面。
     *
     * 返回 true 只代表「请求已发给桌面」；部分国产桌面在「创建桌面快捷方式」权限关闭时
     * 会返回 true 却根本不弹确认框（MIUI / ColorOS / OriginOS / EMUI 等）。所以这里在
     * 发出请求后观察当前窗口是否失去过焦点（系统确认框会盖在应用上），超时仍没失去焦点
     * 就通过 [onNoPrompt] 回调告知调用方，避免用户点了「添加」却毫无反应。
     */
    fun requestPin(
        context: Context,
        kind: TimetableWidgetKind,
        onNoPrompt: (() -> Unit)? = null,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val manager = AppWidgetManager.getInstance(context) ?: return false
        if (!manager.isRequestPinAppWidgetSupported) return false
        val provider = ComponentName(context, kind.providerClass)
        val requested = runCatching { manager.requestPinAppWidget(provider, null, null) }
            .getOrDefault(false)
        if (requested) watchForPrompt(context, onNoPrompt)
        return requested
    }

    private fun watchForPrompt(context: Context, onNoPrompt: (() -> Unit)?) {
        if (onNoPrompt == null) return
        val activity = context.findActivity() ?: return
        val decor = activity.window?.decorView ?: return
        var lostFocus = false
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (!hasFocus) lostFocus = true
        }
        decor.viewTreeObserver.addOnWindowFocusChangeListener(listener)
        decor.postDelayed({
            decor.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
            if (!lostFocus) onNoPrompt()
        }, PROMPT_WATCH_MS)
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    private const val PROMPT_WATCH_MS = 1500L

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
    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle,
    ) = onUpdate(context, manager, intArrayOf(id))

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
                val courses = if (cache.signedIn) raw.filterNot { it.id in deleted } else emptyList()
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

abstract class CompactTimetableProvider : CourseWidgetProvider() {
    override fun render(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray,
        signedIn: Boolean, courses: List<CourseEntry>,
    ) {
        val today = LocalDate.now()
        val start = SettingsStore(context).read().termStartEpochDay
        val term = if (start == 0L) DEFAULT_TERM_START else LocalDate.ofEpochDay(start)
        val week = weekOfTerm(today, term)
        val day = today.dayOfWeek.value - 1
        val afterTerm = !today.isBefore(term.plusWeeks(TOTAL_WEEKS.toLong()))
        val message = when {
            !signedIn -> "请先登录农屿"
            courses.isEmpty() -> "暂无课表，点击查看"
            afterTerm -> "本学期已结束"
            today < term -> "本学期尚未开始"
            else -> null
        }
        val small = this is NextCourseWidgetProvider
        val views = RemoteViews(context.packageName,
            if (small) R.layout.widget_next_course else R.layout.widget_today_timetable)
        val cards = WidgetCards()
        if (small) {
            val next = TimetableWidgetLogic.selectNextCourse(
                courses, week, day, LocalTime.now().toSecondOfDay() / 60,
            )
            views.setImageViewBitmap(R.id.widget_picture, cards.next(next, message))
            views.setContentDescription(R.id.widget_picture, message ?: "${next.title} ${next.subtitle}")
        } else {
            val items = courses.coursesInWeek(week).filter { it.day == day }.mergeAdjacent()
            views.setImageViewBitmap(R.id.widget_picture, cards.today(today, week, items, message))
            views.setContentDescription(R.id.widget_picture, message ?: items.joinToString("，") {
                "${it.name} ${TimetableWidgetLogic.periodTimeRange(it.startPeriod, it.endPeriod)} ${it.room} ${it.teacher}"
            }.ifBlank { "今日无课" })
        }
        views.setOnClickPendingIntent(R.id.widget_root, TimetableWidgetHost.launchAppPendingIntent(context))
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }
}

class NextCourseWidgetProvider : CompactTimetableProvider()
class TodayTimetableWidgetProvider : CompactTimetableProvider()

class FullTimetableWidgetProvider : CourseWidgetProvider() {
    private val actions = listOf("prev", "current", "next")
    private fun prefs(context: Context) = context.getSharedPreferences("widget_weeks", Context.MODE_PRIVATE)

    override fun onReceive(context: Context, intent: Intent) {
        val index = actions.indexOf(intent.action)
        if (index < 0) return super.onReceive(context, intent)
        val manager = AppWidgetManager.getInstance(context)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1)
        if (manager.getAppWidgetInfo(id)?.provider != ComponentName(context, javaClass)) return
        val target = intent.getIntExtra("week", 0).coerceIn(0, TimetableWidgetLogic.LAST_GRID_WEEK)
        prefs(context).edit().putInt(id.toString(), target).apply()
        onUpdate(context, manager, intArrayOf(id))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val edit = prefs(context).edit()
        appWidgetIds.forEach { edit.remove(it.toString()) }
        edit.apply()
    }

    override fun render(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray,
        signedIn: Boolean, courses: List<CourseEntry>,
    ) {
        val today = LocalDate.now()
        val settings = SettingsStore(context).read()
        val start = settings.termStartEpochDay
        val term = if (start == 0L) DEFAULT_TERM_START else LocalDate.ofEpochDay(start)
        val current = weekOfTerm(today, term, maxWeek = TimetableWidgetLogic.LAST_GRID_WEEK)
        val config = TimetableColorConfig(
            preset = TimetableColorPreset.fromIndex(settings.cardColorPreset),
            customColorsArgb = settings.cardCustomColors,
        )
        for (id in appWidgetIds) {
            val week = prefs(context).getInt(id.toString(), 0).takeIf { it in 1..TimetableWidgetLogic.LAST_GRID_WEEK } ?: current
            val entries = courses.coursesInWeek(week).mergeAdjacent()
            val status = when {
                !signedIn -> "请先登录农屿"
                courses.isEmpty() -> "暂无课表"
                entries.isEmpty() -> "暂无课程"
                else -> "${entries.size}次课"
            }
            val views = RemoteViews(context.packageName, R.layout.widget_full_timetable)
            views.setTextViewText(R.id.tv_full_header, "第${week}周  ·  $status")
            val options = appWidgetManager.getAppWidgetOptions(id)
            val landscape = context.resources.configuration.orientation ==
                android.content.res.Configuration.ORIENTATION_LANDSCAPE
            val width = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) - 14
            val height = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
                else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) - 42
            val pixels = if (width > 0 && height > 0) (800 * height / width).coerceIn(620, 1440) else 900
            views.setImageViewBitmap(R.id.full_grid, WeekWidgetGrid.draw(
                today, 7, entries, config, mondayOfTermWeek(term, week), pixels,
            ))
            views.setContentDescription(R.id.full_grid, entries.joinToString("，") {
                "${WEEKDAY_LABELS[it.day]}第${it.startPeriod}至${it.endPeriod}节 ${it.name} ${it.room}"
            }.ifBlank { status })
            views.setOnClickPendingIntent(R.id.widget_root, TimetableWidgetHost.launchAppPendingIntent(context))
            val targets = listOf(maxOf(1, week - 1), 0, minOf(TimetableWidgetLogic.LAST_GRID_WEEK, week + 1))
            listOf(R.id.week_prev, R.id.week_home, R.id.week_next).forEachIndexed { i, button ->
                val intent = Intent(context, javaClass).setAction(actions[i])
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra("week", targets[i])
                views.setInt(button, "setTextColor", if (targets[i] == week) 0x66345147 else 0xff122e2c.toInt())
                views.setOnClickPendingIntent(button, PendingIntent.getBroadcast(context, id, intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
