package com.nongyu.appplus.secondclass.logic

/**
 * i川农（PU）登录请求的**契约插槽**（纯 Kotlin，无 Android 依赖）。
 *
 * ## 为什么是插槽而不是直接实现
 * `POST https://jk.sicau.edu.cn/login/v1.0.0/snoLogin` 的请求参数已确认
 * （`sid` / `loginName` / `password`，form-urlencoded），但**成功响应里 token 的
 * 精确字段名尚未确认**（APK 产物里 `LoginRespVO` 字段缺失，后端文档标注待 HITL）。
 * 按仓库契约纪律，不能猜字段名去实现——猜错是静默失败。
 *
 * 因此把「发请求 + 从响应里取 token」收敛到本接口，等抓包样例到位后
 * 只需提供一个实现（`PuLoginApi`），UI / 调度器 / 托管仓储都不用改。
 *
 * ## 实现方必须遵守
 * - **绝不打印 password / token**，日志只写动作与错误码；
 * - 失败返回 [Result.failure] 带**业务化**文案（供 UI 直接展示）；
 * - 不在此处做任何持久化（token 由 `SecondClassSessionRepository` 交后端保管）。
 */
interface PuLoginGateway {

    /** 登录结果。 */
    sealed interface Result {
        /** 登录成功，[token] 是 PU 平台的 `x-access-token` 值。 */
        data class Success(val token: String) : Result

        /** 登录失败，[message] 是可直接展示给用户的文案。 */
        data class Failure(val message: String) : Result
    }

    /**
     * 用学号 + 密码登录 i川农，拿 `x-access-token`。
     *
     * @param loginName 学号（PU 的 `loginName`）
     * @param password  密码（PU 平台密码，**不要记录**）
     */
    suspend fun login(loginName: String, password: String): Result
}

/**
 * 登录参数与站点常量（纯 Kotlin）。
 *
 * ## sid 取值说明
 * `sid` 是 PU 平台的学校标识。当前用 i川农 APK `build.properties` 里的
 * `sid=3074421`（维护者 2026-12-08 拍板先用此值）。若抓包证明不是它，
 * 改这一处即可——调用方不持有该常量。
 */
object PuLoginContract {

    /** PU 平台 API 根地址（公网 HTTPS 直连，不走 WebVPN 编码）。 */
    const val BASE_URL: String = "https://jk.sicau.edu.cn:443/"

    /**
     * 登录端点路径（相对 [BASE_URL]）。
     *
     * ⚠️ 带 `/user/` 前缀——不是 `login/v1.0.0/snoLogin`。
     * 契约来源：`nongyu-tool-second/core/login/index.ts` 与 2026-08-15 实网验证。
     */
    const val LOGIN_PATH: String = "user/login/v1.0.0/snoLogin"

    /**
     * 学校标识（川农固定值）。
     *
     * **不用猜**：`getSchoolList` 无需登录即可查到，四川农业大学 =
     * `f1c97a0e81c24e98adb1ebdadca0699b`（实测拿到「四川农业大学 / SCNYDX」）。
     */
    const val SID: String = "f1c97a0e81c24e98adb1ebdadca0699b"

    /** 鉴权 header 名。 */
    const val TOKEN_HEADER: String = "x-access-token"

    /** 表单字段名（已由 DEX 静态确认）。 */
    const val FIELD_SID: String = "sid"
    const val FIELD_LOGIN_NAME: String = "loginName"
    const val FIELD_PASSWORD: String = "password"

    /**
     * 成功码。**是字符串 `"0"`，不是整数 0**——用整数比较会一直失败。
     *
     * 注意登录走 `retrofit2.Call`，外层是 `String code` + `content`；
     * 与 Rx 侧 `BaseResponse`（`int code` + `data`）不是同一套解包规则。
     */
    const val SUCCESS_CODE: String = "0"

    /** 密码长度限制（客户端与服务端都校验，6~15 位）。 */
    const val PASSWORD_MIN_LENGTH: Int = 6
    const val PASSWORD_MAX_LENGTH: Int = 15

    /**
     * 入参合法性：学号非空、密码长度 6~15。
     *
     * 密码长度不足 6 位时服务端回 `code=100 密码格式不对`，
     * 本地先挡掉可省一次网络往返、也避免用户误判成「接口不通」。
     */
    fun validate(loginName: String, password: String): String? = when {
        loginName.isBlank() -> "请输入 i川农 账号（学号）"
        password.isBlank() -> "请输入 i川农 密码"
        password.length < PASSWORD_MIN_LENGTH ->
            "i川农 密码至少 $PASSWORD_MIN_LENGTH 位"
        password.length > PASSWORD_MAX_LENGTH ->
            "i川农 密码最多 $PASSWORD_MAX_LENGTH 位"
        else -> null
    }

    /**
     * 把服务端错误码翻成可展示文案。
     *
     * 实测码（2026-12-08）：`100` 密码格式不对 / `2` 用户不存在 / `11` 参数错误。
     * 未知码一律带上原始码，便于排查。
     */
    fun messageForCode(code: String?, serverMessage: String?): String = when (code) {
        "100" -> "密码格式不对（6~15 位）"
        "2" -> "i川农 账号不存在，请检查学号"
        "11" -> "登录参数错误，请稍后再试"
        else -> serverMessage?.takeIf { it.isNotBlank() }
            ?: "登录失败（错误码 ${code ?: "未知"}）"
    }
}
