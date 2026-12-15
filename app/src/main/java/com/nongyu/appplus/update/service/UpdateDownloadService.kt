package com.nongyu.appplus.update.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.nongyu.appplus.BuildConfig
import com.nongyu.appplus.MainActivity
import com.nongyu.appplus.R
import com.nongyu.appplus.update.data.ApkDownloader
import com.nongyu.appplus.update.data.ApkInstaller
import com.nongyu.appplus.update.model.UpdatePhase
import com.nongyu.appplus.update.model.UpdateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * 安装包下载的**前台服务**：下载 + 常驻进度通知。
 *
 * ## 为什么必须是前台服务
 * 下载几十 MB 的包在移动网络下要几十秒到几分钟。普通后台协程会被系统
 * 限流/暂停（Doze、后台执行限制），表现为「切出去再回来进度不动了」。
 * 前台服务带常驻通知，系统不会杀，用户也能在状态栏看到进度。
 *
 * ## 状态出口
 * 进度同时写两处：
 * 1. 常驻通知（状态栏可见，[setProgress]）；
 * 2. [state] 这个 StateFlow（更新弹窗内的进度条订阅它）。
 *
 * 两处都从同一个 [UpdateState] 派生，不会出现「通知 80% 弹窗 60%」。
 *
 * ## 通知权限
 * API 33+ 未授予 `POST_NOTIFICATIONS` 时**不弹通知**，但服务照常跑，
 * 进度只走 [state]。用户拒绝通知不影响功能可用性。
 */
class UpdateDownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var nm: NotificationManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        ensureChannel()
        currentInstance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val versionCode = intent?.getLongExtra(EXTRA_VERSION_CODE, 0L) ?: 0L
        val sha256 = intent?.getStringExtra(EXTRA_SHA256).orEmpty()
        val size = intent?.getLongExtra(EXTRA_SIZE, 0L) ?: 0L

        if (versionCode <= 0L) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        // 必须先把通知挂上，否则 startForeground 在 Android 8+ 会抛异常
        startForegroundCompat(buildNotification(UpdateState(
            phase = UpdatePhase.DOWNLOADING,
            versionCode = versionCode,
            totalBytes = size,
            message = "准备下载",
        )))

        if (job?.isActive == true) return START_NOT_STICKY

        job = scope.launch {
            runDownload(versionCode, sha256, size)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private suspend fun runDownload(versionCode: Long, sha256: String, size: Long) {
        val dir = File(filesDir, DIR_NAME)
        val downloader = ApkDownloader(this, dir)

        publish(UpdateState(UpdatePhase.DOWNLOADING, 0L, size, versionCode, "正在下载"))
        val outcome = downloader.download(versionCode, sha256, size) { done, total ->
            publish(UpdateState(UpdatePhase.DOWNLOADING, done, total, versionCode, null))
        }

        when (outcome) {
            is ApkDownloader.Outcome.Success -> {
                publish(
                    UpdateState(
                        UpdatePhase.READY_TO_INSTALL,
                        outcome.file.length(),
                        outcome.file.length(),
                        versionCode,
                        "下载完成，准备安装",
                    ),
                )
                // 下载完自动拉起安装器
                publish(UpdateState(UpdatePhase.INSTALLING, outcome.file.length(), outcome.file.length(), versionCode, null))
                when (val r = ApkInstaller.install(this, outcome.file)) {
                    ApkInstaller.Outcome.Launched ->
                        publish(UpdateState(UpdatePhase.INSTALLING, outcome.file.length(), outcome.file.length(), versionCode, "请按提示完成安装"))
                    ApkInstaller.Outcome.NeedPermission ->
                        publish(UpdateState(UpdatePhase.READY_TO_INSTALL, outcome.file.length(), outcome.file.length(), versionCode, "请先允许本应用安装未知应用"))
                    is ApkInstaller.Outcome.Failed ->
                        publish(UpdateState(UpdatePhase.READY_TO_INSTALL, outcome.file.length(), outcome.file.length(), versionCode, r.reason))
                }
            }
            is ApkDownloader.Outcome.Failed ->
                publish(UpdateState(UpdatePhase.FAILED, 0L, size, versionCode, outcome.reason))
            ApkDownloader.Outcome.Cancelled ->
                publish(UpdateState(UpdatePhase.CANCELLED, 0L, size, versionCode, "已取消"))
        }
    }

    /** 同时更新通知与 UI 状态。 */
    private fun publish(state: UpdateState) {
        _state.value = state
        val n = buildNotification(state)
        nm?.let {
            if (hasNotificationPermission()) it.notify(NOTIFICATION_ID, n)
        }
        // 前台通知也要跟着更新
        if (state.phase != UpdatePhase.READY_TO_INSTALL && state.phase != UpdatePhase.FAILED) {
            runCatching { startForegroundCompat(n) }
        }
    }

    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                n,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
    }

    private fun buildNotification(state: UpdateState): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when (state.phase) {
            UpdatePhase.FAILED -> "农屿更新失败"
            UpdatePhase.READY_TO_INSTALL -> "农屿更新已下载"
            UpdatePhase.INSTALLING -> "正在安装农屿"
            else -> "正在更新农屿"
        }
        val text = when (state.phase) {
            UpdatePhase.DOWNLOADING -> if (state.percent >= 0) {
                "${state.percent}%（${mb(state.bytesDownloaded)} / ${mb(state.totalBytes)}）"
            } else {
                "正在下载 ${mb(state.bytesDownloaded)}"
            }
            UpdatePhase.VERIFYING -> "正在校验安装包"
            else -> state.message ?: "点击返回农屿"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOnlyAlertOnce(true)

        return when {
            state.phase == UpdatePhase.DOWNLOADING && state.percent >= 0 ->
                builder.setProgress(100, state.percent, false).setOngoing(true).build()
            state.phase == UpdatePhase.DOWNLOADING ->
                builder.setProgress(0, 0, true).setOngoing(true).build()
            state.phase == UpdatePhase.VERIFYING ->
                builder.setProgress(0, 0, true).setOngoing(true).build()
            else -> builder.setOngoing(false).setAutoCancel(true).build()
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val ch = NotificationChannel(
            CHANNEL_ID,
            "应用更新",
            NotificationManager.IMPORTANCE_LOW, // 无声音、无横幅，只在状态栏常驻
        ).apply {
            description = "下载安装包时显示进度"
            setShowBadge(false)
        }
        nm?.createNotificationChannel(ch)
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return true
        return checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private fun mb(bytes: Long): String =
        if (bytes <= 0L) "0 MB" else String.format("%.1f MB", bytes / 1024.0 / 1024.0)

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
        if (currentInstance === this) currentInstance = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "nongyu_update"
        private const val NOTIFICATION_ID = 8801
        const val DIR_NAME = "update"

        private const val EXTRA_VERSION_CODE = "versionCode"
        private const val EXTRA_SHA256 = "sha256"
        private const val EXTRA_SIZE = "size"

        private val _state = MutableStateFlow(UpdateState())

        /** 供 UI 订阅的下载状态。 */
        val state: StateFlow<UpdateState> = _state.asStateFlow()

        @Volatile
        private var currentInstance: UpdateDownloadService? = null

        /** 启动下载（幂等：同一时间只有一个任务）。 */
        fun start(context: Context, versionCode: Long, sha256: String, size: Long) {
            val intent = Intent(context, UpdateDownloadService::class.java).apply {
                putExtra(EXTRA_VERSION_CODE, versionCode)
                putExtra(EXTRA_SHA256, sha256)
                putExtra(EXTRA_SIZE, size)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /** 取消当前下载。 */
        fun cancel() {
            currentInstance?.cancelInternal()
        }

        /** 重置状态（用户重新打开弹窗时用）。 */
        fun resetState() {
            if (_state.value.phase != UpdatePhase.DOWNLOADING) {
                _state.value = UpdateState()
            }
        }
    }

    /** 取消下载任务并结束服务（供伴生对象调用）。 */
    private fun cancelInternal() {
        job?.cancel()
        stopSelf()
    }
}
