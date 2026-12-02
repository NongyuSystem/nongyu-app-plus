package com.nongyu.appplus.net

import android.content.Context
import android.os.SystemClock
import android.view.Choreographer
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.net.model.ReleaseLatestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 应用版本检查状态中心：
 * - 启动时在首帧后异步检查一次（[schedule]）；
 * - 弹窗内支持手动点击「检测更新」（[manualCheck]，带 1 秒防冲限制）；
 * - 「关于农屿」页面自身不自动发请求，仅点击版本卡片时打开更新弹窗（[manualDialogVisible]）。
 */
object AppUpdateChecker {

    private const val CHECK_COOLDOWN_MS = 1000L

    val latestRelease = mutableStateOf<ReleaseLatestDto?>(null)
    val currentVersionNotes = mutableStateOf<String?>(null)
    val dialogDismissed = mutableStateOf(false)
    val manualDialogVisible = mutableStateOf(false)
    val isChecking = mutableStateOf(false)

    @Volatile
    private var scheduled = false

    @Volatile
    private var lastManualCheckAtMs = 0L

    sealed interface ManualCheckOutcome {
        data object Throttled : ManualCheckOutcome
        data class NewerFound(val dto: ReleaseLatestDto) : ManualCheckOutcome
        data object AlreadyLatest : ManualCheckOutcome
        data class Failed(val message: String) : ManualCheckOutcome
    }

    fun schedule(owner: ComponentActivity, context: Context) {
        if (scheduled) return
        scheduled = true
        val appContext = context.applicationContext
        Choreographer.getInstance().postFrameCallback {
            owner.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val resp = NetHolder.release(appContext).latest(BuildConfig.APPLICATION_ID)
                    if (resp.isSuccessful) {
                        val body = resp.body()
                        if (body != null && body.hasUpdate()) {
                            latestRelease.value = body
                        }
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                }
            }
        }
    }

    /**
     * 手动检测更新，带 1 秒防连点/防冲限制。
     */
    suspend fun manualCheck(context: Context): ManualCheckOutcome {
        val now = SystemClock.elapsedRealtime()
        if (isChecking.value || now - lastManualCheckAtMs < CHECK_COOLDOWN_MS) {
            return ManualCheckOutcome.Throttled
        }
        lastManualCheckAtMs = now
        isChecking.value = true
        return try {
            val appContext = context.applicationContext
            val resp = withContext(Dispatchers.IO) {
                NetHolder.release(appContext).latest(BuildConfig.APPLICATION_ID)
            }
            if (!resp.isSuccessful) {
                ManualCheckOutcome.Failed("检查失败（HTTP ${resp.code()}）")
            } else {
                val body = resp.body()
                if (body != null && body.hasUpdate()) {
                    latestRelease.value = body
                    if (body.isNewerThan(BuildConfig.VERSION_CODE)) {
                        ManualCheckOutcome.NewerFound(body)
                    } else {
                        ManualCheckOutcome.AlreadyLatest
                    }
                } else {
                    ManualCheckOutcome.AlreadyLatest
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            ManualCheckOutcome.Failed(t.message ?: "网络连接失败")
        } finally {
            isChecking.value = false
        }
    }

    fun openManualDialog() {
        manualDialogVisible.value = true
    }

    fun dismissDialog(isMandatory: Boolean) {
        if (!isMandatory) {
            manualDialogVisible.value = false
            dialogDismissed.value = true
        }
    }
}
