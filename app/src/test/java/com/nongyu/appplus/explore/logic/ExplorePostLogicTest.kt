package com.nongyu.appplus.explore.logic

import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplorePostLogicTest {

    @Test
    fun validateFields_checksDynamicTypeSpecRules() {
        val customDormSpec = PostTypeSpec(
            code = "dorm_review",
            name = "宿舍评价",
            fields = listOf(
                PostDetailFieldSpec("building", PostDetailFieldType.STRING, required = true, label = "楼栋", minLen = 2),
                PostDetailFieldSpec("rating", PostDetailFieldType.INT_RATING, required = true, label = "评分", minInt = 1, maxInt = 5),
            ),
        )
        assertEquals(
            "请填写标题",
            ExplorePostLogic.validateFields(customDormSpec, "", "body", emptyMap()),
        )
        assertEquals(
            "请填写楼栋",
            ExplorePostLogic.validateFields(customDormSpec, "6舍", "不错", mapOf("rating" to "5")),
        )
        assertNull(
            ExplorePostLogic.validateFields(
                customDormSpec,
                "6舍",
                "不错",
                mapOf("building" to "6舍", "rating" to "5"),
            ),
        )
    }

    @Test
    fun buildDetailMapFromValues_matchesBackendPostContract() {
        val courtyard = PostTypeSpec(code = "courtyard", name = "校园广场", fields = emptyList())
        assertNull(ExplorePostLogic.buildDetailMapFromValues(courtyard, mapOf("courseName" to "a")))

        val courseReview = PostTypeSpec(
            code = "course_review",
            name = "课程评价",
            fields = listOf(
                PostDetailFieldSpec("courseName", PostDetailFieldType.STRING, true, "课程名称"),
                PostDetailFieldSpec("teacherName", PostDetailFieldType.STRING, false, "任课教师"),
                PostDetailFieldSpec("rating", PostDetailFieldType.INT_RATING, true, "课程评分", minInt = 1, maxInt = 5),
            ),
        )
        val courseDetail = ExplorePostLogic.buildDetailMapFromValues(
            courseReview,
            mapOf("courseName" to "大学体育III", "teacherName" to "张老师", "rating" to "5"),
        )
        assertNotNull(courseDetail)
        assertEquals("大学体育III", courseDetail!!["courseName"]?.jsonPrimitive?.content)
        assertEquals("张老师", courseDetail["teacherName"]?.jsonPrimitive?.content)
        assertEquals(5, courseDetail["rating"]?.jsonPrimitive?.int)
    }

    @Test
    fun parseFieldType_mapsIntRangeToRatingAndOthersToNumberOrString() {
        assertEquals(PostDetailFieldType.INT_RATING, ExplorePostLogic.parseFieldType("int", 1.0, 5.0))
        assertEquals(PostDetailFieldType.NUMBER, ExplorePostLogic.parseFieldType("number", 0.0, 100.0))
        assertEquals(PostDetailFieldType.BOOL, ExplorePostLogic.parseFieldType("bool", null, null))
        assertEquals(PostDetailFieldType.STRING, ExplorePostLogic.parseFieldType("string", null, null))
    }

    @Test
    fun markdownHtmlPreview_preservesHtmlAndConvertsMarkdown() {
        val html = ExploreMarkdownHtmlLogic.toPreviewHtml("## 标题\n**加粗** 和 <i>HTML斜体</i>")
        assertTrue(html.contains("<h3>标题</h3>"))
        assertTrue(html.contains("<b>加粗</b>"))
        assertTrue(html.contains("<i>HTML斜体</i>"))
    }
}
