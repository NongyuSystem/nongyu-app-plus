package com.nongyu.appplus.admin.data

import com.nongyu.appplus.net.api.IdentityApi
import com.nongyu.appplus.net.model.UserDto
import kotlinx.coroutines.CancellationException

/**
 * 管理端数据适配。
 *
 * 复用现有 [IdentityApi]：
 * - `GET /identity/users/{studentNo}` —— 按学号查公开画像（后端做角色校验，客户端只做路径映射）
 *
 * 不新增网络入口：管理端只是同一组 admin 路由的另一个调用方。
 */
class AdminRepository(private val api: IdentityApi) {

    sealed interface Result {
        data class Success(val user: UserDto) : Result
        /** 查无此人（后端 404）。 */
        data object NotFound : Result
        /** 无权限（后端 403，当前账号 role < 1）。 */
        data object Forbidden : Result
        data class Failure(val message: String) : Result
    }

    /** 按学号查用户。 */
    suspend fun findUser(studentNo: String): Result = try {
        val response = api.user(studentNo.trim())
        when {
            response.isSuccessful -> response.body()
                ?.let { Result.Success(it) }
                ?: Result.Failure("后端没有返回用户数据")

            response.code() == 404 -> Result.NotFound
            response.code() == 403 -> Result.Forbidden
            response.code() == 401 -> Result.Forbidden
            else -> Result.Failure("查询失败（${response.code()}）")
        }
    } catch (t: Exception) {
        if (t is CancellationException) throw t
        Result.Failure("查询失败：${t.message ?: "网络异常"}")
    }
}
