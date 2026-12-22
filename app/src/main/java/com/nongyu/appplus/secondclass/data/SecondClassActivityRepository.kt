package com.nongyu.appplus.secondclass.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.api.FeedApi
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.profile.data.MeLocalCacheStore
import com.nongyu.appplus.secondclass.logic.SecondClassActivityParser
import com.nongyu.appplus.secondclass.model.SecondClassActivityContact
import com.nongyu.appplus.secondclass.model.SecondClassActivityDetail
import com.nongyu.appplus.secondclass.model.SecondClassActivityEval
import com.nongyu.appplus.secondclass.model.SecondClassActivityItem
import com.nongyu.appplus.secondclass.model.SecondClassActivityMember
import com.nongyu.appplus.secondclass.model.SecondClassActivityTrivia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 个人「二课」子窗体数据源：读取我参与过的二课活动列表与活动详情（支持本地磁盘缓存回落）。
 */
class SecondClassActivityRepository(
    private val sessionRepo: SecondClassSessionRepository,
    private val cacheRepo: SecondClassCacheRepository,
    private val feedApi: FeedApi,
    private val localCache: MeLocalCacheStore? = null,
) {
    sealed interface ListResult {
        data class Ok(val items: List<SecondClassActivityItem>) : ListResult
        data class EmptyOrError(val message: String) : ListResult
    }

    sealed interface DetailResult {
        data class Ok(val detail: SecondClassActivityDetail) : DetailResult
        data class Error(val message: String) : DetailResult
    }

    /**
     * 取活动的参与方式/联系方式（群号 / QQ / 手机 / 联系人 / 赋分）。
     *
     * ## 为什么走 feed 而不是 actDetail
     * `actDetail` 接口的 37 个字段里**没有**群号等——它们由后端从活动
     * description 正文提取后存在 feed 条目的 `payload` 里。
     * 所以按上游活动 id 调 `GET /feed/secondclass/activities/:sourceId` 取。
     *
     * ## 404 是正常态
     * 活动还没被抓进内容流、或已被软删 → 404。返回空对象，
     * UI 不显示「加群」按钮（**不显示**，不是置灰）。
     *
     * ## 不依赖 PU token
     * feed 是农屿自己的后端，不调 i川农。
     */
    suspend fun activityContact(actId: String): SecondClassActivityContact = withContext(Dispatchers.IO) {
        if (actId.isBlank()) return@withContext SecondClassActivityContact()
        val resp = runCatching { feedApi.secondclassActivityBySource(actId) }.getOrNull()
            ?: return@withContext SecondClassActivityContact()
        if (!resp.isSuccessful) {
            // 404（未进流/已软删）与其它失败都按「没有联系方式」处理
            return@withContext SecondClassActivityContact()
        }
        SecondClassActivityParser.parseContact(resp.body()?.payload)
    }

    /** 读取本地磁盘缓存的已参与活动列表（不发网络请求）。 */
    fun cachedMyActivities(): List<SecondClassActivityItem> =
        localCache?.read(SecondClassDataType.MY_ACT_LIST.wireValue)
            ?.let { SecondClassActivityParser.parseMyActList(it) }
            .orEmpty()

    suspend fun myActivities(page: Int = 1): ListResult {
        val tokenHeld = sessionRepo.isHeld()
        if (!tokenHeld) {
            PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
            val cached = if (page == 1) cachedMyActivities() else emptyList()
            return if (cached.isNotEmpty()) {
                ListResult.Ok(cached)
            } else {
                ListResult.EmptyOrError("请先登录 i川农 PU 账号")
            }
        }
        return when (
            val loaded = cacheRepo.load(
                dataType = SecondClassDataType.MY_ACT_LIST,
                tokenHeld = tokenHeld,
                formFields = mapOf("page" to page.toString()),
            )
        ) {
            is SecondClassCacheRepository.Loaded.Hit -> {
                val parsed = SecondClassActivityParser.parseMyActList(loaded.payload)
                if (page == 1 && parsed.isNotEmpty()) {
                    localCache?.save(SecondClassDataType.MY_ACT_LIST.wireValue, loaded.payload)
                }
                ListResult.Ok(parsed)
            }

            is SecondClassCacheRepository.Loaded.Miss -> {
                val cached = if (page == 1) cachedMyActivities() else emptyList()
                if (cached.isNotEmpty()) {
                    ListResult.Ok(cached)
                } else {
                    ListResult.EmptyOrError(loaded.reason)
                }
            }
        }
    }

    suspend fun activityDetail(actId: String): DetailResult {
        val tokenHeld = sessionRepo.isHeld()
        if (!tokenHeld) {
            PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
            return DetailResult.Error("请先登录 i川农 PU 账号")
        }
        return when (
            val loaded = cacheRepo.load(
                dataType = SecondClassDataType.ACT_DETAIL,
                tokenHeld = tokenHeld,
                formFields = mapOf("actId" to actId),
            )
        ) {
            is SecondClassCacheRepository.Loaded.Hit -> {
                val detail = SecondClassActivityParser.parseActDetail(loaded.payload)
                    ?: return DetailResult.Error("活动详情解析失败")
                DetailResult.Ok(detail)
            }

            is SecondClassCacheRepository.Loaded.Miss ->
                DetailResult.Error(loaded.reason)
        }
    }

    /**
     * 活动成员列表。
     *
     * 走正常缓存路径（`load` 带 `actId` 参数）：后端 2026-12-16 `fa2f4bc` 起
     * 缓存键按参数分键，不会再串到别的活动。
     */
    suspend fun activityMembers(actId: String): List<SecondClassActivityMember> =
        fetchActListByActId(
            actId = actId,
            dataType = SecondClassDataType.ACT_MEMBER_LIST,
        ) { payload -> SecondClassActivityParser.parseMemberList(payload) }

    /** 活动评价列表（同 [activityMembers]）。 */
    suspend fun activityEvals(actId: String): List<SecondClassActivityEval> =
        fetchActListByActId(
            actId = actId,
            dataType = SecondClassDataType.ACT_EVAL_LIST,
        ) { payload -> SecondClassActivityParser.parseEvalList(payload) }

    /** 活动花絮列表（同 [activityMembers]）。 */
    suspend fun activityTrivias(actId: String): List<SecondClassActivityTrivia> =
        fetchActListByActId(
            actId = actId,
            dataType = SecondClassDataType.ACT_TRIVIA_LIST,
        ) { payload -> SecondClassActivityParser.parseTriviaList(payload) }

    /**
     * 按 actId 取「活动下挂列表」的公共实现。
     *
     * 统一传 `actId` + `page`（配方里二者是必填/可选槽位，见后端 recipe.go），
     * 然后交给各自 parser。参数同时用于缓存读与回传（后端按参数分键）。
     */
    private suspend fun <T> fetchActListByActId(
        actId: String,
        dataType: SecondClassDataType,
        parse: (kotlinx.serialization.json.JsonElement?) -> List<T>,
    ): List<T> {
        if (actId.isBlank()) return emptyList()
        val tokenHeld = sessionRepo.isHeld()
        if (!tokenHeld) {
            PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN)
            return emptyList()
        }
        return when (
            val loaded = cacheRepo.load(
                dataType = dataType,
                tokenHeld = tokenHeld,
                formFields = mapOf("actId" to actId, "page" to "1"),
            )
        ) {
            is SecondClassCacheRepository.Loaded.Hit -> parse(loaded.payload)
            is SecondClassCacheRepository.Loaded.Miss -> emptyList()
        }
    }

    companion object {
        fun from(context: Context): SecondClassActivityRepository {
            val app = context.applicationContext
            return SecondClassActivityRepository(
                sessionRepo = SecondClassSessionRepository(app),
                cacheRepo = SecondClassCacheRepository.from(app),
                feedApi = NetHolder.feed(app),
                localCache = MeLocalCacheStore(app),
            )
        }
    }
}
