package com.nongyu.appplus.timetable.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.api.get
import com.nongyu.appplus.net.api.invalidate
import com.nongyu.appplus.net.api.submit
import com.nongyu.appplus.net.core.RecipeFetcher
import com.nongyu.appplus.net.model.CacheDataType
import com.nongyu.appplus.net.model.CacheResult
import com.nongyu.appplus.timetable.logic.ExamHtmlParser
import com.nongyu.appplus.timetable.model.ExamItemDto
import com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler
import com.nongyu.appplus.webvpn.model.WebVpnTrigger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 教务「考试安排」仓库：读缓存；miss 时按配方抓取教务 HTML → 解析 → 回传后端缓存。
 */
class ExamRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val prefs = context.applicationContext
        .getSharedPreferences("nongyu_exam_cache", Context.MODE_PRIVATE)

    private fun saveLocal(items: List<ExamItemDto>) {
        val raw = json.encodeToString(ListSerializer(ExamItemDto.serializer()), items)
        prefs.edit().putString("exam_items_v1", raw).apply()
    }

    fun loadLocal(): List<ExamItemDto> {
        val raw = prefs.getString("exam_items_v1", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ExamItemDto.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    suspend fun load(forceRefresh: Boolean = false): Result<List<ExamItemDto>> = runCatching {
        val api = NetHolder.cache(context)
        if (forceRefresh) {
            runCatching { api.invalidate(CacheDataType.EXAM) }
        }
        val resp = api.get(CacheDataType.EXAM)
        if (!resp.isSuccessful) {
            val local = if (!forceRefresh) loadLocal() else emptyList()
            if (local.isNotEmpty()) return@runCatching local
            error("获取考试安排失败：HTTP ${resp.code()}")
        }
        val body = resp.body() ?: error("获取考试安排失败：响应体为空")

        when (val result = body.discriminate()) {
            is CacheResult.Hit -> {
                val arr = result.envelope.payload?.let { runCatching { it.jsonArray }.getOrNull() }
                    ?: error("考试安排缓存格式异常")
                arr.mapNotNull { el ->
                    runCatching { json.decodeFromJsonElement(ExamItemDto.serializer(), el) }.getOrNull()
                }.also { saveLocal(it) }
            }

            is CacheResult.Miss -> fetchAndSubmit(result).also { saveLocal(it) }
        }
    }

    private suspend fun fetchAndSubmit(miss: CacheResult.Miss): List<ExamItemDto> {
        if (miss.isServerFault()) {
            error(miss.message ?: "教务服务暂时不可用")
        }
        if (miss.needsWebVpnLogin()) {
            WebVpnDialogScheduler.request(WebVpnTrigger.MANUAL)
            error("需要先登录 WebVPN 网关后才能获取考试安排")
        }
        if (!miss.hasRecipe()) {
            error(miss.message ?: "未能获取教务考试安排取数配方")
        }

        val html = withContext(Dispatchers.IO) {
            RecipeFetcher.fetch(
                address = miss.address,
                method = miss.method,
                cookies = miss.cookies.mapNotNull { c ->
                    val name = c.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    RecipeFetcher.CookiePair(name, c.value.orEmpty())
                },
            )
        }
        val parsed = ExamHtmlParser.parse(html)
        if (!parsed.looksLikeExamPage) {
            error("教务返回页面不是考试安排表，请检查登录状态或 WebVPN")
        }

        val payloadEl = json.encodeToJsonElement(ListSerializer(ExamItemDto.serializer()), parsed.items)
        val submitObj = JsonObject(
            mapOf(
                "schemaVersion" to JsonPrimitive(1),
                "payload" to payloadEl,
            ),
        )
        runCatching {
            NetHolder.cache(context).submit(
                CacheDataType.EXAM,
                submitObj.toString().toRequestBody("application/json".toMediaType()),
            )
        }
        return parsed.items
    }
}
