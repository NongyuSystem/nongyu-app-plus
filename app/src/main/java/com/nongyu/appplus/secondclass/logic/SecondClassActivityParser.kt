package com.nongyu.appplus.secondclass.logic

import com.nongyu.appplus.secondclass.model.SecondClassActivityDetail
import com.nongyu.appplus.secondclass.model.SecondClassActivityItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * 二课活动列表与详情的纯函数解析器与搜索过滤逻辑（纯 JVM 可测）。
 */
object SecondClassActivityParser {

    fun parseMyActList(payload: JsonElement?): List<SecondClassActivityItem> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id") ?: return@mapNotNull null
            val title = obj.str("title") ?: return@mapNotNull null
            SecondClassActivityItem(
                id = id,
                title = title,
                addr = obj.str("addr"),
                logo = obj.str("logo"),
                startTime = obj.str("startTime"),
                endTime = obj.str("endTime"),
                status = obj.str("status"),
                statusName = obj.str("statusName"),
                type = obj.str("type"),
                typeName = obj.str("typeName"),
                period = obj.str("period"),
                signFlag = obj.str("signFlag"),
                signUpTime = obj.str("signUpTime"),
                signOutTime = obj.str("signOutTime"),
            )
        }
    }

    fun parseActDetail(payload: JsonElement?): SecondClassActivityDetail? {
        val obj = payload as? JsonObject ?: return null
        val title = obj.str("title") ?: return null
        val tags = (obj["tagNames"] as? JsonArray)?.mapNotNull { el ->
            when (el) {
                is JsonPrimitive -> el.content.takeIf { it.isNotBlank() }
                is JsonObject -> el.str("name") ?: el.str("tagName")
                else -> null
            }
        }.orEmpty()
        return SecondClassActivityDetail(
            id = obj.str("id"),
            title = title,
            groupName = obj.str("groupName"),
            schoolName = obj.str("schoolName"),
            typeName = obj.str("typeName"),
            levelName = obj.str("levelName"),
            addr = obj.str("addr"),
            logo = obj.str("logo"),
            description = obj.str("description"),
            statusName = obj.str("statusName"),
            startTime = obj.str("startTime"),
            endTime = obj.str("endTime"),
            signupStartTime = obj.str("signupStartTime"),
            signupEndTime = obj.str("signupEndTime"),
            activityMemberCounts = obj["activityMemberCounts"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull,
            allowUserCount = obj["allowUserCount"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull,
            tagNames = tags,
            signInTime = obj.str("signInTime"),
            signBackTime = obj.str("signBackTime"),
            evaluationScore = obj["evaluationScore"]?.takeIf { it !is JsonNull }?.jsonPrimitive?.doubleOrNull,
            signWay = obj.str("signWay"),
        )
    }

    /** 按关键字（名称 / 地点 / 类别）与类别筛选过滤已参与活动。 */
    fun filterActivities(
        items: List<SecondClassActivityItem>,
        query: String,
        selectedType: String?,
    ): List<SecondClassActivityItem> {
        val q = query.trim()
        return items.filter { item ->
            val typeOk = selectedType.isNullOrBlank() || item.typeName == selectedType
            val queryOk = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.addr.orEmpty().contains(q, ignoreCase = true) ||
                item.typeName.orEmpty().contains(q, ignoreCase = true)
            typeOk && queryOk
        }
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return (el as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    }
}
