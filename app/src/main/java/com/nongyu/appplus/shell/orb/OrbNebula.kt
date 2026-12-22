package com.nongyu.appplus.shell.orb

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.model.OrbMode

/**
 * 星云球宿主（可复用装配点）。
 *
 * 从 `MainShell` 抽出的**参数装配**：把 [OrbShellState] 里散落的十余个系数
 * 一次性喂给 [OrbHost]，避免壳里出现一长串 `scale / alpha / dissolve` 乘法。
 *
 * ⚠️ 只在常态接收触摸（[enabled]）——见 `界面层.md` §8.1 D：
 * 球浮在内容之上，手势区会盖住课表底部，输入态/详情态时球本来也在溶解。
 *
 * ⚠️ 必须在 [OrbHost] 之外保持层级顺序：dim → 雷达波 → 球体由 `OrbHost` 内部保证。
 *
 * @param state 动画系数团（`rememberOrbShellState` 产出）
 * @param orbSize 球径（已乘 uiScale）
 */
@Composable
fun OrbNebula(
    state: OrbShellState,
    orbSize: Dp,
    mode: OrbMode,
    barMode: BarMode,
    uiScale: Float = 1f,
    keepOrbInContextual: Boolean = true,
    onModeChange: (OrbMode) -> Unit,
) {
    OrbHost(
        orbSize = orbSize,
        scale = state.orbScale * state.orbDissolveScale,
        alpha = state.orbAlpha * state.orbDissolveAlpha,
        dimAlpha = state.dimAlpha,
        pulse = state.pulseValue,
        pulseExpand = state.pulseExpand,
        mode = mode,
        onModeChange = onModeChange,
        onPulse = { expand -> state.onPulse(expand) },
        enabled = barMode == BarMode.Normal || (barMode == BarMode.Contextual && keepOrbInContextual),
        dockProgress = state.dockProgress,
        uiScale = uiScale,
    )
}
