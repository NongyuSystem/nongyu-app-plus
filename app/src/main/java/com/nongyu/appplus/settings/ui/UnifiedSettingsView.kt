package com.nongyu.appplus.settings.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.AppUpdateChecker
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.settings.logic.AccountSettings
import com.nongyu.appplus.settings.logic.AppearanceSettings
import com.nongyu.appplus.settings.logic.SettingsBuilders
import com.nongyu.appplus.settings.logic.SystemSettings
import com.nongyu.appplus.settings.logic.TimetableSettings
import com.nongyu.appplus.settings.model.SettingsActionEntry
import com.nongyu.appplus.settings.model.SettingsChoiceEntry
import com.nongyu.appplus.settings.model.SettingsContent
import com.nongyu.appplus.settings.model.SettingsEntry
import com.nongyu.appplus.settings.model.SettingsEntryKey
import com.nongyu.appplus.settings.model.SettingsInfoEntry
import com.nongyu.appplus.settings.model.SettingsSection
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.settings.model.SettingsSwitchEntry
import com.nongyu.appplus.shell.state.CurrentPageHolder
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.skin.SkinStoreLayout
import com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
import com.nongyu.appplus.webvpn.model.WebVpnTrigger
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
class UnifiedSettingsController(
    val content: SettingsContent,
    val onEntryClick: (SettingsEntryKey) -> Unit,
    val onChoiceSelected: (SettingsEntryKey, Int) -> Unit,
)

/**
 * 课程表设置抽屉与个人主页「设置」共用的设置状态与动作控制器。
 */
@Composable
fun rememberUnifiedSettingsController(
    active: Boolean,
    settingsState: SettingsPanelState,
    profileSnapshot: ProfileSnapshot?,
    uiScale: Float,
    onUpdateSchedule: () -> Unit,
    onDismissHost: () -> Unit,
): UnifiedSettingsController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cacheSizeText by remember { mutableStateOf("计算中...") }
    var skinLabel by remember { mutableStateOf("内置默认皮肤") }
    var isSignedIn by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(showLogoutConfirm) {
        CurrentPageHolder.updateLogoutDialog(showLogoutConfirm)
    }
    DisposableEffect(Unit) {
        onDispose { CurrentPageHolder.updateLogoutDialog(false) }
    }

    LaunchedEffect(active) {
        if (active) {
            isSignedIn = NetHolder.sessionStore(context).readToken() != null
            val pointerFile = File(context.filesDir, SkinStoreLayout.POINTER_FILE)
            val skinRef = runCatching {
                if (pointerFile.isFile) SkinStoreLayout.parsePointer(pointerFile.readText()) else null
            }.getOrNull()
            skinLabel = if (skinRef != null) {
                "${skinRef.packId} · v${skinRef.version}"
            } else {
                "内置默认皮肤"
            }
            cacheSizeText = withContext(Dispatchers.IO) {
                formatCacheBytes(directorySizeBytes(context.cacheDir))
            }
        }
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = {
                Text(
                    text = "退出登录",
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text("退出后将清除本机登录凭证，需要重新验证校园账号才能使用。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        onDismissHost()
                        NetHolder.profileStore(context).clear()
                        NetHolder.sessionInvalidListener(context).onSessionInvalid()
                    },
                ) {
                    Text("确认退出", color = Color(0xFFC6362B))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("取消")
                }
            },
        )
    }

    val displayName = profileSnapshot?.name?.takeIf { it.isNotBlank() }
    val displayNo = profileSnapshot?.studentNo?.takeIf { it.isNotBlank() }
    val accountSummary = when {
        displayName != null && displayNo != null -> "$displayName · $displayNo"
        displayName != null -> displayName
        displayNo != null -> displayNo
        isSignedIn -> "已登录校园账号"
        else -> "当前未登录"
    }

    val content = SettingsBuilders.buildContent(
        dayMode = settingsState.dayMode,
        showWeekends = settingsState.showWeekends,
        quietRefresh = settingsState.quietRefresh,
        accountSummary = accountSummary,
        isSignedIn = isSignedIn,
        profileNightMode = settingsState.profileNightMode,
        skinLabel = skinLabel,
        cacheSizeText = cacheSizeText,
        versionSummary = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
    )

    return UnifiedSettingsController(
        content = content,
        onEntryClick = { key ->
            when (key) {
                TimetableSettings.Keys.ShowWeekends -> {
                    settingsState.showWeekends = !settingsState.showWeekends
                }

                TimetableSettings.Keys.QuietRefresh -> {
                    settingsState.quietRefresh = !settingsState.quietRefresh
                }

                TimetableSettings.Keys.UpdateSchedule -> {
                    onDismissHost()
                    onUpdateSchedule()
                }

                TimetableSettings.Keys.WebVpnLogin -> {
                    onDismissHost()
                    WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
                }

                AppearanceSettings.Keys.ProfileNightMode -> {
                    settingsState.profileNightMode = !settingsState.profileNightMode
                }

                SystemSettings.Keys.ClearCache -> {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            clearDirectoryChildren(context.cacheDir)
                        }
                        cacheSizeText = withContext(Dispatchers.IO) {
                            formatCacheBytes(directorySizeBytes(context.cacheDir))
                        }
                        showTextToast(context, "已清理本地缓存", uiScale = uiScale)
                    }
                }

                SystemSettings.Keys.CheckUpdate -> {
                    AppUpdateChecker.openManualDialog()
                }

                AccountSettings.Keys.Logout -> {
                    showLogoutConfirm = true
                }

                else -> Unit
            }
        },
        onChoiceSelected = { key, index ->
            if (key == TimetableSettings.Keys.DayWeekView) {
                settingsState.dayMode = index == 1
            }
        },
    )
}

