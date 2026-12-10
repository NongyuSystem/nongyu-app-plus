package com.nongyu.appplus.net.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * 发布产物只读下载接口（后端 `internal/extras/publish/handler.go`）。
 *
 * `GET /files/publish/{path}` —— 按相对路径下载桶内 `publish/` 前缀下的文件，需 Bearer。
 * 后端返回原始字节流并带 `Content-Disposition: inline` 与 `Cache-Control: no-cache`。
 */
interface PublishApi {

    @GET("files/publish/{path}")
    suspend fun getFile(
        @Path(value = "path", encoded = true) path: String,
    ): Response<ResponseBody>
}
