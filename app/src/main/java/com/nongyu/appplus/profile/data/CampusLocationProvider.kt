package com.nongyu.appplus.profile.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.nongyu.appplus.profile.logic.CampusLocatorLogic
import com.nongyu.appplus.profile.model.CampusId

/**
 * 读取设备最近一次定位并判定所属校区（票 #111 第 8 步）。
 *
 * 仅在已授予粗略或精确定位权限时读取系统 [LocationManager] 缓存定位，
 * 不阻塞启动流程，权限未授予或无定位时安全回落 [CampusId.OFF_CAMPUS]。
 */
object CampusLocationProvider {

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    fun detectCampus(context: Context): CampusId {
        if (!hasLocationPermission(context)) return CampusId.OFF_CAMPUS
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return CampusId.OFF_CAMPUS

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) {
                best = loc
            }
        }
        return CampusLocatorLogic.resolveCampus(best?.latitude, best?.longitude)
    }
}
