package com.nongyu.appplus.shell.model

/**
 * `nongyu://` 深链解析（纯 Kotlin，无 Android 依赖，可纯 JVM 单测）。
 *
 * ## 支持的写法
 * 把 URI 的 host + path 拼成「页面 path」，并把分隔用的 `/` 归一化成 `:`，
 * 因此下面三种等价：
 * ```
 * nongyu://page/profile/school_site     → profile:school_site
 * nongyu://page/profile:school_site     → profile:school_site
 * nongyu://profile/school_site          → profile:school_site   （省略 page 段）
 * ```
 * 带参数的动态页同样支持：
 * ```
 * nongyu://page/profile/school_site/site/7  → profile:school_site:site:7
 * nongyu://page/profile/setting/browser     → profile:setting:browser
 * ```
 *
 * ## 为什么先归一化再交给 [PageCodec]
 * 深链的书写习惯是斜杠，内部页面标识是冒号。若在解析时各自散写字符串比较，
 * 就会出现「深链写对了但匹配不上」的静默失败。这里**只做格式归一**，
 * 语义判定全部交给 [PageCodec.parse]，保持单一真源。
 */
object DeepLinkParser {

    /** 深链 scheme。 */
    const val SCHEME = "nongyu"

    /** 深链里可省略的中间段（`nongyu://page/...` 中的 `page`）。 */
    private const val PAGE_HOST = "page"

    /**
     * 把深链 URI 解析成页面。
     *
     * @param uri 形如 `nongyu://page/profile/school_site`；非本 scheme 或无法识别时返回 null
     */
    fun parse(uri: String?): Page? {
        val pagePath = toPagePath(uri) ?: return null
        return PageCodec.parse(pagePath)
    }

    /**
     * 只做「URI → 页面 path 字符串」的归一化，不校验语义。
     *
     * 便于在日志里打印「这条深链被理解成了什么 path」，再决定是否可解析。
     */
    fun toPagePath(uri: String?): String? {
        val raw = uri?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val prefix = "$SCHEME://"
        if (!raw.startsWith(prefix, ignoreCase = true)) return null

        // 去掉 scheme 与可能的 query / fragment
        var rest = raw.substring(prefix.length)
        rest = rest.substringBefore('#').substringBefore('?')
        if (rest.isEmpty()) return null

        // host + path，例如 page/profile/school_site
        val segments = rest.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null

        // 允许省略开头的 page 段
        val meaningful = if (segments.first().equals(PAGE_HOST, ignoreCase = true)) {
            segments.drop(1)
        } else {
            segments
        }
        if (meaningful.isEmpty()) return null

        // 斜杠 → 冒号；段内已有的冒号保留（兼容 nongyu://page/profile:school_site）
        return meaningful.joinToString(":")
    }
}
