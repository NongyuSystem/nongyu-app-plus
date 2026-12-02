package com.nongyu.appplus.shell.state

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.nongyu.appplus.net.AppUpdateChecker
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.PageNavigationParser
import com.nongyu.appplus.shell.model.PageNavigationRequest
import com.nongyu.appplus.shell.model.ParsedPageTarget
import com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
import com.nongyu.appplus.webvpn.model.WebVpnTrigger
import java.util.concurrent.atomic.AtomicLong

/**
 * 全局页面路由器：支持按 [AppPageId] 跳转到任意页面，并记录来源页面（[PageNavigationRequest.sourcePage]）。
 */
object PageNavigator {
    private val seq = AtomicLong(1L)
    private val _pendingRequest = mutableStateOf<PageNavigationRequest?>(null)
    private val _lastNavigation = mutableStateOf<PageNavigationRequest?>(null)

    /** 待主壳消费的跳转请求。 */
    val pendingRequest: State<PageNavigationRequest?> get() = _pendingRequest

    /** 最近一次已发起的跳转记录（目标页可从中读取 `sourcePage`）。 */
    val lastNavigation: State<PageNavigationRequest?> get() = _lastNavigation

    /**
     * 跳转到指定页面。
     *
     * @param targetPage 目标页面标识（见 [AppPageId]）
     * @param sourcePage 来源页面标识（默认自动读取 [CurrentPageHolder.current]）
     */
    fun navigateTo(
        targetPage: String,
        sourcePage: String = CurrentPageHolder.current,
    ): Boolean {
        val parsed = PageNavigationParser.parse(targetPage) ?: return false
        val request = PageNavigationRequest(
            targetPage = targetPage,
            sourcePage = sourcePage,
            id = seq.getAndIncrement(),
        )
        _lastNavigation.value = request

        if (parsed is ParsedPageTarget.GlobalDialog) {
            when (parsed.dialogId) {
                AppPageId.DIALOG_WEBVPN -> WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
                AppPageId.DIALOG_UPDATE -> AppUpdateChecker.openManualDialog()
            }
            return true
        }

        _pendingRequest.value = request
        return true
    }

    /** 跳回最近一次跳转的来源页面。 */
    fun navigateBackToSource(): Boolean {
        val src = _lastNavigation.value?.sourcePage ?: return false
        return navigateTo(targetPage = src, sourcePage = CurrentPageHolder.current)
    }

    internal fun consumePending(id: Long) {
        if (_pendingRequest.value?.id == id) {
            _pendingRequest.value = null
        }
    }
}
