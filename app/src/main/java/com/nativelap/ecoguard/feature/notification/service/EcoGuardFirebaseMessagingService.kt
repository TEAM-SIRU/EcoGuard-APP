package com.nativelap.ecoguard.feature.notification.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.nativelap.ecoguard.MainActivity
import com.nativelap.ecoguard.R
import com.nativelap.ecoguard.feature.notification.viewmodel.NotificationTarget
import com.nativelap.ecoguard.feature.notification.viewmodel.toNotificationTarget
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class EcoGuardFirebaseMessagingService : FirebaseMessagingService() {
    @Inject
    lateinit var tokenRegistrationCoordinator: NotificationTokenRegistrationCoordinator

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        tokenRegistrationCoordinator.onTokenChanged(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val target = toNotificationTarget(message.data[PAYLOAD_TYPE].orEmpty(), message.data[PAYLOAD_REF_ID])
        if (target == NotificationTarget.Unknown) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val title =
            message.notification?.title?.takeIf(String::isNotBlank)
                ?: message.data[PAYLOAD_TITLE]?.takeIf(String::isNotBlank)
                ?: getString(R.string.app_name)
        val body =
            message.notification?.body?.takeIf(String::isNotBlank)
                ?: message.data[PAYLOAD_BODY]?.takeIf(String::isNotBlank)
                ?: return
        val intent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_NOTIFICATION_TYPE, message.data[PAYLOAD_TYPE])
                putExtra(EXTRA_NOTIFICATION_REF_ID, message.data[PAYLOAD_REF_ID])
                putExtra(
                    EXTRA_NOTIFICATION_ID,
                    message.data[PAYLOAD_NOTIFICATION_ID]?.toLongOrNull()?.takeIf { it > 0L },
                )
            }
        val notificationId =
            message.data[PAYLOAD_NOTIFICATION_ID]?.hashCode()
                ?: message.messageId?.hashCode()
                ?: System.currentTimeMillis().toInt()
        val pendingIntent =
            PendingIntent.getActivity(
                this,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        runCatching {
            NotificationManagerCompat.from(this).notify(
                notificationId,
                NotificationCompat
                    .Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_bell)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .build(),
            )
        }
    }

    companion object {
        const val EXTRA_NOTIFICATION_TYPE = "com.nativelap.ecoguard.notification.type"
        const val EXTRA_NOTIFICATION_REF_ID = "com.nativelap.ecoguard.notification.ref_id"
        const val EXTRA_NOTIFICATION_ID = "com.nativelap.ecoguard.notification.notification_id"
        const val CHANNEL_ID = "general_notifications"
        private const val PAYLOAD_TYPE = "type"
        private const val PAYLOAD_REF_ID = "refId"
        private const val PAYLOAD_TITLE = "title"
        private const val PAYLOAD_BODY = "body"
        private const val PAYLOAD_NOTIFICATION_ID = "notificationId"

        fun createNotificationChannel(
            manager: NotificationManager,
            name: String,
            description: String,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_DEFAULT).apply {
                        this.description = description
                    },
                )
            }
        }
    }
}
