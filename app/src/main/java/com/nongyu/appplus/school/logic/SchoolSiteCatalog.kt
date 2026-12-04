package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.SchoolSiteDto
import com.nongyu.appplus.net.model.SiteCookieResponseDto
import com.nongyu.appplus.school.model.SchoolSite
import com.nongyu.appplus.school.model.SchoolSiteGroup
import com.nongyu.appplus.school.model.SiteCookies

/**
 * 校内网站清单与 cookie 的解析（school 能力域，纯 JVM，无 Android / Compose 依赖）。
 *
 * ## 契约来源
 * 后端 `internal/school/sites/contract.go`：
 * - 清单 `SiteView`：`id` / `name` / `url` / `description`(omitempty)
 * - cookie `CookieResponse`：`siteId` / `mode` / `available` / `cookies`
 *
 * ## 容错原则
 * - 缺 name 或 url 的站点丢弃（无法展示、无法跳转）；
 * - description 缺失用空串；
 * - cookie 端点 `available=false` 或 cookies 为空都返回空 cookie 列表（正常态，调用方按无 cookie 加载）。
 */
object SchoolSiteCatalog {

    /** 把后端 DTO 列表映射成领域模型。 */
    fun parse(list: List<SchoolSiteDto>?): List<SchoolSite> {
        if (list.isNullOrEmpty()) return emptyList()
        return list.mapNotNull { dto ->
            val name = dto.name?.trim().orEmpty()
            val url = dto.url?.trim().orEmpty()
            if (name.isBlank() || url.isBlank()) return@mapNotNull null
            SchoolSite(
                id = dto.id,
                name = name,
                url = url,
                description = dto.description?.trim().orEmpty(),
            )
        }
    }

    /** 把后端 cookie 响应映射成领域模型；`available=false` 是正常态。 */
    fun parseCookies(dto: SiteCookieResponseDto?): SiteCookies {
        val cookies = dto?.cookies.orEmpty().mapNotNull { c ->
            val name = c.name?.trim().orEmpty()
            val value = c.value ?: return@mapNotNull null
            if (name.isBlank()) null else SiteCookies.Cookie(name = name, value = value)
        }
        return SiteCookies(
            siteId = dto?.siteId ?: 0,
            mode = dto?.mode.orEmpty(),
            available = dto?.available == true,
            cookies = cookies,
        )
    }

    /** UI 分组：当前全部站点放进一个「校内网站」组。 */
    fun groupAll(sites: List<SchoolSite>): List<SchoolSiteGroup> {
        if (sites.isEmpty()) return emptyList()
        return listOf(SchoolSiteGroup(title = "校内网站", sites = sites))
    }
}
