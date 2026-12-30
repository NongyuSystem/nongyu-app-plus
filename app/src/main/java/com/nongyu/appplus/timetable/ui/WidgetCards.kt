package com.nongyu.appplus.timetable.ui

import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils

import com.nongyu.appplus.timetable.logic.TimetableWidgetLogic
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import com.nongyu.appplus.timetable.model.CourseEntry
import java.time.LocalDate

/** 每次刷新独立绘制，RemoteViews 只传一张有界位图。 */
internal class WidgetCards {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val ink = 0xff1a3933.toInt()
    private val muted = 0xff476558.toInt()
    private lateinit var canvas: Canvas

    private fun label(
        value: String, x: Int, y: Int, width: Int, size: Int,
        color: Int = ink, bold: Boolean = false, center: Boolean = false,
    ) {
        paint.typeface = if (bold) medium else Typeface.DEFAULT
        paint.color = color
        paint.textSize = size.toFloat()
        while (paint.measureText(value) > width && paint.textSize > size * 0.68f) paint.textSize--
        val text = TextUtils.ellipsize(value, paint, width.toFloat(), TextUtils.TruncateAt.END).toString()
        paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        canvas.drawText(text, x.toFloat(), y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun box(x: Int, y: Int, width: Int, height: Int, color: Int, radius: Float = 24f) {
        paint.color = color
        canvas.drawRoundRect(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + height).toFloat(),
            radius, radius, paint)
    }

    fun next(next: TimetableWidgetLogic.NextCourseResult, message: String?): Bitmap {
        val bitmap = Bitmap.createBitmap(400, 232, Bitmap.Config.ARGB_8888)
        canvas = Canvas(bitmap)
        paint.shader = LinearGradient(0f, 0f, 400f, 130f, 0xffcff8dd.toInt(), 0xfffcf9c9.toInt(), Shader.TileMode.CLAMP)
        box(0, 0, 400, 232, Color.WHITE, 34f)
        paint.shader = null
        paint.color = 0x126ba352
        repeat(3) {
            canvas.save()
            canvas.rotate(if (it == 1) -55f else 42f, 350f, 110f + 32 * it)
            canvas.drawOval(337f, 76f + 32 * it, 363f, 144f + 32 * it, paint)
            canvas.restore()
        }
        val item = next.course.takeIf { message == null }
        val badge = when {
            item == null || next.isToday -> "下一节课"
            next.daysAhead == 1 -> "明天"
            else -> "${next.daysAhead}天后"
        }
        label("🌱 $badge", 22, 38, 222, 30, 0xff276248.toInt(), true)
        label(item?.timeRange?.substringBefore('-').orEmpty(), 267, 38, 116, 33, bold = true)

        // 长课名优先平衡换行，保持汉字和英文的正常字宽。
        val title = (message ?: next.title).replace('\n', ' ')
        val shortTitle = item != null && title.length <= 6
        val inset = if (shortTitle) 52 else 24
        val titlePaint = TextPaint(paint).apply {
            letterSpacing = if (shortTitle) 0.14f else 0f
            typeface = Typeface.DEFAULT_BOLD
            color = ink
            textAlign = Paint.Align.LEFT
            textSize = 44f
            if (measureText(title) > 352f) textSize = 38f
        }
        val mainLength = title.indexOfAny(charArrayOf('(', '（'))
        val split = mainLength / 2
        val displayTitle = if (mainLength >= 4 && titlePaint.measureText(title) > 352f &&
            title.take(mainLength).all { it in '一'..'龥' } &&
            titlePaint.measureText(title.take(split)) <= 352f &&
            titlePaint.measureText(title.drop(split)) <= 352f
        ) {
            title.take(split) + "\n" + title.drop(split)
        } else title
        val layout = StaticLayout.Builder.obtain(displayTitle, 0, displayTitle.length, titlePaint, 352)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(inset.toFloat(), 116f - layout.height / 2f)
        layout.draw(canvas)
        canvas.restore()
        val location = if (message != null) "打开农屿" else item?.room ?: next.subtitle
        if (shortTitle) {
            paint.letterSpacing = 0.035f
            label(location, inset, 193, 400 - 2 * inset, 30, muted)
            paint.letterSpacing = 0f
        } else {
            label(location, inset, 194, 352, 32)
        }
        return bitmap
    }

    fun today(date: LocalDate, week: Int, courses: List<CourseEntry>, message: String?): Bitmap {
        val bitmap = Bitmap.createBitmap(800, 480, Bitmap.Config.ARGB_8888)
        canvas = Canvas(bitmap)
        paint.shader = LinearGradient(0f, 0f, 0f, 480f, 0x99f1fff9.toInt(), 0x65edfcf6, Shader.TileMode.CLAMP)
        box(1, 1, 798, 478, Color.WHITE, 38f)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        box(1, 1, 798, 478, 0xccffffff.toInt(), 38f)
        repeat(3) {
            canvas.save()
            canvas.translate(769f - it * 16, 20f + it * 12)
            canvas.rotate(if (it == 1) 82f else 154f)
            canvas.drawPath(Path().apply {
                moveTo(0f, 0f)
                quadTo(19f, -14f, 38f, 0f)
                quadTo(19f, 14f, 0f, 0f)
                lineTo(38f, 0f)
            }, paint)
            canvas.restore()
        }
        paint.style = Paint.Style.FILL
        label("今日课表", 29, 46, 166, 37, bold = true)
        if (message == null) label("第${week}周", 204, 48, 145, 27)
        label("${WEEKDAY_LABELS[date.dayOfWeek.value - 1]}   ${date.monthValue}月${date.dayOfMonth}日", 474, 48, 245, 27)
        if (message != null || courses.isEmpty()) {
            paint.shader = LinearGradient(20f, 90f, 780f, 460f, 0xffe1fbea.toInt(),
                0xfffdfbdc.toInt(), Shader.TileMode.CLAMP)
            box(20, 90, 760, 370, Color.WHITE)
            paint.shader = null
            label("🌱", 400, 195, 180, 96, center = true)
            label(message ?: "今日无课", 400, 307, 700, 48, bold = true, center = true)
            label(if (message == null) "今天的时间属于你" else "点击查看课表",
                400, 376, 700, 30, muted, center = true)
        } else {
            drawCourses(courses)
        }
        return bitmap
    }

    private fun drawCourses(courses: List<CourseEntry>) {
        val colors = longArrayOf(0xefffdfe6, 0xefdaf5e2, 0xefe9e1ff, 0xefdcefff, 0xefffe6ce)
        val accents = longArrayOf(0xffa34b60, 0xff247258, 0xff68579c, 0xff346d94, 0xff985b32)
        val n = minOf(courses.size, 6)
        val first = if (n <= 3) n else (n + 1) / 2
        courses.take(n).forEachIndexed { i, course ->
            val row = if (i < first) 0 else 1
            val cell = 772 / (if (row == 0) first else n - first)
            val x = 20 + (i - row * first) * cell
            val y = 90 + row * 191
            val w = cell - 12
            val mid = x + w / 2
            val accent = accents[i % accents.size].toInt()
            val time = TimetableWidgetLogic.periodTimeRange(course.startPeriod, course.endPeriod).substringBefore('-')
            box(x, y, w, if (n <= 3) 370 else 179, colors[i % colors.size].toInt())
            when {
                i == 5 && courses.size > 6 ->
                    label("另有${courses.size - 5}门课", mid, y + 89, w - 20, 32, center = true)
                n == 1 -> {
                    label(time, 174, 248, 260, 57, accent, true, true)
                    val periods = if (course.startPeriod == course.endPeriod) course.startPeriod.toString()
                        else "${course.startPeriod}–${course.endPeriod}"
                    label("第${periods}节", 174, 318, 260, 29, muted, center = true)
                    box(320, 194, 2, 162, 0x240e392f)
                    label(course.name, 355, 213, 403, 47, bold = true)
                    label(course.room, 355, 289, 403, 34)
                    label(course.teacher, 355, 345, 403, 29, muted)
                }
                n <= 3 -> {
                    box(mid - 72, 132, 144, 57, 0x99ffffff.toInt())
                    label(time, mid, 160, 140, 33, accent, true, true)
                    label(course.name, mid, 253, w - 20, 42, ink, true, true)
                    label(course.room, mid, 330, w - 20, 31, center = true)
                    label(course.teacher, mid, 391, w - 20, 28, muted, center = true)
                }
                n == 4 -> {
                    label(time, x + 20, y + 54, 110, 33, accent, true)
                    label(course.name, x + 135, y + 54, w - 150, 37, bold = true)
                    label(listOf(course.room, course.teacher).filter { it.isNotBlank() }.joinToString(" · "),
                        mid, y + 122, w - 30, 29, muted, center = true)
                }
                else -> {
                    label(time, mid, y + 34, w - 20, 29, accent, true, true)
                    label(course.name, mid, y + 88, w - 20, 35, ink, true, true)
                    label(course.room, mid, y + 143, w - 20, 28, muted, center = true)
                }
            }
        }
    }
}
