package com.nongyu.appplus.shell.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * 课程详情卡引出的三个子窗体的开关。
 *
 * 从 `MainShell` 原样搬出的三个 `mutableStateOf(false)`，行为未改。
 * 抽成一个对象只为让壳里少三行、且「打开哪个窗」的判定集中在一处。
 */
@Stable
class DialogToggles {
    var locationEdit by mutableStateOf(false)
        internal set

    var weekEdit by mutableStateOf(false)
        internal set

    var locationNav by mutableStateOf(false)
        internal set

    fun openLocationEdit() {
        locationEdit = true
    }

    fun openWeekEdit() {
        weekEdit = true
    }

    fun openLocationNav() {
        locationNav = true
    }

    fun closeAll() {
        locationEdit = false
        weekEdit = false
        locationNav = false
    }
}

/** [DialogToggles] 的 Compose 工厂。 */
@Composable
fun rememberDialogToggles(): DialogToggles = remember { DialogToggles() }
