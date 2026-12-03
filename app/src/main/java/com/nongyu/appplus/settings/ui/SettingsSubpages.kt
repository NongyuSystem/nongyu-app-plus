package com.nongyu.appplus.settings.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.login.session.DeviceIdStore
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.settings.model.BrowserUaMode
import com.nongyu.appplus.timetable.data.MOCK_COURSES
import com.nongyu.appplus.timetable.data.MOCK_SCHEDULES
import com.nongyu.appplus.timetable.model.ScheduleEntry
import com.nongyu.appplus.timetable.ui.TimetableWidgetHost
import com.nongyu.appplus.timetable.ui.TimetableWidgetKind

/**
 * 设置页内部弹出的三级子页面 / WebView 弹窗类型。
 */
sealed interface SettingsSubpage {
    data object TimetableSchedules : SettingsSubpage
    data object TimetableCourses : SettingsSubpage
    data object TimetableBackground : SettingsSubpage
    data object TimetableTutorial : SettingsSubpage
    data object AddDesktopWidget : SettingsSubpage
    data object OriginalWebTimetable : SettingsSubpage
    data object PermissionChecker : SettingsSubpage
    data object UserLoginDevices : SettingsSubpage
    data object UserBindEmail : SettingsSubpage
    data object UserChangePassword : SettingsSubpage
    data object UserPostManage : SettingsSubpage
    data object BecomeDeveloper : SettingsSubpage
    data class Feedback(val category: String) : SettingsSubpage
}

