package com.nongyu.appplus.profile.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.api.CacheApi
import com.nongyu.appplus.net.api.SecondClassApi
import com.nongyu.appplus.net.api.get
import com.nongyu.appplus.net.model.CacheDataType
import com.nongyu.appplus.net.model.CacheResult
import com.nongyu.appplus.net.model.SecondClassDataType
import com.nongyu.appplus.profile.logic.MeSummaryParser
import com.nongyu.appplus.profile.model.ScoreSummary
import com.nongyu.appplus.profile.model.SecondClassCreditSummary

/**
 * 「我」页两个数据组件的读取（成绩 / 二课分）。
 *
 * ## 为什么未命中不是错误
 * 这两个端点都是「读缓存」：还没抓取过时后端回 `cache_miss`（200），
 * 这是**正常态**，UI 显示「暂无数据」即可，不当失败、不发请求报错。
 *
 * ## 形状错误也不报错
 * payload 是 `JsonElement` 原样透传；[MeSummaryParser] 在形状不符时返回 null，
 * 本类将其转成 null —— 组件显示「暂无数据」，不让「我」页崩掉。
 */
class MeSummaryRepository(
    private val cacheApi: CacheApi,
    private val secondClassApi: SecondClassApi,
) {

    /** 成绩缓存。null = 未命中或形状不符。 */
    suspend fun scores(): ScoreSummary? {
        val r = runCatching { cacheApi.get(CacheDataType.SCORE.wireValue) }.getOrNull()
            ?: return null
        if (!r.isSuccessful) return null
        val hit = r.body()?.discriminate() as? CacheResult.Hit ?: return null
        return MeSummaryParser.parseScores(hit.envelope.payload, hit.envelope.fetchedAt)
    }

    /** 二课学分缓存。null = 未命中或形状不符。 */
    suspend fun secondClassCredit(): SecondClassCreditSummary? {
        val r = runCatching {
            secondClassApi.get(SecondClassDataType.SECOND_CLASS_CREDIT.wireValue)
        }.getOrNull() ?: return null
        if (!r.isSuccessful) return null
        val body = r.body() ?: return null
        if (body.isMiss()) return null
        return MeSummaryParser.parseSecondClassCredit(body.payload, body.fetchedAt)
    }

    companion object {
        fun from(context: Context): MeSummaryRepository = MeSummaryRepository(
            cacheApi = NetHolder.cache(context),
            secondClassApi = NetHolder.secondClass(context),
        )
    }
}
