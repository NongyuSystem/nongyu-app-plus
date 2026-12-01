package com.nongyu.appplus.profile.ui

import android.Manifest
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.skin.LocalSkinResolution
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.profile.data.CampusLocationProvider
import com.nongyu.appplus.profile.data.ProfileWeatherRepository
import com.nongyu.appplus.profile.logic.CampusWeatherLogic
import com.nongyu.appplus.profile.model.CampusId
import com.nongyu.appplus.profile.model.ProfileWeatherSnapshot
import com.nongyu.appplus.profile.model.WeatherKind

/**
 * 启动时申请定位权限、识别当前校区（雅安 / 成都温江 / 都江堰 / 校外），
 * 并向后端 `GET /weather?campus=` 拉取对应校区实况天气。
 */
@Composable
fun rememberProfileWeatherSnapshot(selectedTab: Int): ProfileWeatherSnapshot {
    val context = LocalContext.current
    var snapshot by remember {
        mutableStateOf(
            ProfileWeatherSnapshot(
                campus = CampusId.YAAN,
                weather = WeatherKind.SUNNY,
            ),
        )
    }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var permissionRequested by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshTrigger++
    }

    LaunchedEffect(Unit) {
        if (!CampusLocationProvider.hasLocationPermission(context) && !permissionRequested) {
            permissionRequested = true
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ),
            )
        }
    }

    LaunchedEffect(refreshTrigger, selectedTab) {
        val detectedCampus = CampusLocationProvider.detectCampus(context)
        snapshot = snapshot.copy(campus = detectedCampus)
        val repo = ProfileWeatherRepository(NetHolder.weather(context))
        when (val res = repo.load(detectedCampus)) {
            is ProfileWeatherRepository.Result.Success -> snapshot = res.snapshot
            is ProfileWeatherRepository.Result.Failure -> Unit
        }
    }

    return snapshot
}

/** 从当前皮肤包资源解析个人主页背景图；无覆盖时返回 null（回落内置田野天空）。 */
@Composable
fun rememberResolvedProfileBackdrop(): ImageBitmap? {
    val path = LocalSkinResolution.current.resourcePayload().profileBackdrop
    return remember(path) {
        if (path.isNullOrBlank()) null
        else runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
    }
}

/** 个人页左上角轻量化校区与天气胶囊，日夜模式自适应底色，支持点击切换预览天气。 */
@Composable
fun ProfileWeatherBadge(
    snapshot: ProfileWeatherSnapshot,
    isNight: Boolean,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val bgColor = if (isNight) Color(0x66182A44) else Color(0x99FFFFFF)
    val textColor = if (isNight) Color(0xFFEAF2FA) else Color(0xFF1F382C)
    Box(
        modifier = modifier
            .padding(top = (46f * uiScale).dp, start = (18f * uiScale).dp)
            .clip(RoundedCornerShape((16f * uiScale).dp))
            .background(bgColor)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = (12f * uiScale).dp, vertical = (6f * uiScale).dp),
    ) {
        Text(
            text = CampusWeatherLogic.formatBadge(snapshot),
            color = textColor,
            fontSize = (12f * uiScale).sp,
            fontWeight = FontWeight.Medium,
        )
    }
}
