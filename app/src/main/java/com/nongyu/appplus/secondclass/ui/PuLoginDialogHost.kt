package com.nongyu.appplus.secondclass.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.nongyu.appplus.design.uiScaleFor
import com.nongyu.appplus.secondclass.data.PuCredentialStore
import com.nongyu.appplus.secondclass.data.PuLoginApi
import com.nongyu.appplus.secondclass.data.PuLoginDialogScheduler
import com.nongyu.appplus.secondclass.data.PuLoginTrigger
import com.nongyu.appplus.secondclass.data.SecondClassSessionRepository
import com.nongyu.appplus.secondclass.logic.PuLoginGateway

/**
 * i川农登录弹窗的**顶层宿主**（与 WebVpnDialogHost 同构）。
 *
 * - 当开启「记住密码 + 自动登录」且触发源非 [PuLoginTrigger.MANUAL] 时，
 *   先在后台直接调用登录并提交服务端托管，成功则静默完成，不弹出弹窗；
 * - 若自动登录失败或用户手动触发，再展示 [PuLoginDialog]。
 */
@Composable
fun PuLoginDialogHost(
    modifier: Modifier = Modifier,
    gateway: PuLoginGateway? = null,
) {
    val request by PuLoginDialogScheduler.currentRequest.collectAsState()
    val activeRequest = request ?: return

    val context = LocalContext.current
    val resolved = gateway ?: remember { PuLoginApi() }
    val credStore = remember(context) { PuCredentialStore(context.applicationContext) }
    val sessionRepo = remember(context) { SecondClassSessionRepository(context.applicationContext) }

    val stored = remember(activeRequest.nonce) { credStore.read() }
    val shouldSilentAutoLogin = activeRequest.trigger != PuLoginTrigger.MANUAL &&
        stored != null &&
        stored.autoLogin &&
        stored.loginName.isNotBlank() &&
        stored.password.isNotBlank()

    var fallbackToDialog by remember(activeRequest.nonce) { mutableStateOf(!shouldSilentAutoLogin) }
    var autoLoginError by remember(activeRequest.nonce) { mutableStateOf<String?>(null) }

    if (shouldSilentAutoLogin && !fallbackToDialog) {
        LaunchedEffect(activeRequest.nonce) {
            val cred = stored!!
            when (val res = resolved.login(cred.loginName, cred.password)) {
                is PuLoginGateway.Result.Success -> {
                    when (val saved = sessionRepo.submit(res.token)) {
                        is SecondClassSessionRepository.SubmitResult.Success -> {
                            PuLoginDialogScheduler.complete()
                        }
                        is SecondClassSessionRepository.SubmitResult.Failure -> {
                            autoLoginError = "自动登录失败：${saved.message}"
                            fallbackToDialog = true
                        }
                    }
                }
                is PuLoginGateway.Result.Failure -> {
                    autoLoginError = "自动登录失败：${res.message}"
                    fallbackToDialog = true
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier) {
        val uiScale = uiScaleFor(maxWidth.value)
        PuLoginDialog(
            request = activeRequest,
            uiScale = uiScale,
            gateway = resolved,
            initialError = autoLoginError,
        )
    }
}
