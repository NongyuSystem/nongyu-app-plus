package com.nongyu.appplus.profile.data

import android.content.Context
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.AboutAgreementDto
import com.nongyu.appplus.net.model.AboutHistoryGroupDto
import com.nongyu.appplus.net.model.AboutHonorDto
import com.nongyu.appplus.profile.logic.AboutContentLogic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class AboutRemoteSnapshot(
    val historyGroups: List<AboutHistoryGroupDto>,
    val honors: List<AboutHonorDto>,
    val contributors: List<AboutContentLogic.ContributorEntry>,
    val agreements: List<AboutAgreementDto>,
    val loadError: String? = null,
)

/**
 * 「关于农屿」数据仓储：并发拉取 `/about/` 四条只读接口；
 * 不再检测应用版本更新（版本检查统一由启动时 `AppUpdateChecker` 执行）。
 */
class ProfileAboutRepository(private val context: Context) {

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences("nongyu_about_agreements", Context.MODE_PRIVATE)
    }

    suspend fun load(): AboutRemoteSnapshot = coroutineScope {
        val aboutApi = NetHolder.about(context)

        val historyDef = async { runCatchingNonCancel { aboutApi.history(BuildConfig.APPLICATION_ID) } }
        val honorsDef = async { runCatchingNonCancel { aboutApi.honors() } }
        val contribDef = async { runCatchingNonCancel { aboutApi.contributors() } }
        val agreeDef = async { runCatchingNonCancel { aboutApi.agreements() } }

        val historyRes = historyDef.await()
        val honorsRes = honorsDef.await()
        val contribRes = contribDef.await()
        val agreeRes = agreeDef.await()

        val firstError = listOfNotNull(
            historyRes.errorOrNull("版本历史"),
            honorsRes.errorOrNull("农屿荣誉"),
            contribRes.errorOrNull("开发人员"),
            agreeRes.errorOrNull("用户协议"),
        ).firstOrNull()

        val groups = historyRes.bodyOrNull()?.groups.orEmpty()
        val currentHistory = groups.asSequence().flatMap { it.items.asSequence() }.firstOrNull { it.current }
        if (currentHistory != null) {
            val lines = buildList {
                if (currentHistory.title.isNotBlank()) add(currentHistory.title)
                currentHistory.notes.filter { it.isNotBlank() }.forEach { add("• $it") }
            }
            com.nongyu.appplus.net.AppUpdateChecker.currentVersionNotes.value = lines.joinToString("\n").ifBlank { null }
        }

        AboutRemoteSnapshot(
            historyGroups = groups,
            honors = honorsRes.bodyOrNull()?.items.orEmpty(),
            contributors = contribRes.bodyOrNull()?.items.orEmpty().map {
                AboutContentLogic.ContributorEntry(
                    id = it.id,
                    group = it.group,
                    avatarUrl = it.avatarUrl,
                    name = it.name,
                    role = it.role,
                    contribution = it.contribution.orEmpty(),
                )
            },
            agreements = agreeRes.bodyOrNull()?.items.orEmpty(),
            loadError = firstError,
        )
    }

    fun isAgreementAccepted(agreement: AboutAgreementDto): Boolean {
        if (AboutContentLogic.isRequiredAgreement(agreement.kind)) return true
        val storageKey = AboutContentLogic.agreementStorageKey(agreement.key, agreement.version)
        return prefs.getBoolean(storageKey, false)
    }

    fun setAgreementAccepted(agreement: AboutAgreementDto, accepted: Boolean) {
        if (AboutContentLogic.isRequiredAgreement(agreement.kind)) return
        val storageKey = AboutContentLogic.agreementStorageKey(agreement.key, agreement.version)
        prefs.edit().putBoolean(storageKey, accepted).apply()
    }

    private sealed interface CallOutcome<out T> {
        data class Ok<T>(val body: T?) : CallOutcome<T>
        data class Err(val message: String) : CallOutcome<Nothing>
    }

    private fun <T> CallOutcome<T>.bodyOrNull(): T? = (this as? CallOutcome.Ok)?.body
    private fun <T> CallOutcome<T>.errorOrNull(label: String): String? =
        (this as? CallOutcome.Err)?.let { "$label：${it.message}" }

    private suspend fun <T> runCatchingNonCancel(block: suspend () -> retrofit2.Response<T>): CallOutcome<T> = try {
        val resp = block()
        if (resp.isSuccessful) {
            CallOutcome.Ok(resp.body())
        } else {
            CallOutcome.Err("HTTP ${resp.code()}")
        }
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        CallOutcome.Err(t.message ?: "网络连接失败")
    }
}
