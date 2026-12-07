package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.SettingsEntryKey
import com.nongyu.appplus.settings.model.SettingsSection

/**
 * 设置页外部扩展分区接缝（纯 Kotlin，不依赖 Compose/Android；由独立 flavor 按需注册）。
 */
object SettingsExtensionPoint {

    @Volatile
    private var sectionProvider: (() -> SettingsSection)? = null

    @Volatile
    private var clickHandler: ((SettingsEntryKey) -> Boolean)? = null

    @Volatile
    private var sectionIconResId: Int? = null

    fun register(
        iconRes: Int? = null,
        sectionProvider: () -> SettingsSection,
        onEntryClick: (SettingsEntryKey) -> Boolean,
    ) {
        this.sectionIconResId = iconRes
        this.sectionProvider = sectionProvider
        this.clickHandler = onEntryClick
    }

    fun sections(): List<SettingsSection> = sectionProvider?.invoke()?.let(::listOf) ?: emptyList()

    fun iconRes(): Int? = sectionIconResId

    fun handleClick(key: SettingsEntryKey): Boolean = clickHandler?.invoke(key) == true
}