@Composable
fun SettingsSubpageOverlay(
    subpage: SettingsSubpage?,
    uiScale: Float,
    isNight: Boolean,
    onDismiss: () -> Unit,
) {
    if (subpage == null) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        if (subpage is SettingsSubpage.OriginalWebTimetable) {
            OriginalTimetableWebDialog(uiScale = uiScale, onDismiss = onDismiss)
            return@Dialog
        }

    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand
    val context = LocalContext.current

    val pageTitle = when (subpage) {
        SettingsSubpage.TimetableSchedules -> "全部自定义日程"
        SettingsSubpage.TimetableCourses -> "本学期全部课程"
        SettingsSubpage.TimetableBackground -> "课程表背景图片"
        SettingsSubpage.TimetableTutorial -> "课程表完整教程"
        SettingsSubpage.AddDesktopWidget -> "添加桌面小组件"
        SettingsSubpage.PermissionChecker -> "软件权限检测"
        SettingsSubpage.UserLoginDevices -> "登录设备"
        SettingsSubpage.UserBindEmail -> "绑定邮箱"
        SettingsSubpage.UserChangePassword -> "修改密码"
        SettingsSubpage.UserPostManage -> "帖子管理"
        SettingsSubpage.BecomeDeveloper -> "成为开发者"
        is SettingsSubpage.Feedback -> "${subpage.category}问题反馈"
        SettingsSubpage.OriginalWebTimetable -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 20.dp, vertical = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pageTitle,
                    color = titleColor,
                    fontSize = (17f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.12f))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "关闭",
                        color = accent,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (subpage) {
                    SettingsSubpage.TimetableSchedules -> {
                        val schedules: List<ScheduleEntry> = remember { MOCK_SCHEDULES }
                        if (schedules.isEmpty()) {
                            SubpageInfoCard(
                                title = "暂无自定义日程",
                                body = "点击课表右上角「+」或在时间标尺选节次即可添加日程。",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        } else {
                            schedules.forEach { item ->
                                val weeksText = if (item.weeksList.isNotEmpty()) {
                                    "第 ${item.weeksList.joinToString(",")} 周"
                                } else {
                                    "每周"
                                }
                                SubpageInfoCard(
                                    title = item.title,
                                    body = "$weeksText · 周${item.day + 1} · 第 ${item.startPeriod}-${item.endPeriod} 节" +
                                        if (item.location.isNotBlank()) " · ${item.location}" else "",
                                    titleColor = titleColor,
                                    subColor = subColor,
                                )
                            }
                        }
                    }

                    SettingsSubpage.TimetableCourses -> {
                        val courses = remember { MOCK_COURSES }
                        courses.forEach { course ->
                            SubpageInfoCard(
                                title = course.name,
                                body = "${course.teacher} · ${course.room} · 第${course.weeks.start}-${course.weeks.end}周",
                                titleColor = titleColor,
                                subColor = subColor,
                            )
                        }
                    }

                    SettingsSubpage.TimetableBackground -> {
                        SubpageInfoCard(
                            title = "课表背景图片",
                            body = "当前使用主题默认浅绿网格背景；自定义课表背景图裁剪与透明度调节将在皮肤包扩展中开放。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.AddDesktopWidget -> {
                        TimetableWidgetKind.entries.forEach { kind ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(titleColor.copy(alpha = 0.05f))
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = "${kind.title} · ${kind.sizeLabel}",
                                        color = titleColor,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = kind.description,
                                        color = subColor,
                                        fontSize = 12.sp,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f))
                                        .clickable {
                                            val ok = TimetableWidgetHost.requestPin(context, kind)
                                            if (!ok) {
                                                showTextToast(
                                                    context,
                                                    "当前桌面不支持直接固定，请长按桌面空白处添加「${kind.title}」",
                                                    uiScale = uiScale,
                                                )
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Text(
                                        text = "添加",
                                        color = accent,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    SettingsSubpage.TimetableTutorial -> {
                        SubpageInfoCard(
                            title = "1. 周/日视图切换",
                            body = "点击课表右上角视图按钮或在本设置中切换「周视图 / 日视图」，设置会自动持久化。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        SubpageInfoCard(
                            title = "2. 时间标尺与快速添加",
                            body = "拖动左侧时间标尺可快速定位节次并直接新建自定义日程。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                        SubpageInfoCard(
                            title = "3. 课程详情与考勤备注",
                            body = "点击任意课程方块，底部栏将原地展开为课程详情卡，支持修改地点、周次与考勤记录。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.PermissionChecker -> {
                        val perms = remember(context) { inspectRuntimePermissions(context) }
                        perms.forEach { p ->
                            SubpageInfoCard(
                                title = "${p.label}：${if (p.granted) "已授予" else "未授予"}",
                                body = p.description,
                                titleColor = if (p.granted) accent else titleColor,
                                subColor = subColor,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent)
                                .clickable {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "前往系统权限设置",
                                color = Color.White,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    SettingsSubpage.UserLoginDevices -> {
                        val deviceId = remember(context) { DeviceIdStore.getOrCreate(context) }
                        SubpageInfoCard(
                            title = "当前设备：${Build.MANUFACTURER} ${Build.MODEL}",
                            body = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})\n设备标识：$deviceId",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.UserBindEmail -> {
                        SubpageInfoCard(
                            title = "邮箱绑定",
                            body = "平台登录支持邮箱验证码方式。若需更换或绑定常用邮箱，请在后端开放绑定接口后直接同步。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.UserChangePassword -> {
                        SubpageInfoCard(
                            title = "修改密码指引",
                            body = "统一身份认证（校园网）密码请前往四川农业大学信息门户修改；平台账号密码修改将随账户中心接口接入。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.UserPostManage -> {
                        SubpageInfoCard(
                            title = "我的帖子管理",
                            body = "后端 `/posts?mine=true` 接口已就绪，完整发帖与删帖管理页将在「探索」模块联调时接入。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    SettingsSubpage.BecomeDeveloper -> {
                        SubpageInfoCard(
                            title = "加入农屿开发者团队",
                            body = "农屿 Nongyu 面向川农师生开放技术共创（Android / Go 后端 / UI 设计 / 校园活动运营），欢迎在「关于农屿」联系项目维护者。",
                            titleColor = titleColor,
                            subColor = subColor,
                        )
                    }

                    is SettingsSubpage.Feedback -> {
                        var draft by remember { mutableStateOf("") }
                        Text(
                            text = "请简要描述遇到的问题或改进建议：",
                            color = subColor,
                            fontSize = (12.5f * uiScale).sp,
                        )
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = { Text("例如：${subpage.category}在某场景下显示异常...") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            maxLines = 5,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent)
                                .clickable {
                                    if (draft.isBlank()) {
                                        showTextToast(context, "请先填写反馈内容", uiScale = uiScale)
                                    } else {
                                        showTextToast(context, "已记录「${subpage.category}」反馈，感谢支持", uiScale = uiScale)
                                        onDismiss()
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "提交反馈",
                                color = Color.White,
                                fontSize = (13.5f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    SettingsSubpage.OriginalWebTimetable -> Unit
                }
            }
        }
    }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OriginalTimetableWebDialog(
    uiScale: Float,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val context = LocalContext.current
    val browserPrefs = remember(context) { SettingsStore(context).read() }
    val closeAndMaybeClear = {
        if (browserPrefs.clearBrowserOnClose) {
            runCatching {
                WebStorage.getInstance().deleteAllData()
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
        }
        onDismiss()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = closeAndMaybeClear,
            )
            .padding(horizontal = 16.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.colorCard)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "教务原版课表网页",
                    color = colors.surface.colorText,
                    fontSize = (15f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.brand.colorBrand.copy(alpha = 0.12f))
                        .clickable(onClick = closeAndMaybeClear)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "关闭",
                        color = colors.brand.colorBrand,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        if (browserPrefs.browserUaMode == BrowserUaMode.DESKTOP) {
                            settings.userAgentString =
                                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                        }
                        webViewClient = WebViewClient()
                        loadUrl("https://jiaowu.sicau.edu.cn/web/web/web/index")
                    }
                },
            )
        }
    }
}

@Composable
private fun SubpageInfoCard(
    title: String,
    body: String,
    titleColor: Color,
    subColor: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(titleColor.copy(alpha = 0.05f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = body,
            color = subColor,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )
    }
}

private data class RuntimePermItem(
    val label: String,
    val description: String,
    val granted: Boolean,
)

private fun inspectRuntimePermissions(context: Context): List<RuntimePermItem> {
    fun has(perm: String): Boolean =
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

    val items = mutableListOf(
        RuntimePermItem(
            label = "定位权限",
            description = "用于判定校内/校外网络环境与切换校区天气",
            granted = has(Manifest.permission.ACCESS_FINE_LOCATION) ||
                has(Manifest.permission.ACCESS_COARSE_LOCATION),
        ),
        RuntimePermItem(
            label = "系统日历权限",
            description = "用于将课程与自定义日程同步至系统日历",
            granted = has(Manifest.permission.READ_CALENDAR) &&
                has(Manifest.permission.WRITE_CALENDAR),
        ),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        items += RuntimePermItem(
            label = "通知权限",
            description = "用于课前/日程开始前发送系统通知提醒",
            granted = has(Manifest.permission.POST_NOTIFICATIONS),
        )
    }
    return items
}
