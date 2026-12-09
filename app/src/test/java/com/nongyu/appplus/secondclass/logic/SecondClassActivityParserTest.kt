package com.nongyu.appplus.secondclass.logic

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SecondClassActivityParserTest {

    @Test
    fun `parseMyActList parses activity cards and skips invalid items`() {
        val json = Json.parseToJsonElement(
            """
            [
              {
                "id": "1001",
                "title": "校运会志愿服务",
                "addr": "雅安体育场",
                "startTime": "2026-10-12 08:00",
                "endTime": "2026-10-12 18:00",
                "statusName": "已结束",
                "typeName": "德育",
                "period": "4.0"
              },
              {
                "id": "",
                "title": "无效记录"
              }
            ]
            """.trimIndent(),
        )
        val items = SecondClassActivityParser.parseMyActList(json)
        assertEquals(1, items.size)
        assertEquals("1001", items[0].id)
        assertEquals("校运会志愿服务", items[0].title)
        assertEquals("雅安体育场", items[0].addr)
        assertEquals("德育", items[0].typeName)
        assertEquals("4.0", items[0].period)
    }

    @Test
    fun `parseActDetail parses full object and rejects non-object`() {
        val json = Json.parseToJsonElement(
            """
            {
              "id": 1001,
              "title": "校运会志愿服务",
              "groupName": "校团委",
              "typeName": "德育",
              "levelName": "校级",
              "activityMemberCounts": 120,
              "allowUserCount": 150,
              "evaluationScore": 4.9,
              "tagNames": ["志愿", "体育"]
            }
            """.trimIndent(),
        )
        val detail = SecondClassActivityParser.parseActDetail(json)
        assertNotNull(detail)
        assertEquals("校运会志愿服务", detail!!.title)
        assertEquals("校团委", detail.groupName)
        assertEquals(120, detail.activityMemberCounts)
        assertEquals(listOf("志愿", "体育"), detail.tagNames)
        assertNull(SecondClassActivityParser.parseActDetail(Json.parseToJsonElement("[]")))
    }

    @Test
    fun `filterActivities filters by query and typeName`() {
        val list = SecondClassActivityParser.parseMyActList(
            Json.parseToJsonElement(
                """
                [
                  {"id":"1","title":"Python编程竞赛","addr":"十教","typeName":"智育"},
                  {"id":"2","title":"校园歌手大赛","addr":"大礼堂","typeName":"美育"}
                ]
                """.trimIndent(),
            ),
        )
        assertEquals(1, SecondClassActivityParser.filterActivities(list, "python", null).size)
        assertEquals(1, SecondClassActivityParser.filterActivities(list, "", "美育").size)
        assertEquals(0, SecondClassActivityParser.filterActivities(list, "十教", "美育").size)
    }
}
