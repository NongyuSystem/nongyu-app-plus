package com.nongyu.appplus.settings.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.nongyu.appplus.settings.logic.SystemCalendarEventsBuilder
import com.nongyu.appplus.timetable.data.DEFAULT_TERM_START
import com.nongyu.appplus.timetable.data.LocalCourseReader
import java.time.LocalDate
import java.util.TimeZone

/**
 * 系统日历同步器：将本地缓存课表写入系统日历，或在关闭时清理农屿创建的日程。
 */
object SystemCalendarSync {

    sealed interface SyncResult {
        data object MissingPermission : SyncResult
        data object NoWritableCalendar : SyncResult
        data class Synced(val count: Int) : SyncResult
    }

    fun hasCalendarPermission(context: Context): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
        return read && write
    }

    fun syncIfEnabled(context: Context) {
        val snapshot = SettingsStore(context).read()
        if (!snapshot.syncToSystemCalendar || !hasCalendarPermission(context)) return
        syncCoursesToSystemCalendar(context)
    }

    fun syncCoursesToSystemCalendar(context: Context): SyncResult {
        if (!hasCalendarPermission(context)) return SyncResult.MissingPermission
        val calendarId = findWritableCalendarId(context)
            ?: createLocalCalendarId(context)
            ?: return SyncResult.NoWritableCalendar

        clearSystemCalendarEvents(context)

        val snapshot = SettingsStore(context).read()
        val termStart = if (snapshot.termStartEpochDay == 0L) {
            DEFAULT_TERM_START
        } else {
            LocalDate.ofEpochDay(snapshot.termStartEpochDay)
        }
        val courses = LocalCourseReader.read(context)
        val specs = SystemCalendarEventsBuilder.build(courses, termStart)
        if (specs.isEmpty()) return SyncResult.Synced(0)

        val tzId = TimeZone.getDefault().id
        val values = specs.map { spec ->
            ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, spec.title)
                put(CalendarContract.Events.EVENT_LOCATION, spec.location)
                put(CalendarContract.Events.DESCRIPTION, spec.description)
                put(CalendarContract.Events.DTSTART, spec.startMillis)
                put(CalendarContract.Events.DTEND, spec.endMillis)
                put(CalendarContract.Events.EVENT_TIMEZONE, tzId)
            }
        }.toTypedArray()

        val inserted = runCatching {
            context.contentResolver.bulkInsert(CalendarContract.Events.CONTENT_URI, values)
        }.getOrDefault(0)
        return SyncResult.Synced(inserted)
    }

    fun clearSystemCalendarEvents(context: Context): Int {
        if (!hasCalendarPermission(context)) return 0
        return runCatching {
            context.contentResolver.delete(
                CalendarContract.Events.CONTENT_URI,
                "${CalendarContract.Events.DESCRIPTION} LIKE ?",
                arrayOf("%${SystemCalendarEventsBuilder.SYNC_TAG}%"),
            )
        }.getOrDefault(0)
    }

    private fun findWritableCalendarId(context: Context): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
        )
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?"
        val selectionArgs = arrayOf(
            CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString(),
        )
        return runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Calendars.VISIBLE} DESC, ${CalendarContract.Calendars.IS_PRIMARY} DESC",
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        }.getOrNull()
    }

    private fun createLocalCalendarId(context: Context): Long? {
        val accountName = "nongyu_local"
        val uri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, accountName)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, "LOCAL")
            .build()
        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, accountName)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, "LOCAL")
            put(CalendarContract.Calendars.NAME, "nongyu_timetable")
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, "农屿课表")
            put(CalendarContract.Calendars.CALENDAR_COLOR, 0xFF1F7A54.toInt())
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, accountName)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
            put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, TimeZone.getDefault().id)
        }
        val insertedUri = runCatching { context.contentResolver.insert(uri, values) }.getOrNull() ?: return null
        return insertedUri.lastPathSegment?.toLongOrNull()
    }
}
