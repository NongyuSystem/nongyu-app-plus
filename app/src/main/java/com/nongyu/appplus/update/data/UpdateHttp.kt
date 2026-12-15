package com.nongyu.appplus.update.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.core.UrlBuilder
import okhttp3.Request
import okhttp3.Response

/**
 * 安装包下载的 HTTP 薄层。
 *
 * ## 为什么不走 Retrofit
 * `ReleaseApi.latestPack` 是固定签名的 suspend 方法，无法带动态 `Range` 头。
 * 续传必须每次按残片长度拼 `Range`，所以这里直接用 OkHttp。
 *
 * ## 为什么复用 [NetHolder.sharedOkHttpClient]
 * 后端 `/releases/…/pack` 要求 **NY1 请求签名 + Bearer 会话**（契约 §3.1）。
 * 复用同一个 client 才能继承那套拦截器；自己 new 一个会 401。
 */
internal object UpdateHttp {

    /** 下载响应（调用方必须 close）。 */
    fun fetchPack(
        context: Context,
        applicationId: String,
        versionCode: Long,
        rangeHeader: String?,
    ): Response {
        val base = UrlBuilder.normalize(
            // 与 ReleaseApi 同源：走 NetConfig.BASE_URL（debug=127.0.0.1:3000，release=生产域名）
            com.nongyu.appplus.net.NetConfig.BASE_URL,
        )
        val url = UrlBuilder.join(
            base,
            "releases/android/$versionCode/pack?applicationId=$applicationId",
        )
        val builder = Request.Builder().url(url).get()
        if (rangeHeader != null) {
            builder.header("Range", rangeHeader)
        }
        return NetHolder.sharedOkHttpClient(context).newCall(builder.build()).execute()
    }
}
