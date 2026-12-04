package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SchoolSiteEnvelopeDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET

/**
 * 校内网站清单接口（school 能力域）。
 *
 * ## 响应形状（写死）
 * `GET /school/sites` 返回信封 `{"data":[ ... ]}`，里面是 `List<Map<String,String>>`，
 * 每个站点是一个 map，概念字段为「网站名 / 网站 url / cookie 罐 / 解释」。
 * **只认 data** —— 不做 items/sites/裸数组兼容（维护者 2026-12-04 定）。
 * 站点 map 的 key 名尚未定稿，由 `school/logic/SchoolSiteCatalog` 做宽容解析。
 *
 * ## 为什么返回 ResponseBody
 * kotlinx.serialization 对 Retrofit 的裸泛型 `List<Map<String,String>>` 支持不稳，
 * 这里用 [ResponseBody] 承接再手动解码，行为完全可控且可单测。
 * 解码失败返回 null，由仓库层回退占位清单。
 */
interface SchoolSiteApi {

    @GET("school/sites")
    suspend fun list(): Response<ResponseBody>

    companion object {
        /**
         * 把响应体按信封 `{"data":[...]}` 解码；只认 data。
         * 任何异常都返回 null（不抛），由仓库层兜底。
         */
        fun decodeSites(body: ResponseBody?): List<Map<String, String>>? {
            if (body == null) return null
            return try {
                val text = body.string()
                if (text.isBlank()) return null
                NetJson.instance.decodeFromString(
                    SchoolSiteEnvelopeDto.serializer(), text,
                ).data
            } catch (e: Exception) {
                null
            }
        }
    }
}
