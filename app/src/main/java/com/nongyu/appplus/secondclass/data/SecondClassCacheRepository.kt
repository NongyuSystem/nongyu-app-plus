package com.nongyu.appplus.secondclass.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.api.SecondClassApi
import com.nongyu.appplus.net.api.get
import com.nongyu.appplus.net.model.SecondClassCacheResponse
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.net.model.SecondClassRecipeDto
import com.nongyu.appplus.secondclass.logic.PuEnvelope
import com.nongyu.appplus.secondclass.logic.SecondClassRecipeFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 二课数据的三级回落（照课表 CourseRepository 的形态，但协议不同）。
 *
 * ```
 * ① GET /school/secondclass/cache/:dataType
 *      命中 → 返回 payload
 *      cache_miss → 拿到配方（后端可能已把 x-access-token 注入 headers）
 * ② 照配方 POST 取数（[SecondClassRecipeFetcher]）
 * ③ POST /school/secondclass/cache/:dataType 自愿回传 → 返回 payload
 * ```
 *
 * ## 关键：token 由后端注入配方，客户端不持有
 * 后端 `InjectPUToken` 会把已托管的 token 作为一条 `x-access-token` header 塞进配方
 * （`auth.from` 同时改成 `server`）。客户端**只管照 headers 发**，不读也不存 token。
 *
 * ## 未托管 token 时
 * 配方原样返回（`auth.from=client`），客户端没有 token 就取不到数据 ——
 * 此时应弹 i川农 登录窗（由调用方判断 [SecondClassSessionRepository.isHeld]）。
 */
class SecondClassCacheRepository(
    private val context: Context,
    private val api: SecondClassApi,
) {

    /** 取数结果。 */
    sealed interface Loaded {
        /** 有数据（命中缓存或刚抓到并回传成功）。 */
        data class Hit(val payload: JsonElement?, val fetchedAt: String?) : Loaded

        /** 未命中且无法自动取数（未托管 token / 取数失败）。 */
        data class Miss(val reason: String) : Loaded
    }

    /**
     * 读某个 dataType 的数据；miss 时照配方自动取数并回传。
     *
     * @param tokenHeld 调用方已知后端是否托管了 token。为 false 时不做注定失败的取数。
     */
    suspend fun load(
        dataType: SecondClassDataType,
        tokenHeld: Boolean,
        formFields: Map<String, String> = emptyMap(),
        skipSubmit: Boolean = false,
    ): Loaded = withContext(Dispatchers.IO) {
        val resp = runCatching { api.get(dataType) }.getOrNull()
            ?: return@withContext Loaded.Miss("读取二课缓存失败")

        if (!resp.isSuccessful) {
            return@withContext Loaded.Miss("读取二课缓存失败：HTTP ${resp.code()}")
        }
        val body = resp.body() ?: return@withContext Loaded.Miss("二课缓存响应为空")

        if (!body.isMiss()) {
            return@withContext Loaded.Hit(body.payload, body.fetchedAt)
        }

        // 未命中：没托管 token 就没法代取，交给调用方弹登录窗
        if (!tokenHeld) {
            return@withContext Loaded.Miss("需要先登录 i川农")
        }

        val recipe = body.recipe ?: return@withContext Loaded.Miss("后端未下发二课取数配方")
        val raw = runCatching { fetchByRecipe(recipe, formFields) }.getOrElse { e ->
            return@withContext Loaded.Miss(
                "二课取数失败：${e.message ?: e::class.simpleName ?: "网络异常"}",
            )
        }

        // 从上游响应里剥出业务对象（`content`），它就是要展示的 payload。
        val payload = runCatching { PuEnvelope.payloadOf(raw) }.getOrNull()
            ?: return@withContext Loaded.Miss("二课响应缺少业务数据")

        // 自愿回传：失败不影响本次展示（数据已在手上）；按 id 查询的端点不覆盖单键缓存
        if (!skipSubmit) {
            runCatching { submit(dataType, payload) }
        }

        // 直接用刚取到的数据，**不重读缓存**——
        // 刚拿到的一定是最新的，多读一次既慢又可能读到旧副本。
        Loaded.Hit(payload = payload, fetchedAt = null)
    }

    /** 直接按 recipeId 取配方并带参数请求（用于 actDetail 等按 id 查询的端点）。 */
    suspend fun fetchByRecipeId(
        recipeId: String,
        tokenHeld: Boolean,
        formFields: Map<String, String>,
    ): Loaded = withContext(Dispatchers.IO) {
        if (!tokenHeld) {
            return@withContext Loaded.Miss("需要先登录 i川农")
        }
        val resp = runCatching { api.recipe(recipeId) }.getOrNull()
            ?: return@withContext Loaded.Miss("获取二课配方失败")
        if (!resp.isSuccessful) {
            return@withContext Loaded.Miss("获取二课配方失败：HTTP ${resp.code()}")
        }
        val recipe = resp.body() ?: return@withContext Loaded.Miss("二课配方为空")
        val raw = runCatching { fetchByRecipe(recipe, formFields) }.getOrElse { e ->
            return@withContext Loaded.Miss(
                "二课取数失败：${e.message ?: e::class.simpleName ?: "网络异常"}",
            )
        }
        val payload = runCatching { PuEnvelope.payloadOf(raw) }.getOrNull()
            ?: return@withContext Loaded.Miss("二课响应缺少业务数据")
        Loaded.Hit(payload = payload, fetchedAt = null)
    }

    /** 照配方 POST 取数，返回原始 JSON 文本。 */
    private fun fetchByRecipe(
        recipe: SecondClassRecipeDto,
        formFields: Map<String, String> = emptyMap(),
    ): String {
        // 后端 2026-12-08 起直接下发完整 url，客户端不拼 host。
        val address = recipe.url?.takeIf { it.isNotBlank() }
            ?: error("配方缺少 url")

        val headers = recipe.headers.orEmpty().mapNotNull { h ->
            val name = h.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SecondClassRecipeFetcher.HeaderPair(name, h.value.orEmpty())
        }

        return SecondClassRecipeFetcher.fetch(
            address = address,
            method = recipe.method,
            contentType = recipe.contentType,
            headers = headers,
            formFields = formFields,
        )
    }

    /**
     * 自愿回传（形状见后端 `cacheSubmitHandler`：`{payload, schemaVersion}`）。
     *
     * ## 必须剥掉上游外壳
     * 二课平台返回 `{"code":"0","message":"成功","content":{...}}`，
     * 而后端 schema 要求 `payload` **直接是业务对象**（`{unitName,totalHours,...}`）。
     * 把整个上游响应当 payload 会多包一层 `content`，后端能存但客户端读出来解析不出字段
     * （2026-12-08 实测踩过：UI 一直空白）。
     *
     * 所以这里取 `content` 作为 payload；`code != "0"` 时视为取数失败，不回传。
     */
    /**
     * 自愿回传（形状见后端 `cacheSubmitHandler`：`{payload, schemaVersion}`）。
     *
     * [payload] 已经是剥掉上游外壳后的业务对象（见 [payloadOf]），
     * 这里只负责包成后端要的信封。
     */
    private suspend fun submit(
        dataType: SecondClassDataType,
        payload: kotlinx.serialization.json.JsonElement,
    ) {
        val body = buildString {
            append("{\"schemaVersion\":1,\"payload\":")
            append(payload.toString())
            append("}")
        }
        api.submit(dataType.wireValue, body.toRequestBody("application/json".toMediaType()))
    }

    companion object {
        fun from(context: Context): SecondClassCacheRepository =
            SecondClassCacheRepository(context.applicationContext, NetHolder.secondClass(context))
    }
}
