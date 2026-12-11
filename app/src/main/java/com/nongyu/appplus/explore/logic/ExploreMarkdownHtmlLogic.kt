package com.nongyu.appplus.explore.logic

/**
 * Markdown 与 HTML 混编轻量转换（纯 JVM，保留原生 HTML 标签，供预览区渲染）。
 */
object ExploreMarkdownHtmlLogic {

    private val boldRegex = Regex("""\*\*(.+?)\*\*""")
    private val italicRegex = Regex("""(?<!\*)\*(?!\*)(.+?)(?<!\*)\*(?!\*)""")
    private val codeRegex = Regex("""`([^`]+)`""")
    private val linkRegex = Regex("""\[([^\]]+)]\(([^)]+)\)""")

    fun toPreviewHtml(source: String): String {
        if (source.isBlank()) return "<p><i>暂无正文内容</i></p>"
        val lines = source.replace("\r\n", "\n").split('\n')
        val sb = StringBuilder()
        var inList = false

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                if (!inList) {
                    sb.append("<ul>")
                    inList = true
                }
                sb.append("<li>").append(inlineFormat(trimmed.drop(2))).append("</li>")
                continue
            }
            if (inList) {
                sb.append("</ul>")
                inList = false
            }

            when {
                trimmed.isEmpty() -> sb.append("<br/>")
                trimmed.startsWith("### ") -> sb.append("<h4>").append(inlineFormat(trimmed.drop(4))).append("</h4>")
                trimmed.startsWith("## ") -> sb.append("<h3>").append(inlineFormat(trimmed.drop(3))).append("</h3>")
                trimmed.startsWith("# ") -> sb.append("<h2>").append(inlineFormat(trimmed.drop(2))).append("</h2>")
                trimmed.startsWith("> ") -> sb.append("<blockquote>").append(inlineFormat(trimmed.drop(2))).append("</blockquote>")
                trimmed.startsWith("<") -> sb.append(rawLine)
                else -> sb.append("<p>").append(inlineFormat(rawLine)).append("</p>")
            }
        }
        if (inList) sb.append("</ul>")
        return sb.toString()
    }

    private fun inlineFormat(text: String): String {
        var out = linkRegex.replace(text) { m ->
            """<a href="${m.groupValues[2]}">${m.groupValues[1]}</a>"""
        }
        out = boldRegex.replace(out) { m -> "<b>${m.groupValues[1]}</b>" }
        out = italicRegex.replace(out) { m -> "<i>${m.groupValues[1]}</i>" }
        out = codeRegex.replace(out) { m -> "<tt>${m.groupValues[1]}</tt>" }
        return out
    }
}
