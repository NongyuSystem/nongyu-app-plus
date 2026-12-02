package com.nongyu.appplus.profile.logic

/**
 * 「关于农屿」内容分组与协议条款纯逻辑（无 Android / Compose 依赖）。
 */
object AboutContentLogic {

    const val GROUP_IOT = "IOT工作室"
    const val GROUP_STUDENTS = "广大同学"
    const val ROLE_ALL = "全部"

    data class ContributorEntry(
        val id: Long,
        val group: String,
        val avatarUrl: String?,
        val name: String,
        val role: String,
        val contribution: String,
    )

    data class ContributorSection(
        val groupName: String,
        val members: List<ContributorEntry>,
    )

    fun contributorRoles(items: List<ContributorEntry>): List<String> {
        val roles = items.mapNotNull { it.role.trim().takeIf(String::isNotEmpty) }.distinct()
        return listOf(ROLE_ALL) + roles
    }

    fun groupContributors(
        items: List<ContributorEntry>,
        selectedRole: String,
    ): List<ContributorSection> {
        val filtered = if (selectedRole == ROLE_ALL) {
            items
        } else {
            items.filter { it.role.trim() == selectedRole }
        }
        if (filtered.isEmpty()) return emptyList()

        val iot = filtered.filter { it.group.trim() == GROUP_IOT }
        val students = filtered.filter { it.group.trim() == GROUP_STUDENTS }
        val others = filtered.filter {
            val g = it.group.trim()
            g != GROUP_IOT && g != GROUP_STUDENTS
        }

        return buildList {
            if (iot.isNotEmpty()) add(ContributorSection(GROUP_IOT, iot))
            if (students.isNotEmpty()) add(ContributorSection(GROUP_STUDENTS, students))
            others.groupBy { it.group.ifBlank { "其他贡献者" } }.forEach { (g, list) ->
                add(ContributorSection(g, list))
            }
        }
    }

    fun isRequiredAgreement(kind: String): Boolean =
        kind.trim().equals("required", ignoreCase = true)

    fun agreementStorageKey(key: String, version: String): String =
        "${key.trim()}@${version.trim().ifEmpty { "1" }}"
}
