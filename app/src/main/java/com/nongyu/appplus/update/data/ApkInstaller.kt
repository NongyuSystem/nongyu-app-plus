package com.nongyu.appplus.update.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * 安装已下载的 APK。
 *
 * ## 平台限制（写清楚，别当成 bug）
 * 普通应用**没有** `INSTALL_PACKAGES` 系统权限，**无法静默安装**。
 * 能做的只有：通过 FileProvider 授权读权限，拉起系统安装器让用户点「安装」。
 * 这是 Android 的安全模型，不是实现缺陷。
 *
 * ## 两种失败要区分
 * - 未授予「安装未知应用」→ 跳该应用的设置页，让用户先授权；
 * - 其它 → 返回失败原因给 UI。
 */
object ApkInstaller {

    /** 安装结果。 */
    sealed interface Outcome {
        /** 已成功拉起系统安装器。 */
        data object Launched : Outcome

        /** 未授予「安装未知应用」，已跳转设置页。 */
        data object NeedPermission : Outcome

        data class Failed(val reason: String) : Outcome
    }

    /** 是否允许安装未知应用（Android 8.0+ 按应用授权）。 */
    fun canInstall(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true // minSdk=26，这条分支实际走不到，保留以表达语义
        }

    /** 跳到本应用的「安装未知应用」设置页。 */
    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    /**
     * 拉起系统安装器。
     *
     * @param apk 已校验通过的 APK 文件（必须位于 FileProvider 的 `<paths>` 内）
     */
    fun install(context: Context, apk: File): Outcome {
        if (!apk.isFile || apk.length() <= 0L) {
            return Outcome.Failed("安装包不存在或为空：${apk.name}")
        }
        if (!canInstall(context)) {
            openInstallPermissionSettings(context)
            return Outcome.NeedPermission
        }

        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apk,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Outcome.Launched
        } catch (t: Throwable) {
            Outcome.Failed("拉起安装器失败：${t.message}")
        }
    }
}
