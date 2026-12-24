package com.nongyu.appplus.net

import android.content.Context
import com.nongyu.appplus.net.api.ApiKeyApi
import com.nongyu.appplus.net.api.AnnouncementApi
import com.nongyu.appplus.net.api.CacheApi
import com.nongyu.appplus.net.api.ClassroomApi
import com.nongyu.appplus.net.api.SchoolApi
import com.nongyu.appplus.net.api.IdentityApi
import com.nongyu.appplus.net.api.PresenceApi
import com.nongyu.appplus.net.api.SecondClassApi
import com.nongyu.appplus.net.api.SecondClassSessionApi
import com.nongyu.appplus.net.api.WebVpnApi
import com.nongyu.appplus.net.auth.AuthTokenProvider
import com.nongyu.appplus.net.auth.DefaultSessionInvalidListener
import com.nongyu.appplus.net.auth.MinimalSessionStore
import com.nongyu.appplus.net.auth.SessionStore
import com.nongyu.appplus.net.auth.SessionInvalidListener
import com.nongyu.appplus.net.profile.MinimalProfileStore
import com.nongyu.appplus.net.profile.ProfileStore
import com.nongyu.appplus.net.api.http.AndroidLogger
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.net.api.http.OkHttpFactory
import com.nongyu.appplus.net.sign.AppRequestSigner
import com.nongyu.appplus.net.model.NetJson
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/**
 * 网络层惰性装配点（规格 §2.4）。
 *
 * ## ⚠️ 三条守卫（违反会破坏 ADR-0006）
 *
 * **1. 禁止在 Composable / Activity / `onCreate` 路径上访问 [api]。**
 * `docs/adr/0006-冷启动只读本地皮肤包不碰网络.md` 明写「冷启动只读本地、绝不碰网络」。
 * 当前启动路径是 `MainActivity.onCreate` → `enableEdgeToEdge()` → `FileSkinSource.resolve()`
 * → `setContent`，**没有任何网络入口**。本类是 `by lazy`，所以只要没人访问就不会构造 ——
 * 但「没人访问」这件事必须由调用方守住。
 *
 * **2. 首次访问会阻塞调用线程。**
 * `by lazy` 默认 `SYNCHRONIZED` 模式。它不做网络 IO（只构造 OkHttpClient / Retrofit），
 * 但**会话存储的 Keystore 初始化是磁盘 + IPC**。所以 `MinimalSessionStore` 自己也是惰性的
 * （构造只存 context，首次读写才真正打开）。即便如此，也**不要在主线程首次访问本类**。
 *
 * **3. 将来接入「启动时恢复会话」或「皮肤包下载器」时，必须在首帧之后。**
 * ADR-0006 的约束是对整条启动路径的，不只是皮肤。
 *
 * ## 一期构造范围
 * [NongyuGateWay] 只持有 [IdentityApi]；[SchoolApi] / [PresenceApi] 只定义接口、不构造实例
 * （属「客户端直连学校」的独立平面，out of scope）。
 *
 * **例外**：[CacheApi]（回传缓存 3 条路由）已纳入一期，由 [cache] 单独暴露，
 * 与 [api] 共享同一个 Retrofit / OkHttp 连接池。见规格 §3.6。
 */
object NetHolder {

    @Volatile
    private var initialized: NongyuGateWay? = null

    /** 共享的 Retrofit 实例，`api()` 与 `cache()` 复用它（避免重复建 OkHttp 连接池）。 */
    @Volatile
    private var retrofitRef: Retrofit? = null

    /**
     * 共享的 OkHttpClient（票 #120）：由 [buildRetrofit] 构造时留存，供 Coil 显式复用。
     * 这样头像请求走同一套签名 / 401 统一处理 / 日志脱敏，不自建 client。
     */
    @Volatile
    private var okHttpClientRef: OkHttpClient? = null

    /** 会话存储（票 #90）：同一实例供 token 来源、失效分流、启动校验共用，避免第二套真源。 */
    @Volatile
    private var sessionStoreRef: SessionStore? = null

    /** 失效分流（票 #90）：启动校验判会话结束时复用它清凭证。 */
    @Volatile
    private var sessionInvalidListenerRef: DefaultSessionInvalidListener? = null