/**
 * 统一的设置内容组件：
 * - [showNavigationRail] 为 `true` 时（个人主页「设置」）：左侧竖排分类导航栏 + 右侧内容卡片（与「关于农屿」一致）。
 * - [showNavigationRail] 为 `false` 时（课表设置抽屉）：无左侧导航栏，纵向平铺所有分区。
 */
@Composable
fun UnifiedSettingsContent(
    content: SettingsContent,
    showNavigationRail: Boolean,
    uiScale: Float,
    onEntryClick: (SettingsEntryKey) -> Unit,
    onChoiceSelected: (SettingsEntryKey, Int) -> Unit,
    modifier: Modifier = Modifier,
    isNight: Boolean = false,
    onlySectionKey: SettingsSectionKey? = null,
    requestedSectionName: String? = null,
    onSectionChange: (String) -> Unit = {},
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp

    if (content.isEmpty) {
        Text(
            text = "暂无设置项",
            color = colors.surface.colorTextSecondary,
            fontSize = (13f * uiScale).sp,
            modifier = modifier,
        )
        return
    }

    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    if (!showNavigationRail) {
        val visibleSections = if (onlySectionKey != null) {
            content.sections.filter { it.key == onlySectionKey }
        } else {
            content.sections
        }
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            visibleSections.forEach { section ->
                Text(
                    text = section.title,
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                SettingsSectionEntriesCard(
                    section = section,
                    uiScale = uiScale,
                    s = ::s,
                    onEntryClick = onEntryClick,
                    onChoiceSelected = onChoiceSelected,
                    cardTint = if (isNight) Color(0xFF262E29) else colors.surface.colorText.copy(alpha = 0.05f),
                    dividerColor = if (isNight) Color(0xFF1E2420) else cardBg,
                    titleColor = titleColor,
                    subColor = subColor,
                )
            }
        }
        return
    }

    var selectedSectionName by rememberSaveable {
        mutableStateOf(content.sections.first().key.name)
    }
    LaunchedEffect(requestedSectionName) {
        if (!requestedSectionName.isNullOrBlank() &&
            content.sections.any { it.key.name == requestedSectionName }
        ) {
            selectedSectionName = requestedSectionName
        }
    }
    val selectedSection = content.sections.firstOrNull { it.key.name == selectedSectionName }
        ?: content.sections.first()
    LaunchedEffect(selectedSection.key.name) {
        onSectionChange("profile:setting:${selectedSection.key.name}")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 106.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .width(82.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content.sections.forEach { section ->
                val active = section.key.name == selectedSection.key.name
                val itemBg = if (active) accent.copy(alpha = if (isNight) 0.24f else 0.14f) else Color.Transparent
                val itemTint = if (active) accent else subColor
                val navLabel = sectionNavLabel(section)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(itemBg)
                        .clickable { selectedSectionName = section.key.name }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        painter = painterResource(sectionIconRes(section.key)),
                        contentDescription = navLabel,
                        tint = itemTint,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = navLabel,
                        color = if (active) titleColor else subColor,
                        fontSize = (10.5f * uiScale).sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = selectedSection.title,
                color = titleColor,
                fontSize = (16f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
            SettingsSectionEntriesCard(
                section = selectedSection,
                uiScale = uiScale,
                s = ::s,
                onEntryClick = onEntryClick,
                onChoiceSelected = onChoiceSelected,
                cardTint = if (isNight) Color(0xFF262E29) else colors.surface.colorText.copy(alpha = 0.05f),
                dividerColor = if (isNight) Color(0xFF1E2420) else cardBg,
                titleColor = titleColor,
                subColor = subColor,
            )
        }
    }
}

@Composable
private fun SettingsSectionBlock(
    section: SettingsSection,
    uiScale: Float,
    s: (Dp) -> Dp,
    onEntryClick: (SettingsEntryKey) -> Unit,
    onChoiceSelected: (SettingsEntryKey, Int) -> Unit,
) {
    val colors = NongyuTheme.colors
    Text(
        text = section.title,
        color = colors.surface.colorTextSecondary,
        fontSize = (12f * uiScale).sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = s(2.dp), bottom = s(6.dp)),
    )
    SettingsSectionEntriesCard(
        section = section,
        uiScale = uiScale,
        s = s,
        onEntryClick = onEntryClick,
        onChoiceSelected = onChoiceSelected,
        cardTint = colors.surface.colorText.copy(alpha = 0.06f),
        dividerColor = colors.surface.colorCard,
        titleColor = colors.surface.colorText,
        subColor = colors.surface.colorTextSecondary,
    )
}

@Composable
private fun SettingsSectionEntriesCard(
    section: SettingsSection,
    uiScale: Float,
    s: (Dp) -> Dp,
    onEntryClick: (SettingsEntryKey) -> Unit,
    onChoiceSelected: (SettingsEntryKey, Int) -> Unit,
    cardTint: Color,
    dividerColor: Color,
    titleColor: Color,
    subColor: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(s(12.dp)))
            .background(cardTint),
    ) {
        section.entries.forEachIndexed { idx, entry ->
            SettingsEntryRow(
                entry = entry,
                uiScale = uiScale,
                s = s,
                titleColor = titleColor,
                subColor = subColor,
                onClick = { onEntryClick(entry.key) },
                onChoiceSelected = { i -> onChoiceSelected(entry.key, i) },
            )
            if (idx != section.entries.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = s(12.dp))
                        .height(1.dp)
                        .background(dividerColor),
                )
            }
        }
    }
}

