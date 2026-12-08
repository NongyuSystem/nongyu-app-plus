package com.nongyu.appplus.secondclass.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.nongyu.appplus.design.uiScaleFor
import com.nongyu.appplus.secondclass.data.PuLoginDialogScheduler
import com.nongyu.appplus.secondclass.logic.PuLoginGateway

/**
 * i川农登录弹窗的**顶层宿主**（与 WebVpnDialogHost 同构）。
 *
 * 由 `NongyuApp` 放在根 `Box` 的最后一个子节点：同层 Box 后声明者绘制在上，
 * 因此盖住 MainShell、登录中心与一切页面内浮层。
 *
 * 只观察 [PuLoginDialogScheduler.currentRequest]；非 null 即渲染弹窗，
 * 弹窗内部通过 `complete()` / `dismiss()` 置 null，本宿主随之移除——没有第二套开关。
 *
 * @param gateway 登录实现；契约未到位时传 null，弹窗会明确提示「暂未接入」。
 */
@Composable
fun PuLoginDialogHost(
    modifier: Modifier = Modifier,
    gateway: PuLoginGateway? = null,
) {
    val request by PuLoginDialogScheduler.currentRequest.collectAsState()
    if (request == null) return

    BoxWithConstraints(modifier = modifier) {
        val uiScale = uiScaleFor(maxWidth.value)
        PuLoginDialog(
            request = request!!,
            uiScale = uiScale,
            gateway = gateway,
        )
    }
}
