package com.nongyu.appplus.settings.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.alpha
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
import com.nongyu.appplus.design.responsiveRailWidthDp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.AppUpdateChecker
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.core.ApiCall
import com.nongyu.appplus.profile.logic.ProfileLogic
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.settings.logic.AboutShortcutSettings
import com.nongyu.appplus.settings.logic.AppSettings
import com.nongyu.appplus.settings.logic.BrowserSettings
import com.nongyu.appplus.settings.logic.ActivitySettings
import com.nongyu.appplus.settings.logic.PermissionsSettings
import com.nongyu.appplus.settings.logic.SettingsBuilders
import com.nongyu.appplus.settings.logic.SettingsLinkage
import com.nongyu.appplus.settings.logic.SettingsSearch
import com.nongyu.appplus.settings.logic.SkinSettings
import com.nongyu.appplus.settings.logic.SettingsExtensionPoint
import com.nongyu.appplus.settings.logic.TimetableSettings
import com.nongyu.appplus.settings.logic.UserSettings
import com.nongyu.appplus.settings.model.BrowserUaMode
import com.nongyu.appplus.settings.model.NightMode
import com.nongyu.appplus.settings.model.SettingsActionEntry
import com.nongyu.appplus.settings.model.SettingsChoiceEntry
import com.nongyu.appplus.settings.model.SettingsContent
import com.nongyu.appplus.settings.model.SettingsEntry
import com.nongyu.appplus.settings.model.SettingsEntryKey
import com.nongyu.appplus.settings.model.SettingsGroupHeader
import com.nongyu.appplus.settings.model.SettingsInfoEntry
import com.nongyu.appplus.settings.model.SettingsSection
import com.nongyu.appplus.settings.model.SettingsSectionKey
import com.nongyu.appplus.settings.model.SettingsSwitchEntry
import com.nongyu.appplus.settings.model.TimetableAlertMode
import com.nongyu.appplus.shell.model.AppPageId
import com.nongyu.appplus.shell.state.CurrentPageHolder
import com.nongyu.appplus.shell.state.PageNavigator
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.skin.SkinStoreLayout
import com.nongyu.appplus.secondclass.data.PuLoginDialogScheduler
import com.nongyu.appplus.secondclass.data.PuLoginTrigger
import com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
import com.nongyu.appplus.webvpn.model.WebVpnTrigger
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
class UnifiedSettingsController(
    val content: SettingsContent,
    val onEntryClick: (SettingsEntryKey) -> Unit,
    val onChoiceSelected: (SettingsEntryKey, Int) -> Unit,
    /** 当前在右侧内容区展示的设置子页（null = 显示分区列表）。 */
    val activeSubpage: SettingsSubpage?,
    /** 返回分区列表。 */
    val onDismissSubpage: () -> Unit,
)