@Composable
private fun SettingsEntryRow(
    entry: SettingsEntry,
    uiScale: Float,
    s: (Dp) -> Dp,
    titleColor: Color,
    subColor: Color,
    onClick: () -> Unit,
    onChoiceSelected: (Int) -> Unit,
) {
    val colors = NongyuTheme.colors
    val rowClickable = entry !is SettingsInfoEntry && entry !is SettingsChoiceEntry
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (rowClickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = s(12.dp), vertical = s(11.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                color = if (entry is SettingsActionEntry && entry.emphasis) {
                    colors.brand.colorBrand
                } else {
                    titleColor
                },
                fontSize = (14f * uiScale).sp,
            )
            entry.subtitle?.let {
                Text(
                    text = it,
                    color = subColor,
                    fontSize = (11f * uiScale).sp,
                    style = TextStyle(lineHeight = (11f * uiScale * 1.35f).sp),
                    modifier = Modifier.padding(top = s(2.dp)),
                )
            }
        }

        when (entry) {
            is SettingsSwitchEntry -> SettingsSwitchDot(on = entry.isOn, s = s)
            is SettingsChoiceEntry -> SettingsChoiceChips(
                entry = entry,
                uiScale = uiScale,
                s = s,
                onSelected = onChoiceSelected,
            )
            is SettingsActionEntry -> SettingsChevronRight(
                size = s(14.dp),
                tint = subColor,
            )
            is SettingsInfoEntry -> Unit
        }
    }
}

