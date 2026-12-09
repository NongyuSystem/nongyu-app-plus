package com.nongyu.appplus.secondclass.data

import com.nongyu.appplus.shell.state.GlobalDialogRequest
import com.nongyu.appplus.shell.state.GlobalDialogScheduler

/**
 * i川农（PU）登录弹窗的**全局调度接缝**（基于 [GlobalDialogScheduler] 统一 API）。
 *
 * 弹窗挂在根节点，但调度方可能散落在多处：成绩/二课组件发现缺 token、
 * 后端返回 code=5（token 失效）、设置里手动登录入口等。
 */
object PuLoginDialogScheduler : GlobalDialogScheduler<PuLoginTrigger>() {
    internal fun reset() = resetState()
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
typealias PuLoginRequest = GlobalDialogRequest<PuLoginTrigger>
