package com.nongyu.appplus.secondclass.data

import android.content.Context
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.profile.data.MeLocalCacheStore
import com.nongyu.appplus.secondclass.logic.SecondClassActivityParser
import com.nongyu.appplus.secondclass.model.SecondClassActivityDetail
import com.nongyu.appplus.secondclass.model.SecondClassActivityItem

/**
 * 个人「二课」子窗体数据源：读取我参与过的二课活动列表与活动详情（支持本地磁盘缓存回落）。
 */
class SecondClassActivityRepository(
    private val sessionRepo: SecondClassSessionRepository,
    private val cacheRepo: SecondClassCacheRepository,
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
                skipSubmit = true,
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

    companion object {
        fun from(context: Context): SecondClassActivityRepository {
            val app = context.applicationContext
            return SecondClassActivityRepository(
                sessionRepo = SecondClassSessionRepository(app),
                cacheRepo = SecondClassCacheRepository.from(app),
                localCache = MeLocalCacheStore(app),
            )
        }
    }
}
