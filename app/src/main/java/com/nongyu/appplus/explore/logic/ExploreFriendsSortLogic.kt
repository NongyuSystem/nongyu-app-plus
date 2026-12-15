package com.nongyu.appplus.explore.logic

import java.nio.charset.Charset

enum class ContactKind {
    FRIEND,
    GROUP,
}

data class ContactEntry(
    val id: Long,
    val kind: ContactKind,
    val displayName: String,
    val subtitle: String = "",
    val unreadCount: Long = 0L,
) {
    val sectionLetter: Char
        get() = ExploreFriendsSortLogic.initialLetter(displayName)
}

data class ContactSection(
    val letter: Char,
    val items: List<ContactEntry>,
)

/**
 * 好友与群聊混合列表的搜索过滤与拼音/字母分组排序（纯 JVM 可测）。
 */
object ExploreFriendsSortLogic {

    val INDEX_LETTERS: List<Char> = ('A'..'Z').toList() + '#'

    private val GBK: Charset? = runCatching { Charset.forName("GBK") }.getOrNull()

    // GB2312 一级汉字拼音首字母区位码边界（不含 I/U/V）
    private val GB_AREA_BOUNDS = intArrayOf(
        1601, 1637, 1833, 2078, 2274, 2302, 2433, 2594, 2787,
        3106, 3212, 3472, 3635, 3722, 3730, 3858, 4027, 4086,
        4390, 4558, 4684, 4925, 5249, 5590,
    )
    private val GB_AREA_LETTERS = charArrayOf(
        'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J',
        'K', 'L', 'M', 'N', 'O', 'P', 'Q', 'R', 'S',
        'T', 'W', 'X', 'Y', 'Z',
    )

    fun initialLetter(text: String): Char {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return '#'
        val ch = trimmed[0]
        if (ch in 'a'..'z') return ch.uppercaseChar()
        if (ch in 'A'..'Z') return ch
        val gbk = GBK ?: return '#'
        val bytes = ch.toString().toByteArray(gbk)
        if (bytes.size < 2) return '#'
        val b1 = bytes[0].toInt() and 0xFF
        val b2 = bytes[1].toInt() and 0xFF
        if (b1 < 0xA1 || b2 < 0xA1) return '#'
        val code = (b1 - 0xA0) * 100 + (b2 - 0xA0)
        if (code < GB_AREA_BOUNDS[0] || code >= GB_AREA_BOUNDS.last()) return '#'
        for (i in 0 until GB_AREA_LETTERS.size) {
            if (code >= GB_AREA_BOUNDS[i] && code < GB_AREA_BOUNDS[i + 1]) {
                return GB_AREA_LETTERS[i]
            }
        }
        return '#'
    }

    fun filterAndGroup(
        entries: List<ContactEntry>,
        query: String,
    ): List<ContactSection> {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) {
            entries
        } else {
            entries.filter {
                it.displayName.lowercase().contains(q) ||
                    it.id.toString().contains(q) ||
                    it.subtitle.lowercase().contains(q)
            }
        }
        if (filtered.isEmpty()) return emptyList()

        val grouped = filtered.groupBy { it.sectionLetter }
        return INDEX_LETTERS.mapNotNull { letter ->
            val list = grouped[letter] ?: return@mapNotNull null
            ContactSection(
                letter = letter,
                items = list.sortedWith(
                    compareBy<ContactEntry> { it.displayName.lowercase() }.thenBy { it.id },
                ),
            )
        }
    }
}
