package com.nongyu.appplus.shell.geometry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.nongyu.appplus.icon.NavIconStrokes
import com.nongyu.appplus.skin.LocalSkinResolution
import com.nongyu.appplus.skin.LocalSkinSource
import com.nongyu.appplus.skin.NavIconKey

/**
 * 壳内通用的**一次性派生**工具（纯计算 + Compose 缓存）。
 *
 * 抽自 `MainShell`，行为未改。共同点是：它们都是「输入一对 → 输出一个值」，
 * 且必须在壳里 `remember` 住，否则每帧重算。
 */

/**
 * 导航图标的已解析线宽与位图覆盖。
 *
 * ⚠️ **只读已解析结果，不要在这里再 `resolve()`**（详见 §8.5 C）：
 * 启动路径上的解析只在 `MainActivity.setContent` 之前做一次（ADR-0006），
 * 曾在此处再 resolve 一次，导致冷启动多做一遍磁盘读 + 一遍日志。
 *
 * @return (线宽表, 位图覆盖表)；缺项的图标逐图标回落到几何绘制
 */
@Composable
fun rememberResolvedNavIcons(): Pair<Map<NavIconKey, Float>, Map<NavIconKey, String>> {
    val skin = LocalSkinSource.current
    val resolution = LocalSkinResolution.current
    val strokes = remember(skin, resolution) {
        NavIconStrokes.resolve(
            payload = resolution.resourcePayload(),
            builtIn = skin.builtIn.resources,
        )
    }
    val images = remember(resolution) { resolution.resourcePayload().iconImages }
    return strokes to images
}
