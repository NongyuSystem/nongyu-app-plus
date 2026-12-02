package com.nongyu.appplus.shell.dialogs

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.AppUpdateChecker
import kotlinx.coroutines.launch

/**
 * 应用更新弹窗：
 * - 当前版本说明真实来自服务端（`/releases/android/latest` 同版本号 `changelog` 或 `/about/history` 当前版本条目），无数据时展示「暂无当前版本说明」；
 * - 含「点击反馈」与「检测更新 / 立即更新」（1 秒防冲限制 + 底部 Toast）。
 */
@Composable
fun AppUpdateDialogHost() {
    val latest = AppUpdateChecker.latestRelease.value
    val manualOpen = AppUpdateChecker.manualDialogVisible.value
    val mandatory = latest?.isMandatoryFor(BuildConfig.VERSION_CODE) == true
    val newer = latest?.isNewerThan(BuildConfig.VERSION_CODE) == true
    val autoOpen = latest != null && (mandatory || (newer && !AppUpdateChecker.dialogDismissed.value))

    if (!manualOpen && !autoOpen) return

    BackHandler(enabled = !mandatory) {
        AppUpdateChecker.dismissDialog(isMandatory = false)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = NongyuTheme.colors
    val accent = colors.brand.colorBrand
    val checking = AppUpdateChecker.isChecking.value
    val remoteVersionLabel = latest?.versionName?.takeIf { it.isNotBlank() } ?: latest?.versionCode?.toString().orEmpty()

    val currentNotes = remember(latest, AppUpdateChecker.currentVersionNotes.value) {
        when {
            latest != null && latest.versionCode == BuildConfig.VERSION_CODE.toLong() && !latest.changelog.isNullOrBlank() ->
                latest.changelog
            !AppUpdateChecker.currentVersionNotes.value.isNullOrBlank() ->
                AppUpdateChecker.currentVersionNotes.value!!
            else ->
                "暂无当前版本说明"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = !mandatory,
            ) {
                AppUpdateChecker.dismissDialog(isMandatory = false)
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surface.colorCard)
                .border(1.dp, colors.surface.colorOutline, RoundedCornerShape(26.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            // 顶部品牌渐变头区
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(start = 22.dp, end = 18.dp, top = 20.dp, bottom = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_about_update),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = when {
                                mandatory -> "需要更新版本"
                                newer -> "发现新版本 v$remoteVersionLabel"
                                else -> "版本与更新"
                            },
                            color = colors.surface.colorText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.12f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                            Text(
                                text = "Build ${BuildConfig.VERSION_CODE}",
                                color = colors.surface.colorTextSecondary,
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    if (!mandatory) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colors.surface.colorBackground.copy(alpha = 0.9f))
                                .border(1.dp, colors.surface.colorOutline, CircleShape)
                                .clickable { AppUpdateChecker.dismissDialog(isMandatory = false) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "✕",
                                color = colors.surface.colorTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 当前版本说明（完全来自后端）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface.colorBackground)
                        .border(1.dp, colors.surface.colorOutline, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "当前版本说明",
                        color = colors.surface.colorText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = currentNotes,
                        color = colors.surface.colorTextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                    )
                }

                // 新版本更新说明（仅检测到新版本时展示）
                if ((newer || mandatory) && latest != null) {
                    val changelog = latest.changelog?.takeIf { it.isNotBlank() }
                        ?: "已发布新版本 v$remoteVersionLabel，建议更新。"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = 0.08f))
                            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = "新版本 v$remoteVersionLabel 说明",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = changelog,
                            color = colors.surface.colorText,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface.colorBackground)
                            .border(1.dp, colors.surface.colorOutline, RoundedCornerShape(14.dp))
                            .clickable {
                                showTextToast(context, "反馈功能即将接入")
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "点击反馈",
                            color = colors.surface.colorText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    val isUpdateAction = newer || mandatory
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (checking) accent.copy(alpha = 0.6f) else accent)
                            .clickable(enabled = !checking) {
                                if (isUpdateAction) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://github.com/NongyuSystem/nongyu-app-plus/releases"),
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                } else {
                                    scope.launch {
                                        when (val res = AppUpdateChecker.manualCheck(context)) {
                                            AppUpdateChecker.ManualCheckOutcome.Throttled -> {
                                                showTextToast(context, "操作过于频繁，请 1 秒后再试")
                                            }
                                            is AppUpdateChecker.ManualCheckOutcome.NewerFound -> {
                                                val ver = res.dto.versionName ?: res.dto.versionCode.toString()
                                                showTextToast(context, "发现新版本 v$ver，可点击立即更新")
                                            }
                                            AppUpdateChecker.ManualCheckOutcome.AlreadyLatest -> {
                                                showTextToast(context, "当前已是最新版本 v${BuildConfig.VERSION_NAME}")
                                            }
                                            is AppUpdateChecker.ManualCheckOutcome.Failed -> {
                                                showTextToast(context, res.message)
                                            }
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isUpdateAction && !checking) {
                            Icon(
                                painter = painterResource(R.drawable.ic_about_update),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Text(
                            text = when {
                                checking -> "检测中…"
                                isUpdateAction -> "立即更新"
                                else -> "检测更新"
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
