package com.nongyu.appplus.settings.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nongyu.appplus.MainActivity
import com.nongyu.appplus.R
import com.nongyu.appplus.settings.model.AlarmRingtoneOption
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.settings.model.TimetableAlertMode
import com.nongyu.appplus.settings.model.VibrationFrequency
import com.nongyu.appplus.settings.model.VibrationIntensity

/**
 * 接收定时课程提醒广播，执行通知、震动与闹钟响铃。
 */
class CourseReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_STOP_REMINDER -> {
                CourseReminderExecutor.stopAll(context)
            }
            ACTION_COURSE_REMINDER -> {
                val courseName = intent.getStringExtra(EXTRA_COURSE_NAME).orEmpty().ifBlank { "即将上课" }
                val room = intent.getStringExtra(EXTRA_ROOM).orEmpty()
                val periodRange = intent.getStringExtra(EXTRA_PERIOD_RANGE).orEmpty()
                val startTime = intent.getStringExtra(EXTRA_START_TIME).orEmpty()
                val snapshot = SettingsStore(context).read()
                if (snapshot.alertMode == TimetableAlertMode.NONE && !snapshot.notifyBeforeEvent) {
                    return
                }
                if (courseName in snapshot.mutedCourseNames) {
                    return
                }
                CourseReminderExecutor.fireReminder(
                    context = context,
                    snapshot = snapshot,
                    courseName = courseName,
                    room = room,
                    periodRange = periodRange,
                    startTime = startTime,
                )
            }
        }
    }

    companion object {
        const val ACTION_COURSE_REMINDER = "com.nongyu.appplus.action.COURSE_REMINDER"
        const val ACTION_STOP_REMINDER = "com.nongyu.appplus.action.STOP_COURSE_REMINDER"
        const val EXTRA_COURSE_NAME = "course_name"
        const val EXTRA_ROOM = "room"
        const val EXTRA_PERIOD_RANGE = "period_range"
        const val EXTRA_START_TIME = "start_time"
    }
}

/**
 * 课程提醒执行器：统一负责通知渠道、震动波形与闹钟铃声播放。
 */
object CourseReminderExecutor {

    private const val CHANNEL_ID = "nongyu_course_reminder"
    private const val NOTIFICATION_ID = 41001
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activePlayer: MediaPlayer? = null
    private var autoStopRunnable: Runnable? = null
    private var gradualRunnable: Runnable? = null

    fun fireReminder(
        context: Context,
        snapshot: SettingsSnapshot,
        courseName: String,
        room: String,
        periodRange: String,
        startTime: String,
    ) {
        postNotification(
            context = context,
            courseName = courseName,
            room = room,
            periodRange = periodRange,
            startTime = startTime,
            leadMinutes = snapshot.reminderLeadMinutes,
            showStopAction = snapshot.alertMode != TimetableAlertMode.NONE,
        )
        when (snapshot.alertMode) {
            TimetableAlertMode.NONE -> Unit
            TimetableAlertMode.VIBRATION -> {
                triggerVibration(
                    context = context,
                    frequency = snapshot.vibrationFrequency,
                    intensity = snapshot.vibrationIntensity,
                )
            }
            TimetableAlertMode.ALARM -> {
                triggerVibration(
                    context = context,
                    frequency = snapshot.vibrationFrequency,
                    intensity = snapshot.vibrationIntensity,
                )
                playRingtone(
                    context = context,
                    option = snapshot.ringtoneOption,
                    customUri = snapshot.customRingtoneUri,
                    volumePercent = snapshot.ringtoneVolumePercent,
                    gradual = snapshot.ringtoneGradualIncrease,
                    durationMs = 20_000L,
                )
            }
        }
    }

    fun previewVibration(context: Context, snapshot: SettingsSnapshot) {
        triggerVibration(
            context = context,
            frequency = snapshot.vibrationFrequency,
            intensity = snapshot.vibrationIntensity,
        )
    }

    fun togglePreviewRingtone(context: Context, snapshot: SettingsSnapshot): Boolean {
        if (activePlayer != null) {
            stopRingtone()
            return false
        }
        playRingtone(
            context = context,
            option = snapshot.ringtoneOption,
            customUri = snapshot.customRingtoneUri,
            volumePercent = snapshot.ringtoneVolumePercent,
            gradual = snapshot.ringtoneGradualIncrease,
            durationMs = 8_000L,
        )
        return true
    }

    fun stopAll(context: Context) {
        stopRingtone()
        runCatching { vibratorOf(context)?.cancel() }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(NOTIFICATION_ID)
    }

