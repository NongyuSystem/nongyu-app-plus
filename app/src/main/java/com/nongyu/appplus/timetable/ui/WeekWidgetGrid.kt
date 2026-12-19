package com.nongyu.appplus.timetable.ui

import com.nongyu.appplus.timetable.logic.CoursePalette
import com.nongyu.appplus.timetable.logic.TimetableColorConfig
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.PERIOD_COUNT
import java.time.LocalDate

// RemoteViews 仅传一张有尺寸上限的周表，避免每节课重复创建子视图。
internal object WeekWidgetGrid {
    @JvmOverloads
    fun draw(
        today: LocalDate,
        days: Int,
        entries: List<CourseEntry>,
        config: TimetableColorConfig = CoursePalette.activeConfig,
    ): Bitmap {
        val slots = CoursePalette.assignHueSlots(entries.map { it.name })
        val bitmap = Bitmap.createBitmap(800, 700, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
        val col = 748f / days
        val row = 620f / PERIOD_COUNT
        val monday = today.minusDays(today.dayOfWeek.value - 1L)
        fun box(x: Float, y: Float, w: Float, h: Float, rgb: Int) {
            paint.color = rgb or 0xff000000.toInt()
            canvas.drawRoundRect(RectF(x+3, y+3, x+w-3, y+h-3), 13f, 13f, paint)
        }
        fun label(text: String, x: Float, y: Float, size: Float, rgb: Int, bold: Boolean = false) {
            paint.textSize = size
            paint.isFakeBoldText = bold
            paint.color = rgb or 0xff000000.toInt()
            canvas.drawText(text, x, y - (paint.ascent()+paint.descent())/2, paint)
        }
        label("${today.monthValue}月", 25f, 37f, 21f, 0x456557)
        for (p in 0 until PERIOD_COUNT) {
            label((p+1).toString(), 25f, 80+row*(p+.5f), 22f, 0x597368)
        }
        for (d in 0 until days) {
            val date = monday.plusDays(d.toLong())
            val x = 52 + d*col
            val center = x+col/2
            val active = today == date
            val ink = if (active) 0xFFFFFF else 0x3B584C
            box(x, 0f, col, 78f, if (active) 0x27765A else 0xE7F0EB)
            label(WEEKDAY_LABELS[d], center, 23f, 22f, ink)
            label(date.dayOfMonth.toString(), center, 54f, 26f, ink, true)
            for (p in 0 until PERIOD_COUNT step 2) {
                box(x, 80+p*row, col, row*2, if (active) 0xEDF6F0 else 0xF4F6F5)
            }
            val pending = entries.filter { it.day == d }.sortedBy { it.startPeriod }
            var i = 0
            while (i < pending.size) {
                val course = pending[i++]
                var end = course.endPeriod
                var count = 1
                while (i < pending.size && pending[i].startPeriod <= end) {
                    end = maxOf(end, pending[i++].endPeriod)
                    count++
                }
                val y = 80+(course.startPeriod-1)*row
                val h = (end-course.startPeriod+1)*row
                val slot = slots[course.name] ?: CoursePalette.preferredSlot(course.name)
                box(x, y, col, h, CoursePalette.backgroundArgb(slot, course.isSpanning, config).toInt())
                val detail = if (count > 1) "共${count}门" else course.room
                val showDetail = h >= row*2 && detail.isNotBlank()
                val size = if (h < row*2) 21f else 24f
                val width = col-14
                paint.textSize = size
                paint.isFakeBoldText = true
                val title = course.name.trim()
                val cut = paint.breakText(title, true, width, null)
                val split = cut in 1 until title.length && h >= row*2
                val half = (title.length + 1) / 2
                val at = if (half < cut && paint.measureText(title.substring(half)) <= width) half else cut
                val lines = if (split) listOf(title.take(at), title.drop(at)) else listOf(title)
                val mid = y+h/2
                lines.forEachIndexed { index, line ->
                    paint.textSize = size
                    paint.isFakeBoldText = true
                    val n = paint.breakText(line, true, width, null)
                    val text = if (n == line.length) line else line.take((n-1).coerceAtLeast(0))+"…"
                    label(text, center, mid+(index-(lines.size-1)/2f)*29-(if(showDetail) 15 else 0), size, CoursePalette.textArgb(slot).toInt(), true)
                }
                if (showDetail) {
                    paint.textSize = 20f
                    paint.isFakeBoldText = false
                    val n = paint.breakText(detail, true, width, null)
                    label(if (n == detail.length) detail else detail.take((n-1).coerceAtLeast(0))+"…",
                        center, mid+lines.size*14f+4, 20f, CoursePalette.secondaryTextArgb(slot).toInt())
                }
            }
        }
        return bitmap
    }
}
