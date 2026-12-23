package com.nongyu.appplus.shell.state

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.nongyu.appplus.shell.data.UsageHabitStore
import kotlinx.coroutines.delay

/**
 * 壳内两个「一次性动画 / 定时」副作用。
 *
 * 从 `MainShell` 原样搬出，行为一行未改。抽出的理由：它们各自自洽，
 * 且都踩过「effect key 放错导致行为异常」的坑，集中在一处更好审查。
 */

/** 轻提示自动消失时长（ms）。 */
private const val PLACEHOLDER_HINT_MS = 2200L

/** 课表图标填充动画时长（ms）。 */
private const val ICON_FILL_MS = 800

/**
 * 票 #60 需求 4.1：切到课表 Tab 时，课表图标从底部往上变绿（800ms）。
 * 切走直接归零，**不做离场动画**（需求 5）。
 *
 * @param selectedTab 当前 Tab 索引
 * @param timetableTab 哪一个是课表 Tab
 * @return 当前填充进度 `0f..1f`，直接喂给导航行
 */
@Composable
fun rememberTimetableIconFill(selectedTab: Int, timetableTab: Int): Float {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(selectedTab) {
        if (selectedTab == timetableTab) {
            fill.snapTo(0f)
            fill.animateTo(1f, tween(ICON_FILL_MS, easing = LinearOutSlowInEasing))
        } else {
            fill.snapTo(0f)
        }
    }
    return fill.value
}

/**
 * 占位轻提示的自动消失（设置 / 更新课表按钮，不接任何真实逻辑）。
 *
 * ⚠️ 用独立 effect 盯 `hint`，**不要**放在组装点里，避免被后续重组打断。
 *
 * @param hint 当前提示文案（null = 不显示）
 * @param onClear 超时后清空
 */
@Composable
fun AutoDismissPlaceholderHint(hint: String?, onClear: () -> Unit) {
    LaunchedEffect(hint) {
        if (hint != null) {
            delay(PLACEHOLDER_HINT_MS)
            onClear()
        }
    }
}

/**
 * 使用习惯定期上报副作用（挂载到进程生命周期后按固定间隔上报）。
 */
@Composable
fun AttachUsageHabitUpload(context: Context) {
    LaunchedEffect(Unit) {
        UsageHabitStore.attach(context)
        while (true) {
            delay(UsageHabitStore.UPLOAD_INTERVAL_MS)
            UsageHabitStore.uploadPendingIfDue()
        }
    }
}
