package com.nongyu.appplus.settings.ui

import androidx.compose.runtime.Composable

/**
 * 设置页外部扩展分区的 UI 渲染接缝（仅由独立 flavor 注册，main 源集零业务代码）。
 */
object SettingsExtensionOverlay {

    @Volatile
    private var renderer: (@Composable (isNight: Boolean, uiScale: Float) -> Unit)? = null

    fun register(renderer: @Composable (isNight: Boolean, uiScale: Float) -> Unit) {
        this.renderer = renderer
    }

    @Composable
    fun Render(isNight: Boolean, uiScale: Float) {
        renderer?.invoke(isNight, uiScale)
    }
}
