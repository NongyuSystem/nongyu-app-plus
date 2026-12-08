package com.nongyu.appplus.profile.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.net.AppUpdateChecker
import com.nongyu.appplus.net.model.AboutAgreementDto
import com.nongyu.appplus.net.model.AboutHistoryGroupDto
import com.nongyu.appplus.net.model.AboutHonorDto
import com.nongyu.appplus.profile.data.AboutRemoteSnapshot
import com.nongyu.appplus.profile.data.ProfileAboutRepository
import com.nongyu.appplus.profile.logic.AboutContentLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

private enum class AboutSection(
    val navLabel: String,
    val title: String,
    @DrawableRes val iconRes: Int,
) {
    INTRO("具体介绍", "具体介绍", R.drawable.ic_about_intro),
    HISTORY("农屿历史", "农屿历史", R.drawable.ic_about_history),
    HONOR("农屿荣誉", "农屿荣誉", R.drawable.ic_about_honor),
    TEAM("开发人员", "开发人员名单", R.drawable.ic_about_team),
    AGREEMENT("用户协议", "用户协议与隐私", R.drawable.ic_about_agreement),
    OTHER("其他信息", "其他信息", R.drawable.ic_about_more),
}

/**
 * 第 11 步：「关于农屿」完整交互页（四川农业大学，接入 `/about/` 与 `ReleaseApi`）。
 */
