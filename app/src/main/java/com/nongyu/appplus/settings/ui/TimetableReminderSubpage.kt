package com.nongyu.appplus.settings.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.settings.data.CourseReminderExecutor
import com.nongyu.appplus.settings.data.CourseReminderScheduler
import com.nongyu.appplus.settings.model.AlarmRingtoneOption
import com.nongyu.appplus.settings.model.TimetableAlertMode
import com.nongyu.appplus.settings.model.VibrationFrequency
import com.nongyu.appplus.settings.model.VibrationIntensity
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.timetable.data.LocalCourseReader

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimetableReminderSubpageContent(
    settingsState: SettingsPanelState,
    uiScale: Float,
    titleColor: Color,
    subColor: Color,
    accent: Color,
) {
    val context = LocalContext.current
    val snapshot = settingsState.snapshot
    var isPreviewPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isPreviewPlaying) {
                CourseReminderExecutor.stopAll(context)
            }
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val pickedUri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (pickedUri != null) {
                settingsState.updateSnapshot {
                    copy(
                        ringtoneOption = AlarmRingtoneOption.CUSTOM,
                        customRingtoneUri = pickedUri.toString(),
                    )
                }
                showTextToast(context, "已选择自定义铃声", uiScale = uiScale)
            }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            showTextToast(context, "已授权通知权限", uiScale = uiScale)
        } else {
            showTextToast(context, "未授予通知权限，提醒可能无法弹窗", uiScale = uiScale)
        }
    }

    val ensureNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val distinctCourses = remember(context) {
        LocalCourseReader.read(context)
            .groupBy { it.name.trim() }
            .filterKeys { it.isNotEmpty() }
            .map { (name, entries) ->
                val sample = entries.first()
                val info = listOfNotNull(
                    sample.teacher.takeIf { it.isNotBlank() },
                    sample.room.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                name to info
            }
            .sortedBy { it.first }
    }

    val scheduledPreview = remember(snapshot) {
        CourseReminderScheduler.reschedule(context, snapshot)
    }

    // 1. 提醒方式（关闭 / 震动 / 闹钟）
    ReminderSectionCard(titleColor = titleColor) {
        ReminderCardTitle("提醒方式", "选择上课前的提醒形式", titleColor, subColor, uiScale)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TimetableAlertMode.entries.forEach { mode ->
                val selected = snapshot.alertMode == mode
                ReminderChoiceChip(
                    label = mode.label,
                    selected = selected,
                    accent = accent,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (mode != TimetableAlertMode.NONE) {
                            ensureNotificationPermission()
                        }
                        settingsState.updateSnapshot { copy(alertMode = mode) }
                    },
                )
            }
        }
    }

    if (snapshot.alertMode == TimetableAlertMode.NONE) return

    // 2. 公用设置：提前多久提醒
    ReminderSectionCard(titleColor = titleColor) {
        ReminderCardTitle(
            title = "提前提醒时间",
            subtitle = "震动与闹钟共用的课前提前量（当前提前 ${snapshot.reminderLeadMinutes} 分钟）",
            titleColor = titleColor,
            subColor = subColor,
            uiScale = uiScale,
        )
        val leadOptions = listOf(5, 10, 15, 20, 30)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            leadOptions.forEach { mins ->
                ReminderChoiceChip(
                    label = "${mins}分钟",
                    selected = snapshot.reminderLeadMinutes == mins,
                    accent = accent,
                    titleColor = titleColor,
                    uiScale = uiScale,
                    onClick = {
                        settingsState.updateSnapshot { copy(reminderLeadMinutes = mins) }
                    },
                )
            }
        }
    }

    // 3. 震动设置（频率 + 强度）
    if (snapshot.alertMode == TimetableAlertMode.VIBRATION || snapshot.alertMode == TimetableAlertMode.ALARM) {
        ReminderSectionCard(titleColor = titleColor) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ReminderCardTitle(
                    title = "震动设置",
                    subtitle = "调整震动频率与马达强度",
                    titleColor = titleColor,
                    subColor = subColor,
                    uiScale = uiScale,
                    modifier = Modifier.weight(1f),
                )
                ReminderSmallButton(
                    label = "试振一下",
                    accent = accent,
                    uiScale = uiScale,
                    onClick = {
                        CourseReminderExecutor.previewVibration(context, snapshot)
                    },
                )
            }

            Text(
                text = "震动频率",
                color = subColor,
                fontSize = (12f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VibrationFrequency.entries.forEach { freq ->
                    ReminderChoiceChip(
                        label = freq.label,
                        selected = snapshot.vibrationFrequency == freq,
                        accent = accent,
                        titleColor = titleColor,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            settingsState.updateSnapshot { copy(vibrationFrequency = freq) }
                        },
                    )
                }
            }

            Text(
                text = "震动强度",
                color = subColor,
                fontSize = (12f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VibrationIntensity.entries.forEach { intensity ->
                    ReminderChoiceChip(
                        label = intensity.label,
                        selected = snapshot.vibrationIntensity == intensity,
                        accent = accent,
                        titleColor = titleColor,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            settingsState.updateSnapshot { copy(vibrationIntensity = intensity) }
                        },
                    )
                }
            }
        }
    }

    // 4. 铃声选项与铃声设置（仅闹钟模式）
    if (snapshot.alertMode == TimetableAlertMode.ALARM) {
        ReminderSectionCard(titleColor = titleColor) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ReminderCardTitle(
                    title = "铃声选项与设置",
                    subtitle = "选择闹钟铃声、音量与渐强效果",
                    titleColor = titleColor,
                    subColor = subColor,
                    uiScale = uiScale,
                    modifier = Modifier.weight(1f),
                )
                ReminderSmallButton(
                    label = if (isPreviewPlaying) "停止试听" else "试听铃声",
                    accent = accent,
                    uiScale = uiScale,
                    onClick = {
                        isPreviewPlaying = CourseReminderExecutor.togglePreviewRingtone(context, snapshot)
                    },
                )
            }

            Text(
                text = "铃声选项",
                color = subColor,
                fontSize = (12f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlarmRingtoneOption.entries.forEach { opt ->
                    ReminderChoiceChip(
                        label = opt.label,
                        selected = snapshot.ringtoneOption == opt,
                        accent = accent,
                        titleColor = titleColor,
                        uiScale = uiScale,
                        onClick = {
                            if (opt == AlarmRingtoneOption.CUSTOM) {
                                val pickerIntent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择课程闹钟铃声")
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    if (snapshot.customRingtoneUri.isNotBlank()) {
                                        putExtra(
                                            RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                            Uri.parse(snapshot.customRingtoneUri),
                                        )
                                    }
                                }
                                runCatching { ringtonePickerLauncher.launch(pickerIntent) }
                                    .onFailure {
                                        settingsState.updateSnapshot { copy(ringtoneOption = opt) }
                                        showTextToast(context, "当前设备不支持系统铃声选择器", uiScale = uiScale)
                                    }
                            } else {
                                settingsState.updateSnapshot { copy(ringtoneOption = opt) }
                            }
                        },
                    )
                }
            }

            Text(
                text = "铃声音量（${snapshot.ringtoneVolumePercent}%）",
                color = subColor,
                fontSize = (12f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(40, 60, 80, 100).forEach { vol ->
                    ReminderChoiceChip(
                        label = "${vol}%",
                        selected = snapshot.ringtoneVolumePercent == vol,
                        accent = accent,
                        titleColor = titleColor,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            settingsState.updateSnapshot { copy(ringtoneVolumePercent = vol) }
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "铃声渐强",
                        color = titleColor,
                        fontSize = (13.5f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "响铃前几秒由轻到重逐步提高音量",
                        color = subColor,
                        fontSize = (11.5f * uiScale).sp,
                    )
                }
                Switch(
                    checked = snapshot.ringtoneGradualIncrease,
                    onCheckedChange = { checked ->
                        settingsState.updateSnapshot { copy(ringtoneGradualIncrease = checked) }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent),
                )
            }
        }
    }

    // 5. 调度状态与生效验证
    ReminderSectionCard(titleColor = titleColor) {
        ReminderCardTitle(
            title = "排程状态与测试",
            subtitle = CourseReminderScheduler.formatNextSummary(scheduledPreview),
            titleColor = titleColor,
            subColor = subColor,
            uiScale = uiScale,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReminderSmallButton(
                label = "3秒后闹钟测试",
                accent = accent,
                uiScale = uiScale,
                modifier = Modifier.weight(1f),
                onClick = {
                    ensureNotificationPermission()
                    if (snapshot.alertMode == TimetableAlertMode.NONE) {
                        showTextToast(context, "请先选择「震动」或「闹钟」模式", uiScale = uiScale)
                    } else {
                        CourseReminderScheduler.scheduleTestAlarm(context, delaySeconds = 3)
                        showTextToast(context, "已预约 3 秒后触发真实提醒", uiScale = uiScale)
                    }
                },
            )
            ReminderSmallButton(
                label = "停止当前响铃",
                accent = titleColor.copy(alpha = 0.7f),
                uiScale = uiScale,
                modifier = Modifier.weight(1f),
                onClick = {
                    CourseReminderExecutor.stopAll(context)
                    isPreviewPlaying = false
                    showTextToast(context, "已停止提醒", uiScale = uiScale)
                },
            )
        }
    }

    // 6. 自定义哪些课提醒 / 不提醒
    ReminderSectionCard(titleColor = titleColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ReminderCardTitle(
                title = "自定义提醒课程",
                subtitle = "单独控制每门课是否开启课前提醒",
                titleColor = titleColor,
                subColor = subColor,
                uiScale = uiScale,
                modifier = Modifier.weight(1f),
            )
            if (distinctCourses.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReminderSmallButton(
                        label = "全开",
                        accent = accent,
                        uiScale = uiScale,
                        onClick = {
                            settingsState.updateSnapshot { copy(mutedCourseNames = emptySet()) }
                        },
                    )
                    ReminderSmallButton(
                        label = "全关",
                        accent = titleColor.copy(alpha = 0.7f),
                        uiScale = uiScale,
                        onClick = {
                            val allNames = distinctCourses.map { it.first }.toSet()
                            settingsState.updateSnapshot { copy(mutedCourseNames = allNames) }
                        },
                    )
                }
            }
        }

        if (distinctCourses.isEmpty()) {
            Text(
                text = "暂无本地课程缓存，请先在「课表」页同步课表后再单独设置各门课程。",
                color = subColor,
                fontSize = (12.5f * uiScale).sp,
                lineHeight = (18f * uiScale).sp,
            )
        } else {
            distinctCourses.forEach { (courseName, info) ->
                val enabled = courseName !in snapshot.mutedCourseNames
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(titleColor.copy(alpha = 0.04f))
                        .clickable {
                            settingsState.updateSnapshot {
                                val nextMuted = if (enabled) {
                                    mutedCourseNames + courseName
                                } else {
                                    mutedCourseNames - courseName
                                }
                                copy(mutedCourseNames = nextMuted)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                    ) {
                        Text(
                            text = courseName,
                            color = titleColor,
                            fontSize = (13.5f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (info.isNotBlank()) {
                            Text(
                                text = info,
                                color = subColor,
                                fontSize = (11.5f * uiScale).sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { checked ->
                            settingsState.updateSnapshot {
                                val nextMuted = if (checked) {
                                    mutedCourseNames - courseName
                                } else {
                                    mutedCourseNames + courseName
                                }
                                copy(mutedCourseNames = nextMuted)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = accent,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderSectionCard(
    titleColor: Color,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(titleColor.copy(alpha = 0.05f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        content()
    }
}

@Composable
private fun ReminderCardTitle(
    title: String,
    subtitle: String,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            color = titleColor,
            fontSize = (14.5f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = subtitle,
            color = subColor,
            fontSize = (12f * uiScale).sp,
            lineHeight = (16f * uiScale).sp,
        )
    }
}

@Composable
private fun ReminderChoiceChip(
    label: String,
    selected: Boolean,
    accent: Color,
    titleColor: Color,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else titleColor.copy(alpha = 0.07f))
            .border(
                width = if (selected) 0.dp else 0.6.dp,
                color = if (selected) Color.Transparent else titleColor.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else titleColor,
            fontSize = (12.5f * uiScale).sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReminderSmallButton(
    label: String,
    accent: Color,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = accent,
            fontSize = (12f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
