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
import com.nongyu.appplus.profile.logic.InnovationScoreParser
import com.nongyu.appplus.profile.logic.MeSummaryParser
import com.nongyu.appplus.profile.logic.PersonalScoreParser
import com.nongyu.appplus.profile.logic.RankHtmlParser
import com.nongyu.appplus.profile.logic.ScoreHtmlParser
import com.nongyu.appplus.profile.model.InnovationScore
import com.nongyu.appplus.profile.model.ScoreItem
import com.nongyu.appplus.profile.model.ScoreRank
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
import kotlinx.serialization.json.putJsonObject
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
    /** 本地磁盘缓存（失败回落 + 秒显）。 */
    private val localCache: MeLocalCacheStore? = null,
) {
    /** 内存中已抓到的成绩，避免同一会话重复走 miss→抓取链路。 */
    private var fetchedScores: ScoreSummary? = null

    /** 已抓到的三种排名（按 dataType 分槽，互不干扰）。 */
    private val rankCache = HashMap<CacheDataType, ScoreRank>()

    /** 已抓到的个人成绩单条目。 */
    private var personalCache: List<ScoreItem>? = null

    /** 已抓到的课程明细（score / scoreValidCredit 各一个槽）。 */
    private val courseCache = HashMap<CacheDataType, ScoreSummary>()

    /** 已抓到的创新创业折算记录（实测本账号分值为空，但仍要缓存结果）。 */
    private var innovationCache: List<InnovationScore>? = null

    /** 读取本地磁盘缓存的成绩（不发网络请求）。 */
    fun cachedScores(): ScoreSummary? =
        localCache?.read(CacheDataType.SCORE.wireValue)
            ?.let { MeSummaryParser.parseScores(it, null) }

    /** 读取本地磁盘缓存的加权排名（不发网络请求）。 */
    fun cachedRank(dataType: CacheDataType): ScoreRank? =
        if (dataType !in RANK_TYPES) null
        else localCache?.read(dataType.wireValue)
            ?.let { MeSummaryParser.parseRank(it, null) }

    /** 读取本地磁盘缓存的二课学分（不发网络请求）。 */
    fun cachedSecondClassCredit(): SecondClassCreditSummary? =
        localCache?.read(SecondClassDataType.SECOND_CLASS_CREDIT.wireValue)
            ?.let { MeSummaryParser.parseSecondClassCredit(it, null) }

    /**
     * 成绩：读缓存；未命中则照配方抓取 + 回传；失败回落本地缓存。
     *
     * @return null 表示既无网络数据也无本地缓存
     */
    suspend fun scores(): ScoreSummary? {
        fetchedScores?.let { return it }
        val r = runCatching { cacheApi.get(CacheDataType.SCORE.wireValue) }.getOrNull()
            ?: return cachedScores()
        if (!r.isSuccessful) return cachedScores()
        val body = r.body() ?: return cachedScores()
        return when (val result = body.discriminate()) {
            is CacheResult.Hit -> {
                val parsed = MeSummaryParser.parseScores(result.envelope.payload, result.envelope.fetchedAt)
                if (parsed != null) {
                    localCache?.save(CacheDataType.SCORE.wireValue, result.envelope.payload)
                    fetchedScores = parsed
                }
                parsed ?: cachedScores()
            }

            is CacheResult.Miss -> fetchScoresByRecipe(result) ?: cachedScores()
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
        if (miss.needsWebVpnLogin()) {
            requestWebVpnIfNeeded(miss)
            return null
        }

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
        }.getOrElse { e ->
            requestWebVpnOnRedirectIfNeeded(miss.address, e)
            return null
        }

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
        localCache?.save(
            CacheDataType.SCORE.wireValue,
            kotlinx.serialization.json.Json.parseToJsonElement(buildScorePayload(parsed.items))
                .let { (it as? kotlinx.serialization.json.JsonObject)?.get("payload") },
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
     * 加权排名：读缓存 → miss 时照配方抓页面 → 解析 → 回传。
     *
     * 三种排名（有效必修 / 全部成绩 / 初修必修）共用这一条链路，
     * 差别全在 [dataType] 对应的后端配方与列名（见 [RankHtmlParser]）。
     *
     * @return null 表示无缓存且抓取失败；UI 显示「暂无」。
     */
    suspend fun rank(dataType: CacheDataType): ScoreRank? {
        if (dataType !in RANK_TYPES) return null
        rankCache[dataType]?.let { return it }

        val r = runCatching { cacheApi.get(dataType.wireValue) }.getOrNull()
            ?: return cachedRank(dataType)
        if (!r.isSuccessful) return cachedRank(dataType)
        val body = r.body() ?: return cachedRank(dataType)

        return when (val result = body.discriminate()) {
            is CacheResult.Hit -> {
                val rank = MeSummaryParser.parseRank(result.envelope.payload, result.envelope.fetchedAt)
                if (rank != null) {
                    localCache?.save(dataType.wireValue, result.envelope.payload)
                    rankCache[dataType] = rank
                }
                rank ?: cachedRank(dataType)
            }

            is CacheResult.Miss -> fetchRankByRecipe(dataType, result) ?: cachedRank(dataType)
        }
    }

    /** 照配方抓排名页 → 解析 → 回传。 */
    private suspend fun fetchRankByRecipe(
        dataType: CacheDataType,
        miss: CacheResult.Miss,
    ): ScoreRank? {
        if (miss.isServerFault() || !miss.hasRecipe()) return null
        if (miss.needsWebVpnLogin()) {
            requestWebVpnIfNeeded(miss)
            return null
        }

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
                RankHtmlParser.parse(html)
            }
        }.getOrElse { e ->
            requestWebVpnOnRedirectIfNeeded(miss.address, e)
            return null
        }

        val rank = parsed.rank ?: return null
        val rankPayloadJson = buildRankPayload(rank)
        localCache?.save(
            dataType.wireValue,
            kotlinx.serialization.json.Json.parseToJsonElement(rankPayloadJson)
                .let { (it as? kotlinx.serialization.json.JsonObject)?.get("payload") },
        )
        runCatching {
            cacheApi.submit(
                dataType.wireValue,
                rankPayloadJson.toRequestBody("application/json".toMediaType()),
            )
        }
        rankCache[dataType] = rank
        return rank
    }

    /**
     * 课程明细类 dataType（成绩表头都是同一种 18 列结构）。
     *
     * `score` / `scoreValidCredit` 两页**表头完全一致**（实测 2026-12-08），
     * 差别只在数据（后者只含「有效=是」的课程，25 门 vs 24 门），
     * 所以共用一个解析器 [ScoreHtmlParser]。
     *
     * `scoreInnovation`（创新创业折算）是 14 列的另一张表，
     * 不属于这个集合。
     */
    suspend fun courseDetails(dataType: CacheDataType): ScoreSummary? {
        if (dataType !in COURSE_DETAIL_TYPES) return null
        courseCache[dataType]?.let { return it }

        val r = runCatching { cacheApi.get(dataType.wireValue) }.getOrNull() ?: return null
        if (!r.isSuccessful) return null
        val body = r.body() ?: return null

        return when (val result = body.discriminate()) {
            is CacheResult.Hit -> {
                val summary = MeSummaryParser.parseScores(result.envelope.payload, result.envelope.fetchedAt)
                if (summary != null) courseCache[dataType] = summary
                summary
            }

            is CacheResult.Miss -> fetchCourseByRecipe(dataType, result)
        }
    }

    /** 照配方抓课程成绩页 → 解析 → 回传。 */
    private suspend fun fetchCourseByRecipe(
        dataType: CacheDataType,
        miss: CacheResult.Miss,
    ): ScoreSummary? {
        if (miss.isServerFault() || !miss.hasRecipe()) return null
        if (miss.needsWebVpnLogin()) {
            requestWebVpnIfNeeded(miss)
            return null
        }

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
        }.getOrElse { e ->
            requestWebVpnOnRedirectIfNeeded(miss.address, e)
            return null
        }

        if (!parsed.looksLikeScorePage || parsed.items.isEmpty()) return null

        runCatching {
            cacheApi.submit(
                dataType.wireValue,
                buildScorePayload(parsed.items).toRequestBody("application/json".toMediaType()),
            )
        }
        val summary = ScoreSummary(items = parsed.items, total = parsed.items.size)
        courseCache[dataType] = summary
        return summary
    }

    /**
     * 创新创业折算成绩：读缓存 → miss 时抓 `shsj_cj.asp` → 解析 → 回传。
     *
     * 与课程明细不同：这一页没有学分/绩点/学期，核心是「课程名称 + 分值」，
     * 且实测本账号分值与成绩都为空（尚未折算），所以不进 [COURSE_DETAIL_TYPES]。
     */
    suspend fun innovationScores(): List<InnovationScore> {
        innovationCache?.let { return it }

        val r = runCatching { cacheApi.get(CacheDataType.SCORE_INNOVATION.wireValue) }.getOrNull()
            ?: return emptyList()
        if (!r.isSuccessful) return emptyList()
        val body = r.body() ?: return emptyList()

        return when (val result = body.discriminate()) {
            is CacheResult.Hit -> {
                val items = MeSummaryParser.parseInnovation(result.envelope.payload)
                innovationCache = items
                items
            }

            is CacheResult.Miss -> fetchInnovationByRecipe(result)
        }
    }

    /** 照配方抓创新创业折算页 → 解析 → 回传。 */
    private suspend fun fetchInnovationByRecipe(miss: CacheResult.Miss): List<InnovationScore> {
        if (miss.isServerFault() || !miss.hasRecipe()) return emptyList()
        if (miss.needsWebVpnLogin()) {
            requestWebVpnIfNeeded(miss)
            return emptyList()
        }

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
                InnovationScoreParser.parse(html)
            }
        }.getOrNull() ?: return emptyList()

        if (!parsed.looksLikeInnovationPage || parsed.items.isEmpty()) return emptyList()

        runCatching {
            cacheApi.submit(
                CacheDataType.SCORE_INNOVATION.wireValue,
                buildInnovationPayload(parsed.items).toRequestBody("application/json".toMediaType()),
            )
        }
        innovationCache = parsed.items
        return parsed.items
    }

    /** 拼创新创业折算回传体（payload 数组，courseName 必填）。 */
    private fun buildInnovationPayload(items: List<InnovationScore>): String = buildJsonObject {
        put("schemaVersion", 1)
        put("success", true)
        putJsonArray("payload") {
            for (item in items) {
                addJsonObject {
                    put("courseName", item.courseName)
                    item.point?.let { put("point", it) }
                    item.score?.let { put("score", it) }
                    item.level?.let { put("level", it) }
                }
            }
        }
    }.toString()

    /**
     * 个人成绩单：读缓存 → miss 时抓页面 → 一行 12 格拆两条 → 回传。
     *
     * 与 [scores] 的差别：这一页没有学年学期列（成绩单是学籍级快照），
     * 且一行的左右两栏各是一条记录。
     */
    suspend fun personalScores(): List<ScoreItem> {
        personalCache?.let { return it }

        val r = runCatching { cacheApi.get(CacheDataType.SCORE_PERSONAL.wireValue) }.getOrNull()
            ?: return emptyList()
        if (!r.isSuccessful) return emptyList()
        val body = r.body() ?: return emptyList()

        return when (val result = body.discriminate()) {
            is CacheResult.Hit -> {
                val items = MeSummaryParser.parseScoreItems(result.envelope.payload)
                personalCache = items
                items
            }

            is CacheResult.Miss -> fetchPersonalByRecipe(result)
        }
    }

    /** 照配方抓成绩单页 → 两栏拆条 → 回传。 */
    private suspend fun fetchPersonalByRecipe(miss: CacheResult.Miss): List<ScoreItem> {
        if (miss.isServerFault() || !miss.hasRecipe()) return emptyList()
        if (miss.needsWebVpnLogin()) {
            requestWebVpnIfNeeded(miss)
            return emptyList()
        }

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
                PersonalScoreParser.parse(html)
            }
        }.getOrNull() ?: return emptyList()

        if (!parsed.looksLikeTranscript || parsed.items.isEmpty()) return emptyList()

        runCatching {
            cacheApi.submit(
                CacheDataType.SCORE_PERSONAL.wireValue,
                buildScorePayload(parsed.items).toRequestBody("application/json".toMediaType()),
            )
        }
        personalCache = parsed.items
        return parsed.items
    }

    /** 拼排名回传体（schema/rank*.json：payload 单对象）。 */
    private fun buildRankPayload(rank: ScoreRank): String = buildJsonObject {
        put("schemaVersion", 1)
        put("success", true)
        putJsonObject("payload") {
            rank.weightedScore?.let { put("weightedScore", it) }
            rank.majorRank?.let { put("majorRank", it) }
            rank.totalStudents?.let { put("totalStudents", it) }
            rank.studentNo?.let { put("studentNo", it) }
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
            is SecondClassCacheRepository.Loaded.Hit -> {
                val parsed = MeSummaryParser.parseSecondClassCredit(loaded.payload, loaded.fetchedAt)
                if (parsed != null) {
                    localCache?.save(SecondClassDataType.SECOND_CLASS_CREDIT.wireValue, loaded.payload)
                }
                parsed ?: cachedSecondClassCredit()
            }

            is SecondClassCacheRepository.Loaded.Miss -> cachedSecondClassCredit()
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

    /** WebVPN 配方返回 HTTP 302 跳转登录页时，说明后端持有的票已过期，调度 WebVPN 重新登录。 */
    private fun requestWebVpnOnRedirectIfNeeded(address: String?, error: Throwable) {
        if (address?.contains("webvpn", ignoreCase = true) == true &&
            error.message?.contains("HTTP 302") == true
        ) {
            com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler.request(
                com.nongyu.appplus.webvpn.model.WebVpnTrigger.TICKET_EXPIRED,
            )
        }
    }

    /** 缺网关票时请求调度 WebVPN 登录弹窗（复用 WebVpnDialogScheduler 的冷却/禁用闸门）。 */
    private fun requestWebVpnIfNeeded(miss: CacheResult.Miss) {
        val trigger = when (miss.webvpn?.code) {
            com.nongyu.appplus.net.core.ApiErrorCode.WEBVPN_TICKET_EXPIRED ->
                com.nongyu.appplus.webvpn.model.WebVpnTrigger.TICKET_EXPIRED

            else -> com.nongyu.appplus.webvpn.model.WebVpnTrigger.TICKET_MISSING
        }
        com.nongyu.appplus.webvpn.data.WebVpnDialogScheduler.request(trigger)
    }

    companion object {
        /**
         * 三个排名 dataType。
         *
         * `rank` 是既有类型（有效必修），另外两个是 2026-12-08 新增的扩展范围。
         * [rank] 只接受这三个，其它 dataType 直接返回 null——
         * 避免调用方误把 `score` 之类传进来当成排名。
         */
        val RANK_TYPES: Set<CacheDataType> = setOf(
            CacheDataType.RANK,
            CacheDataType.RANK_ALL,
            CacheDataType.RANK_FIRST_REQUIRED,
        )

        /**
         * 共用 18 列课程明细结构的 dataType。
         *
         * 实测两页表头逐字相同（序/姓名/班级/年级/课程/教师/课程性质/学分/记分/学期/
         * 成绩/绩点/成绩来源/有效/开课课程性质/综测课程性质/来源校区/成绩说明）。
         */
        val COURSE_DETAIL_TYPES: Set<CacheDataType> = setOf(
            CacheDataType.SCORE,
            CacheDataType.SCORE_VALID_CREDIT,
        )

        fun from(context: Context): MeSummaryRepository = MeSummaryRepository(
            cacheApi = NetHolder.cache(context),
            secondClassApi = NetHolder.secondClass(context),
            sessionRepo = SecondClassSessionRepository(context.applicationContext),
            secondClassCacheRepo = SecondClassCacheRepository.from(context),
            localCache = MeLocalCacheStore(context.applicationContext),
        )
    }
}
