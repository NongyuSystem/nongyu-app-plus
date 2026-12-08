package com.nongyu.appplus.secondclass.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.secondclass.data.PuLoginDialogScheduler
import com.nongyu.appplus.secondclass.data.PuLoginRequest
import com.nongyu.appplus.secondclass.data.SecondClassSessionRepository
import com.nongyu.appplus.secondclass.logic.PuLoginContract
import com.nongyu.appplus.secondclass.logic.PuLoginGateway
import kotlinx.coroutines.launch

/** 弹窗内的阶段。 */
private enum class PuLoginPhase { IDLE, SUBMITTING, DONE }

/**
 * i川农（PU）登录弹窗（根节点最顶层，原生表单）。
 *
 * ## 与 WebVPN 弹窗的关键区别
 * WebVPN 用 WebView 内嵌学校登录页（图形验证码无法可靠自动填）。
 * i川农登录是**纯表单 POST**（`sid`/`loginName`/`password`），没有验证码，
 * 所以这里用**原生输入框 + 原生请求**，不嵌 WebView。
 *
 * ## token 去向
 * 登录成功拿到的 `x-access-token` **不落客户端磁盘**：
 * 立即交给 [SecondClassSessionRepository] 提交后端保管（与 WebVPN 票同一安全边界）。
 *
 * ## 登录请求的实现
 * 由 [PuLoginGateway] 插槽提供（响应字段待抓包确认）。未注入实现时，
 * 点登录会明确提示「登录服务暂未接入」，不会静默失败。
 */
@Composable
fun PuLoginDialog(
    request: PuLoginRequest,
    uiScale: Float,
    /** 登录实现；null 表示契约未到位，UI 只提示不请求。 */
    gateway: PuLoginGateway? = null,
    modifier: Modifier = Modifier,
) {
    val colors = NongyuTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionRepo = remember { SecondClassSessionRepository(context.applicationContext) }
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp

    var loginName by remember(request.nonce) { mutableStateOf("") }
    var password by remember(request.nonce) { mutableStateOf("") }
    var phase by remember(request.nonce) { mutableStateOf(PuLoginPhase.IDLE) }
    var errorText by remember(request.nonce) { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { PuLoginDialogScheduler.dismiss() }

    fun submit() {
        if (phase == PuLoginPhase.SUBMITTING || phase == PuLoginPhase.DONE) return
        PuLoginContract.validate(loginName, password)?.let {
            errorText = it
            return
        }
        val gw = gateway ?: run {
            errorText = "登录服务暂未接入，请稍后再试"
            return
        }
        phase = PuLoginPhase.SUBMITTING
        errorText = null
        scope.launch {
            when (val r = gw.login(loginName.trim(), password)) {
                is PuLoginGateway.Result.Failure -> {
                    phase = PuLoginPhase.IDLE
                    errorText = r.message
                }

                is PuLoginGateway.Result.Success -> {
                    // token 只进内存，立刻交后端保管，不落盘
                    when (val saved = sessionRepo.submit(r.token)) {
                        is SecondClassSessionRepository.SubmitResult.Success -> {
                            phase = PuLoginPhase.DONE
                            PuLoginDialogScheduler.complete()
                        }

                        is SecondClassSessionRepository.SubmitResult.Failure -> {
                            phase = PuLoginPhase.IDLE
                            errorText = saved.message
                        }
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().imePadding()) {
        // 遮罩：点空白关闭
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = { PuLoginDialogScheduler.dismiss() },
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = s(24.dp))
                .clip(RoundedCornerShape(s(20.dp)))
                .background(colors.surface.colorCard)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                )
                .padding(s(20.dp)),
            verticalArrangement = Arrangement.spacedBy(s(12.dp)),
        ) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "登录 i川农",
                        color = colors.surface.colorText,
                        fontSize = (16f * uiScale).sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "登录后可查看二课学分",
                        color = colors.brand.colorBrand,
                        fontSize = (10f * uiScale).sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(s(28.dp))
                        .clip(CircleShape)
                        .background(colors.surface.colorOutline.copy(alpha = 0.25f))
                        .clickable { PuLoginDialogScheduler.dismiss() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = colors.surface.colorTextSecondary, fontSize = (12f * uiScale).sp)
                }
            }

            OutlinedTextField(
                value = loginName,
                onValueChange = { loginName = it; errorText = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("学号", fontSize = (12f * uiScale).sp) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorText = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("i川农 密码", fontSize = (12f * uiScale).sp) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
            )

            errorText?.let {
                Text(it, color = Color(0xFFD14343), fontSize = (11f * uiScale).sp)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(s(10.dp)),
            ) {
                TextButton(
                    onClick = { PuLoginDialogScheduler.dismiss() },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消", color = colors.surface.colorTextSecondary, fontSize = (13f * uiScale).sp)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(s(42.dp))
                        .clip(RoundedCornerShape(s(12.dp)))
                        .background(
                            if (phase == PuLoginPhase.SUBMITTING) {
                                colors.brand.colorBrand.copy(alpha = 0.5f)
                            } else {
                                colors.brand.colorBrand
                            },
                        )
                        .border(0.dp, Color.Transparent)
                        .clickable { submit() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = when (phase) {
                            PuLoginPhase.SUBMITTING -> "登录中…"
                            PuLoginPhase.DONE -> "已登录"
                            else -> "登录"
                        },
                        color = Color.White,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Text(
                text = "凭据仅用于向 i川农 换取访问令牌，令牌交由服务器保管，不会留在本机。",
                color = colors.surface.colorTextSecondary,
                fontSize = (9f * uiScale).sp,
            )
        }
    }
}