@Composable
fun ProfileAboutSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    requestedSectionPage: String? = null,
    onSubpageChange: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val repo = remember(context) { ProfileAboutRepository(context) }
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val innerBg = if (isNight) Color(0xFF262E29) else Color(0xFFF6F9F7)
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var selectedSection by rememberSaveable { mutableStateOf(AboutSection.INTRO) }
    var introTechMode by rememberSaveable { mutableStateOf(false) }
    var expandedAgreement by remember { mutableStateOf<AboutAgreementDto?>(null) }
    var remoteSnapshot by remember { mutableStateOf<AboutRemoteSnapshot?>(null) }
    val consentMap = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(requestedSectionPage) {
        when (requestedSectionPage) {
            com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_INTRO -> {
                selectedSection = AboutSection.INTRO
                expandedAgreement = null
            }
            com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_HISTORY -> {
                selectedSection = AboutSection.HISTORY
                expandedAgreement = null
            }
            com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_HONOR -> {
                selectedSection = AboutSection.HONOR
                expandedAgreement = null
            }
            com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_TEAM -> {
                selectedSection = AboutSection.TEAM
                expandedAgreement = null
            }
            com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_AGREEMENT -> {
                selectedSection = AboutSection.AGREEMENT
                expandedAgreement = null
            }
            com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_OTHER -> {
                selectedSection = AboutSection.OTHER
                expandedAgreement = null
            }
        }
    }

    LaunchedEffect(visible, selectedSection, expandedAgreement) {
        if (visible) {
            val pageId = when (selectedSection) {
                AboutSection.INTRO -> com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_INTRO
                AboutSection.HISTORY -> com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_HISTORY
                AboutSection.HONOR -> com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_HONOR
                AboutSection.TEAM -> com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_TEAM
                AboutSection.AGREEMENT -> {
                    val expanded = expandedAgreement
                    if (expanded != null) {
                        com.nongyu.appplus.shell.model.AppPageId.aboutAgreementDetail(expanded.key)
                    } else {
                        com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_AGREEMENT
                    }
                }
                AboutSection.OTHER -> com.nongyu.appplus.shell.model.AppPageId.PROFILE_ABOUT_OTHER
            }
            onSubpageChange(pageId)
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            val loaded = repo.load()
            remoteSnapshot = loaded
            loaded.agreements.forEach { ag ->
                val k = AboutContentLogic.agreementStorageKey(ag.key, ag.version)
                consentMap[k] = repo.isAgreementAccepted(ag)
            }
        } else {
            expandedAgreement = null
        }
    }

    val latest = AppUpdateChecker.latestRelease.value
    val hasNewerVersion = latest?.isNewerThan(BuildConfig.VERSION_CODE) == true

    ProfileSubpageScaffold(
        visible = visible,
        title = "关于农屿",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = {
            if (expandedAgreement != null) {
                expandedAgreement = null
            } else {
                onDismiss()
            }
        },
        modifier = modifier,
    ) {
        // 顶部品牌与版本卡（点击弹出版本更新弹窗）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isNight) 0.22f else 0.12f),
                            cardBg,
                        ),
                    ),
                )
                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                .clickable { AppUpdateChecker.openManualDialog() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_root_about),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "农屿 Nongyu",
                    color = titleColor,
                    fontSize = (17f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        color = accent,
                        fontSize = (12.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (hasNewerVersion && latest != null) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f))
                                .border(1.dp, accent.copy(alpha = 0.32f), CircleShape)
                                .clickable {
                                    val ver = latest.versionName ?: latest.versionCode.toString()
                                    showTextToast(context, "发现新版本 v$ver，可前往更新", uiScale = uiScale)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_about_update),
                                contentDescription = "发现新版本",
                                tint = accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE53935)),
                            )
                        }
                    }
                }
                Text(
                    text = "四川农业大学校园生活与课表助手",
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // 下方左右分栏（查看完整条款时左侧导航栏顺滑缩起，点击空白处恢复）
        // 底部避让由 ProfileSubpageScaffold 统一负责，这里不再单独 padding。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(if (expandedAgreement == null) 12.dp else 0.dp),
        ) {
            AnimatedVisibility(
                visible = expandedAgreement == null,
                enter = expandHorizontally(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                exit = shrinkHorizontally(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(150)),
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
                    AboutSection.entries.forEach { section ->
                        val active = section == selectedSection
                        val itemBg = if (active) accent.copy(alpha = if (isNight) 0.24f else 0.14f) else Color.Transparent
                        val itemTint = if (active) accent else subColor
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(itemBg)
                                .clickable {
                                    selectedSection = section
                                    expandedAgreement = null
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                painter = painterResource(section.iconRes),
                                contentDescription = section.navLabel,
                                tint = itemTint,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = section.navLabel,
                                color = if (active) titleColor else subColor,
                                fontSize = (10.5f * uiScale).sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // 右侧大面积内容区
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                    .let { base ->
                        if (expandedAgreement != null) {
                            base.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { expandedAgreement = null },
                            )
                        } else {
                            base
                        }
                    }
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val activeAgreement = expandedAgreement
                if (activeAgreement != null && selectedSection == AboutSection.AGREEMENT) {
                    AgreementFullDetailView(
                        agreement = activeAgreement,
                        accepted = consentMap[AboutContentLogic.agreementStorageKey(activeAgreement.key, activeAgreement.version)]
                            ?: repo.isAgreementAccepted(activeAgreement),
                        isNight = isNight,
                        titleColor = titleColor,
                        subColor = subColor,
                        accent = accent,
                        uiScale = uiScale,
                        onToggle = { checked ->
                            val k = AboutContentLogic.agreementStorageKey(activeAgreement.key, activeAgreement.version)
                            consentMap[k] = checked
                            repo.setAgreementAccepted(activeAgreement, checked)
                        },
                        onBack = { expandedAgreement = null },
                    )
                } else {
                    if (selectedSection == AboutSection.INTRO) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (introTechMode) "技术与算法" else selectedSection.title,
                                color = titleColor,
                                fontSize = (16f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (introTechMode) accent else innerBg)
                                    .border(1.dp, if (introTechMode) accent else cardBorder, CircleShape)
                                    .clickable { introTechMode = !introTechMode },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(if (introTechMode) R.drawable.ic_about_intro else R.drawable.ic_about_tech),
                                    contentDescription = if (introTechMode) "切换产品介绍" else "切换技术与算法",
                                    tint = if (introTechMode) Color.White else accent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    } else {
                        Text(
                            text = selectedSection.title,
                            color = titleColor,
                            fontSize = (16f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    when (selectedSection) {
                        AboutSection.INTRO -> IntroTwoStateContent(
                            techMode = introTechMode,
                            titleColor = titleColor,
                            subColor = subColor,
                            uiScale = uiScale,
                        )
                        AboutSection.HISTORY -> HistoryContent(
                            groups = remoteSnapshot?.historyGroups.orEmpty(),
                            innerBg = innerBg,
                            cardBorder = cardBorder,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            uiScale = uiScale,
                        )
                        AboutSection.HONOR -> HonorsContent(
                            honors = remoteSnapshot?.honors.orEmpty(),
                            innerBg = innerBg,
                            cardBorder = cardBorder,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            uiScale = uiScale,
                        )
                        AboutSection.TEAM -> ContributorsContent(
                            items = remoteSnapshot?.contributors.orEmpty(),
                            innerBg = innerBg,
                            cardBorder = cardBorder,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            uiScale = uiScale,
                        )
                        AboutSection.AGREEMENT -> AgreementsListContent(
                            agreements = remoteSnapshot?.agreements.orEmpty(),
                            consentMap = consentMap,
                            repo = repo,
                            innerBg = innerBg,
                            cardBorder = cardBorder,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            uiScale = uiScale,
                            onExpand = { expandedAgreement = it },
                        )
                        AboutSection.OTHER -> OtherInfoContent(
                            context = context,
                            latest = latest,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                            uiScale = uiScale,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroTwoStateContent(
    techMode: Boolean,
    titleColor: Color,
    subColor: Color,
    uiScale: Float,
) {
    if (!techMode) {
        AboutDetailBlock(
            "定位与初心",
            "农屿（Nongyu）是面向四川农业大学师生的原生校园生活与课表助手，坚持原生流畅、离线可用、无广告与极简克制的设计理念。",
            titleColor,
            subColor,
            uiScale,
        )
        AboutDetailBlock(
            "面对痛点",
            "• 教务入口分散、校外访问依赖 WebVPN 手动跳转繁琐\n• 课表工具断网打不开、节次时间轴不直观\n• 缺少贴合川农三校区（雅安/成都温江/都江堰）的统一服务入口",
            titleColor,
            subColor,
            uiScale,
        )
        AboutDetailBlock(
            "核心特点与功能",
            "• 课表时间尺：本地优先缓存 + 后端取数配方更新，断网秒开，支持日/周滑动与日程添加\n• 校园矢量地图：基于 MapEditor 矢量文档，教学楼直达导航\n• 农小屿 AI 球：全局悬浮呼出与对话\n• 个人主页根系：开页生长茎与地下马铃薯根系交互，汇聚校园功能入口",
            titleColor,
            subColor,
            uiScale,
        )
    } else {
        AboutDetailBlock(
            "工程技术栈（README 实况）",
            "• 构建工具：Gradle 9.4.1 + AGP 9.2.1 + JDK 17\n• 语言与 UI：Kotlin 2.3.0 + Jetpack Compose BOM 2025.12.00（compileSdk 36）\n• 网络与序列化：Retrofit + OkHttp + Kotlinx Serialization",
            titleColor,
            subColor,
            uiScale,
        )
        AboutDetailBlock(
            "架构与分层（ADR-0008）",
            "按单数能力域切分顶层包（login / timetable / skin / net / shell / profile / webvpn / webpage / design / icon），域内严格遵循 model ← logic ← data ← ui，纯逻辑层零 Android/Compose 依赖以支持纯 JVM 单测。",
            titleColor,
            subColor,
            uiScale,
        )
        AboutDetailBlock(
            "关键算法与机制",
            "• NY1 请求签名与 Keystore 会话持久化，401 自动失效分流\n• 课表三层读取（本地 → 后端缓存 → 教务自动抓取）与 WebVPN 纯 HTTP 换票\n• 个人主页根系：Catmull-Rom → 三次贝塞尔 C1 连续曲线 + 两遍无接缝渲染 + 分层间距块茎分布算法",
            titleColor,
            subColor,
            uiScale,
        )
    }
}

@Composable
private fun HistoryContent(
    groups: List<AboutHistoryGroupDto>,
    innerBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
) {
    if (groups.isEmpty()) {
        AboutDetailBlock("暂无版本历史", "后端暂无发布历史记录。", titleColor, subColor, uiScale)
        return
    }
    groups.forEach { group ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(innerBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = group.majorTitle,
                    color = accent,
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (!group.releasedAt.isNullOrBlank()) {
                    Text(text = group.releasedAt, color = subColor, fontSize = (11f * uiScale).sp)
                }
            }
            if (!group.summary.isNullOrBlank()) {
                Text(text = group.summary, color = subColor, fontSize = (12f * uiScale).sp, lineHeight = (17f * uiScale).sp)
            }
            group.items.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (item.current) accent.copy(alpha = 0.12f) else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (item.current) accent.copy(alpha = 0.45f) else cardBorder.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "v${item.versionName}",
                            color = if (item.current) accent else titleColor,
                            fontSize = (12.5f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (item.current) {
                            Text(
                                text = "当前",
                                color = Color.White,
                                fontSize = (9.5f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent)
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (!item.releasedAt.isNullOrBlank()) {
                            Text(text = item.releasedAt, color = subColor, fontSize = (10.5f * uiScale).sp)
                        }
                    }
                    if (item.title.isNotBlank()) {
                        Text(text = item.title, color = titleColor, fontSize = (12f * uiScale).sp, fontWeight = FontWeight.Medium)
                    }
                    item.notes.forEach { note ->
                        Text(text = "• $note", color = subColor, fontSize = (11.5f * uiScale).sp, lineHeight = (16f * uiScale).sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun HonorsContent(
    honors: List<AboutHonorDto>,
    innerBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
) {
    if (honors.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(innerBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = "暂无荣誉记录", color = titleColor, fontSize = (13.5f * uiScale).sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = "后端 `/about/honors` 录入荣誉条目后，这里将自动展示荣誉小卡片。",
                color = subColor,
                fontSize = (12f * uiScale).sp,
                lineHeight = (18f * uiScale).sp,
            )
        }
        return
    }
    honors.forEach { honor ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(innerBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = honor.title,
                    color = titleColor,
                    fontSize = (13.5f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (!honor.level.isNullOrBlank()) {
                    Text(
                        text = honor.level,
                        color = accent,
                        fontSize = (10.5f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            val meta = listOfNotNull(honor.issuer.takeIf { it.isNotBlank() }, honor.date?.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(text = meta, color = accent, fontSize = (11.5f * uiScale).sp)
            }
            if (!honor.description.isNullOrBlank()) {
                Text(text = honor.description, color = subColor, fontSize = (12f * uiScale).sp, lineHeight = (17f * uiScale).sp)
            }
        }
    }
}

@Composable
private fun ContributorsContent(
    items: List<AboutContentLogic.ContributorEntry>,
    innerBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
) {
    val sections = remember(items) { AboutContentLogic.groupContributors(items, AboutContentLogic.ROLE_ALL) }
    if (sections.isEmpty()) {
        AboutDetailBlock("暂无开发人员记录", "后端暂未录入开发人员名单。", titleColor, subColor, uiScale)
        return
    }

    sections.forEach { section ->
        Text(
            text = section.groupName,
            color = accent,
            fontSize = (13f * uiScale).sp,
            fontWeight = FontWeight.Bold,
        )
        section.members.forEach { member ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(innerBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ContributorAvatar(
                    name = member.name,
                    avatarUrl = member.avatarUrl,
                    accent = accent,
                    uiScale = uiScale,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = member.name,
                            color = titleColor,
                            fontSize = (13.5f * uiScale).sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (member.role.isNotBlank()) {
                            Text(
                                text = member.role,
                                color = accent,
                                fontSize = (10f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (member.contribution.isNotBlank()) {
                        Text(
                            text = member.contribution,
                            color = subColor,
                            fontSize = (12f * uiScale).sp,
                            lineHeight = (17f * uiScale).sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContributorAvatar(
    name: String,
    avatarUrl: String?,
    accent: Color,
    uiScale: Float,
) {
    var bmp by remember(avatarUrl) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(avatarUrl) {
        bmp = if (avatarUrl.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    URL(avatarUrl).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                }.getOrNull()
            }
        }
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = name.trim().take(1).ifEmpty { "农" },
                color = accent,
                fontSize = (15f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun AgreementsListContent(
    agreements: List<AboutAgreementDto>,
    consentMap: MutableMap<String, Boolean>,
    repo: ProfileAboutRepository,
    innerBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
    onExpand: (AboutAgreementDto) -> Unit,
) {
    if (agreements.isEmpty()) {
        AboutDetailBlock("暂无协议条款", "后端暂未配置用户协议与隐私条款。", titleColor, subColor, uiScale)
        return
    }
    Text(
        text = "点击条款可全屏展开阅读（左侧导航栏将自动收起）",
        color = subColor,
        fontSize = (11.5f * uiScale).sp,
    )
    agreements.forEach { ag ->
        val required = AboutContentLogic.isRequiredAgreement(ag.kind)
        val storageKey = AboutContentLogic.agreementStorageKey(ag.key, ag.version)
        val accepted = if (required) true else (consentMap[storageKey] ?: repo.isAgreementAccepted(ag))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(innerBg)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .clickable { onExpand(ag) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = ag.title,
                        color = titleColor,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (required) "必选" else "可选",
                        color = if (required) accent else subColor,
                        fontSize = (9.5f * uiScale).sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background((if (required) accent else subColor).copy(alpha = 0.14f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                Text(
                    text = ag.content,
                    color = subColor,
                    fontSize = (11.5f * uiScale).sp,
                    maxLines = 2,
                )
            }
            Switch(
                checked = accepted,
                onCheckedChange = if (required) {
                    null
                } else {
                    { checked ->
                        consentMap[storageKey] = checked
                        repo.setAgreementAccepted(ag, checked)
                    }
                },
                enabled = !required,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent,
                    disabledCheckedThumbColor = Color.White,
                    disabledCheckedTrackColor = accent.copy(alpha = 0.55f),
                ),
            )
        }
    }
}

@Composable
private fun AgreementFullDetailView(
    agreement: AboutAgreementDto,
    accepted: Boolean,
    isNight: Boolean,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
    onToggle: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val required = AboutContentLogic.isRequiredAgreement(agreement.kind)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "← 返回条款列表（或点空白处）",
            color = accent,
            fontSize = (12f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onBack)
                .padding(vertical = 4.dp, horizontal = 2.dp),
        )
        Text(
            text = "v${agreement.version}",
            color = subColor,
            fontSize = (11f * uiScale).sp,
        )
    }
    Text(
        text = agreement.title,
        color = titleColor,
        fontSize = (16f * uiScale).sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        text = agreement.content,
        color = if (isNight) Color(0xFFD6E0DA) else titleColor.copy(alpha = 0.88f),
        fontSize = (13.5f * uiScale).sp,
        lineHeight = (21f * uiScale).sp,
    )
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (required) "必需条款（默认同意）" else if (accepted) "当前状态：已同意" else "当前状态：未同意",
            color = if (accepted) accent else subColor,
            fontSize = (12.5f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Switch(
            checked = if (required) true else accepted,
            onCheckedChange = if (required) null else onToggle,
            enabled = !required,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                disabledCheckedThumbColor = Color.White,
                disabledCheckedTrackColor = accent.copy(alpha = 0.55f),
            ),
        )
    }
}

@Composable
private fun OtherInfoContent(
    context: Context,
    latest: com.nongyu.appplus.net.model.ReleaseLatestDto?,
    titleColor: Color,
    subColor: Color,
    accent: Color,
    uiScale: Float,
) {
    AboutDetailBlock(
        title = "开源仓库",
        body = "https://github.com/NongyuSystem/nongyu-app-plus",
        titleColor = titleColor,
        bodyColor = accent,
        uiScale = uiScale,
        onClick = {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/NongyuSystem/nongyu-app-plus"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        },
    )
    AboutDetailBlock("开源许可", "MIT License · 原生构建，无第三方商业追踪", titleColor, subColor, uiScale)
    val releaseText = if (latest?.isNewerThan(BuildConfig.VERSION_CODE) == true) {
        "发现新版本 v${latest.versionName ?: latest.versionCode}"
    } else {
        "当前已是最新版本 v${BuildConfig.VERSION_NAME}"
    }
    AboutDetailBlock("版本状态", releaseText, titleColor, subColor, uiScale)
}

@Composable
private fun AboutDetailBlock(
    title: String,
    body: String,
    titleColor: Color,
    bodyColor: Color,
    uiScale: Float,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            color = titleColor,
            fontSize = (13.5f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = body,
            color = bodyColor,
            fontSize = (12.5f * uiScale).sp,
            lineHeight = (19f * uiScale).sp,
        )
    }
}
