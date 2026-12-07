package com.nongyu.appplus.shell.state

import androidx.compose.runtime.Composable

/**
 * 管理台入口的装配接缝（**main 源集，零 admin 代码**）。
 *
 * ## 为什么需要这条接缝
 * 管理端只能出现在 `admin` 补丁包里。如果把 admin 的 UI / DTO 放在 `main`，
 * 普通用户包的 dex 里就会有全部管理端代码——即使界面上不显示，
 * 反编译也能看到、包体也更大，而且权限相关代码不该随普通包分发。
 *
 * ## 为什么不用「同路径覆盖」
 * Kotlin 源集**不支持**同名同路径覆盖（实测报 `Redeclaration`；
 * 与仓库既有记录 `DebugApp` 那条限制同源）。所以只能：
 * - `main` 留本接口
 * - `src/admin` 提供实现并在此注册
 * - `src/user`（或不注册）保持 null
 *
 * ## 用法
 * 装配点（`admin` flavor 的 Application 或 MainActivity 起始处）调用 [install]。
 * 未安装时 [render] 什么都不做，普通包因此**完全没有**管理台。
 */
object AdminEntryPoint {

    /**
     * 渲染管理台。由 flavor 源集注入；null = 本包无管理台。
     *
     * 签名固定为「可见性 + 关闭回调」，不暴露任何 admin 类型，
     * 这样 main 不需要 import 任何 admin 包。
     */
    @Volatile
    private var renderer: (@Composable (visible: Boolean, onDismiss: () -> Unit) -> Unit)? = null

    /** 入口展示名（仅由 admin flavor 注入，普通包保持空串）。 */
    @Volatile
    var entryLabel: String = ""
        private set

    /** 入口图标资源 ID（仅由 admin flavor 注入，普通包为 null）。 */
    @Volatile
    var entryIconRes: Int? = null
        private set

    /** 本包是否装配了管理台。 */
    val installed: Boolean get() = renderer != null

    /** 由 admin flavor 的装配点调用。 */
    fun install(
        label: String = "",
        iconRes: Int? = null,
        renderer: @Composable (visible: Boolean, onDismiss: () -> Unit) -> Unit,
    ) {
        this.entryLabel = label
        this.entryIconRes = iconRes
        this.renderer = renderer
    }

    /** 渲染（未装配时不做任何事）。 */
    @Composable
    fun render(visible: Boolean, onDismiss: () -> Unit) {
        renderer?.invoke(visible, onDismiss)
    }
}
