package com.nongyu.appplus

import android.os.Bundle
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.nongyu.appplus.login.session.LoginSessionHolder
import com.nongyu.appplus.login.session.SessionStartupVerifier
import com.nongyu.appplus.login.model.VerificationResult
import com.nongyu.appplus.net.CampusNetworkProbe
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.NetStartupProbe
import com.nongyu.appplus.net.push.FcmTokenStore
import com.nongyu.appplus.webvpn.data.WebVpnErrorDispatcher
import com.nongyu.appplus.skin.FileSkinSource
import com.nongyu.appplus.design.NongyuAppPlusTheme

/**
 * 应用唯一入口 Activity。
 *
 * 骨架阶段只负责挂载 Compose 根节点，不承载业务逻辑；
 * 后续路由、依赖注入等能力均在 [NongyuApp] 内部扩展。
 *
 * ## 皮肤在哪儿解析（ADR-0006，重要）
 *
 * 皮肤在 [setContent] **之前**同步解析完，然后把结果作为 `colors` 传进主题。
 * 这样做的原因只有一条：**不允许首帧后跳色**。
 *
 * 如果改成「先渲染默认色板、异步加载后再换」，用户会看到一次颜色跳变
 * （`staticCompositionLocalOf` 换值还会触发整块 content 重组）。而先解析再渲染，
 * 首帧就是最终色板，观感稳定。
 *
 * 代价是启动路径上多了一次**本地磁盘读**（读指针小文件 + 可能的包清单）。
 * 这个代价是 ADR-0006 明确接受的；它**绝不包含网络**：
 * 换肤数据的网络刷新必须放在首帧之后，由下载器负责写盘，下次启动才生效。
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 系统启动画面主题化（票 #55）。官方硬要求：必须在 super.onCreate() 之前调用。
        // 不设 setKeepOnScreenCondition —— 皮肤解析本就在首帧前同步完成（ADR-0006）。
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 键盘不许推动整页（维护者要求「只用输入框上移」）。
        // 必须在 super.onCreate + enableEdgeToEdge 之后设：这两步都会重算窗口 flag，
        // 只写在 AndroidManifest 里会被覆盖（实测键盘弹出时整页仍上移 63px）。
        // 真正的「输入条上移」由 MainShell 里底栏的 imePadding() 负责。
        window.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED,
        )

        // 同步解析皮肤：只读本地，不碰网络（ADR-0006）。
        // 任何异常都在 FileSkinSource 内部被兜住并回落内置默认，这里不需要 try/catch。
        val skin = FileSkinSource(
            context = applicationContext,
            appVersionCode = BuildConfig.VERSION_CODE,
        )
        val resolution = skin.resolve()

        // 票 #90：会话失效时（含业务请求 401 兜底）驱动根节点回登录中心。
        // UI → net 注入，net 层不反向依赖 UI。
        NetHolder.setOnSessionInvalidUi {
            LoginSessionHolder.onVerified(VerificationResult.SESSION_ENDED)
        }

        // 票 #90：首帧前用会话存储判定落地去向（只读本地，不碰网络，ADR-0006）。
        // 同一 SessionStore 实例由 NetHolder 持有，供 token 来源 / 失效分流 / 校验复用。
        LoginSessionHolder.initialize(NetHolder.sessionStore(applicationContext))

        val settingsSnapshot = com.nongyu.appplus.settings.data.SettingsStore(applicationContext).read()
        // 夜间模式设置灌入全局 holder：主题挂在根层，靠它响应设置变化。
        com.nongyu.appplus.settings.data.NightModeHolder.set(settingsSnapshot.nightMode)
        // 课表背景图配置灌入 holder（本地文件路径 + 遮罩透明度）。
        com.nongyu.appplus.timetable.data.TimetableBackgroundHolder.initialize(applicationContext)
        // 统一「完全禁止 WebVPN」设置与弹窗自动调度闸门（冷启动首帧前同步）
        com.nongyu.appplus.webvpn.data.WebVpnConsentStore.setDisabledBySettings(settingsSnapshot.disableWebVpn)

        // 开学日期：首帧前从设置持久化灌入课表 SSOT（只读本地，不碰网络）。
        // 否则首帧周次会先按默认锚点算一遍再跳变（用户看到周次闪一下）。
        com.nongyu.appplus.timetable.data.TermStartHolder.initialize(
            settingsSnapshot.termStartEpochDay.let { epoch ->
                if (epoch == 0L) {
                    com.nongyu.appplus.timetable.data.DEFAULT_TERM_START
                } else {
                    java.time.LocalDate.ofEpochDay(epoch)
                }
            },
        )

        // WebVPN：后端票缺失/失效（409/401）时驱动顶层登录弹窗。
        // 与上面会话失效回调用同一套「UI → net 注入」做法：只存函数引用，
        // 不装配网络、不发请求（ADR-0006 安全）。判定与闸门都在 webvpn/ 侧。
        NetHolder.setOnWebVpnTicketRequired(WebVpnErrorDispatcher::dispatch)

        setContent {
            // 夜间三态（跟随系统/开/关）+ 系统深色 → 是否用暗色色板
            val nightModeSetting by com.nongyu.appplus.settings.data.NightModeHolder.mode
            val systemInDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkTheme = com.nongyu.appplus.settings.logic.NightModeLogic.isDark(
                mode = nightModeSetting,
                systemInDark = systemInDark,
            )
            val destination = LoginSessionHolder.state.value.destination
            androidx.compose.runtime.LaunchedEffect(destination) {
                androidx.compose.runtime.withFrameNanos { }
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    com.nongyu.appplus.timetable.data.CourseCache(applicationContext).refreshWidgets()
                }
            }
            NongyuAppPlusTheme(
                colors = resolution.palette(),
                nightMode = darkTheme,
                source = skin,
                resolution = resolution,
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                ) {
                    NongyuApp()
                    com.nongyu.appplus.design.GlobalNetworkOverlay()
                }
            }
        }

        // 首帧之后打一次健康探针（**不违反 ADR-0006**）。
        //
        // 为什么需要它：没有从入口点可达的网络调用时，R8 会把 okhttp3 / retrofit2 /
        // kotlinx.serialization 整条链删光（mapping.txt 保留 0 个类），
        // 「R8 需要什么 keep」与真机验收都无从验证。见 docs/specs/网络层-N6-实施记录.md §3。
        //
        // 为什么安全：schedule() 内部用 Choreographer.postFrameCallback 等首帧，
        // 再切到协程里发请求；失败只记日志，绝不影响可用性。
        NetStartupProbe.schedule(owner = this, context = applicationContext)
        FcmTokenStore.refreshToken(applicationContext)

        // 票 #90：首帧之后打一次 GET /identity/me 做事后纠正（同样不延长开屏）。
        // 401 会话结束 → 走既有失效分流清凭证并切回登录中心；其余乐观放行、零提示。
        SessionStartupVerifier.schedule(owner = this, context = applicationContext)

        // 校内 / 校外判定：首帧之后探测一次教务域名可达性，并把结果上报 POST /school/presence。
        // 同时注册网络变化监听，覆盖「走进校园 / 切换 Wi-Fi」等场景。
        //
        // 为什么安全：schedule() 内部 Choreographer 等首帧 → 后台线程探测；
        // 探测失败保持 Unknown（不发 X-Nongyu-Campus-Network 头，后端用默认值），
        // 任何异常只记日志，绝不影响首帧去向或可用性（ADR-0006）。
        CampusNetworkProbe.schedule(owner = this, context = applicationContext)

        // 启动时在首帧后异步检查一次应用版本更新（「关于农屿」页不再单独请求）。
        com.nongyu.appplus.net.AppUpdateChecker.schedule(owner = this, context = applicationContext)

        // 票 #53 的皮肤自动更新**已按维护者要求移除**（2026-11-16）：
        // 冷启动不再自动拉皮肤目录，改为手动触发
        // （`SkinUpdateScheduler.requestManualUpdate(...)`，由将来的设置页/检查更新按钮调用）。
        // 这样启动路径上**一个皮肤网络入口都没有**，比 ADR-0006 的要求更保守。

        // 深链：nongyu://page/<页面 path>。首帧后再处理，避免打断开屏动画。
        dispatchDeepLink(intent)
    }

    /**
     * 前台时收到深链（singleTask/singleTop 下复用实例）。
     *
     * 与 [onCreate] 共用 [dispatchDeepLink]，两处行为一致。
     */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchDeepLink(intent)
    }

    /**
     * 解析并派发 `nongyu://` 深链。
     *
     * 解析全部走纯逻辑的 [com.nongyu.appplus.shell.model.DeepLinkParser]：
     * - 斜杠/冒号两种写法等价；
     * - 无法识别的页面**不猜**，只记一条日志并忽略；
     * - 页面标识来自 SSOT（[com.nongyu.appplus.shell.model.PageCodec]），与内部跳转同一套。
     */
    private fun dispatchDeepLink(intent: android.content.Intent?) {
        val data = intent?.data ?: return
        if (!data.scheme.equals(com.nongyu.appplus.shell.model.DeepLinkParser.SCHEME, true)) return

        val normalized = com.nongyu.appplus.shell.model.DeepLinkParser.toPagePath(data.toString())
        val page = com.nongyu.appplus.shell.model.DeepLinkParser.parse(data.toString())
        android.util.Log.i(
            "NongyuDeepLink",
            "uri=$data normalized=$normalized page=${page?.path ?: "unrecognized"}",
        )
        if (page == null) return

        // 首帧之后派发，避免影响开屏去向
        window.decorView.post {
            com.nongyu.appplus.shell.state.PageNavigator.navigateTo(page.path)
        }
    }
}
