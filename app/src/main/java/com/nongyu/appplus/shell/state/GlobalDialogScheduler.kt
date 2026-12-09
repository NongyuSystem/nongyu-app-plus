package com.nongyu.appplus.shell.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 统一的全局弹窗请求容器（供 WebVPN、i川农 PU 登录等根层调度弹窗共用）。
 *
 * @param trigger 触发源，决定提示文案与闸门策略
 * @param nonce 自增序号：同触发源连续两次调度也能区分成两个独立请求，
 *   避免 `StateFlow` 相等性判定把第二次当成未变化而吞掉弹窗。
 */
data class GlobalDialogRequest<T>(
    val trigger: T,
    val nonce: Long,
)

/**
 * 全局弹窗统一调度基类（线程安全 + 单实例互斥 + nonce 去重）。
 *
 * 所有需要挂在 `NongyuApp` 最顶层的全局弹窗调度器均复用本类，
 * 统一提供 [currentRequest]、[request]、[complete]、[dismiss]、[isActive]。
 */
open class GlobalDialogScheduler<T> {
    private val _currentRequest = MutableStateFlow<GlobalDialogRequest<T>?>(null)

    /** 当前应当显示的弹窗请求；`null` = 无弹窗。 */
    val currentRequest: StateFlow<GlobalDialogRequest<T>?> = _currentRequest.asStateFlow()

    private var nonce: Long = 0L

    protected fun <R> withLock(block: () -> R): R = synchronized(this) { block() }

    protected fun emitRequest(trigger: T): GlobalDialogRequest<T> =
        GlobalDialogRequest(trigger = trigger, nonce = ++nonce).also {
            _currentRequest.value = it
        }

    /** 投递一次弹窗调度；已有活跃弹窗时不重复弹出。 */
    open fun request(trigger: T): Boolean = synchronized(this) {
        if (_currentRequest.value != null) return@synchronized false
        emitRequest(trigger)
        true
    }

    /** 完成并关闭当前弹窗。 */
    open fun complete() {
        _currentRequest.value = null
    }

    /** 取消 / 关闭当前弹窗。 */
    open fun dismiss() {
        _currentRequest.value = null
    }

    /** 当前是否有弹窗正在显示。 */
    fun isActive(): Boolean = _currentRequest.value != null

    /** 仅供测试：复位队列与自增序号。 */
    internal open fun resetState() {
        synchronized(this) {
            _currentRequest.value = null
            nonce = 0L
        }
    }
}