@Composable
private fun SettingsSwitchDot(on: Boolean, s: (Dp) -> Dp) {
    val colors = NongyuTheme.colors
    val trackW = s(38.dp)
    val trackH = s(22.dp)
    Box(
        modifier = Modifier
            .size(width = trackW, height = trackH)
            .clip(RoundedCornerShape(trackH / 2))
            .background(if (on) colors.brand.colorBrand else colors.surface.colorText.copy(alpha = 0.06f)),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = s(3.dp))
                .size(trackH - s(6.dp))
                .clip(RoundedCornerShape(trackH / 2))
                .background(
                    if (on) colors.brand.colorOnBrand else colors.surface.colorTextSecondary,
                ),
        )
    }
}

@Composable
private fun SettingsChoiceChips(
    entry: SettingsChoiceEntry,
    uiScale: Float,
    s: (Dp) -> Dp,
    onSelected: (Int) -> Unit,
) {
    val colors = NongyuTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(s(6.dp))) {
        entry.options.forEachIndexed { i, label ->
            val active = i == entry.selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(s(8.dp)))
                    .background(if (active) colors.brand.colorBrand else colors.surface.colorText.copy(alpha = 0.06f))
                    .clickable { onSelected(i) }
                    .padding(horizontal = s(9.dp), vertical = s(5.dp)),
            ) {
                Text(
                    text = label,
                    color = if (active) {
                        colors.brand.colorOnBrand
                    } else {
                        colors.surface.colorTextSecondary
                    },
                    fontSize = (11f * uiScale).sp,
                )
            }
        }
    }
}

@Composable
private fun SettingsChevronRight(size: Dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.13f
        drawLine(tint, Offset(w * 0.35f, h * 0.2f), Offset(w * 0.68f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.68f, h * 0.5f), Offset(w * 0.35f, h * 0.8f), sw, StrokeCap.Round)
    }
}

@DrawableRes
private fun sectionIconRes(key: SettingsSectionKey): Int = when (key) {
    SettingsSectionKey.Timetable -> R.drawable.ic_nav_calendar
    SettingsSectionKey.Account -> R.drawable.ic_nav_person
    SettingsSectionKey.Appearance -> R.drawable.ic_about_intro
    SettingsSectionKey.System -> R.drawable.ic_about_update
    else -> R.drawable.ic_toolbar_settings
}

private fun sectionNavLabel(section: SettingsSection): String = when (section.key) {
    SettingsSectionKey.Timetable -> "课程表"
    SettingsSectionKey.Account -> "账号安全"
    SettingsSectionKey.Appearance -> "外观皮肤"
    SettingsSectionKey.System -> "存储版本"
    else -> section.title
}

private fun directorySizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    val children = dir.listFiles() ?: return 0L
    var total = 0L
    for (child in children) {
        total += directorySizeBytes(child)
    }
    return total
}

private fun clearDirectoryChildren(dir: File?) {
    if (dir == null || !dir.exists()) return
    val children = dir.listFiles() ?: return
    for (child in children) {
        child.deleteRecursively()
    }
}

private fun formatCacheBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}
