package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.explore.model.ExplorePostBoard
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

enum class PostDetailFieldType {
    STRING,
    INT_RATING,
    NUMBER,
    BOOL,
}

data class PostDetailFieldSpec(
    val field: String,
    val valueType: PostDetailFieldType,
    val required: Boolean,
    val label: String,
    val placeholder: String = "",
    val minLen: Int = 0,
    val maxLen: Int = 0,
    val minInt: Int = 1,
    val maxInt: Int = 5,
    val minValue: Double? = null,
    val maxValue: Double? = null,
)

data class PostTypeSpec(
    val code: String,
    val name: String,
    val fields: List<PostDetailFieldSpec> = emptyList(),
)

/**
 * 探索页发帖表单校验与按后端 `GET /posts/type-rules` 动态驱动的配置拼装（纯 JVM）。
 */
object ExplorePostLogic {

    fun parseFieldType(
        rawType: String,
        minValue: Double?,
        maxValue: Double?,
    ): PostDetailFieldType = when (rawType.trim().lowercase()) {
        "int" -> {
            val lo = minValue?.toInt()
            val hi = maxValue?.toInt()
            if (lo != null && hi != null && lo >= 1 && hi in (lo + 1)..10) {
                PostDetailFieldType.INT_RATING
            } else {
                PostDetailFieldType.NUMBER
            }
        }
        "number" -> PostDetailFieldType.NUMBER
        "bool" -> PostDetailFieldType.BOOL
        else -> PostDetailFieldType.STRING
    }

    /**
     * 离线或首屏未返回前的内置默认类型清单；服务端 `GET /posts/type-rules` 返回后全量替换。
     */
    fun defaultTypeSpecs(): List<PostTypeSpec> = ExplorePostBoard.entries.map { b ->
        PostTypeSpec(
            code = b.wireCode,
            name = b.label,
            fields = fieldSpecsFor(b),
        )
    }

    fun fieldSpecsFor(board: ExplorePostBoard): List<PostDetailFieldSpec> = when (board) {
        ExplorePostBoard.COURSE_REVIEW -> listOf(
            PostDetailFieldSpec(
                field = "courseName",
                valueType = PostDetailFieldType.STRING,
                required = true,
                label = "课程名称",
                placeholder = "例如：大学体育 III",
                minLen = 1,
                maxLen = 128,
            ),
            PostDetailFieldSpec(
                field = "teacherName",
                valueType = PostDetailFieldType.STRING,
                required = false,
                label = "任课教师",
                placeholder = "例如：张老师（选填）",
                maxLen = 64,
            ),
            PostDetailFieldSpec(
                field = "rating",
                valueType = PostDetailFieldType.INT_RATING,
                required = true,
                label = "课程评分",
                minInt = 1,
                maxInt = 5,
                minValue = 1.0,
                maxValue = 5.0,
            ),
        )
        ExplorePostBoard.TEACHER_REVIEW -> listOf(
            PostDetailFieldSpec(
                field = "teacherName",
                valueType = PostDetailFieldType.STRING,
                required = true,
                label = "教师姓名",
                placeholder = "例如：王老师",
                minLen = 1,
                maxLen = 64,
            ),
            PostDetailFieldSpec(
                field = "rating",
                valueType = PostDetailFieldType.INT_RATING,
                required = true,
                label = "教师评分",
                minInt = 1,
                maxInt = 5,
                minValue = 1.0,
                maxValue = 5.0,
            ),
        )
        ExplorePostBoard.COURTYARD, ExplorePostBoard.FEEDBACK -> emptyList()
    }

    fun validateFields(
        typeSpec: PostTypeSpec,
        title: String,
        body: String,
        values: Map<String, String>,
    ): String? {
        if (title.trim().isEmpty()) return "请填写标题"
        if (body.trim().isEmpty()) return "请填写正文内容"
        for (spec in typeSpec.fields) {
            val raw = values[spec.field]?.trim().orEmpty()
            val label = spec.label.ifBlank { spec.field }
            if (spec.required && raw.isEmpty()) {
                return "请填写$label"
            }
            if (raw.isEmpty()) continue
            when (spec.valueType) {
                PostDetailFieldType.STRING -> {
                    if (spec.minLen > 0 && raw.length < spec.minLen) {
                        return "${label}至少需要 ${spec.minLen} 个字"
                    }
                    if (spec.maxLen > 0 && raw.length > spec.maxLen) {
                        return "${label}不能超过 ${spec.maxLen} 个字"
                    }
                }
                PostDetailFieldType.INT_RATING -> {
                    val n = raw.toIntOrNull()
                    if (n == null || n !in spec.minInt..spec.maxInt) {
                        return "请选择 ${spec.minInt}-${spec.maxInt} 的$label"
                    }
                }
                PostDetailFieldType.NUMBER -> {
                    val d = raw.toDoubleOrNull() ?: return "${label}必须是数字"
                    if (spec.minValue != null && d < spec.minValue) {
                        return "${label}不能小于 ${spec.minValue}"
                    }
                    if (spec.maxValue != null && d > spec.maxValue) {
                        return "${label}不能大于 ${spec.maxValue}"
                    }
                }
                PostDetailFieldType.BOOL -> Unit
            }
        }
        return null
    }

    fun buildDetailMapFromValues(
        typeSpec: PostTypeSpec,
        values: Map<String, String>,
    ): Map<String, JsonElement>? {
        if (typeSpec.fields.isEmpty()) return null
        val out = LinkedHashMap<String, JsonElement>(typeSpec.fields.size)
        for (spec in typeSpec.fields) {
            val raw = values[spec.field]?.trim().orEmpty()
            if (raw.isEmpty()) continue
            when (spec.valueType) {
                PostDetailFieldType.STRING -> out[spec.field] = JsonPrimitive(raw)
                PostDetailFieldType.INT_RATING -> {
                    val v = raw.toIntOrNull()?.coerceIn(spec.minInt, spec.maxInt) ?: spec.maxInt
                    out[spec.field] = JsonPrimitive(v)
                }
                PostDetailFieldType.NUMBER -> {
                    raw.toDoubleOrNull()?.let { out[spec.field] = JsonPrimitive(it) }
                }
                PostDetailFieldType.BOOL -> {
                    out[spec.field] = JsonPrimitive(raw == "true" || raw == "1")
                }
            }
        }
        return out
    }
}
