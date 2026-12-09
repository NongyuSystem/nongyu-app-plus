package com.nongyu.appplus.net.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.nongyu.appplus.MainActivity
import com.nongyu.appplus.R

/**
 * 接收 Firebase Cloud Messaging 远端推送与令牌更新。
 */
class FcmMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        FcmTokenStore.saveToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "农屿通知"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: return
        val deepLink = message.data["deepLink"] ?: message.data["url"]
        showPushNotification(title = title, body = body, deepLink = deepLink)
    }

    private fun showPushNotification(
        title: String,
        body: String,
        deepLink: String?,
    ) {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "农屿消息推送",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "校园公告、站内信与系统提醒推送"
            }
            nm.createNotificationChannel(channel)
        }

        val tapIntent = if (!deepLink.isNullOrBlank() && deepLink.startsWith("nongyu://")) {
            Intent(Intent.ACTION_VIEW, Uri.parse(deepLink), this, MainActivity::class.java)
        } else {
            Intent(this, MainActivity::class.java)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        nm.notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), notification)
    }

    companion object {
        const val CHANNEL_ID = "nongyu_fcm_push"
    }
}
