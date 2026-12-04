package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SchoolSiteEnvelopeDto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET

/**
 * 校内网站清单接口（school 能力域第 1 步，契约先定、后端待提供）。
 *
 * ## 响应形状（维护者给定）
 * 后端返回**信封**，里面包着 `List<Map<String,String>>`，
 * 每个站点是一个 map，概念字段为「网站名 / 网站 url / cookie 罐 / 解释」。
 * 信封的具体 key 名（`data`/`items`/`sites`）与站点 map 的 key 名尚未定稿，
 * 由本类的 [decodeSites] 与 `school/logic/SchoolSiteCatalog` 做宽容解析。
 *
 * ## 为什么返回 ResponseBody
 * kotlinx.serialization 对 Retrofit 的裸泛型 `List<Map<String,String>>` 支持不稳，
 * 这里用 [ResponseBody] 承接再手动解码，行为完全可控且可单测。
 * [decodeSites] 先按信封解，失败再按裸数组解；都失败返回 null，
 * 由仓库层回退占位清单。
 */
interface SchoolSiteApi {

    @GET("school/sites")
    suspend fun list(): Response<ResponseBody>

    companion object {
        private val stringMapListSerializer =
            ListSerializer(MapSerializer(String.serializer(), String.serializer()))

        /**
         * 把响应体解码成 `List<Map<String,String>>`。
         * 先按信封（`{"data"/"items"/"sites":[...]}`）解，失败再按裸数组解。
         * 任何异常都返回 null（不抛），由仓库层兜底。
         */
        fun decodeSites(body: ResponseBody?): List<Map<String, String>>? {
            if (body == null) return null
            val text = try {
                body.string()
            } catch (e: Exception) {
                return null
            }
            if (text.isBlank()) return null

            // 1) 信封
            try {
                val envelope = NetJson.instance.decodeFromString(
                    SchoolSiteEnvelopeDto.serializer(), text,
                )
                val list = listOf(envelope.data, envelope.items, envelope.sites)
                    .firstOrNull { !it.isNullOrEmpty() }
                if (list != null) return list
            } catch (e: Exception) {
                // 不是信封，落到裸数组分支
            }

            // 2) 裸数组兜底
            return try {
                NetJson.instance.decodeFromString(stringMapListSerializer, text)
            } catch (e: Exception) {
                null
            }
        }
    }
}
