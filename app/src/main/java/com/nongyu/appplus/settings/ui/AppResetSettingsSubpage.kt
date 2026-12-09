package com.nongyu.appplus.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.settings.logic.SettingsLinkage
import com.nongyu.appplus.shell.state.SettingsPanelState

@Composable
internal fun AppResetSettingsSubpageContent(
    settingsState: SettingsPanelState,
    uiScale: Float,
    titleColor: Color,
    subColor: Color,
    accent: Color,
) {
    val context = LocalContext.current
    var selectedScopes by remember { mutableStateOf(emptySet<SettingsLinkage.ResetScope>()) }
    var confirmResetAll by remember { mutableStateOf(false) }

    // 1. 恢复部分选项默认设置
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(titleColor.copy(alpha = 0.05f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "恢复部分选项默认设置",
                    color = titleColor,
                    fontSize = (14.5f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "勾选需要重置的设置分类，其余选项保持不变",
                    color = subColor,
                    fontSize = (12f * uiScale).sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .clickable {
                            selectedScopes = SettingsLinkage.ResetScope.entries.toSet()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "全选",
                        color = accent,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(titleColor.copy(alpha = 0.08f))
                        .clickable { selectedScopes = emptySet() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "清空",
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        SettingsLinkage.ResetScope.entries.forEach { scope ->
            val checked = scope in selectedScopes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (checked) accent.copy(alpha = 0.10f) else titleColor.copy(alpha = 0.04f))
                    .border(
                        width = if (checked) 1.dp else 0.dp,
                        color = if (checked) accent else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable {
                        selectedScopes = if (checked) selectedScopes - scope else selectedScopes + scope
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { isChecked ->
                        selectedScopes = if (isChecked) selectedScopes + scope else selectedScopes - scope
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = accent,
                        checkmarkColor = Color.White,
                    ),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = scope.title,
                        color = titleColor,
                        fontSize = (13.5f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = scope.subtitle,
                        color = subColor,
                        fontSize = (11.5f * uiScale).sp,
                        lineHeight = (16f * uiScale).sp,
                    )
                }
            }
        }

        val canResetPartial = selectedScopes.isNotEmpty()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (canResetPartial) accent else titleColor.copy(alpha = 0.10f))
                .clickable(enabled = canResetPartial) {
                    val count = selectedScopes.size
                    settingsState.updateSnapshot {
                        SettingsLinkage.resetScopes(this, selectedScopes)
                    }
                    selectedScopes = emptySet()
                    showTextToast(context, "已恢复所选 $count 项分类的默认设置", uiScale = uiScale)
                }
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (canResetPartial) "恢复所选分类默认设置（${selectedScopes.size} 项）" else "请先勾选要恢复的分类",
                color = if (canResetPartial) Color.White else subColor,
                fontSize = (13.5f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    // 2. 恢复全部默认设置
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFD94A4A).copy(alpha = 0.07f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "恢复全部默认设置",
            color = Color(0xFFD94A4A),
            fontSize = (14.5f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "将课表、提醒、浏览器与软件偏好全部恢复为初始默认状态（不会退出账号或清除本地课表）。",
            color = subColor,
            fontSize = (12f * uiScale).sp,
            lineHeight = (17f * uiScale).sp,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFFD94A4A))
                .clickable { confirmResetAll = true }
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "一键恢复全部默认设置",
                color = Color.White,
                fontSize = (13.5f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    if (confirmResetAll) {
        AlertDialog(
            onDismissRequest = { confirmResetAll = false },
            title = { Text("确认恢复全部默认设置？") },
            text = { Text("此操作会将所有设置项恢复为初始默认值，不影响当前登录状态与已缓存课表。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmResetAll = false
                        settingsState.updateSnapshot {
                            SettingsLinkage.resetAll(this)
                        }
                        selectedScopes = emptySet()
                        showTextToast(context, "已恢复全部默认设置", uiScale = uiScale)
                    },
                ) {
                    Text("确认恢复", color = Color(0xFFD94A4A))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetAll = false }) {
                    Text("取消")
                }
            },
        )
    }
}
