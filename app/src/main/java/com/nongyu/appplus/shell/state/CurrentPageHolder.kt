package com.nongyu.appplus.shell.state

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.nongyu.appplus.shell.model.AppPageId

/**
 * 全局「当前页面」状态持有者。
 *
 * 任意模块均可直接读取 [currentPage]（Compose 响应）或 [current]（即时值），
 * 例如 `timetable:setting`、`profile:about:intro`、`profile:about:intro@dialog:update`。
 */
object CurrentPageHolder {
    private val _currentPage = mutableStateOf(AppPageId.LOGIN)

    val currentPage: State<String> get() = _currentPage

    val current: String get() = _currentPage.value

    private var _shellPage: String = AppPageId.TIMETABLE
    private var _loginSubpage: String = AppPageId.LOGIN_CAMPUS_PASSWORD
    private var _isLoginScreen: Boolean = true
    private var _webVpnDialogOpen: Boolean = false
    private var _updateDialogOpen: Boolean = false
    private var _logoutDialogOpen: Boolean = false

    internal fun updateShellPage(page: String) {
        if (_shellPage != page) {
            _shellPage = page
            recompute()
        }
    }

    internal fun updateLoginSubpage(page: String) {
        if (_loginSubpage != page) {
            _loginSubpage = page
            recompute()
        }
    }

    internal fun updateLogoutDialog(open: Boolean) {
        if (_logoutDialogOpen != open) {
            _logoutDialogOpen = open
            recompute()
        }
    }

    internal fun updateRoot(
        isLoginScreen: Boolean,
        webVpnDialogOpen: Boolean,
        updateDialogOpen: Boolean,
    ) {
        if (
            _isLoginScreen != isLoginScreen ||
            _webVpnDialogOpen != webVpnDialogOpen ||
            _updateDialogOpen != updateDialogOpen
        ) {
            _isLoginScreen = isLoginScreen
            _webVpnDialogOpen = webVpnDialogOpen
            _updateDialogOpen = updateDialogOpen
            recompute()
        }
    }

    private fun recompute() {
        val resolved = AppPageId.resolveRootPage(
            isLoginScreen = _isLoginScreen,
            loginSubpage = _loginSubpage,
            webVpnDialogOpen = _webVpnDialogOpen,
            updateDialogOpen = _updateDialogOpen,
            logoutDialogOpen = _logoutDialogOpen,
            shellPage = _shellPage,
        )
        if (_currentPage.value != resolved) {
            _currentPage.value = resolved
        }
    }
}
