package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SchoolSiteEnvelopeDto
import com.nongyu.appplus.net.model.SiteCookieResponseDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

/**
 * 校内网站域接口（后端 `internal/school/sites/`，2026-12-04 新增）。
 *
 * ## 两个端点（读后端 `handler.go` 核实）
 * | 端点 | 作用 | 鉴权 |
 * | --- | --- | --- |
 * | `GET /school/sites` | 站点清单 `{"data":[SiteView...]}` | Bearer |
 * | `GET /school/sites/{id}/cookies` | 跑链路拿 cookie，`{siteId,mode,available,cookies}` | Bearer |
 *
 * ## cookie 端点的 `X-Nongyu-Campus-Network` 头
 * 后端据此判定 `mode`（`direct`/`vpn`），并作为 cookie 缓存的键之一。
 * 客户端传当前网络判定结果；不传时后端按校外处理。
 *
 * ## `available=false` 不是错误
 * 没配请求链路 / 链路跑不通时后端返回空 cookies 且 HTTP 200，
 * 客户端应按「无 cookie 加载网页」处理。
 */
interface SchoolSiteApi {

    /** 站点清单；只认信封里的 `data`。 */
    @GET("school/sites")
    suspend fun list(): Response<SchoolSiteEnvelopeDto>

    /**
     * 取某站点的 cookie。
     *
     * @param id 站点 id（来自清单的 [com.nongyu.appplus.net.model.SchoolSiteDto.id]）
     * @param campusNetwork 形如 `campus`/`vpn`；为 null 时不发该头，后端按校外处理
     */
    @GET("school/sites/{id}/cookies")
    suspend fun cookies(
        @Path("id") id: Long,
        @Header("X-Nongyu-Campus-Network") campusNetwork: String?,
    ): Response<SiteCookieResponseDto>

    companion object {
        /** 把非 2xx 的响应体解析成后端错误码；解析不出返回 null（不抛）。 */
        fun decodeErrorCode(body: String?): String? {
            if (body.isNullOrBlank()) return null
            return try {
                NetJson.instance
                    .decodeFromString(
                        com.nongyu.appplus.net.model.SiteErrorEnvelopeDto.serializer(),
                        body,
                    )
                    .code
            } catch (e: Exception) {
                null
            }
        }
    }
}
