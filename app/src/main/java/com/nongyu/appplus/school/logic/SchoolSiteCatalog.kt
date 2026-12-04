package com.nongyu.appplus.school.logic

import com.nongyu.appplus.school.model.SchoolSite
import com.nongyu.appplus.school.model.SchoolSiteGroup

/**
 * 校内网站清单解析与分组（school 能力域第 1 步，纯 JVM，无 Android / Compose 依赖）。
 *
 * ## 为什么做宽容解析
 * 后端 `GET /school/sites` 的原始形状是 `List<Map<String,String>>`，
 * 每个站点含「网站名 / 网站 url / cookie 罐 / 解释」四个概念键，但**具体 key 名尚未最终定稿**。
 * 这里为每个概念准备一组候选 key（中文概念名 + 英文 snake/camel），
 * 解析时按优先级取第一个非空值。等后端 key 定稿，只需调整 [KEY_ALIASES]，
 * 不需要改 UI 或 DTO。
 *
 * ## 容错原则
 * - 单条站点缺 name 或 url → 丢弃该条（没有名字/地址的站点无法展示，也无法跳转）；
 * - cookieJar / description 缺失 → 用空串兜底，不丢站点；
 * - 整表为空或 null → 返回空列表，由 UI 显示空态。
 */
object SchoolSiteCatalog {

    /** 概念字段 → 候选 key（按优先级）。后端定稿后把真实 key 提到第一位即可。 */
    private val KEY_ALIASES: Map<Field, List<String>> = mapOf(
        Field.NAME to listOf("name", "网站名", "siteName", "site_name", "title"),
        Field.URL to listOf("url", "网站url", "网站URL", "siteUrl", "site_url"),
        Field.COOKIE_JAR to listOf("cookieJar", "cookie罐", "cookie_jar", "cookie", "cookies", "cache"),
        Field.DESCRIPTION to listOf("description", "解释", "desc", "说明", "remark"),
    )

    private enum class Field { NAME, URL, COOKIE_JAR, DESCRIPTION }

    /**
     * 把后端原始清单解析为领域模型。
     *
     * @param raw 后端返回的 `List<Map<String,String>>`；可为 null。
     */
    fun parse(raw: List<Map<String, String>>?): List<SchoolSite> {
        if (raw.isNullOrEmpty()) return emptyList()
        return raw.mapNotNull { item -> parseOne(item) }
    }

    private fun parseOne(item: Map<String, String>): SchoolSite? {
        // key 大小写不敏感：先建一份小写索引，匹配时也用小写候选。
        val lower = item.entries.associate { it.key.lowercase() to it.value }
        fun pick(field: Field): String {
            for (key in KEY_ALIASES[field].orEmpty()) {
                val value = item[key] ?: lower[key.lowercase()]
                if (!value.isNullOrBlank()) return value
            }
            return ""
        }
        val name = pick(Field.NAME)
        val url = pick(Field.URL)
        if (name.isBlank() || url.isBlank()) return null
        return SchoolSite(
            name = name,
            url = url,
            cookieJar = pick(Field.COOKIE_JAR),
            description = pick(Field.DESCRIPTION),
        )
    }

    /**
     * 第 1 步的单组展示：全部站点放进一个「校内网站」组。
     *
     * 第 2 步后端清单到位后，可改为按 description 前缀或新增 group 字段分组。
     * 这里刻意保持简单——第 1 步只验证「清单能渲染出来」。
     */
    fun groupAll(sites: List<SchoolSite>): List<SchoolSiteGroup> {
        if (sites.isEmpty()) return emptyList()
        return listOf(SchoolSiteGroup(title = "校内网站", sites = sites))
    }

    /**
     * 第 1 步后端接口未通时的占位清单，仅用于装机看 UI 布局。
     * 第 2 步接真实接口后删除。用 `internal` 限定，避免泄漏到生产装配。
     */
    internal val placeholders: List<SchoolSite> = listOf(
        SchoolSite(
            name = "教务系统",
            url = "https://jiaowu.sicau.edu.cn",
            cookieJar = "jiaowu",
            description = "查看课表、成绩与学籍信息",
        ),
        SchoolSite(
            name = "图书馆",
            url = "https://lib.sicau.edu.cn",
            cookieJar = "lib",
            description = "图书检索与借阅查询",
        ),
        SchoolSite(
            name = "信息门户",
            url = "https://portal.sicau.edu.cn",
            cookieJar = "portal",
            description = "校内通知与个人信息服务",
        ),
    )
}
