package com.nongyu.appplus.profile.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * 「我」页与成绩/二课数据的本地磁盘缓存（SharedPreferences + JSON payload）。
 *
 * 策略：
 * - 联网/取数成功时保存最新 payload 副本到本机；
 * - 进页面可先读本地缓存秒显；
 * - 联网或抓取失败（离线 / 302 / 超时 / 未命中且缺凭据）时回落使用本地缓存。
 */
class MeLocalCacheStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(key: String, payload: JsonElement?) {
        if (payload == null) return
        prefs.edit().putString(key, payload.toString()).apply()
    }

    fun read(key: String): JsonElement? {
        val raw = prefs.getString(key, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { Json.parseToJsonElement(raw) }.getOrNull()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "nongyu_me_local_cache"
    }
}
