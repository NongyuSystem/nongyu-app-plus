package com.nongyu.appplus.school.data

import com.nongyu.appplus.net.api.SchoolSiteApi
import com.nongyu.appplus.school.logic.SchoolSiteCatalog
import com.nongyu.appplus.school.model.SchoolSite
import com.nongyu.appplus.school.model.SiteCookies
import kotlinx.coroutines.CancellationException

/**
 * 校内网站域的数据适配（school 能力域）。
 *
 * 两个接口对两个方法，**不做占位/假数据回退**：
 * - [load] → `GET /school/sites`；失败返回 [Result.Failure] 由 UI 显示空态
 * - [loadCookies] → `GET /school/sites/{id}/cookies`；`available=false` 是正常态，
 *   返回 [CookieResult.Success] 且 cookies 为空，调用方按无 cookie 加载网页
 *
 * 协程取消照常向上抛，不吞。
 */
class SchoolSiteRepository(private val api: SchoolSiteApi) {

    sealed interface Result {
        data class Success(val sites: List<SchoolSite>) : Result
        data class Failure(val message: String) : Result
    }

    sealed interface CookieResult {
        data class Success(val cookies: SiteCookies) : CookieResult
        data class Failure(val message: String) : CookieResult
    }

    /**
     * 拉站点清单。
     *
     * @param campusNetwork 当前网络判定（`campus`/`vpn`），随 cookie 端点一起用
     */
    suspend fun load(): Result = try {
        val response = api.list()
        if (!response.isSuccessful) {
            Result.Failure("校内网站清单加载失败（${response.code()}）")
        } else {
            Result.Success(SchoolSiteCatalog.parse(response.body()?.data))
        }
    } catch (t: Exception) {
        if (t is CancellationException) throw t
        Result.Failure("校内网站清单加载失败：${t.message ?: "网络异常"}")
    }

    /**
     * 取某站点的 cookie。
     *
     * `available=false` / cookies 为空 → [CookieResult.Success] 且 cookies 空，
     * 不是错误。只有 HTTP 失败或异常才返回 [CookieResult.Failure]。
     */
    suspend fun loadCookies(site: SchoolSite, campusNetwork: String?): CookieResult = try {
        val response = api.cookies(site.id, campusNetwork)
        if (!response.isSuccessful) {
            CookieResult.Failure("站点登录态获取失败（${response.code()}）")
        } else {
            CookieResult.Success(SchoolSiteCatalog.parseCookies(response.body()))
        }
    } catch (t: Exception) {
        if (t is CancellationException) throw t
        CookieResult.Failure("站点登录态获取失败：${t.message ?: "网络异常"}")
    }
}
