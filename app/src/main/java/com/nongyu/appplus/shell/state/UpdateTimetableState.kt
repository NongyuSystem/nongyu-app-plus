package com.nongyu.appplus.shell.state

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.timetable.data.CourseRepository
import kotlinx.coroutines.launch

/**
 * 「更新课表」的状态与唯一实现。
 *
 * 从 `MainShell` 抽离，行为未改。抽离的理由与 `SettingsPanelState` 相同：
 * 它是**工具条按钮与设置面板条目共用的同一个动作**，原先写在
 * `BoxWithConstraints` 作用域里，两处调用点各写一遍就会有一处漏掉 60s 限流。
 */
@androidx.compose.runtime.Stable
class UpdateTimetableState {
    /** 是否进行中（防连点）。 */
    var running by mutableStateOf(false)
        internal set

    /** 每次成功自增，喂给课表页当重载信号。 */
    var reloadKey by mutableIntStateOf(0)
        internal set

    /**
     * 执行一次更新。
     *
     * @param quiet 静默模式：成功时不弹「已更新」提示（读设置里的开关）
     */
    fun run(
        context: Context,
        scope: kotlinx.coroutines.CoroutineScope,
        uiScale: Float,
        quiet: Boolean,
    ) {
        if (running) return
        running = true
        scope.launch {
            CourseRepository(context).refreshFromJiaowu()
                .onSuccess { count ->
                    if (!quiet) {
                        showTextToast(context, "课表已更新：$count 个时段", uiScale = uiScale)
                    }
                    reloadKey++
                }
                .onFailure { e ->
                    val msg = when (e) {
                        is CourseRepository.TooFrequentException ->
                            e.message ?: "更新过于频繁，请稍后再试"
                        else -> e.message ?: "更新课表失败"
                    }
                    showTextToast(context, msg, uiScale = uiScale, long = true)
                }
            running = false
        }
    }
}

/** [UpdateTimetableState] 的 Compose 工厂（无副作用，仅需 `remember` 固定身份）。 */
@Composable
fun rememberUpdateTimetableState(): UpdateTimetableState = remember { UpdateTimetableState() }
