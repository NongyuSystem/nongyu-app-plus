package com.nongyu.appplus.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.shell.geometry.shellDp
import com.nongyu.appplus.shell.state.SettingsPanelState

/**
 * **可复用的「单分区设置」滑入面板**（与课程表齿轮设置同一套布局与动效）。
 *
 * 课程表点击齿轮会弹出全局设置面板；本组件把这个能力抽出来，
 * 让任意页面（如校内网站浏览器）用一行调用弹出**只包含某个分区**的设置面板：
 * 右侧滑入、遮板压暗、右上角 X / 点遮板关闭，布局与全局设置完全一致。
 *
 * ## 用法
 * ```kotlin
 * val state = rememberSectionSettingsState()
 * // 打开：PanelSection.Browser
 * state.open(SettingsSectionKey.Browser)
 * SectionSettingsPanel(state = state, uiScale = uiScale, profileSnapshot = null)
 * ```
 *
 * ## 与全局设置面板的关系
 * 内部直接复用 [SettingsPanel]（`onlySectionKey` 只渲染指定分区），
 * 因此布局、动效、齿轮克隆、条目交互全部继承，不另写一份 UI。
 */
class SectionSettingsPanelState {
    internal val panel = SettingsPanelState()

    /** 当前要展示的分区。 */
    var sectionKey: SettingsSectionKey = SettingsSectionKey.Browser
        internal set

    /** 打开指定分区的设置面板。 */
    fun open(section: SettingsSectionKey) {
        sectionKey = section
        panel.sectionKey = section
        panel.open = true
    }

    /** 关闭。 */
    fun dismiss() {
        panel.open = false
    }

    internal val isOpen: Boolean get() = panel.open || panel.progress.value > 0f
}

/** 记住一份 [SectionSettingsPanelState]。 */
@Composable
fun rememberSectionSettingsPanelState(): SectionSettingsPanelState =
    remember { SectionSettingsPanelState() }

/**
 * 渲染单分区设置面板。未打开时不占布局。
 *
 * @param state 由 [rememberSectionSettingsPanelState] 创建，调用 [SectionSettingsPanelState.open] 打开
 */
@Composable
fun SectionSettingsPanel(
    state: SectionSettingsPanelState,
    uiScale: Float,
    profileSnapshot: ProfileSnapshot? = null,
    onUpdateSchedule: () -> Unit = {},
    onOpenFullSettings: () -> Unit = {},
) {
    val settingsState = state.panel

    // 显式读取 progress 的 value，保证动画推进时能重组
    val progress = settingsState.progress.value
    val opened = settingsState.open

    // 驱动滑入/滑出动画
    LaunchedEffect(opened) {
        if (opened) {
            settingsState.progress.animateTo(1f, settingsTween())
        } else {
            settingsState.progress.animateTo(0f, settingsTween())
        }
    }

    if (!opened && progress <= 0f) return

    val controller = rememberUnifiedSettingsController(
        active = true,
        settingsState = settingsState,
        profileSnapshot = profileSnapshot,
        uiScale = uiScale,
        onUpdateSchedule = onUpdateSchedule,
        onDismissHost = { settingsState.open = false },
    )

    SettingsPanel(
        content = controller.content,
        sectionKey = state.sectionKey,
        uiScale = uiScale,
        gearSize = shellDp(16.dp),
        gearCenterPx = null,
        gearRotation = 0f,
        progress = settingsState.progress.value,
        onGearTakenOverChange = {},
        onDismiss = { settingsState.open = false },
        onOpenFullSettings = onOpenFullSettings,
        onEntryClick = controller.onEntryClick,
        onChoiceSelected = controller.onChoiceSelected,
        activeSubpage = controller.activeSubpage,
        settingsState = settingsState,
        onDismissSubpage = controller.onDismissSubpage,
    )
}
