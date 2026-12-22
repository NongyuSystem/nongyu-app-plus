package com.nongyu.appplus.shell.state

import android.util.Log
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.nongyu.appplus.shell.model.GlobalDialog
import com.nongyu.appplus.shell.model.OrbLayer
import com.nongyu.appplus.shell.model.Page
import com.nongyu.appplus.shell.model.PageCodec

/**
 * 全局「当前页面」状态持有者（SSOT 的运行时容器）。
 *
 * ## 页面标识从哪来
 * 全部走 [PageCodec]：内部只持有结构化 [Page]，对外暴露 `path` 字符串。
 * 因此日志里出现的任何 `page=` 值都能用 [PageCodec.parse] **回读成结构**，
 * 不再是一串没人校验的拼接字符串。
 *
 * ## 日志约定（便于排查与自动化解析）
 * 页面变化时打一条固定格式：
 * ```
 * NongyuPage: page=profile:school_site:site:7 prev=profile:roots dialog=null orb=null
 * ```
 * - `page=` 当前页 path（无弹窗后缀时即可直接给 [PageCodec.parse]）
 * - `dialog=` 叠加弹窗的 [GlobalDialog] 名，无则 `null`
 * - `orb=` 星云球层，无则 `null`
 * 用 `adb logcat -s NongyuPage` 即可看到完整页面轨迹。
 */
object CurrentPageHolder {
    private const val TAG = "NongyuPage"

    private val _currentPage = mutableStateOf(Page.Login.CampusPassword.path)

    /** 当前页面 path（Compose 响应）。 */
    val currentPage: State<String> get() = _currentPage

    /** 当前页面 path（即时值）。 */
    val current: String get() = _currentPage.value

    /** 当前结构化页面；解析不出时为 null（不会静默兜底成某一页）。 */
    val currentStructured: Page? get() = PageCodec.parseBase(current)

    /** 当前叠加弹窗。 */
    val currentDialog: GlobalDialog? get() = PageCodec.parseDialog(current)

    private var _shellPage: Page = Page.Timetable
    private var _loginSubpage: Page.Login = Page.Login.CampusPassword
    private var _isLoginScreen: Boolean = true
    private var _dialog: GlobalDialog? = null
    private var _orb: OrbLayer? = null
    private var _guideKey: String? = null

    /** 管理台内部页面；null 表示当前不在管理台（普通包恒为 null）。 */
    private var _adminPage: Page? = null

    /** 是否已经打过首帧基线日志（避免每次启动第一帧静默）。 */
    private var baselineLogged = false

    /**
     * 打首帧基线日志。
     *
     * 为什么要它：初始值就是登录页，若启动后状态没有变化，
     * [recompute] 会因为「值相同」直接返回，日志一条都没有 ——
     * 排查时无法确认「当时到底在哪一页」。
     */
    internal fun logBaseline() {
        if (baselineLogged) return
        baselineLogged = true
        Log.i(TAG, "page=${_currentPage.value} prev=none dialog=null orb=null baseline=true")
    }

    internal fun updateShellPage(page: Page) {
        if (_shellPage != page) {
            _shellPage = page
            recompute()
        }
    }

    internal fun updateLoginSubpage(page: Page.Login) {
        if (_loginSubpage != page) {
            _loginSubpage = page
            recompute()
        }
    }

    /** 设置当前叠加弹窗；传 null 表示无弹窗。 */
    internal fun updateDialog(dialog: GlobalDialog?) {
        if (_dialog != dialog) {
            _dialog = dialog
            recompute()
        }
    }

    /**
     * 只增删「登出」这一种弹窗，不影响 WebVPN / 更新弹窗。
     *
     * 设置页自己会开关登出确认框，若直接用 [updateDialog] 会覆盖掉别的弹窗状态。
     */
    internal fun updateLogoutDialog(open: Boolean) {
        when {
            open -> updateDialog(GlobalDialog.Logout)
            _dialog == GlobalDialog.Logout -> updateDialog(null)
            else -> Unit // 其它弹窗在场时不动它
        }
    }

    /** 设置星云球交互层；传 null 表示回到普通页面。 */
    internal fun updateOrb(orb: OrbLayer?) {
        if (_orb != orb) {
            _orb = orb
            recompute()
        }
    }

    /** 设置全局指导覆盖层；传 null 表示已关闭指导。 */
    internal fun updateGuide(guideKey: String?) {
        val clean = guideKey?.trim()?.takeIf { it.isNotEmpty() }
        if (_guideKey != clean) {
            _guideKey = clean
            recompute()
        }
    }

    internal fun updateRoot(isLoginScreen: Boolean) {
        if (_isLoginScreen != isLoginScreen) {
            _isLoginScreen = isLoginScreen
            recompute()
        }
    }

    /**
     * 管理台内部页面（由 admin 源集上报）。
     *
     * ## 为什么单独存一份而不是塞进 `_shellPage`
     * `_shellPage` 由 `MainShell` 按 Tab/弹窗状态推导，管理台开在个人页之上时
     * 它仍会算出 `profile:roots` 之类。如果管理台的页面写进同一字段，会被下一帧
     * 推导覆盖回去。因此这里存成**独立的最高优先级覆盖层**，null 表示不在管理台。
     *
     * @param page 管理台根或内部子页；null 表示已离开管理台
     */
    internal fun updateAdminPage(page: Page?) {
        if (_adminPage != page) {
            _adminPage = page
            recompute()
        }
    }

    private fun recompute() {
        // 优先级：管理台 > 星云球层 > 弹窗后缀 > 基础页
        //
        // 管理台是全屏子窗体，它开着时用户看到的永远是它，
        // 因此排在最前——否则日志会把「在管理台」误报成底下那一页。
        val basePage = if (_isLoginScreen) _loginSubpage else _shellPage
        val resolved = when {
            _adminPage != null -> _adminPage!!.path
            _guideKey != null -> "${basePage.path}@guide:$_guideKey"
            _orb != null -> _orb!!.path
            _dialog != null -> PageCodec.withDialog(basePage, _dialog!!)
            else -> basePage.path
        }
        if (_currentPage.value == resolved) return
        val prev = _currentPage.value
        _currentPage.value = resolved
        // 自动记录用户页面打开频率与停留时间（无 Context 的纯 JVM 环境下静默跳过）
        runCatching {
            com.nongyu.appplus.shell.data.UsageHabitStore.onPageChanged(resolved)
        }
        // 固定格式，供 logcat 与自动化解析回读（page= 的值可直接 PageCodec.parse）
        Log.i(
            TAG,
            "page=$resolved prev=$prev dialog=${_dialog?.name ?: "null"} orb=${_orb?.name ?: "null"}",
        )
    }
}
