package com.nongyu.appplus.settings.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.model.TimetableAlertMode
import com.nongyu.appplus.timetable.data.DEFAULT_TERM_START
import com.nongyu.appplus.timetable.data.LocalCourseReader
import com.nongyu.appplus.timetable.logic.CourseReminderLogic
import com.nongyu.appplus.timetable.logic.UpcomingCourseReminder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 基于 [AlarmManager] 调度/取消即将到来的课程提醒。
 */
object CourseReminderScheduler {

    private const val PREFS_SCHEDULER = "nongyu_course_reminder_codes"
    private const val KEY_CODES = "scheduled_codes"
    private val TIME_FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm")

    /**
     * 根据当前 [snapshot] 与本地课表重新调度未来 14 天内的课程提醒。
     * 返回成功调度的提醒列表（供界面展示与验证）。
     */
    fun reschedule(
        context: Context,
        snapshot: SettingsSnapshot = SettingsStore(context).read(),
    ): List<UpcomingCourseReminder> {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return emptyList()

        cancelPreviousAlarms(appCtx, alarmManager)

        val enabled = snapshot.alertMode != TimetableAlertMode.NONE || snapshot.notifyBeforeEvent
        if (!enabled) return emptyList()

        val courses = LocalCourseReader.read(appCtx)
        val termStart = if (snapshot.termStartEpochDay == 0L) {
            DEFAULT_TERM_START
        } else {
            LocalDate.ofEpochDay(snapshot.termStartEpochDay)
        }
        val upcoming = CourseReminderLogic.findUpcomingReminders(
            courses = courses,
            termStart = termStart,
            nowMillis = System.currentTimeMillis(),
            zoneId = ZoneId.systemDefault(),
            enabled = true,
            leadMinutes = snapshot.reminderLeadMinutes,
            mutedCourseNames = snapshot.mutedCourseNames,
        )
        if (upcoming.isEmpty()) return emptyList()

        val scheduledCodes = mutableSetOf<String>()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        for (item in upcoming) {
            val pending = buildPendingIntent(appCtx, item)
            runCatching {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        item.triggerAtMillis,
                        pending,
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        item.triggerAtMillis,
                        pending,
                    )
                }
                scheduledCodes += item.requestCode.toString()
            }
        }
        appCtx.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CODES, scheduledCodes)
            .apply()
        return upcoming
    }

    /**
     * 立即在 [delaySeconds] 秒后触发一次真实 AlarmManager 课程提醒（用于验证整条链路）。
     */
    fun scheduleTestAlarm(
        context: Context,
        delaySeconds: Int = 3,
    ) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val item = UpcomingCourseReminder(
            courseName = "课程提醒测试",
            room = "教学楼示例",
            periodRange = "第1-2节",
            startTimeText = "08:10",
            triggerAtMillis = System.currentTimeMillis() + delaySeconds * 1000L,
            courseStartMillis = System.currentTimeMillis() + (delaySeconds + 60) * 1000L,
            requestCode = 999001,
        )
        val pending = buildPendingIntent(appCtx, item)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pending)
            }
        }
    }

    fun formatNextSummary(upcoming: List<UpcomingCourseReminder>): String {
        val first = upcoming.firstOrNull() ?: return "当前无待提醒课程"
        val triggerText = Instant.ofEpochMilli(first.triggerAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(TIME_FMT)
        return "最近一次：$triggerText · ${first.courseName}（共已排程 ${upcoming.size} 节）"
    }

    private fun cancelPreviousAlarms(context: Context, alarmManager: AlarmManager) {
        val prefs = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val oldCodes = prefs.getStringSet(KEY_CODES, emptySet()).orEmpty()
        for (raw in oldCodes) {
            val code = raw.toIntOrNull() ?: continue
            val intent = Intent(context, CourseReminderReceiver::class.java).apply {
                action = CourseReminderReceiver.ACTION_COURSE_REMINDER
            }
            val pending = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
        prefs.edit().remove(KEY_CODES).apply()
    }

    private fun buildPendingIntent(
        context: Context,
        item: UpcomingCourseReminder,
    ): PendingIntent {
        val intent = Intent(context, CourseReminderReceiver::class.java).apply {
            action = CourseReminderReceiver.ACTION_COURSE_REMINDER
            putExtra(CourseReminderReceiver.EXTRA_COURSE_NAME, item.courseName)
            putExtra(CourseReminderReceiver.EXTRA_ROOM, item.room)
            putExtra(CourseReminderReceiver.EXTRA_PERIOD_RANGE, item.periodRange)
            putExtra(CourseReminderReceiver.EXTRA_START_TIME, item.startTimeText)
        }
        return PendingIntent.getBroadcast(
            context,
            item.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