    fun resolveRingtoneUri(
        option: AlarmRingtoneOption,
        customUri: String,
    ): Uri {
        if (option == AlarmRingtoneOption.CUSTOM && customUri.isNotBlank()) {
            return Uri.parse(customUri)
        }
        val type = when (option) {
            AlarmRingtoneOption.SYSTEM_ALARM -> RingtoneManager.TYPE_ALARM
            AlarmRingtoneOption.SYSTEM_NOTIFICATION -> RingtoneManager.TYPE_NOTIFICATION
            AlarmRingtoneOption.CUSTOM -> RingtoneManager.TYPE_ALARM
        }
        return RingtoneManager.getDefaultUri(type)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
    }

    private fun postNotification(
        context: Context,
        courseName: String,
        room: String,
        periodRange: String,
        startTime: String,
        leadMinutes: Int,
        showStopAction: Boolean,
    ) {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "课程上课提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "课前震动、闹钟与通知提醒"
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val detailParts = buildList {
            if (startTime.isNotBlank()) add("${startTime}开课（提前${leadMinutes}分钟）")
            if (periodRange.isNotBlank()) add(periodRange)
            if (room.isNotBlank()) add(room)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("上课提醒：$courseName")
            .setContentText(detailParts.joinToString(" · ").ifBlank { "课程即将开始" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(openPending)

        if (showStopAction) {
            val stopIntent = Intent(context, CourseReminderReceiver::class.java).apply {
                action = CourseReminderReceiver.ACTION_STOP_REMINDER
            }
            val stopPending = PendingIntent.getBroadcast(
                context,
                1,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "停止提醒", stopPending)
        }

        nm.notify(NOTIFICATION_ID, builder.build())
    }

    private fun triggerVibration(
        context: Context,
        frequency: VibrationFrequency,
        intensity: VibrationIntensity,
    ) {
        val vibrator = vibratorOf(context) ?: return
        if (!vibrator.hasVibrator()) return
        val timings: LongArray
        val amplitudes: IntArray
        val amp = intensity.amplitude.coerceIn(1, 255)
        when (frequency) {
            VibrationFrequency.SINGLE -> {
                timings = longArrayOf(0L, 450L)
                amplitudes = intArrayOf(0, amp)
            }
            VibrationFrequency.INTERMITTENT -> {
                timings = longArrayOf(0L, 350L, 250L, 350L, 250L, 450L)
                amplitudes = intArrayOf(0, amp, 0, amp, 0, amp)
            }
            VibrationFrequency.CONTINUOUS -> {
                timings = longArrayOf(0L, 1200L, 180L, 1200L)
                amplitudes = intArrayOf(0, amp, 0, amp)
            }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vibrator.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(timings, amplitudes, -1)
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(timings, -1)
            }
        }
    }

    private fun playRingtone(
        context: Context,
        option: AlarmRingtoneOption,
        customUri: String,
        volumePercent: Int,
        gradual: Boolean,
        durationMs: Long,
    ) {
        stopRingtone()
        val uri = resolveRingtoneUri(option, customUri)
        val targetVol = (volumePercent.coerceIn(20, 100) / 100f)
        val initialVol = if (gradual) (targetVol * 0.2f).coerceAtLeast(0.05f) else targetVol
        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(context.applicationContext, uri)
                isLooping = true
                setVolume(initialVol, initialVol)
                prepare()
                start()
            }
            activePlayer = player
            if (gradual) {
                var step = 1
                val totalSteps = 8
                val runnable = object : Runnable {
                    override fun run() {
                        val p = activePlayer ?: return
                        if (!p.isPlaying) return
                        step++
                        val ratio = (step.toFloat() / totalSteps).coerceIn(0.2f, 1f)
                        val v = targetVol * ratio
                        runCatching { p.setVolume(v, v) }
                        if (step < totalSteps) {
                            mainHandler.postDelayed(this, 600L)
                        }
                    }
                }
                gradualRunnable = runnable
                mainHandler.postDelayed(runnable, 600L)
            }
            val stopTask = Runnable { stopRingtone() }
            autoStopRunnable = stopTask
            mainHandler.postDelayed(stopTask, durationMs)
        }
    }

    private fun stopRingtone() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        gradualRunnable?.let { mainHandler.removeCallbacks(it) }
        autoStopRunnable = null
        gradualRunnable = null
        activePlayer?.let { p ->
            runCatching {
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
        activePlayer = null
    }

    private fun vibratorOf(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
