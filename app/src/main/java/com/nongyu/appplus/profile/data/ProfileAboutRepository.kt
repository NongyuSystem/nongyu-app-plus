package com.nongyu.appplus.profile.data

import android.content.Context
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.AboutAgreementDto
import com.nongyu.appplus.net.model.AboutHistoryGroupDto
import com.nongyu.appplus.net.model.AboutHistoryItemDto
import com.nongyu.appplus.net.model.AboutHonorDto
import com.nongyu.appplus.net.model.ReleaseLatestDto
import com.nongyu.appplus.profile.logic.AboutContentLogic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class AboutRemoteSnapshot(
    val historyGroups: List<AboutHistoryGroupDto>,
    val honors: List<AboutHonorDto>,
    val contributors: List<AboutContentLogic.ContributorEntry>,
    val agreements: List<AboutAgreementDto>,
    val latestRelease: ReleaseLatestDto?,
)

/**
 * 「关于农屿」数据仓储：并发拉取 `/about/` 与 `/releases/android/latest`，
 * 并在离线或后端尚未录入种子数据时提供与仓库事实一致的兜底数据。
 */
class ProfileAboutRepository(private val context: Context) {

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences("nongyu_about_agreements", Context.MODE_PRIVATE)
    }

    suspend fun load(): AboutRemoteSnapshot = coroutineScope {
        val aboutApi = NetHolder.about(context)
        val releaseApi = NetHolder.release(context)

        val historyDef = async { runCatchingNonCancel { aboutApi.history(BuildConfig.APPLICATION_ID).body()?.groups } }
        val honorsDef = async { runCatchingNonCancel { aboutApi.honors().body()?.items } }
        val contribDef = async { runCatchingNonCancel { aboutApi.contributors().body()?.items } }
        val agreeDef = async { runCatchingNonCancel { aboutApi.agreements().body()?.items } }
        val releaseDef = async { runCatchingNonCancel { releaseApi.latest(BuildConfig.APPLICATION_ID).body() } }

        val history = historyDef.await()?.takeIf { it.isNotEmpty() } ?: fallbackHistoryGroups()
        val honors = honorsDef.await().orEmpty()
        val contributors = contribDef.await()
            ?.takeIf { it.isNotEmpty() }
            ?.map {
                AboutContentLogic.ContributorEntry(
                    id = it.id,
                    group = it.group,
                    avatarUrl = it.avatarUrl,
                    name = it.name,
                    role = it.role,
                    contribution = it.contribution.orEmpty(),
                )
            }
            ?: fallbackContributors()
        val agreements = agreeDef.await()?.takeIf { it.isNotEmpty() } ?: fallbackAgreements()

        AboutRemoteSnapshot(
            historyGroups = history,
            honors = honors,
            contributors = contributors,
            agreements = agreements,
            latestRelease = releaseDef.await(),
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

    private suspend fun <T> runCatchingNonCancel(block: suspend () -> T): T? = try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        null
    }

    private fun fallbackHistoryGroups(): List<AboutHistoryGroupDto> = listOf(
        AboutHistoryGroupDto(
            majorTitle = "v0.0.6x · 个人主页与地图生态",
            summary = "引入个人主页生长茎与马铃薯根系交互、MapEditor 校园矢量地图导航与时间尺对齐。",
            releasedAt = "2026-12",
            items = listOf(
                AboutHistoryItemDto(73L, "0.0.65test", "个人主页地下马铃薯根系", listOf("Catmull-Rom C1 平滑须根网与 40 颗块茎窝", "支持上下长图直接切换与白边按钮区分"), "2026-12-02", current = BuildConfig.VERSION_CODE == 73),
                AboutHistoryItemDto(72L, "0.0.64test", "个人主页生长茎与田野天气", listOf("开页生长茎与果实详情卡", "GPS 识别川农校区与昼夜切换"), "2026-12-01", current = BuildConfig.VERSION_CODE == 72),
                AboutHistoryItemDto(71L, "0.0.63test", "校园矢量地图导航", listOf("接入 MapEditor 矢量地图", "修复时间尺全局避让对齐"), "2026-11-26"),
                AboutHistoryItemDto(70L, "0.0.62test", "WebVPN 内嵌登录重构", listOf("校外免手动切页的纯 HTTP 换票流程"), "2026-11-20"),
            ),
        ),
        AboutHistoryGroupDto(
            majorTitle = "v0.0.5x · 课表时间尺与皮肤引擎",
            summary = "完成日/周课表时间条、动态底栏变形与本地皮肤资源通道。",
            releasedAt = "2026-11",
            items = listOf(
                AboutHistoryItemDto(66L, "0.0.58test", "更新课表与图标资源化", listOf("接入后端取数配方更新课表", "内置矢量图标回落机制"), "2026-11-16"),
                AboutHistoryItemDto(63L, "0.0.55test", "流水时间条与入场动画", listOf("水线倾斜与课表时间尺流体动画"), "2026-11-11"),
                AboutHistoryItemDto(57L, "0.0.49test", "滑动切周与日程添加", listOf("支持左右滑周、按天视图与自定义日程"), "2026-11-10"),
            ),
        ),
    )

    private fun fallbackContributors(): List<AboutContentLogic.ContributorEntry> = listOf(
        AboutContentLogic.ContributorEntry(
            id = 1L,
            group = AboutContentLogic.GROUP_IOT,
            avatarUrl = null,
            name = "yaoyifei",
            role = "全栈/主程",
            contribution = "主导 nongyu-app-plus 客户端架构、课表时间尺、WebVPN 接入、个人主页动效及后端核心网关开发。",
        ),
        AboutContentLogic.ContributorEntry(
            id = 2L,
            group = AboutContentLogic.GROUP_IOT,
            avatarUrl = null,
            name = "IOT 工作室成员",
            role = "后端/运维",
            contribution = "负责农屿服务端部署、教务抓取配方维护、版本发布仓库与接口测试保障。",
        ),
        AboutContentLogic.ContributorEntry(
            id = 3L,
            group = AboutContentLogic.GROUP_STUDENTS,
            avatarUrl = null,
            name = "川农内测同学",
            role = "测试/反馈",
            contribution = "提供雅安/成都/都江堰三校区真实课表样本、UI 细节打磨建议与真机兼容性反馈。",
        ),
    )

    private fun fallbackAgreements(): List<AboutAgreementDto> = listOf(
        AboutAgreementDto(
            key = "service_terms",
            title = "基础校园服务协议",
            kind = "required",
            version = "1",
            content = "农屿（Nongyu）为四川农业大学师生提供课表查询、校园地图与校内通知浏览服务。使用本应用即表示你理解教务数据来源于学校官方系统，本应用仅作本地缓存与便捷展示，不篡改任何教务原始记录。",
        ),
        AboutAgreementDto(
            key = "credential_security",
            title = "账号凭据本地加密说明",
            kind = "required",
            version = "1",
            content = "你的统一身份认证会话令牌仅保存在本机 Android Keystore 加密存储中，所有业务请求均经过 NY1 请求签名与加密通道校验。你可随时通过退出登录清除本地凭据。",
        ),
        AboutAgreementDto(
            key = "campus_weather_location",
            title = "校区定位与实况天气（可选）",
            kind = "optional",
            version = "1",
            content = "开启后，个人主页仅在本地通过坐标范围识别你当前所在的四川农业大学校区（雅安、成都温江或都江堰），向后端请求对应校区的实况天气用于背景展示，不会上传或留存你的精确经纬度轨迹。",
        ),
        AboutAgreementDto(
            key = "experience_diagnostics",
            title = "测试版体验反馈与诊断（可选）",
            kind = "optional",
            version = "1",
            content = "允许在测试版期间收集非个人身份相关的接口耗时与崩溃摘要，用于帮助 IOT 工作室定位课表解析异常并持续提升启动速度。",
        ),
    )
}
