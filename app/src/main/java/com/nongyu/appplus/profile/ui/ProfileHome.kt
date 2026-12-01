package com.nongyu.appplus.profile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.nongyu.appplus.profile.logic.FieldBackdropLogic
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.shell.state.PROFILE_TAB

/**
 * 个人主页完整组合（票 #111）。
 *
 * 负责持有本页的昼夜模式、开场太阳/茎生长动画、GPS 校区天气与皮肤背景解析，
 * 避免业务状态与组合代码堆积在 `MainShell` 中。
 */
@Composable
fun ProfileHome(
    selectedTab: Int,
    orbSize: Dp,
    uiScale: Float,
    profileSnapshot: ProfileSnapshot?,
    onFieldClick: (ProfileFieldItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weatherSnapshot = rememberProfileWeatherSnapshot(selectedTab)
    val customProfileBackdrop = rememberResolvedProfileBackdrop()
    var profileNightMode by rememberSaveable { mutableStateOf(false) }
    val profileIntroProgress = remember { Animatable(0f) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == PROFILE_TAB) {
            profileIntroProgress.snapTo(0f)
            profileIntroProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2400, easing = LinearEasing),
            )
        }
    }

    val introP = profileIntroProgress.value
    Box(modifier = modifier.fillMaxSize()) {
        ProfileFieldBackdrop(
            orbSize = orbSize,
            weather = weatherSnapshot.weather,
            isNight = profileNightMode,
            introProgress = introP,
            customBackdrop = customProfileBackdrop,
            uiScale = uiScale,
        )
        ProfileStem(
            modifier = Modifier.fillMaxSize(),
            orbSize = orbSize,
            uiScale = uiScale,
            profile = profileSnapshot,
            growthOverride = FieldBackdropLogic.stemGrowthAt(introP),
            isNight = profileNightMode,
            onFieldClick = onFieldClick,
        )
        ProfileWeatherBadge(
            snapshot = weatherSnapshot,
            isNight = profileNightMode,
            uiScale = uiScale,
        )
        ProfileSunToggleHotspot(
            isNight = profileNightMode,
            onToggle = { profileNightMode = !profileNightMode },
            uiScale = uiScale,
        )
    }
}
