package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.WeatherDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * 校区天气查询（后端 `internal/extras/weather/`，2026-12-01 commit `c58eeba` 新增）。
 *
 * ## 一条路由，**需 Bearer**
 * 后端把它挂在 `sessionGroup`（ScopeApp + RevocableAuth）上，
 * 未登录不可调。与「所有业务都要认证」的全仓口径一致。
 *
 * ## 校区取值
 * `campus` 与 `/classrooms` 复用同一套枚举：`yaan` / `chengdu` / `dujiangyan`。
 * 非法校区后端返回 **404 `not_found`**（apperr.CodeNotFound）。
 *
 * ## 响应形状
 * **平铺对象**（不是信封，见 [WeatherDto]）。字段取自中国天气网实况，
 * 后端做定时拉取与缓存，客户端只读缓存；`fetchedAt` 是后端拉取时刻，
 * 可用于判断数据新鲜度。
 *
 * ## 不做 WeatherKind 映射
 * 后端给的是中文现象（如「多云」）+ 上游代码（如 `d01`），
 * 与 `profile/model` 的 `WeatherKind`（sunny/cloudy/... wireCode）不是一套编码。
 * 本层只忠实透传后端字段；映射属业务判断，留给 profile 层，避免网络层承担业务语义。
 */
interface WeatherApi {

    /**
     * `GET /weather?campus=yaan` —— 查询指定校区的当前天气，需 Bearer。
     *
     * @param campus 校区标识：`yaan` / `chengdu` / `dujiangyan`
     */
    @GET("weather")
    suspend fun current(@Query("campus") campus: String): Response<WeatherDto>
}
