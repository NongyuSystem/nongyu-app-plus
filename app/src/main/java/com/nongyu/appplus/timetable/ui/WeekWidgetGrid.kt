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
        monday: LocalDate = today.minusDays(today.dayOfWeek.value - 1L),
        height: Int = 900,
    ): Bitmap {
        val slots = CoursePalette.assignHueSlots(entries.map { it.name })
        val bitmap = Bitmap.createBitmap(800, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
        val gutter = 60f
        val header = 68f
        val col = (bitmap.width - gutter) / days
        val row = (bitmap.height - header) / PERIOD_COUNT
        val bounds = android.graphics.Rect()
        fun box(x: Float, y: Float, w: Float, h: Float, rgb: Int, alpha: Int = 225) {
            paint.color = (rgb and 0xffffff) or (alpha shl 24)
            canvas.drawRoundRect(RectF(x+3, y+3, x+w-3, y+h-3), 13f, 13f, paint)
        }
        fun label(text: String, x: Float, y: Float, size: Float, rgb: Int, bold: Boolean = false) {
            paint.textSize = size
            paint.isFakeBoldText = bold
            paint.color = rgb or 0xff000000.toInt()
            paint.getTextBounds(text, 0, text.length, bounds)
            canvas.drawText(text, x, y - bounds.exactCenterY(), paint)
        }
        box(0f, 0f, gutter, header, 0xDDEDE5)
        label("${monday.monthValue}月", gutter / 2, header / 2, 19f, 0x365F50, true)
        for (p in 0 until PERIOD_COUNT) {
            val top = header + p * row
            box(0f, top, gutter, row, 0xE7F0EB)
            label((p + 1).toString(), gutter / 2, top + row / 2, 22f, 0x456557, true)
        }
        for (d in 0 until days) {
            val date = monday.plusDays(d.toLong())
            val x = gutter + d*col
            val center = x+col/2
            val active = today == date
            val ink = if (active) 0xFFFFFF else 0x3B584C
            box(x, 0f, col, header, if (active) 0x27765A else 0xE7F0EB)
            label(WEEKDAY_LABELS[d], center, 20f, 20f, ink)
            label(date.dayOfMonth.toString(), center, 47f, 24f, ink, true)
            for (p in 0 until PERIOD_COUNT step 2) {
                box(x, header + p*row, col, row*2, 0xFFFFFF, if (active) 82 else 52)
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
                val y = header + (course.startPeriod-1)*row
                val h = (end-course.startPeriod+1)*row
                val slot = slots[course.name] ?: CoursePalette.preferredSlot(course.name)
                box(x, y, col, h, CoursePalette.backgroundArgb(slot, course.isSpanning, config).toInt())
                val detail = if (count > 1) "共${count}门" else course.room
                val single = h < row * 2
                val width = col - 14f
                var size = if (single) 19f else if (row < 80) 21f else 23f
                paint.textSize = size
                paint.isFakeBoldText = true
                val maxLines = if (single) 1 else if (h >= 150) 4 else if (h >= 115) 3 else 2
                var title = wrap(paint, course.name, width, maxLines)
                while (size > 16f && (title.lastOrNull()?.endsWith("…") == true ||
                        title.size * (size + 3f) > h - 44f)) {
                    size -= 1f
                    paint.textSize = size
                    title = wrap(paint, course.name, width, maxLines)
                }
                paint.isFakeBoldText = false
                val titleHeight = title.size * (size + 3f)
                val gap = if (detail.isBlank()) 0f else if (single) 3f else 10f
                val available = h - titleHeight - gap - 10f
                var roomSize = if (single) 14f else if (row < 80) 15f else 17f
                var room: List<String>
                do {
                    paint.textSize = roomSize
                    val limit = (available / (roomSize + 2f)).toInt().coerceIn(1, 3)
                    room = wrap(paint, detail, width, limit)
                    if (room.lastOrNull()?.endsWith("…") != true || roomSize <= 12f) break
                    roomSize -= 1f
                } while (true)
                // 用实际字形高度把课名与教室作为一组居中。
                val lines = title + room
                val heights = lines.mapIndexed { index, line ->
                    paint.isFakeBoldText = index < title.size
                    paint.textSize = if (paint.isFakeBoldText) size else roomSize
                    paint.getTextBounds(line, 0, line.length, bounds)
                    bounds.height().toFloat()
                }
                val spacing = if (single) 2f else 5f
                val total = heights.sum() + gap + spacing * ((title.size - 1).coerceAtLeast(0) +
                    (room.size - 1).coerceAtLeast(0))
                var top = y + (h - total) / 2
                lines.forEachIndexed { index, line ->
                    val heading = index < title.size
                    if (index > 0) top += if (index == title.size) gap else spacing
                    val color = if (heading) CoursePalette.textArgb(slot) else CoursePalette.secondaryTextArgb(slot)
                    label(line, center, top + heights[index] / 2, if (heading) size else roomSize, color.toInt(), heading)
                    top += heights[index]
                }
            }
        }
        return bitmap
    }

    private fun wrap(paint: Paint, text: String, width: Float, limit: Int): List<String> {
        val lines = mutableListOf<String>()
        var rest = text.trim()
        while (rest.isNotEmpty()) {
            val cut = paint.breakText(rest, true, width, null)
            if (cut == rest.length) {
                lines.add(rest)
                break
            }
            if (lines.size + 1 == limit || cut == 0) {
                val n = paint.breakText(rest, true, width - paint.measureText("…"), null)
                lines.add(rest.take(n) + "…")
                break
            }
            // 不把末尾的教室编号拆到两行。
            val prefix = rest.take(cut)
            val boundary = prefix.trimEnd { it.isLetterOrDigit() && it.code < 128 }.length
            val half = (rest.length + 1) / 2
            val split = when {
                boundary > 0 && rest[cut].code < 128 -> boundary
                paint.isFakeBoldText && half < cut && paint.measureText(rest.drop(half)) <= width -> half
                else -> cut
            }
            lines.add(rest.take(split).trimEnd())
            rest = rest.drop(split).trimStart()
        }
        return lines
    }
}
