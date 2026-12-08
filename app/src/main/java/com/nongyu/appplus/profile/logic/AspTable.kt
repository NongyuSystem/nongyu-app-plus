package com.nongyu.appplus.profile.logic

/**
 * 教务老 ASP 表格的**嵌套感知**单元格提取。
 *
 * ## 为什么不能用非贪婪正则
 * 排名页（`zytongbf.asp` / `zytongall.asp` / `zytong_cx.asp`）的表头单元格里
 * 为了放排序小图标，嵌了一层 `<table>`：
 *
 * ```html
 * <td class=g_column align=left>
 *   <table cellspacing=0 cellpadding=0 height="100%">
 *     <tr><td width=16><img src='.../up.png'></td><td><A>系别</A></td></tr>
 *   </table>
 * </td>
 * ```
 *
 * 用 `/<td[^>]*>(.*?)<\/td>/` 会在**内层 `</td>`** 处提前闭合，
 * 每遇一个排序图标就多吐一个空串。2026-12-08 实测对比：
 * 朴素正则得 25 格、深度感知得 15 格（正确 11 列）。
 *
 * ## 做法
 * 数 `<td>` / `</td>` 深度，只在深度归 0 时收一个单元格。
 * 纯字符串扫描，不引 DOM 库（与旧仓 `html.ts` 的取舍一致）。
 */
internal object AspTable {

    private val TR_TOKEN = Regex("<tr\\b[^>]*>|</tr\\s*>", RegexOption.IGNORE_CASE)
    private val TD_TOKEN = Regex("<td\\b[^>]*>|</td\\s*>", RegexOption.IGNORE_CASE)
    private val TAG = Regex("<[^>]+>")

    /**
     * 把整页 HTML 拆成「行 → 单元格文本」。
     *
     * ## `</tr>` 也必须按深度判断
     * 排名页表头格里嵌了一层 `<table>`，那个内层 table **也有自己的 `<tr>`**。
     * 用 `indexOf("</tr")` 会停在**内层 `</tr>`**，把整行截断
     * （实测 `zytongbf.asp` 的表头行有 2961 字符，截断后只剩前 4 格）。
     * 所以这里对 `<tr>` 同样数深度，只在深度归 0 时收行。
     */
    fun rows(html: String): List<List<String>> {
        val out = ArrayList<List<String>>()
        var depth = 0
        var rowStart = -1
        for (m in TR_TOKEN.findAll(html)) {
            val isClose = m.value.length > 2 && m.value[1] == '/'
            if (!isClose) {
                if (depth == 0) rowStart = m.range.last + 1
                depth++
            } else {
                depth--
                if (depth == 0 && rowStart >= 0) {
                    val cells = cellsOf(html.substring(rowStart, m.range.first))
                    if (cells.isNotEmpty()) out.add(cells)
                    rowStart = -1
                }
            }
        }
        return out
    }

    /**
     * 取一段行 HTML 里的**顶层**单元格文本。
     *
     * 内层 `<td>`（嵌在头格里的排序图标）不会各自成格。
     */
    fun cellsOf(rowHtml: String): List<String> {
        val out = ArrayList<String>()
        var depth = 0
        var cellStart = -1
        for (m in TD_TOKEN.findAll(rowHtml)) {
            val isClose = m.value.length > 2 && m.value[1] == '/'
            if (!isClose) {
                if (depth == 0) cellStart = m.range.last + 1
                depth++
            } else {
                depth--
                if (depth == 0 && cellStart >= 0) {
                    out.add(clean(rowHtml.substring(cellStart, m.range.first)))
                    cellStart = -1
                }
            }
        }
        return out
    }

    /**
     * 去标签、去实体、压空白。
     *
     * 实体只解教务实际会用到的几个（与旧仓 `decodeEntities` 同口径），
     * 不引实体表：`&nbsp; &lt; &gt; &amp; &quot; &#39;` + 十进制 `&#NNN;`。
     */
    fun clean(raw: String): String {
        var s = TAG.replace(raw, "")
        s = s.replace("&nbsp;", " ")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
        s = DECIMAL_ENTITY.replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
        }
        // 压掉全部空白（含换行/制表）成单个空格，再 trim
        return s.replace(WHITESPACE, " ").trim()
    }

    private val DECIMAL_ENTITY = Regex("&#(\\d{1,6});")
    private val WHITESPACE = Regex("[\\s\\u00A0]+")

    /**
     * 这一行是否是页面顶部那条导航栏。
     *
     * 七个成绩页顶部都有一行 `【全部成绩】【有效学分成绩】…` 的链接，
     * 会被 [rows] 当成普通行收进来。特征：整行有 ≥2 个 `【…】`。
     */
    fun isNavRow(cells: List<String>): Boolean =
        cells.count { it.startsWith("【") && it.endsWith("】") } >= 2

    /** 表尾版权行（`四川农业大学教务处`），不含数字序号，不是数据。 */
    fun isFooterRow(cells: List<String>): Boolean =
        cells.any { "四川农业大学教务处" in it }
}
