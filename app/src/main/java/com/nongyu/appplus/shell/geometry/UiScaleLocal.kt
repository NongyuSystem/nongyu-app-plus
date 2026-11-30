package com.nongyu.appplus.shell.geometry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 当前屏宽自适应系数（`界面层.md` §8.6，基准 411dp、上限 1.25）。
 *
 * 由 `MainShell` 的 `BoxWithConstraints` 在根节点提供一次，
 * 各浮层直接用 [shellDp] 换算，不必把 `s: (Dp) -> Dp` 一层层往下传。
 *
 * ⚠️ 只在 `MainShell` 的 `BoxWithConstraints` 作用域内有效；
 * 在它之外读取会拿到默认值 1f（即不做缩放）。
 */
val LocalUiScale = compositionLocalOf { 1f }

/** 按当前 [LocalUiScale] 缩放的 dp。 */
@Composable
fun shellDp(value: Dp): Dp = scaledDp(value, LocalUiScale.current)

/** 纯计算版本：给非 Composable 场景与单测用。 */
fun scaledDp(dp: Dp, uiScale: Float): Dp = (dp.value * uiScale).dp
