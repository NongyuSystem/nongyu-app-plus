package com.nongyu.appplus.shell.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.logic.ProfileLogic
import com.nongyu.appplus.profile.model.ProfileSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 画像快照（「个人」Tab 用）。
 *
 * 从 `MainShell` 原样搬出的副作用，行为未改：
 * 1. 先读本地 `ProfileStore` 缓存；
 * 2. 切到「个人」Tab（`PROFILE_TAB`）且仍缺关键字段时，
 *    经唯一 `/me` 出口（`NongyuGateWay.me()`，成功自动合并落盘）拉取一次并重读缓存。
 *
 * ⚠️ 不要在这里直接 `collectAsState` 订阅 store：本 Tab 的数据只在切换时读一次，
 * 订阅会让每次别的写入都把整页重算。
 *
 * @param selectedTab 当前 Tab 索引
 * @return 最新快照；尚未读到时为 null
 */
@Composable
fun rememberProfileSnapshot(selectedTab: Int): ProfileSnapshot? {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf<ProfileSnapshot?>(null) }
    val store = remember { NetHolder.profileStore(context.applicationContext) }

    LaunchedEffect(selectedTab) {
        val cached = withContext(Dispatchers.IO) { store.read() }
        snapshot = cached
        if (selectedTab == PROFILE_TAB && ProfileLogic.shouldRefreshMe(cached)) {
            withContext(Dispatchers.IO) { NetHolder.api(context.applicationContext).me() }
            snapshot = withContext(Dispatchers.IO) { store.read() }
        }
    }
    return snapshot
}

/** 「个人」Tab 的路由索引（与 `MainShell` 的四 Tab 顺序一致）。 */
const val PROFILE_TAB = 3

/** 「课表」Tab 的路由索引。 */
const val TIMETABLE_TAB = 1
