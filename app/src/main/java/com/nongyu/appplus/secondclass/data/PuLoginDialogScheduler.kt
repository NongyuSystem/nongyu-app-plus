package com.nongyu.appplus.secondclass.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * i川农（PU）登录弹窗的**全局调度接缝**（与 WebVpnDialogScheduler 同构）。
 *
 * 弹窗挂在根节点，但调度方可能散落在多处：成绩/二课组件发现缺 token、
 * 后端返回 code=5（token 失效）、设置里手动登录入口等。用进程内单例 + StateFlow
 * 做「当前请求」，根节点 collectAsState 即可响应，不依赖任何页面内部状态。
 *
 * ## 触发源
 * - [PuLoginTrigger.NEEDS_TOKEN]：某个二课功能需要 token 但本地没有
 * - [PuLoginTrigger.TOKEN_EXPIRED]：请求返回 code=5，token 失效
 * - [PuLoginTrigger.MANUAL]：用户主动点「登录 i川农」
 *
 * ## 请求生命周期
 * ```
 * request(trigger) ──闸门──▶ currentRequest = Request(nonce++)
 *                               │ UI 观察渲染
 *                               ▼
 *            登录成功 complete() / 用户取消 dismiss()
 *                               ▼
 *                       currentRequest = null
 * ```
 * nonce 自增保证同触发源连续两次调度也是两个不等对象，
 * 否则 StateFlow 相等性判断会把第二次当没变化，弹窗弹不出来。
 */
object PuLoginDialogScheduler {

    private val _currentRequest = MutableStateFlow<PuLoginRequest?>(null)
    val currentRequest: StateFlow<PuLoginRequest?> = _currentRequest.asStateFlow()

    private var nonce: Long = 0L

    /**
     * 投递弹窗调度。可被任意线程调用；闸门判定与状态更新在同一把锁内。
     *
     * @return 是否真的弹出（已被别的弹窗占用时返回 false）
     */
    fun request(trigger: PuLoginTrigger): Boolean = synchronized(this) {
        if (_currentRequest.value != null) return@synchronized false
        _currentRequest.value = PuLoginRequest(trigger = trigger, nonce = ++nonce)
        true
    }

    /** 登录成功并保存 token 后关闭。 */
    fun complete() {
        _currentRequest.value = null
    }

    /** 用户取消 / 失败关闭（不改任何持久状态，下次还能弹）。 */
    fun dismiss() {
        _currentRequest.value = null
    }

    fun isActive(): Boolean = _currentRequest.value != null

    internal fun reset() {
        synchronized(this) {
            _currentRequest.value = null
            nonce = 0L
        }
    }
}

/** PU 登录弹窗触发源。 */
enum class PuLoginTrigger {
    /** 二课功能需要 token 但本地没有。 */
    NEEDS_TOKEN,
    /** 后端返回 code=5，token 失效。 */
    TOKEN_EXPIRED,
    /** 用户主动登录。 */
    MANUAL,
}

/** 一次 PU 登录弹窗请求。 */
data class PuLoginRequest(
    val trigger: PuLoginTrigger,
    val nonce: Long,
)