private enum class AccountSafetyDialog {
    LOGOUT,
    FREEZE,
    DELETE,
}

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
    var safetyDialog by remember { mutableStateOf<AccountSafetyDialog?>(null) }
    var activeSubpage by remember { mutableStateOf<SettingsSubpage?>(null) }
    var showTermStartDateDialog by remember { mutableStateOf(false) }

    fun performCalendarSync() {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                com.nongyu.appplus.settings.data.SystemCalendarSync.syncCoursesToSystemCalendar(context)
            }
            val msg = when (result) {
                is com.nongyu.appplus.settings.data.SystemCalendarSync.SyncResult.Synced ->
                    if (result.count > 0) "已同步 ${result.count} 节课程到系统日历" else "当前暂无可同步的本地课表"
                com.nongyu.appplus.settings.data.SystemCalendarSync.SyncResult.NoWritableCalendar ->
                    "未找到可写入的系统日历账户"
                com.nongyu.appplus.settings.data.SystemCalendarSync.SyncResult.MissingPermission ->
                    "未授予日历权限，无法同步到系统日历"
            }
            showTextToast(context, msg, uiScale = uiScale)
        }
    }

    val calendarPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[android.Manifest.permission.READ_CALENDAR] == true &&
            grants[android.Manifest.permission.WRITE_CALENDAR] == true
        if (granted) {
            settingsState.updateSnapshot { copy(syncToSystemCalendar = true) }
            performCalendarSync()
        } else {
            settingsState.updateSnapshot { copy(syncToSystemCalendar = false) }
            showTextToast(context, "未授予日历权限，无法同步到系统日历", uiScale = uiScale)
        }
    }

    LaunchedEffect(safetyDialog) {
        CurrentPageHolder.updateLogoutDialog(safetyDialog == AccountSafetyDialog.LOGOUT)
    }
    DisposableEffect(Unit) {
        onDispose { CurrentPageHolder.updateLogoutDialog(false) }
    }

    LaunchedEffect(active, settingsState.pendingColorSchemeDialog) {
        if (active) {
            if (settingsState.pendingColorSchemeDialog) {
                settingsState.pendingColorSchemeDialog = false
                activeSubpage = SettingsSubpage.TimetableColorScheme
            }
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
        } else {
            activeSubpage = null
            showTermStartDateDialog = false
        }
    }

    LaunchedEffect(activeSubpage) {
        if (activeSubpage == SettingsSubpage.TimetableColorScheme) {
            com.nongyu.appplus.shell.state.CurrentPageHolder.updateShellPage(
                com.nongyu.appplus.shell.model.Page.TimetableSub.ColorScheme,
            )
        } else if (active && activeSubpage == null && settingsState.open) {
            com.nongyu.appplus.shell.state.CurrentPageHolder.updateShellPage(
                com.nongyu.appplus.shell.model.Page.TimetableSub.Setting,
            )
        }
    }

    // 需要独立弹窗的三种（反馈表单 / 原版网页课表 / 卡片色系）走 Dialog；
    // 其余子页改为在设置页右侧内容区切换，与「关于农屿」的分区切换一致。
    SettingsSubpageOverlay(
        subpage = activeSubpage,
        uiScale = uiScale,
        onDismiss = { activeSubpage = null },
        settingsState = settingsState,
    )
    SettingsExtensionOverlay.Render(
        isNight = com.nongyu.appplus.settings.logic.NightModeLogic.isDark(
            settingsState.nightMode,
            androidx.compose.foundation.isSystemInDarkTheme(),
        ),
        uiScale = uiScale,
    )

    if (showTermStartDateDialog) {
        TermStartDateDialog(
            currentTermStart = settingsState.termStart,
            uiScale = uiScale,
            onPick = { picked ->
                settingsState.termStart = picked
                showTextToast(context, "开学日期已设为 $picked", uiScale = uiScale)
            },
            onDismiss = { showTermStartDateDialog = false },
        )
    }

    safetyDialog?.let { dlg ->
        var safetyBusy by remember(dlg) { mutableStateOf(false) }
        val (title, body, confirmLabel) = when (dlg) {
            AccountSafetyDialog.LOGOUT -> Triple(
                "退出登录",
                "退出后将清除本机登录凭证，需要重新验证校园账号才能使用。",
                "确认退出",
            )
            AccountSafetyDialog.FREEZE -> Triple(
                "冻结 / 解冻账号",
                "冻结后将暂停本账号在平台侧的登录权限；若当前账号处于冻结或受限状态，也可尝试申请解冻。",
                "确认冻结",
            )
            AccountSafetyDialog.DELETE -> Triple(
                "注销账号",
                "注销将永久移除平台账号与关联资料，且不可恢复。",
                "确认注销",
            )
        }
        AlertDialog(
            onDismissRequest = { if (!safetyBusy) safetyDialog = null },
            title = { Text(text = title, fontWeight = FontWeight.SemiBold) },
            text = { Text(body) },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (dlg == AccountSafetyDialog.FREEZE) {
                        TextButton(
                            enabled = !safetyBusy,
                            onClick = {
                                safetyDialog = null
                                showTextToast(context, "解冻需在未登录状态凭学号与密码发起", uiScale = uiScale)
                            },
                        ) {
                            Text("解冻说明")
                        }
                    }
                    TextButton(
                        enabled = !safetyBusy,
                        onClick = {
                            if (dlg == AccountSafetyDialog.LOGOUT) {
                                safetyDialog = null
                                onDismissHost()
                                NetHolder.profileStore(context).clear()
                                NetHolder.sessionInvalidListener(context).onSessionInvalid()
                            } else {
                                safetyBusy = true
                                scope.launch {
                                    val resp = withContext(Dispatchers.IO) {
                                        runCatching {
                                            if (dlg == AccountSafetyDialog.FREEZE) {
                                                NetHolder.identity(context).freezeAccount()
                                            } else {
                                                NetHolder.identity(context).deleteAccount()
                                            }
                                        }.getOrNull()
                                    }
                                    safetyBusy = false
                                    if (resp != null && resp.isSuccessful) {
                                        safetyDialog = null
                                        val doneMsg = if (dlg == AccountSafetyDialog.FREEZE) "账号已冻结" else "账号已注销"
                                        showTextToast(context, doneMsg, uiScale = uiScale)
                                        onDismissHost()
                                        NetHolder.profileStore(context).clear()
                                        NetHolder.sessionInvalidListener(context).onSessionInvalid()
                                    } else {
                                        val code = resp?.code()
                                        val actionName = if (dlg == AccountSafetyDialog.FREEZE) "冻结" else "注销"
                                        showTextToast(
                                            context,
                                            if (code != null) "${actionName}失败（HTTP $code）" else "网络异常，${actionName}失败",
                                            uiScale = uiScale,
                                        )
                                    }
                                }
                            }
                        },
                    ) {
                        Text(
                            text = if (safetyBusy) "处理中..." else confirmLabel,
                            color = Color(0xFFC6362B),
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !safetyBusy,
                    onClick = { safetyDialog = null },
                ) {
                    Text("取消")
                }
            },
        )
    }

    val snapshot = settingsState.snapshot
    val displayName = profileSnapshot?.name?.takeIf { it.isNotBlank() }
    val displayNo = profileSnapshot?.studentNo?.takeIf { it.isNotBlank() }
    val accountSummary = when {
        displayName != null && displayNo != null -> "$displayName · $displayNo"
        displayName != null -> displayName
        displayNo != null -> displayNo
        isSignedIn -> "已登录校园账号"
        else -> "当前未登录"
    }

    val tokenValiditySummary = remember(profileSnapshot, isSignedIn) {
        if (!isSignedIn) {
            "当前未登录"
        } else {
            val remaining = ProfileLogic.remaining(
                expiresAtUnixSeconds = profileSnapshot?.expiresAtUnixSeconds,
                nowEpochSeconds = System.currentTimeMillis() / 1000L,
            )
            when {
                remaining == null -> "已登录（点击检查并续期 Token）"
                remaining.isExpired -> "会话已过期（点击重新校验）"
                else -> "剩余 ${remaining.totalMinutes / 60} 小时 ${remaining.totalMinutes % 60} 分钟（点击校验）"
            }
        }
    }

    val lastSyncSummary = remember(snapshot.lastTimetableSyncMillis) {
        if (snapshot.lastTimetableSyncMillis <= 0L) {
            "尚未记录同步时间"
        } else {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                .format(Date(snapshot.lastTimetableSyncMillis))
        }
    }

    val content = SettingsBuilders.buildContent(
        snapshot = snapshot,
        accountSummary = accountSummary,
        tokenValiditySummary = tokenValiditySummary,
        isSignedIn = isSignedIn,
        skinLabel = skinLabel,
        cacheSizeText = cacheSizeText,
        versionSummary = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
        lastSyncSummary = lastSyncSummary,
        termStartSummary = settingsState.termStart.toString(),
    )

    return UnifiedSettingsController(
        content = content,
        activeSubpage = activeSubpage,
        onDismissSubpage = { activeSubpage = null },
        onEntryClick = { key ->
            when (key) {
                // 1. 课程表
                TimetableSettings.Keys.ShowWeekends -> {
                    settingsState.showWeekends = !settingsState.showWeekends
                }
                TimetableSettings.Keys.StartupAsTimetable -> {
                    settingsState.updateSnapshot {
                        SettingsLinkage.setTimetableAsStartup(
                            this,
                            startupTab != SettingsLinkage.TAB_TIMETABLE,
                        )
                    }
                }
                TimetableSettings.Keys.BackgroundImage -> {
                    activeSubpage = SettingsSubpage.TimetableBackground
                }
                TimetableSettings.Keys.CardColorScheme -> {
                    activeSubpage = SettingsSubpage.TimetableColorScheme
                }
                TimetableSettings.Keys.NonUniformTimeAxis -> {
                    settingsState.updateSnapshot {
                        copy(nonUniformTimeAxis = !nonUniformTimeAxis)
                    }
                }
                TimetableSettings.Keys.AutoPastAttendance -> {
                    settingsState.updateSnapshot {
                        copy(autoCompletePastAttendance = !autoCompletePastAttendance)
                    }
                }
                TimetableSettings.Keys.NotifyBeforeEvent -> {
                    settingsState.updateSnapshot {
                        copy(notifyBeforeEvent = !notifyBeforeEvent)
                    }
                }
                TimetableSettings.Keys.AlertMode -> {
                    activeSubpage = SettingsSubpage.TimetableReminder
                }
                TimetableSettings.Keys.SyncSystemCalendar -> {
                    if (settingsState.snapshot.syncToSystemCalendar) {
                        settingsState.updateSnapshot { copy(syncToSystemCalendar = false) }
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                com.nongyu.appplus.settings.data.SystemCalendarSync.clearSystemCalendarEvents(context)
                            }
                            showTextToast(context, "已关闭并清理系统日历同步", uiScale = uiScale)
                        }
                    } else if (com.nongyu.appplus.settings.data.SystemCalendarSync.hasCalendarPermission(context)) {
                        settingsState.updateSnapshot { copy(syncToSystemCalendar = true) }
                        performCalendarSync()
                    } else {
                        calendarPermLauncher.launch(
                            arrayOf(
                                android.Manifest.permission.READ_CALENDAR,
                                android.Manifest.permission.WRITE_CALENDAR,
                            ),
                        )
                    }
                }
                TimetableSettings.Keys.ViewSchedules -> {
                    activeSubpage = SettingsSubpage.TimetableSchedules
                }
                TimetableSettings.Keys.ImportExams -> {
                    activeSubpage = SettingsSubpage.TimetableImportExams
                }
                TimetableSettings.Keys.ViewCourses -> {
                    activeSubpage = SettingsSubpage.TimetableCourses
                }
                TimetableSettings.Keys.ViewOriginalWebTimetable -> {
                    val snap = settingsState.snapshot
                    if (snap.useSystemBrowserForPartialOps) {
                        val url = if (snap.alwaysUseWebVpnInBrowser && !snap.disableWebVpn) {
                            com.nongyu.appplus.webvpn.model.WebVpnGateway.ORIGIN
                        } else {
                            "https://jiaowu.sicau.edu.cn/web/web/web/index"
                        }
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    } else {
                        activeSubpage = SettingsSubpage.OriginalWebTimetable
                    }
                }
                TimetableSettings.Keys.TermStartDate -> {
                    showTermStartDateDialog = true
                }
                TimetableSettings.Keys.UpdateSchedule -> {
                    settingsState.updateSnapshot {
                        copy(lastTimetableSyncMillis = System.currentTimeMillis())
                    }
                    onDismissHost()
                    onUpdateSchedule()
                }
                TimetableSettings.Keys.QuietRefresh -> {
                    settingsState.quietRefresh = !settingsState.quietRefresh
                }
                TimetableSettings.Keys.AddDesktopWidget -> {
                    activeSubpage = SettingsSubpage.AddDesktopWidget
                }
                TimetableSettings.Keys.FullTutorial -> {
                    activeSubpage = SettingsSubpage.TimetableTutorial
                }
                TimetableSettings.Keys.Feedback -> {
                    activeSubpage = SettingsSubpage.Feedback("课程表")
                }

                // 2. 活动
                ActivitySettings.Keys.PuLogin -> {
                    PuLoginDialogScheduler.request(PuLoginTrigger.MANUAL)
                }
                ActivitySettings.Keys.SignupStartReminder -> {
                    settingsState.updateSnapshot {
                        copy(activitySignupStartReminder = !activitySignupStartReminder)
                    }
                }
                ActivitySettings.Keys.SignupEndReminder -> {
                    settingsState.updateSnapshot {
                        copy(activitySignupEndReminder = !activitySignupEndReminder)
                    }
                }
                ActivitySettings.Keys.ScheduleBoth -> {
                    settingsState.updateSnapshot {
                        copy(activityScheduleBothSignupTimes = !activityScheduleBothSignupTimes)
                    }
                }
                ActivitySettings.Keys.ScheduleConflictWarn -> {
                    settingsState.updateSnapshot {
                        copy(activityScheduleConflictWarn = !activityScheduleConflictWarn)
                    }
                }
                ActivitySettings.Keys.ScheduleAutoCleanup -> {
                    settingsState.updateSnapshot {
                        copy(activityScheduleAutoCleanup = !activityScheduleAutoCleanup)
                    }
                }
                ActivitySettings.Keys.ScheduleColorByType -> {
                    settingsState.updateSnapshot {
                        copy(activityScheduleColorByType = !activityScheduleColorByType)
                    }
                }
                ActivitySettings.Keys.ScheduleTitlePrefix -> {
                    settingsState.updateSnapshot {
                        copy(activityScheduleTitlePrefix = !activityScheduleTitlePrefix)
                    }
                }
                ActivitySettings.Keys.ScheduleNoteActId -> {
                    settingsState.updateSnapshot {
                        copy(activityScheduleNoteActId = !activityScheduleNoteActId)
                    }
                }
                ActivitySettings.Keys.RememberFilter -> {
                    settingsState.updateSnapshot {
                        copy(activityRememberFilter = !activityRememberFilter)
                    }
                }
                ActivitySettings.Keys.ShowPersonalizedAds -> {
                    settingsState.updateSnapshot {
                        copy(showPersonalizedAds = !showPersonalizedAds)
                    }
                }
                ActivitySettings.Keys.UserProfiling -> {
                    settingsState.updateSnapshot {
                        copy(userProfilingEnabled = !userProfilingEnabled)
                    }
                }
                ActivitySettings.Keys.RefreshSecondClass -> {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            val repo = com.nongyu.appplus.secondclass.data.SecondClassIngestRepository(
                                NetHolder.feed(context),
                            )
                            val cacheRepo =
                                com.nongyu.appplus.secondclass.data.SecondClassCacheRepository.from(context)
                            val tokenHeld =
                                com.nongyu.appplus.secondclass.data.SecondClassSessionRepository(context)
                                    .isHeld()
                            repo.refreshSecondClass(cacheRepo, tokenHeld)
                        }
                        showTextToast(context, msg, uiScale = uiScale)
                    }
                }
                ActivitySettings.Keys.GoTimetableReminder -> {
                    activeSubpage = SettingsSubpage.TimetableReminder
                }
                ActivitySettings.Keys.GoCustomSchedules -> {
                    activeSubpage = SettingsSubpage.TimetableSchedules
                }
                ActivitySettings.Keys.GoPermissionChecker -> {
                    activeSubpage = SettingsSubpage.PermissionChecker
                }
                ActivitySettings.Keys.Feedback -> {
                    activeSubpage = SettingsSubpage.Feedback("活动")
                }

                // 3. 浏览器
                BrowserSettings.Keys.DisableWebVpn -> {
                    settingsState.updateSnapshot {
                        SettingsLinkage.setDisableWebVpn(this, !disableWebVpn)
                    }
                }
                BrowserSettings.Keys.AlwaysUseWebVpn -> {
                    if (!settingsState.snapshot.disableWebVpn) {
                        settingsState.updateSnapshot {
                            SettingsLinkage.setAlwaysUseWebVpnInBrowser(this, !alwaysUseWebVpnInBrowser)
                        }
                    }
                }
                BrowserSettings.Keys.SaveWebVpnCredentials -> {
                    if (!settingsState.snapshot.disableWebVpn) {
                        val nextSave = !settingsState.snapshot.saveWebVpnCredentials
                        settingsState.updateSnapshot {
                            SettingsLinkage.setSaveWebVpnCredentials(this, nextSave)
                        }
                        if (!nextSave) {
                            com.nongyu.appplus.webvpn.data.WebVpnCredentialStore(context.applicationContext).clear()
                        }
                    }
                }
                BrowserSettings.Keys.WebVpnLogin -> {
                    if (!settingsState.snapshot.disableWebVpn) {
                        WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
                    }
                }
                BrowserSettings.Keys.ClearOnClose -> {
                    settingsState.updateSnapshot {
                        copy(clearBrowserOnClose = !clearBrowserOnClose)
                    }
                }
                BrowserSettings.Keys.UseSystemBrowser -> {
                    settingsState.updateSnapshot {
                        copy(useSystemBrowserForPartialOps = !useSystemBrowserForPartialOps)
                    }
                }
                BrowserSettings.Keys.ClearWebData -> {
                    runCatching {
                        WebStorage.getInstance().deleteAllData()
                        CookieManager.getInstance().removeAllCookies(null)
                        CookieManager.getInstance().flush()
                    }
                    showTextToast(context, "已清理网页缓存与 Cookie", uiScale = uiScale)
                }
                BrowserSettings.Keys.AllowlistPolicy -> {
                    activeSubpage = SettingsSubpage.AllowlistPolicy
                }
                BrowserSettings.Keys.OfficialSite -> {
                    activeSubpage = SettingsSubpage.WebPage(
                        title = "IoT 工作室官网",
                        url = "http://113.44.193.72/",
                    )
                }
                BrowserSettings.Keys.Feedback -> {
                    activeSubpage = SettingsSubpage.Feedback("浏览器")
                }

                // 4. 软件
                AppSettings.Keys.StartupTab -> {
                    activeSubpage = SettingsSubpage.AppStartupPage
                }
                AppSettings.Keys.CheckBackend -> {
                    scope.launch {
                        val t0 = System.currentTimeMillis()
                        val outcome = withContext(Dispatchers.IO) {
                            NetHolder.api(context).healthz()
                        }
                        val ms = System.currentTimeMillis() - t0
                        val msg = if (outcome is ApiCall.Outcome.Success) {
                            "后端连接正常（${ms} ms）"
                        } else {
                            "后端连接异常，请检查网络"
                        }
                        showTextToast(context, msg, uiScale = uiScale)
                    }
                }
                AppSettings.Keys.CheckPermissions,
                PermissionsSettings.Keys.CheckPermissions -> {
                    activeSubpage = SettingsSubpage.PermissionChecker
                }
                AppSettings.Keys.ClearCache -> {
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
                AppSettings.Keys.CheckUpdate -> {
                    AppUpdateChecker.openManualDialog()
                }
                AppSettings.Keys.ResetSettings -> {
                    activeSubpage = SettingsSubpage.AppResetSettings
                }
                AppSettings.Keys.ShareApp -> {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "推荐川农校园生活与课表助手「农屿 Nongyu」：https://github.com/NongyuSystem/nongyu-app-plus",
                        )
                    }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(share, "分享农屿给朋友")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                AppSettings.Keys.BecomeDeveloper -> {
                    activeSubpage = SettingsSubpage.BecomeDeveloper
                }
                AppSettings.Keys.Feedback -> {
                    activeSubpage = SettingsSubpage.Feedback("软件")
                }

                // 5. 用户
                UserSettings.Keys.TokenValidity -> {
                    scope.launch {
                        val outcome = withContext(Dispatchers.IO) {
                            NetHolder.api(context).me()
                        }
                        val msg = if (outcome is ApiCall.Outcome.Success) {
                            "当前登录凭证有效"
                        } else {
                            "凭证校验失败，可能需要重新登录"
                        }
                        showTextToast(context, msg, uiScale = uiScale)
                    }
                }
                UserSettings.Keys.LoginDevices -> {
                    activeSubpage = SettingsSubpage.UserLoginDevices
                }
                UserSettings.Keys.BindEmail -> {
                    activeSubpage = SettingsSubpage.UserBindEmail
                }
                UserSettings.Keys.ChangePassword -> {
                    activeSubpage = SettingsSubpage.UserChangePassword
                }
                UserSettings.Keys.WebVpnLogin -> {
                    if (!settingsState.snapshot.disableWebVpn) {
                        WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
                    }
                }
                UserSettings.Keys.PostManage -> {
                    activeSubpage = SettingsSubpage.UserPostManage
                }
                UserSettings.Keys.MessageManage -> {
                    PageNavigator.navigateTo(AppPageId.PROFILE_INBOX)
                }
                UserSettings.Keys.Logout -> {
                    safetyDialog = AccountSafetyDialog.LOGOUT
                }
                UserSettings.Keys.FreezeAccount -> {
                    safetyDialog = AccountSafetyDialog.FREEZE
                }
                UserSettings.Keys.DeleteAccount -> {
                    safetyDialog = AccountSafetyDialog.DELETE
                }

                // 6. 权限协议
                PermissionsSettings.Keys.SystemPermissions -> {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
                PermissionsSettings.Keys.Agreements -> {
                    PageNavigator.navigateTo(AppPageId.PROFILE_ABOUT_AGREEMENT)
                }

                // 7. 皮肤（夜间模式是三态下拉，走 onChoiceSelected 处理）
                // 8. 关于农屿
                AboutShortcutSettings.Keys.OpenAbout -> {
                    PageNavigator.navigateTo(AppPageId.PROFILE_ABOUT_INTRO)
                }

                else -> {
                    SettingsExtensionPoint.handleClick(key)
                }
            }
        },
        onChoiceSelected = { key, index ->
            when (key) {
                TimetableSettings.Keys.DayWeekView -> {
                    settingsState.dayMode = index == 1
                }
                BrowserSettings.Keys.BrowserUa -> {
                    settingsState.updateSnapshot {
                        copy(browserUaMode = BrowserUaMode.fromIndex(index))
                    }
                }
                SkinSettings.Keys.NightMode -> {
                    settingsState.nightMode = NightMode.fromIndex(index)
                }
                AppSettings.Keys.StartupTab -> {
                    settingsState.updateSnapshot {
                        SettingsLinkage.setStartupTab(this, index)
                    }
                }
                ActivitySettings.Keys.SignupStartLead -> {
                    val minutes = listOf(5, 10, 15, 30, 60).getOrElse(index) { 15 }
                    settingsState.updateSnapshot {
                        copy(activitySignupStartLeadMinutes = minutes)
                    }
                }
                ActivitySettings.Keys.NearbyWindow -> {
                    val minutes = listOf(5, 10, 20, 30).getOrElse(index) { 20 }
                    settingsState.updateSnapshot {
                        copy(activityNearbyWindowMinutes = minutes)
                    }
                }
                ActivitySettings.Keys.SignupEndLead -> {
                    val minutes = listOf(30, 60, 360, 1440).getOrElse(index) { 60 }
                    settingsState.updateSnapshot {
                        copy(activitySignupEndLeadMinutes = minutes)
                    }
                }
                ActivitySettings.Keys.ScheduleDuration -> {
                    settingsState.updateSnapshot {
                        copy(activityScheduleDurationMode = index.coerceIn(0, 1))
                    }
                }
                ActivitySettings.Keys.DefaultSort -> {
                    settingsState.updateSnapshot {
                        copy(activityDefaultSort = index.coerceIn(0, 2))
                    }
                }
                else -> {
                    SettingsExtensionPoint.handleClick(key)
                }
            }
        },
    )
}

