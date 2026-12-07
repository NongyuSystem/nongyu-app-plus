package com.nongyu.appplus.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.timetable.data.TermStartHolder
import com.nongyu.appplus.timetable.ui.CourseCalendar
import java.time.LocalDate
import java.time.YearMonth

/**
 * 「修改开学日期」日历子窗体。
 *
 * 复用 [CourseCalendar]（点日期回调 LocalDate，本身不认识业务语义），
 * 这里只加开学日的业务语义：**选中日期自动对齐到所在周的周一**
 * （现有 weekOfTerm / AttendanceStats 都假设开学日是周一）。
 *
 * ⚠️ 不做「确认」按钮：与 JumpToDateDialog 一致，点日期即刻生效并关闭，
 * 避免「选了但没确认」的半截状态。
 *
 * @param currentTermStart 当前开学日期（用于日历默认定位月份）
 */
@Composable
fun TermStartDateDialog(
    currentTermStart: LocalDate,
    uiScale: Float,
    onPick: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(s(20.dp)))
                .background(colors.surface.colorCard)
                .padding(s(14.dp)),
        ) {
            Text(
                text = "修改开学日期",
                color = colors.surface.colorText,
                fontSize = (13f * uiScale).sp,
                lineHeight = (16f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(s(3.dp)))
            Text(
                text = "当前开学日：${currentTermStart}（周${currentTermStart.dayOfWeek.value}）。点日期设为新开学日，自动对齐到当周周一。",
                color = colors.surface.colorTextSecondary.copy(alpha = 0.8f),
                fontSize = (8.5f * uiScale).sp,
                lineHeight = (11f * uiScale).sp,
            )
            Spacer(Modifier.height(s(10.dp)))

            CourseCalendar(
                selectedDays = setOf(currentTermStart),
                onSelectionChange = { days ->
                    days.lastOrNull()?.let { picked ->
                        onPick(TermStartHolder.resolveToMonday(picked))
                        onDismiss()
                    }
                },
                uiScale = uiScale,
                classDays = emptySet(),
                multiSelect = false,
                initialMonth = YearMonth.from(currentTermStart),
            )
        }
    }
}
