package com.nongyu.appplus.profile.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.api.CacheApi
import com.nongyu.appplus.net.api.SecondClassApi
import com.nongyu.appplus.net.api.get
import com.nongyu.appplus.net.core.RecipeFetcher
import com.nongyu.appplus.net.model.CacheDataType
import com.nongyu.appplus.net.model.CacheResult
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.profile.logic.MeSummaryParser
import com.nongyu.appplus.profile.logic.ScoreHtmlParser
import com.nongyu.appplus.profile.model.ScoreItem
import com.nongyu.appplus.profile.model.ScoreSummary
import com.nongyu.appplus.profile.model.ReportCardSummary
import com.nongyu.appplus.profile.model.SecondClassCreditSummary
import com.nongyu.appplus.secondclass.data.PuLoginDialogScheduler
import com.nongyu.appplus.secondclass.data.PuLoginTrigger
import com.nongyu.appplus.secondclass.data.SecondClassCacheRepository
import com.nongyu.appplus.secondclass.data.SecondClassSessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 「我」页两个数据组件的读取（成绩 / 二课分）。
 *
 * ## 成绩：完整三级回落（照课表 CourseRepository）
 * ① 缓存命中 → 直接解析；
 * ② `cache_miss` → 照后端配方抓教务 HTML → [ScoreHtmlParser] 解析 → POST 回传 → 返回；
 * 抓到的同时落一份到本地内存，避免同一页面重复抓。
 *
 * ## 二课：只读缓存 + 缺 token 时弹登录
 * 二课直连需 PU 平台 `x-access-token`，token 由**后端托管**（客户端不持有）。
 * 未命中时若后端也没托管 token，投递 i川农 登录弹窗；已托管则静默返回 null。
 *
 * ## 形状错误也不报错
 * payload 是 `JsonElement` 原样透传；[MeSummaryParser] 形状不符返回 null，
 * 组件显示占位，不让「我」页崩掉。
 */
class MeSummaryRepository(
    private val cacheApi: CacheApi,
    private val secondClassApi: SecondClassApi,
    /** PU token 托管状态查询（判断要不要弹登录窗）。 */
    private val sessionRepo: SecondClassSessionRepository,
    /** 二课三级回落取数（照配方 POST + 回传）。 */
    private val secondClassCacheRepo: SecondClassCacheRepository,
) {
    /** 内存中已抓到的成绩，避免同一会话重复走 miss→抓取链路。 */
    private var fetchedScores: ScoreSummary? = null

    /**
     * 成绩：读缓存；未命中则照配方抓取 + 回传。
     *
     * @return null 表示既无缓存、也无法抓取（缺配方/缺票/解析失败）
     */
    suspend fun scores(): ScoreSummary? {
        fetchedScores?.let { return it }
        val r = runCatching { cacheApi.get(CacheDataType.SCORE.wireValue) }.getOrNull()
            ?: return null
        if (!r.isSuccessful) return null
        val body = r.body() ?: return null
        return when (val result = body.discriminate()) {
            is CacheResult.Hit ->
                MeSummaryParser.parseScores(result.envelope.payload, result.envelope.fetchedAt)
                    .also { fetchedScores = it }

            is CacheResult.Miss -> fetchScoresByRecipe(result)
        }
    }

    /**
     * 照后端下发的配方抓教务成绩页 → 解析 → 回传。
     *
     * 地址/方法/Cookie 全由 [CacheResult.Miss] 给，客户端不写死任何教务细节。
     * 裸 OkHttp 同步调用，必须切 IO 线程（否则 NetworkOnMainThreadException）。
     */
    private suspend fun fetchScoresByRecipe(miss: CacheResult.Miss): ScoreSummary? {
        if (miss.isServerFault() || !miss.hasRecipe()) return null
        if (miss.needsWebVpnLogin()) return null // 缺网关票：由课表等其它入口引导登录，这里不弹窗

        val parsed = runCatching {
            withContext(Dispatchers.IO) {
                val html = RecipeFetcher.fetch(
                    address = miss.address,
                    method = miss.method,
                    cookies = miss.cookies.mapNotNull { c ->
                        val name = c.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        RecipeFetcher.CookiePair(name, c.value.orEmpty())
                    },
                )
                ScoreHtmlParser.parse(html)
            }
        }.getOrNull() ?: return null

        if (!parsed.looksLikeScorePage || parsed.items.isEmpty()) return null

        // 回传后端：形状见 schema/score.json（payload 数组 + schemaVersion）。
        runCatching {
            cacheApi.submit(
                CacheDataType.SCORE.wireValue,
                buildScorePayload(parsed.items).toRequestBody("application/json".toMediaType()),
            )
        }

        val summary = ScoreSummary(
            items = parsed.items,
            total = parsed.items.size,
        )
        fetchedScores = summary
        return summary
    }

    /** 拼成绩回传体（schema/score.json：payload 数组，每项 courseName+score 必填）。 */
    private fun buildScorePayload(items: List<ScoreItem>): String = buildJsonObject {
        put("schemaVersion", 1)
        put("success", true)
        putJsonArray("payload") {
            for (item in items) {
                addJsonObject {
                    put("courseName", item.courseName)
                    put("score", item.score)
                    item.credit?.let { put("credit", it) }
                    item.gradePoint?.let { put("gradePoint", it) }
                    item.term?.let { put("term", it) }
                    item.courseType?.let { put("courseType", it) }
                }
            }
        }
    }.toString()

    /**
     * 二课学分：三级回落（照课表形态，协议不同）。
     *
     * ```
     * ① 读缓存命中 → 直接解析
     * ② cache_miss + 后端已托管 token → 照配方 POST 取数 → 自愿回传 → 解析
     * ③ 未托管 token → 弹 i川农 登录窗，返回 null
     * ```
     *
     * token 由后端保管并注入配方 headers，客户端不持有也不存储。
     */
    suspend fun secondClassCredit(): SecondClassCreditSummary? {
        val tokenHeld = sessionRepo.isHeld()
        if (!tokenHeld) {
            // 没凭据就弹登录窗（已弹过会被调度器闸门挡住，不会叠加）
            PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
        }
        return when (
            val loaded = secondClassCacheRepo.load(SecondClassDataType.SECOND_CLASS_CREDIT, tokenHeld)
        ) {
            is SecondClassCacheRepository.Loaded.Hit ->
                MeSummaryParser.parseSecondClassCredit(loaded.payload, loaded.fetchedAt)

            is SecondClassCacheRepository.Loaded.Miss -> null
        }
    }

    /**
     * 综测成绩单：二课 `myReportCard`，综测总分在 `payload.totalScore`。
     *
     * 与二课学分共用同一套三级回落与 token 托管判断。
     */
    suspend fun reportCard(): ReportCardSummary? {
        val tokenHeld = sessionRepo.isHeld()
        if (!tokenHeld) {
            PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
        }
        return when (
            val loaded = secondClassCacheRepo.load(SecondClassDataType.REPORT_CARD, tokenHeld)
        ) {
            is SecondClassCacheRepository.Loaded.Hit ->
                MeSummaryParser.parseReportCard(loaded.payload, loaded.fetchedAt)

            is SecondClassCacheRepository.Loaded.Miss -> null
        }
    }

    companion object {
        fun from(context: Context): MeSummaryRepository = MeSummaryRepository(
            cacheApi = NetHolder.cache(context),
            secondClassApi = NetHolder.secondClass(context),
            sessionRepo = SecondClassSessionRepository(context.applicationContext),
            secondClassCacheRepo = SecondClassCacheRepository.from(context),
        )
    }
}