/**
 * 统一的设置内容组件：支持按 [SettingsGroupHeader] 分小类渲染多张卡片。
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
    /** 当前子页（非 null 时右侧内容区整体换成子页内容，与「关于农屿」分区切换一致）。 */
    activeSubpage: SettingsSubpage? = null,
    settingsState: SettingsPanelState? = null,
    onDismissSubpage: () -> Unit = {},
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
        val inlinedSubpage = activeSubpage?.takeUnless {
            it is SettingsSubpage.Feedback ||
                it is SettingsSubpage.OriginalWebTimetable ||
                it is SettingsSubpage.WebPage ||
                it is SettingsSubpage.TimetableColorScheme
        }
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (inlinedSubpage != null && settingsState != null) {
                SettingsSubpageBody(
                    subpage = inlinedSubpage,
                    settingsState = settingsState,
                    uiScale = uiScale,
                    isNight = isNight,
                    onDismiss = onDismissSubpage,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    visibleSections.forEach { section ->
                        Text(
                            text = section.title,
                            color = titleColor,
                            fontSize = (16f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        SettingsSectionGroupedCards(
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
            }
        }
        return
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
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

    val searchHits = remember(content, searchQuery) {
        SettingsSearch.search(content, searchQuery)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "搜索设置项（如 WebVPN、小组件、缓存）",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = titleColor,
                        fontSize = (13.5f * uiScale).sp,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchQuery.isNotEmpty()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(subColor.copy(alpha = 0.14f))
                        .clickable { searchQuery = "" }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "清空",
                        color = subColor,
                        fontSize = (11f * uiScale).sp,
                    )
                }
            }
        }

        if (searchQuery.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "搜索结果（${searchHits.size}）",
                    color = titleColor,
                    fontSize = (15f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                if (searchHits.isEmpty()) {
                    Text(
                        text = "未找到匹配的设置项",
                        color = subColor,
                        fontSize = (13f * uiScale).sp,
                    )
                } else {
                    searchHits.forEach { hit ->
                        val path = if (hit.groupTitle != null) {
                            "${hit.sectionTitle} · ${hit.groupTitle}"
                        } else {
                            hit.sectionTitle
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = path,
                                color = accent,
                                fontSize = (11f * uiScale).sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(s(12.dp)))
                                    .background(
                                        if (isNight) Color(0xFF262E29) else colors.surface.colorText.copy(alpha = 0.05f),
                                    ),
                            ) {
                                SettingsEntryRow(
                                    entry = hit.entry,
                                    uiScale = uiScale,
                                    s = ::s,
                                    titleColor = titleColor,
                                    subColor = subColor,
                                    onClick = { onEntryClick(hit.entry.key) },
                                    onChoiceSelected = { i -> onChoiceSelected(hit.entry.key, i) },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
            val railWidth = responsiveRailWidthDp(maxWidth.value).dp
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(s(10.dp)),
            ) {
        Column(
            modifier = Modifier
                .width(railWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                .verticalScroll(rememberScrollState())
                .padding(vertical = s(8.dp), horizontal = s(5.dp)),
            verticalArrangement = Arrangement.spacedBy(s(6.dp)),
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
                        .clickable {
                            onDismissSubpage()
                            if (section.key == SettingsSectionKey.About) {
                                PageNavigator.navigateTo(AppPageId.PROFILE_ABOUT_INTRO)
                            } else {
                                selectedSectionName = section.key.name
                            }
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        painter = painterResource(sectionIconRes(section.key)),
                        contentDescription = navLabel,
                        tint = itemTint,
                        modifier = Modifier.size(s(18.dp)),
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val inlinedSubpage = activeSubpage?.takeUnless {
                it is SettingsSubpage.Feedback ||
                    it is SettingsSubpage.OriginalWebTimetable ||
                    it is SettingsSubpage.WebPage ||
                    it is SettingsSubpage.TimetableColorScheme
            }
            if (inlinedSubpage != null && settingsState != null) {
                // 子页内容：与「关于农屿」一致，右侧内容区整体切换，不弹独立窗体
                SettingsSubpageBody(
                    subpage = inlinedSubpage,
                    settingsState = settingsState,
                    uiScale = uiScale,
                    isNight = isNight,
                    onDismiss = onDismissSubpage,
                )
            } else {
                Text(
                    text = selectedSection.title,
                    color = titleColor,
                    fontSize = (16f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSectionGroupedCards(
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
            }
            }
        }
    }
}

private data class EntryGroup(
    val headerTitle: String?,
    val entries: List<SettingsEntry>,
)

private fun splitSectionGroups(entries: List<SettingsEntry>): List<EntryGroup> {
    val groups = mutableListOf<EntryGroup>()
    var currentTitle: String? = null
    var currentList = mutableListOf<SettingsEntry>()
    for (entry in entries) {
        if (entry is SettingsGroupHeader) {
            if (currentList.isNotEmpty()) {
                groups += EntryGroup(currentTitle, currentList)
                currentList = mutableListOf()
            }
            currentTitle = entry.title
        } else {
            currentList += entry
        }
    }
    if (currentList.isNotEmpty()) {
        groups += EntryGroup(currentTitle, currentList)
    }
    return groups
}

@Composable
private fun SettingsSectionGroupedCards(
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
    val groups = remember(section) { splitSectionGroups(section.entries) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        groups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                group.headerTitle?.let { header ->
                    Text(
                        text = header,
                        color = subColor,
                        fontSize = (11.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = s(4.dp)),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s(12.dp)))
                        .background(cardTint),
                ) {
                    group.entries.forEachIndexed { idx, entry ->
                        SettingsEntryRow(
                            entry = entry,
                            uiScale = uiScale,
                            s = s,
                            titleColor = titleColor,
                            subColor = subColor,
                            onClick = { onEntryClick(entry.key) },
                            onChoiceSelected = { i -> onChoiceSelected(entry.key, i) },
                        )
                        if (idx != group.entries.lastIndex) {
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
    val entryEnabled = when (entry) {
        is SettingsSwitchEntry -> entry.enabled
        is SettingsActionEntry -> entry.enabled
        is SettingsChoiceEntry -> entry.enabled
        is SettingsInfoEntry, is SettingsGroupHeader -> true
    }
    // 整行都可点：开关/跳转项触发原动作，下拉选择项则展开选项菜单
    // （此前 ChoiceEntry 只有右侧当前值那一小块可点，点标题/副标题整行无反应）。
    var choiceExpanded by remember(entry.key) { mutableStateOf(false) }
    val rowClickable = entryEnabled && entry !is SettingsInfoEntry
    val onRowClick: () -> Unit = if (entry is SettingsChoiceEntry) {
        { choiceExpanded = true }
    } else {
        onClick
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (entryEnabled) 1f else 0.42f)
            .then(if (rowClickable) Modifier.clickable(onClick = onRowClick) else Modifier)
            .padding(horizontal = s(12.dp), vertical = s(11.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = s(10.dp))) {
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
            is SettingsChoiceEntry -> Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(s(8.dp)))
                        .clickable(enabled = entryEnabled) { choiceExpanded = true }
                        .padding(horizontal = s(4.dp), vertical = s(2.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s(2.dp)),
                ) {
                    Text(
                        text = entry.options.getOrElse(entry.selectedIndex) { "" },
                        color = if (entryEnabled) colors.brand.colorBrand else subColor,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                    )
                    SettingsChevronDown(size = s(12.dp), tint = subColor)
                }
                DropdownMenu(
                    expanded = choiceExpanded,
                    onDismissRequest = { choiceExpanded = false },
                    containerColor = colors.surface.colorCard,
                ) {
                    entry.options.forEachIndexed { i, label ->
                        val active = i == entry.selectedIndex
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color = if (active) colors.brand.colorBrand else titleColor,
                                    fontSize = (13f * uiScale).sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            trailingIcon = if (active) {
                                {
                                    Text(
                                        text = "✓",
                                        color = colors.brand.colorBrand,
                                        fontSize = (13f * uiScale).sp,
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                choiceExpanded = false
                                onChoiceSelected(i)
                            },
                        )
                    }
                }
            }
            is SettingsActionEntry -> SettingsChevronRight(
                size = s(14.dp),
                tint = subColor,
            )
            is SettingsInfoEntry, is SettingsGroupHeader -> Unit
        }
    }
}

@Composable
private fun SettingsChevronDown(size: Dp, tint: Color) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.13f
        drawLine(tint, Offset(w * 0.2f, h * 0.35f), Offset(w * 0.5f, h * 0.68f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.5f, h * 0.68f), Offset(w * 0.8f, h * 0.35f), sw, StrokeCap.Round)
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
    SettingsSectionKey.Activity -> R.drawable.ic_about_honor
    SettingsSectionKey.Browser -> R.drawable.ic_root_school_site
    SettingsSectionKey.App -> R.drawable.ic_toolbar_settings
    SettingsSectionKey.User -> R.drawable.ic_nav_person
    SettingsSectionKey.Permissions -> R.drawable.ic_about_agreement
    SettingsSectionKey.Skin -> R.drawable.ic_about_intro
    SettingsSectionKey.About -> R.drawable.ic_root_about
    else -> SettingsExtensionPoint.iconRes() ?: R.drawable.ic_toolbar_settings
}

private fun sectionNavLabel(section: SettingsSection): String = when (section.key) {
    SettingsSectionKey.Timetable -> "课程表"
    SettingsSectionKey.Activity -> "活动"
    SettingsSectionKey.Browser -> "浏览器"
    SettingsSectionKey.App -> "软件"
    SettingsSectionKey.User -> "用户"
    SettingsSectionKey.Permissions -> "权限协议"
    SettingsSectionKey.Skin -> "皮肤"
    SettingsSectionKey.About -> "关于农屿"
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
