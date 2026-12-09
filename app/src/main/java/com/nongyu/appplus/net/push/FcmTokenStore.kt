package com.nongyu.appplus.net.push

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging

/**
 * 本地保存并刷新 FCM 设备推送令牌（`net/push`）。
 *
 * 当前后端尚未开放设备令牌上报接口；拿到新令牌后先持久化在本地，
 * 待后续后端补齐 `/identity/push-token` 类接口时直接读取 [currentToken] 上报。
 */
object FcmTokenStore {

    private const val TAG = "FcmTokenStore"
    private const val PREFS_NAME = "nongyu_fcm"
    private const val KEY_FCM_TOKEN = "fcm_token"

    fun currentToken(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)
            ?.takeIf { it.isNotBlank() }

    fun saveToken(context: Context, token: String) {
        if (token.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token)
            .apply()
    }

    /**
     * 异步向 Firebase 拉取最新设备令牌；无 Google Play 服务的设备安全忽略失败。
     */
    fun refreshToken(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        saveToken(appCtx, token)
                        Log.d(TAG, "FCM token refreshed (len=${token.length})")
                    }
                }
                .addOnFailureListener { err ->
                    Log.w(TAG, "FCM token fetch skipped/failed: ${err.message}")
                }
        }.onFailure { err ->
            Log.w(TAG, "FirebaseMessaging unavailable: ${err.message}")
        }
    }
}
