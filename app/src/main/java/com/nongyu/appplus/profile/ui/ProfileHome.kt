package com.nongyu.appplus.profile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.profile.logic.FieldBackdropLogic
import com.nongyu.appplus.profile.logic.ProfileRootLogic
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.shell.state.PROFILE_TAB
import kotlinx.coroutines.launch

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
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val weatherSnapshot = rememberProfileWeatherSnapshot(selectedTab)
    val customProfileBackdrop = rememberResolvedProfileBackdrop()
    var profileNightMode by rememberSaveable { mutableStateOf(false) }
    var showAboutSheet by rememberSaveable { mutableStateOf(false) }
    var showInboxSheet by rememberSaveable { mutableStateOf(false) }
    val profileIntroProgress = remember { Animatable(0f) }
    val rootRevealProgress = remember { Animatable(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == PROFILE_TAB) {
            rootRevealProgress.snapTo(0f)
            profileIntroProgress.snapTo(0f)
            profileIntroProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2400, easing = LinearEasing),
            )
        }
    }

    val introP = profileIntroProgress.value
    val rootP = rootRevealProgress.value
    val orbSizePx = with(density) { orbSize.toPx() }
    val worldShiftY = if (containerHeightPx > 0f) {
        ProfileRootLogic.worldShiftY(containerHeightPx, orbSizePx, rootP)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height.toFloat() }
            .pointerInput(orbSizePx) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        val dragRange = ProfileRootLogic.worldShiftDistance(size.height.toFloat(), orbSizePx)
                        val next = (rootRevealProgress.value - dragAmount / dragRange).coerceIn(0f, 1f)
                        scope.launch { rootRevealProgress.snapTo(next) }
                    },
                    onDragEnd = {
                        val target = if (ProfileRootLogic.shouldSnapRevealed(rootRevealProgress.value)) 1f else 0f
                        scope.launch {
                            rootRevealProgress.animateTo(
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = 260,
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        val target = if (ProfileRootLogic.shouldSnapRevealed(rootRevealProgress.value)) 1f else 0f
                        scope.launch {
                            rootRevealProgress.animateTo(
                                targetValue = target,
                                animationSpec = tween(
                                    durationMillis = 260,
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                        }
                    },
                )
            },
    ) {
        ProfileFieldBackdrop(
            orbSize = orbSize,
            weather = weatherSnapshot.weather,
            isNight = profileNightMode,
            introProgress = introP,
            worldShiftY = worldShiftY,
            customBackdrop = customProfileBackdrop,
            uiScale = uiScale,
        )
        ProfileStem(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = worldShiftY
                },
            orbSize = orbSize,
            uiScale = uiScale,
            profile = profileSnapshot,
            growthOverride = FieldBackdropLogic.stemGrowthAt(introP),
            isNight = profileNightMode,
            onFieldClick = onFieldClick,
        )
        ProfileRootSystem(
            orbSize = orbSize,
            revealProgress = rootP,
            isNight = profileNightMode,
            uiScale = uiScale,
            onFruitClick = { fruit ->
                when (fruit) {
                    com.nongyu.appplus.profile.logic.RootFruitId.ABOUT -> showAboutSheet = true
                    com.nongyu.appplus.profile.logic.RootFruitId.INBOX -> showInboxSheet = true
                    else -> showTextToast(context, fruit.label, uiScale = uiScale)
                }
            },
        )
        val topOverlayAlpha = (1f - rootP * 2.5f).coerceIn(0f, 1f)
        if (topOverlayAlpha > 0.01f) {
            ProfileWeatherBadge(
                snapshot = weatherSnapshot,
                isNight = profileNightMode,
                uiScale = uiScale,
                modifier = Modifier.alpha(topOverlayAlpha),
            )
            ProfileSunToggleHotspot(
                isNight = profileNightMode,
                onToggle = { profileNightMode = !profileNightMode },
                uiScale = uiScale,
                modifier = Modifier.alpha(topOverlayAlpha),
            )
        }
        ProfileAboutSheet(
            visible = showAboutSheet,
            isNight = profileNightMode,
            uiScale = uiScale,
            onDismiss = { showAboutSheet = false },
        )
        ProfileInboxSheet(
            visible = showInboxSheet,
            isNight = profileNightMode,
            uiScale = uiScale,
            onDismiss = { showInboxSheet = false },
        )
    }
}
