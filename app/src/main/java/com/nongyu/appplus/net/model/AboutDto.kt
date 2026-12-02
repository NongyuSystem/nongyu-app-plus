package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/**
 * 「关于农屿」域 DTO（对齐后端 `internal/extras/about/contract.go` 与 `handler.go`）。
 */

@Serializable
data class AboutHistoryResponseDto(
    val currentVersionCode: Long = 0L,
    val groups: List<AboutHistoryGroupDto> = emptyList(),
)

@Serializable
data class AboutHistoryGroupDto(
    val majorTitle: String = "",
    val summary: String? = null,
    val releasedAt: String? = null,
    val items: List<AboutHistoryItemDto> = emptyList(),
)

@Serializable
data class AboutHistoryItemDto(
    val versionCode: Long = 0L,
    val versionName: String = "",
    val title: String = "",
    val notes: List<String> = emptyList(),
    val releasedAt: String? = null,
    val current: Boolean = false,
)

@Serializable
data class AboutHonorsResponseDto(
    val items: List<AboutHonorDto> = emptyList(),
)

@Serializable
data class AboutHonorDto(
    val id: Long = 0L,
    val title: String = "",
    val issuer: String = "",
    val level: String? = null,
    val date: String? = null,
    val description: String? = null,
    val iconUrl: String? = null,
)

@Serializable
data class AboutContributorsResponseDto(
    val items: List<AboutContributorDto> = emptyList(),
)

@Serializable
data class AboutContributorDto(
    val id: Long = 0L,
    val group: String = "",
    val avatarUrl: String? = null,
    val name: String = "",
    val role: String = "",
    val contribution: String? = null,
)

@Serializable
data class AboutAgreementsResponseDto(
    val items: List<AboutAgreementDto> = emptyList(),
)

@Serializable
data class AboutAgreementDto(
    val key: String = "",
    val title: String = "",
    val kind: String = "required",
    val content: String = "",
    val version: String = "1",
)
