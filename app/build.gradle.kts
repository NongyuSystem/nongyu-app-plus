plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // 票 #48 实测：AGP 9 内置 Kotlin 下按目录 alias 声明即可，不需要 buildscript classpath。
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.nongyu.appplus"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.nongyu.appplus"
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        targetSdk = 36
        // 每次打包都必须递增 versionCode / versionName，并 commit + push 到 GitHub。
        // v45：表头周次两行微调（第一行缩小到 8.5sp、两行间距 3dp）。
        // 底部避让改为让 Shell 直接上报底栏占位高度（不再做坐标换算）。
        // versionCode 必须大于已发布的 46，否则手机无法覆盖安装。
        //
        // v70 → v71：地点导航接入校园矢量地图（MapEditor，无高德 SDK）；
        // 标注 JSON 收敛为带版本号的 MapDoc 文档；导航窗改上/中/下三段；
        // 修地图 viewport 用写死屏幕尺寸导致的不居中与拖动跳位；
        // 修时间尺因全局 systemBars 避让而整体偏下（改用同一坐标系）。
        // v71 → v72：个人主页生长茎与果实、底栏动态高度详情卡、田野天气背景（GPS 校区 + 皮肤覆盖）。
        // v72 → v73：第10步-个人主页上滑地下马铃薯须根系、成窝块茎与功能土豆按钮。
        // v74 → v75(hotfix)：设置子页改为在右侧内容区切换（与「关于农屿」一致），不再弹独立子窗体。
        // v75 → v76：二课详情「添加到日程」按钮放大 + 多色渐变；列表/详情卡片放大过渡动画。
        // v76 → v77：接通二课回灌（探索页 refresh 配方抓取提交 + cache_miss 票据回灌 actList/actDetail）。
        // v77 → v78：活动设置页（报名提醒/临近阈值/日程联动/默认排序/记住筛选/个性化广告/用户画像）、
        // 立刻刷新二课、活动问题反馈、设置相关跳转；设置单选项改为「当前值 + 下拉」。
        // v78 → v80：夜间主题（NongyuColors.Dark 色板 + 跟随系统/开/关三态夜间模式）；
        // 探索页头部/地图底色/黑白动效发帖按钮；指导覆盖层（guide）骨架与契约。
        // v81 → v82：修复问题反馈带日志发送 415（附件端点 text/plain 白名单放行，
        // 日志走 .txt 附件、正文只放反馈元信息）；二课详情跳转 QQ 补包可见性声明。
        // v83 → v84：后端请求统一走 OkHttp 拦截器做普通重试/429 退避/遮板/WS 升级放行，
        // ApiCall 收敛为单次结果分类，清理重复错误 DTO。
        // v84 → v85：补齐可实现的设置项与课表/二课设置；接入 HDiffPatch 增量 APK 更新（libhpatchz.so）。
        // v87 → v88：「我的帖子」卡片可点进帖子详情（页面编解码与测试）；「关于农屿」协议正文展示。
        // v88 → v89：基于远端最新（多级评论 DTO/扁平化、浏览器策略等）合并帖子详情页。
        // v89 → v90：评教改为原生表单子页直连 POST pjsave.asp、支持深链、右上角一键评优与同步发课程评价贴。
        // v90 → v91：接入学工回校签到（周点名）、文件查询（PDF预览）、请假申请（日期时间选择器）与校外住宿（走读）。
        // v93 → v94：帖子详情页对齐最新 HTML 原型（真实照片、B 站式评论区、举报弹层、底部常驻互动栏）、
        // 评论独立页与多级回复展开/收起；探索页未改动。
        // v94 → v95：帖子详情改为上下文底栏（ProvideCustomBottomBar 原地变形为互动栏，不再隐藏底栏）；
        // 帖子附件补齐 attachmentUrls 为空时按 attachments 拼地址；发帖人头像接入 /identity/me/nongyu
        // （仅本人非匿名帖）。
        // v95 → v96：课程学习平台（EOL 任务板）客户端按配方抓取课程与任务、解析并回传同步，
        // 支持标记已读/忽略、截止时间与同步时间本地格式化、WebVPN 未登录引导与学务「平台任务」待提交计数修正。
        // v96 → v97：修复课表表头第 1 周日期在 weekOfTerm 钳制后固定停在 9/14 的问题，
        // 表头改为从开学日期正推，改开学日期全链路生效。
        // v97 → v98：thisWeek / showingThisWeek / totalWeeks 与切周上限 maxWeek 对齐，
        // 修复考试日程周次 >16 时「今天」高亮错日（12/30 显示 12/23）。
        versionCode = 108
        versionName = "0.0.100test"

        // 调试期兜底 token（票 #43 Q5=A / 规格 §2.3）。
        // 默认空串：设了才有值，避免把真实 token 写进仓库。
        // 用法：./gradlew :app:assembleDebug -PdevToken=<你的 token>
        //      或写入 ~/.gradle/gradle.properties 的 devToken=（不进仓库）
        //
        // ⚠️ 这里放在 defaultConfig（两个变体都注入）而**不是** debug{}，原因是：
        // DefaultTokenProvider.kt 已合并进 src/main 单一真源，主代码会引用该符号；
        // 若 release 变体没有它，assembleRelease 会直接编译失败。
        // release 侧注入空串 —— 即使 BuildConfig.DEBUG 分支被改坏也拿不到真实 token。
        buildConfigField(
            "String",
            "DEV_TOKEN",
            "\"${providers.gradleProperty("devToken").orNull ?: ""}\"",
        )
        // 请求签名密钥。默认是与后端 .env.example 对齐的开发密钥，不是生产秘密。
        // 轮换：./gradlew -PappSigningKeyId=v2 -PappSigningKey=<base64url>
        val appSigningKeyId = providers.gradleProperty("appSigningKeyId").orNull ?: "dev"
        val appSigningKey = providers.gradleProperty("appSigningKey").orNull
            ?: "bm9uZ3l1LWRldi1hcHAtc2lnbi1rZXktdjEtMzJiISE"
        buildConfigField("String", "APP_SIGNING_KEY_ID", "\"$appSigningKeyId\"")
        buildConfigField("String", "APP_SIGNING_KEY_B64", "\"$appSigningKey\"")
        // debug 后端地址。**必须为本地后端**（维护者 2026-12-27 明确要求）：
        // 默认 `http://127.0.0.1:3000/`，配 `adb reverse tcp:3000 tcp:3000` 联调；
        // 模拟器实例 reverse 不通时用 `-PdebugBaseUrl=http://10.0.2.2:3000/` 覆盖。
        // 禁止把 debug 默认地址改成公网测试后端 —— 那会让本机联调打到远端，
        // 掩盖本地后端问题、污染远端数据，且 debug 与 release 的 Redis 数据不再隔离。
        // 末尾斜杠是 Retrofit 硬要求。
        val debugBaseUrl = providers.gradleProperty("debugBaseUrl").orNull
            ?: "http://127.0.0.1:3000/"
        buildConfigField("String", "DEBUG_BASE_URL", "\"$debugBaseUrl\"")
    }

    // ── 变体：普通包 / 管理端补丁包 ────────────────────────────────
    //
    // 维护者要求：管理端只作为「补丁包」存在——打上它才有管理员入口，
    // 不打就是普通用户包。用 productFlavor 而不是 sourceSet，因为：
    //   1. 版本号必须不同（管理端 9.9.9admin），flavor 能按变体分别设 versionName；
    //   2. 两个包要能同时产出（assembleRelease / assembleAdminRelease）；
    //   3. BuildConfig 开关（BUILD_HAS_ADMIN）让 main 源集能判断，不必复制 UI 代码。
    flavorDimensions += "edition"
    productFlavors {
        create("user") {
            dimension = "edition"
            // 普通包：不带管理员入口
            buildConfigField("boolean", "BUILD_HAS_ADMIN", "false")
        }
        create("admin") {
            dimension = "edition"
            // 管理端补丁包：出现管理员入口，版本号独立
            applicationIdSuffix = ".admin"
            versionCode = 999
            versionName = "9.9.9admin"
            buildConfigField("boolean", "BUILD_HAS_ADMIN", "true")
        }
    }

    // 发布签名：CI 通过环境变量注入固定 keystore（GitHub Secrets 的 base64 在 runner 上解码）。
    // 本机没有这些环境变量时退回 Android debug keystore（仅本地开发；不能用于对外发布，
    // 因为每台机器的 debug keystore 指纹不同，会导致「安装包签名不一致」无法覆盖升级）。
    val releaseKeystoreFile = System.getenv("RELEASE_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
    if (releaseKeystoreFile != null) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseKeystoreFile)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD").orEmpty()
                keyAlias = System.getenv("RELEASE_KEY_ALIAS").orEmpty()
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD").orEmpty()
            }
        }
    }

    buildTypes {
        debug {
            // 调试包保持不收缩，保证断点/栈可读
            isMinifyEnabled = false
        }
        release {
            // 发布物形态是第一性能杠杆（ADR-0007）：探针实测 debug 冷启动 1164.0ms
            // vs release 384.5ms（3.03 倍），APK 10.4MB vs 804KB（13.3 倍）。
            // 因此 release 必须真的开启 R8 + 资源收缩，否则「发布包」等同于 debug 包。
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // 有固定发布 keystore 时优先用它；否则本机开发回退 debug 签名。
            // 同一 applicationId 的更新必须使用同一指纹签名，否则安装器报签名不一致。
            signingConfig = if (releaseKeystoreFile != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // 皮肤包要判定 minAppVersion（ADR-0003：判定权在客户端），
        // 启动路径上需要读到当前 versionCode，故开启 BuildConfig。
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    // 系统冷启动画面主题化（票 #55 / Q2=A 最小改动）
    implementation(libs.androidx.core.splashscreen)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    debugImplementation(libs.androidx.compose.ui.tooling)

    // --- 网络层（票 #48 spike 实测通过）---
    // Retrofit 3.0.0 的 POM 自带 okhttp 4.12.0，这里的 4.12.1 显式覆盖它。
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    // coroutines 显式声明：实测本工程本就解析到 1.9.0，钉死后零抬升、零体积增量。
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    // debug 请求日志。与 okhttp 严格同版本；release 侧 level=NONE（隔源集装配见 net/http）。
    implementation(libs.okhttp.logging.interceptor)
    // 最小会话存储（Keystore + AES）。引入由维护者 2026-11-09 拍板，
    // 见 docs/specs/网络层.md §10.4；会拖 tink-android:1.8.0。
    // DataStore：令牌密文的落盘层（票 #43/#44 后续；EncryptedSharedPreferences 已弃用）
    implementation(libs.androidx.datastore.preferences)

    // FCM 推送（配合 app/google-services.json）
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // 原生 3D 引擎预埋（Google Filament：后续用于首页 3D 浮岛与元宇宙星球渲染）
    implementation(libs.filament.android)
    implementation(libs.filament.utils.android)
    implementation(libs.gltfio.android)

    // 二维码生成/识别 + CameraX 实时扫码
    implementation(libs.zxing.core)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    testImplementation(libs.junit)
    // MockWebServer：假服务端，纯 JVM 可跑（不编译 Android 运行时）。
    // testImplementation 不进 runtime classpath，R8 看不到，不会污染 release。
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)

    // instrumented 测试：加密存储要真实 Keystore，只能在设备上验。
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
