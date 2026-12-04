package com.nongyu.appplus.school.data

import com.nongyu.appplus.net.api.SchoolSiteApi
import com.nongyu.appplus.school.logic.SchoolSiteCatalog
import com.nongyu.appplus.school.model.SchoolSite

/**
 * 校内网站清单的数据适配（school 第 1 步）。
 *
 * 职责：调 [SchoolSiteApi]、把 DTO 映射成领域模型。
 * **后端未通时回退占位清单**（第 1 步装机只看布局，不依赖后端接口）：
 * 只要网络请求失败 / 非 2xx / 解析失败，就用 [SchoolSiteCatalog.placeholders]，
 * 并把 [Result.fromPlaceholder] 标为 true，UI 可据此显示「示例数据」提示。
 *
 * 第 2 步接真实接口后，把回退分支删掉即可，UI 与 logic 不用改。
 */
class SchoolSiteRepository(private val api: SchoolSiteApi) {

    sealed interface Result {
        data class Success(
            val sites: List<SchoolSite>,
            val fromPlaceholder: Boolean = false,
        ) : Result

        data class Failure(val message: String) : Result
    }

    /** 拉取站点清单；任何失败都回退占位，保证 UI 第 1 步永远有内容可渲染。 */
    suspend fun load(): Result = try {
        val response = api.list()
        val raw = if (response.isSuccessful) {
            SchoolSiteApi.decodeSites(response.body())
        } else {
            null
        }
        if (raw != null) {
            val sites = SchoolSiteCatalog.parse(raw)
            if (sites.isNotEmpty()) {
                Result.Success(sites)
            } else {
                Result.Success(SchoolSiteCatalog.placeholders, fromPlaceholder = true)
            }
        } else {
            Result.Success(SchoolSiteCatalog.placeholders, fromPlaceholder = true)
        }
    } catch (t: Exception) {
        if (t is kotlinx.coroutines.CancellationException) throw t
        Result.Success(SchoolSiteCatalog.placeholders, fromPlaceholder = true)
    }
}
