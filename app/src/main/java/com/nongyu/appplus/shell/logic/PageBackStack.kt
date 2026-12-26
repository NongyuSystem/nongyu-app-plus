package com.nongyu.appplus.shell.logic

import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.model.PageNavigationRequest

/**
 * 页面返回栈（纯 Kotlin，无 Android / Compose 依赖）。
 *
 * ## 为什么需要栈
 * [PageNavigationRequest.sourcePage] 只记最近一次来源：A→B→C 时 C 的来源是 B，
 * 但 B 的来源被覆盖，返回到 B 后就再也回不到 A。本类把每次跳转的来源 push 进栈，
 * 返回时 pop 逐级回退。
 *
 * ## 约定
 * - `navigate(target, source)`：把 (target←source) 这条边 push 进栈；
 * - `back(current)`：返回上一页——弹出栈顶，得到"当前页的来源"；
 * - 栈空或来源为空：回退到 [FALLBACK_PAGE]（个人页根），不卡死。
 *
 * 纯函数式：所有操作返回新状态或明确结果，便于单测钉死多级返回。
 */
class PageBackStack {

    private val stack = ArrayDeque<PageNavigationRequest>()

    /** 当前栈深度（诊断/测试用）。 */
    val size: Int get() = stack.size

    /** 清空（如登出、切换账号）。 */
    fun clear() = stack.clear()

    /**
     * 记录一次跳转。
     *
     * @param request 已经构造好的跳转请求（含 target / source / id）
     */
    fun push(request: PageNavigationRequest) {
        val targetGroup = backGroupOf(request.targetPage)
        val sourceGroup = backGroupOf(request.sourcePage)
        if (targetGroup != null && targetGroup == sourceGroup) {
            val last = stack.lastOrNull()
            if (last != null && backGroupOf(last.targetPage) == targetGroup) {
                stack.removeLast()
                stack.addLast(last.copy(targetPage = request.targetPage, id = request.id))
            }
            return
        }
        stack.addLast(request)
    }

    /**
     * 返回上一页：弹出栈顶，返回它的来源页。
     *
     * 若栈顶来源与当前页属于同一子窗体组，会连同组内连续切换帧一并清除，
     * 直接回到进入该子窗体组之前的外部来源页。
     *
     * @param current 当前页 path
     * @return 上一页 path；栈空或来源为空时返回 [FALLBACK_PAGE]
     */
    fun back(current: String? = null): String {
        val currentGroup = current?.let(::backGroupOf)
        var top = stack.removeLastOrNull() ?: return FALLBACK_PAGE
        while (currentGroup != null && backGroupOf(top.sourcePage) == currentGroup) {
            top = stack.removeLastOrNull() ?: return FALLBACK_PAGE
        }
        return top.sourcePage.takeIf { it.isNotBlank() } ?: FALLBACK_PAGE
    }

    /** 只读窥视栈顶（不弹），供 UI 判断"有没有上一页"。 */
    fun peekSource(): String? = stack.lastOrNull()?.sourcePage?.takeIf { it.isNotBlank() }

    companion object {
        /** 没有历史时回退到的页面：个人页根。 */
        const val FALLBACK_PAGE: String = AppPageId.PROFILE

        /**
         * 同组子窗体归属：同一组内的兄弟页互切不增加返回层级。
         */
        fun backGroupOf(pageId: String): String? {
            val path = pageId.substringBefore('@').substringBefore('?').trim()
            return when {
                path == AppPageId.EXPLORE_ME_LIKES ||
                    path == AppPageId.EXPLORE_ME_FAVORITES ||
                    path == AppPageId.EXPLORE_ME_VIEWS -> "explore:workbench"
                path == AppPageId.EXPLORE_MY_LIKES ||
                    path == AppPageId.EXPLORE_MY_FAVORITES ||
                    path == AppPageId.EXPLORE_MY_COMMENTS -> "explore:me"
                path == AppPageId.EXPLORE_ME_FRIENDS ||
                    path == AppPageId.EXPLORE_ME_MESSAGES -> "explore:social"
                path == AppPageId.PROFILE_SETTING ||
                    path.startsWith("${AppPageId.PROFILE_SETTING}:") -> "profile:setting"
                path == AppPageId.PROFILE_ABOUT ||
                    path.startsWith("${AppPageId.PROFILE_ABOUT}:") -> "profile:about"
                else -> null
            }
        }
    }
}