    /** 会话存储：构造只存 context，惰性打开（守卫 2）。 */
    fun sessionStore(context: Context): SessionStore =
        sessionStoreRef ?: synchronized(this) {
            sessionStoreRef ?: MinimalSessionStore(context.applicationContext, AndroidLogger)
                .also { sessionStoreRef = it }
        }

    /**
     * 画像存储（票 #112 / ADR-0011）：与 [sessionStore] 同风格的惰性 getter。
     *
     * **不进 [NongyuGateWay] 的门面方法清单**：页面/装配点从此处拿缓存，
     * 门面只在 `me()` / `login()` 成功时顺手写入。
     * 只存画像，不存凭证 —— 凭证真源仍是 [sessionStore]。
     */
    @Volatile
    private var profileStoreRef: ProfileStore? = null

    fun profileStore(context: Context): ProfileStore =
        profileStoreRef ?: synchronized(this) {
            profileStoreRef ?: MinimalProfileStore(context.applicationContext, AndroidLogger)
                .also { profileStoreRef = it }
        }

    /**
     * UI 侧「会话失效」回调注入点（票 #90）。
     *
     * 由 UI 层（MainActivity）注入，依赖方向 UI → net，net 层不 import UI。
     * [DefaultSessionInvalidListener] 的 `onCleared` 会调用它，使**业务请求 401 兜底**
     * 也能驱动根节点回登录中心（规格 #89 / US3）。
     */
    @Volatile
    private var onSessionInvalidUi: (() -> Unit)? = null

    fun setOnSessionInvalidUi(callback: (() -> Unit)?) {
        onSessionInvalidUi = callback
    }

    /** 失效分流：与 [sessionStore] 同一实例。 */
    fun sessionInvalidListener(context: Context): SessionInvalidListener =
        sessionInvalidListenerRef ?: synchronized(this) {
            sessionInvalidListenerRef ?: DefaultSessionInvalidListener(
                sessionStore(context),
                AndroidLogger,
                onCleared = { onSessionInvalidUi?.invoke() },
            ).also { sessionInvalidListenerRef = it }
        }

    /**
     * 身份域门面。**首次访问才装配**。
     *
     * @param context 用来建会话存储。传 `applicationContext`，不要传 Activity（防泄漏）。
     */
    fun api(context: Context): NongyuGateWay =
        initialized ?: synchronized(this) {
            initialized ?: build(context.applicationContext).also { initialized = it }
        }

