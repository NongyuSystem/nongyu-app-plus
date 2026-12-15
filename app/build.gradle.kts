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
        versionCode = 82
        versionName = "0.0.74test"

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
        // debug 后端地址。默认走 adb reverse（127.0.0.1:3000）；
        // 模拟器实例 reverse 不通时用 -PdebugBaseUrl=http://10.0.2.2:3000/ 覆盖。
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
            // 尚未上架应用商店，沿用 debug 签名，让 release 包可以直接装到测试设备上验证；
            // 将来上架时改为读取 keystore.properties（勿把密钥写入仓库）。
            signingConfig = signingConfigs.getByName("debug")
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