    /**
     * 回传缓存接口（规格 §3.6）。**独立入口，不并入 [NongyuGateWay]**。
     *
     * 与 [api] 共享同一个 [Retrofit] / OkHttp 连接池；若 [api] 已装配，这里不再重复构建。
     * 三条路由都需要 Bearer，无票时由 `AuthInterceptor` 本地短路。
     *
     * @param context 首次装配时用；已装配时可传任意 context（不会用到）。
     */
    fun cache(context: Context): CacheApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(CacheApi::class.java)
    }

    /**
     * WebVPN 网关票接口（规格 §3「WebVPN 网关票」）。**独立入口，不并入 [NongyuGateWay]**。
     *
     * 与 [cache] / [api] 共享同一个 [Retrofit] / OkHttp 连接池，天然带上 NY1 签名与
     * Bearer（后端 `requireUserID` 只认中间件身份）。四条路由都由
     * `webvpn/data/WebVpnSessionRepository` 与未来的代取调用方消费。
     *
     * 装配仍是惰性的：本方法只在**首次被调用时**才建 client，而调用方（弹窗提交票）
     * 只发生在登录 / 用户手动操作之后，不在冷启动路径上 —— 不违反 ADR-0006。
     */
    fun webVpn(context: Context): WebVpnApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(WebVpnApi::class.java)
    }

    /**
     * i川农（PU）token 托管接口（客户端契约；后端端点待实现）。
     *
     * 与 [webVpn] 同构：共享同一个 Retrofit / OkHttp 连接池，天然带 Bearer。
     * 装配惰性——只在首次提交 token 时建 client，不在冷启动路径上（ADR-0006）。
     */
    fun secondClassSession(context: Context): SecondClassSessionApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(SecondClassSessionApi::class.java)
    }

    /**
     * 帖子/评价域（后端 `internal/content/post/`）。
     *
     * 查询评价（`teacher-course`）需要 Bearer；发表评价也需要。
     * 与 [api] / [cache] 共享同一个 Retrofit 与拦截器。
     */
    fun posts(context: Context): com.nongyu.appplus.net.api.PostApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.PostApi::class.java)
    }

    /**
     * 账号设备、绑定邮箱、改密、冻结/注销等直接身份接口（共享同一 Retrofit 与拦截器）。
     */
    fun identity(context: Context): IdentityApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(IdentityApi::class.java)
    }

    /**
     * 供扩展 flavor（如独立包）按接口类型创建 Retrofit 服务，共享同一连接池与签名/鉴权拦截器。
     */
    fun <T> createService(context: Context, serviceClass: Class<T>): T {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(serviceClass)
    }

    /**
     * 教室楼栋与导航（后端 `internal/classroom/`，2026-11-23 新增）。
     *
     * 三条查询都是**匿名可读**（后端 `RegisterPublic`），所以这个入口不要求已登录。
     */
    fun classroom(context: Context): ClassroomApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(ClassroomApi::class.java)
    }

    /**
     * 校区天气查询（后端 `internal/extras/weather/`，2026-12-01 新增）。
     *
     * **需 Bearer**（后端挂在 sessionGroup），与 [api] / [cache] 共享同一个 Retrofit
     * 与拦截器，401 由既有失效分流统一处理。独立入口，不并入 [NongyuGateWay]。
     * 惰性装配：首次调用才建 client，不在冷启动路径上。
     */
    fun weather(context: Context): com.nongyu.appplus.net.api.WeatherApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.WeatherApi::class.java)
    }

    /**
     * 高德密钥池（后端 `internal/apikey/`）。**需 Bearer**。
     *
     * ⚠️ 返回的是明文 Key，调用方**不要落盘、不要打日志**。
     */
    fun apiKeys(context: Context): ApiKeyApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(ApiKeyApi::class.java)
    }

    /**
     * 二课缓存与配方（后端 `internal/school/secondclass/`，2026-11-23 接入）。
     *
     * 四条路由都需 Bearer。与 [cache]（jiaowu）**形状不同**，见 [SecondClassApi]。
     */
    fun secondClass(context: Context): SecondClassApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(SecondClassApi::class.java)
    }

    /**
     * 课程学习平台（EOL 任务板，后端 `internal/school/tasks/`）。需 Bearer。
     */
    fun tasks(context: Context): com.nongyu.appplus.net.api.TasksApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.TasksApi::class.java)
    }

    /**
     * 农屿元宇宙房间 HTTP 接口（后端 `internal/metaverse/handler.go`）。需 Bearer。
     */
    fun metaverse(context: Context): com.nongyu.appplus.net.api.MetaverseApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.MetaverseApi::class.java)
    }

    /**
     * 学工「回校签到」（后端 `internal/school/xsgz/signin_handler.go`）。需 Bearer。
     */
    fun signTask(context: Context): com.nongyu.appplus.net.api.SignTaskApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.SignTaskApi::class.java)
    }

    /**
     * 学工「文件查询」（只读，后端 `school/xsgz/file-query/`）。需 Bearer。
     */
    fun xsgzFileQuery(context: Context): com.nongyu.appplus.net.api.XsgzFileQueryApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.XsgzFileQueryApi::class.java)
    }

    /**
     * 学工「请假申请」（后端 `school/xsgz/leave/`）。需 Bearer。
     */
    fun xsgzLeave(context: Context): com.nongyu.appplus.net.api.XsgzLeaveApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.XsgzLeaveApi::class.java)
    }

    /**
     * 学工「校外住宿（走读）」（后端 `school/xsgz/day-boarder/`）。需 Bearer。
     */
    fun xsgzDayBoarder(context: Context): com.nongyu.appplus.net.api.XsgzDayBoarderApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.XsgzDayBoarderApi::class.java)
    }

    /**
     * 「关于农屿」只读接口（后端 `internal/extras/about/`）。需 Bearer。
     */
    fun about(context: Context): com.nongyu.appplus.net.api.AboutApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.AboutApi::class.java)
    }

    /**
     * 应用发布与检查更新（后端 `internal/release/`）。需 Bearer。
     */
    fun release(context: Context): com.nongyu.appplus.net.api.ReleaseApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.ReleaseApi::class.java)
    }

    /**
     * 校内信息公告（票 #114，后端 `internal/content/announcement/`）。
     *
     * 三条路由都需 Bearer，与 [api] / [cache] 共享同一个 Retrofit 与拦截器，
     * 401 由既有失效分流统一处理。**独立入口，不并入 [NongyuGateWay]** 门面方法清单。
     * `data:null` 是「当前没有生效公告」的正常空态，由调用方按空态处理，不是错误。
     */
    fun announcements(context: Context): AnnouncementApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(AnnouncementApi::class.java)
    }

    /**
     * 校内网站清单（school 能力域第 1 步，契约先定、后端待提供）。
     *
     * 需 Bearer，与 [api] / [cache] 共享同一个 Retrofit 与拦截器。
     * 后端路由 `GET /school/sites` 尚未提供，调用会得到 404，由
     * `school/data/SchoolSiteRepository` 回退占位清单 —— 本 getter 只负责装配接口。
     * 惰性装配：首次调用才建 client，不在冷启动路径上。
     */
    fun schoolSites(context: Context): com.nongyu.appplus.net.api.SchoolSiteApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.SchoolSiteApi::class.java)
    }

    /**
     * 发布产物只读下载接口（后端 `internal/extras/publish/`）。
     *
     * 需 Bearer，与 [api] / [cache] 共享同一个 Retrofit 与拦截器。
     */
    fun publish(context: Context): com.nongyu.appplus.net.api.PublishApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.PublishApi::class.java)
    }

    /**
     * 统一内容流接口（后端 `internal/content/feed/`）。需 Bearer。
     */
    fun feed(context: Context): com.nongyu.appplus.net.api.FeedApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.FeedApi::class.java)
    }

    /** `GET /messages` 等站内信端点（需 Bearer）。 */
    fun messages(context: Context): com.nongyu.appplus.net.api.MessageApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.MessageApi::class.java)
    }

    /** `GET /friends`、`GET /chat/conversations` 等社交与群聊端点（需 Bearer）。 */
    fun social(context: Context): com.nongyu.appplus.net.api.SocialApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.net.api.SocialApi::class.java)
    }

    /** `GET /guides/{key}`、`POST /guides/{key}/seen` 指导覆盖层端点（需 Bearer）。 */
    fun guide(context: Context): com.nongyu.appplus.guide.data.GuideApi {
        val r = retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }
        return r.create(com.nongyu.appplus.guide.data.GuideApi::class.java)
    }

    /**
     * UI 侧「网关票失效/缺失」回调注入点（WebVPN 登录弹窗）。
     *
     * 与 [setOnSessionInvalidUi] 同构：**UI → net 注入**，net 层不 import webvpn。
     * 生产装配把 `(code, status)` 转交给 `webvpn/logic/WebVpnErrorClassifier`
     * 判定要不要弹窗，再由 `WebVpnDialogScheduler` 投递请求。
     */
    @Volatile
    private var onWebVpnTicketRequired: ((code: String?, status: Int) -> Unit)? = null

    fun setOnWebVpnTicketRequired(callback: ((code: String?, status: Int) -> Unit)?) {
        onWebVpnTicketRequired = callback
    }

    /** 仅供测试：注入一个预构造的实例，绕过 Keystore 与网络装配。 */
    internal fun overrideForTest(api: NongyuGateWay?) {
        synchronized(this) { initialized = api }
    }

    /** 测试用：读取当前是否已装配（验证惰性）。 */
    internal fun isInitialized(): Boolean = initialized != null

    private fun build(context: Context): NongyuGateWay {
        val retrofit = buildRetrofit(context).also { retrofitRef = it }
        return NongyuGateWay(
            identity = retrofit.create(IdentityApi::class.java),
            presence = retrofit.create(PresenceApi::class.java),
            baseUrl = retrofit.baseUrl().toString(),
            profileStore = profileStore(context),
            logger = AndroidLogger,
        )
    }

    /**
     * 供图片加载器（Coil）显式复用的 HTTP 客户端（票 #120）。
     *
     * 必须与业务请求走同一个 [OkHttpFactory] 客户端 —— 否则头像请求会绕过 NY1 签名、
     * 401 统一处理与日志脱敏。首次调用会触发网络层装配（惰性，不违反 ADR-0006
     * 冷启动守卫：本 getter 只在开页动画收尾帧真正要显示头像时才被调用）。
     */
    fun sharedOkHttpClient(context: Context): OkHttpClient {
        okHttpClientRef?.let { return it }
        synchronized(this) {
            okHttpClientRef?.let { return it }
            // 若 Retrofit 已装配，直接从它取 client；否则走一次完整装配（会同时留存 client）。
            val client = retrofitRef?.callFactory() as? OkHttpClient
                ?: buildRetrofit(context.applicationContext).callFactory() as? OkHttpClient
                ?: throw IllegalStateException("OkHttpClient 未装配")
            okHttpClientRef = client
            return client
        }
    }

    /**
     * 取得共享的 Retrofit 实例（**不暴露任何具体业务接口**）。
     *
     * 用途：让不出现在 main 里的接口（如 admin 源集的管理端 API）
     * 也能复用同一套 OkHttp / 拦截器 / NY1 签名，而不必在 main 增加对它们的引用。
     *
     * 惰性装配：首次调用才建 client。调用方必须保证不在冷启动路径上（ADR-0006）。
     */
    fun retrofitFor(context: Context): Retrofit =
        retrofitRef ?: synchronized(this) {
            retrofitRef ?: buildRetrofit(context.applicationContext).also { retrofitRef = it }
        }

    /** 构造 Retrofit —— 唯一一处装配 OkHttp 客户端与转换器。 */
    private fun buildRetrofit(context: Context): Retrofit {
        // 1) 会话存储 / 失效分流：与启动校验共用同一实例（票 #90）
        val store: SessionStore = sessionStore(context)
        val sessionInvalidListener = sessionInvalidListener(context)

        // 2) token 来源：读会话存储（票 #90 起，接真实登录）
        val tokenProvider = defaultTokenProvider(store)

        // 3) baseUrl 规范化（空串会在这里抛带明确文案的异常，不静默失败）
        val baseUrl = com.nongyu.appplus.net.core.UrlBuilder.normalize(NetConfig.BASE_URL).toHttpUrl()

        // 4) OkHttp：超时 + retryOnConnectionFailure(false) + 三个拦截器
        //    日志开关按变体分流。
        //    backendOrigin = 后端源：AuthInterceptor / AppSignInterceptor 只对同源请求
        //    挂 Authorization 与 NY1 签名，外部图片/第三方地址原样透传（避免凭据外泄）。
        val client: OkHttpClient = OkHttpFactory.build(
            tokenProvider = tokenProvider,
            sessionInvalidListener = sessionInvalidListener,
            loggingEnabled = netLoggingEnabled(),
            logger = AndroidLogger,
            requestSigner = AppRequestSigner.fromBase64(
                BuildConfig.APP_SIGNING_KEY_ID,
                BuildConfig.APP_SIGNING_KEY_B64,
            ),
            // 把 401/409 的码转交 UI 侧判定「要不要弹 WebVPN 登录窗」。
            // 抓的是注入瞬间的引用：回调本身由 UI 侧常驻单例承载，不会失效。
            webVpnTicketRequired = { code, status -> onWebVpnTicketRequired?.invoke(code, status) },
            // 校内/校外判定头：唯一开启点（其它调用点默认 false）。
            campusNetworkEnabled = true,
            // 全部后端请求统一在 OkHttp 层做 429 退避、遮板与升级放行。
            backendResponseHandling = true,
            backendOrigin = baseUrl,
        )

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(NetJson.converterFactory())
            .build()
    }

    /**
     * 构造带独立 Token 提供方的 Retrofit（供独立 scope 会话使用，不干扰主 App 会话）。
     */
    fun buildScopedRetrofit(
        tokenProvider: () -> String?,
        onSessionInvalid: () -> Unit = {},
    ): Retrofit {
        val baseUrl = com.nongyu.appplus.net.core.UrlBuilder.normalize(NetConfig.BASE_URL).toHttpUrl()
        val client: OkHttpClient = OkHttpFactory.build(
            tokenProvider = AuthTokenProvider { tokenProvider() },
            sessionInvalidListener = SessionInvalidListener { onSessionInvalid() },
            loggingEnabled = netLoggingEnabled(),
            logger = AndroidLogger,
            requestSigner = AppRequestSigner.fromBase64(
                BuildConfig.APP_SIGNING_KEY_ID,
                BuildConfig.APP_SIGNING_KEY_B64,
            ),
            webVpnTicketRequired = { code, status -> onWebVpnTicketRequired?.invoke(code, status) },
            campusNetworkEnabled = true,
            backendOrigin = baseUrl,
        )
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(NetJson.converterFactory())
            .build()
    }
}
