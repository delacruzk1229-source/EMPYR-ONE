package com.example.notifications

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class EmpyrMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("EmpyrFCM", "New FCM token received")
        EmpyrNotificationHelper.persistTokenForCurrentUser(applicationContext, token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "EMPYR CONNECT"
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: return
        val type = remoteMessage.data["type"].orEmpty()
        val channelId = if (type.equals("message", ignoreCase = true)) {
            EmpyrNotificationHelper.CHANNEL_MESSAGES
        } else {
            EmpyrNotificationHelper.CHANNEL_GENERAL
        }
        // Re-delivery of the same outbox item updates the same Android notification
        // instead of creating a duplicate alert.
        val notificationKey = remoteMessage.data["notification_id"].orEmpty()
        val stableNotificationId = notificationKey.hashCode().and(0x7FFFFFFF)
            .takeIf { notificationKey.isNotBlank() && it != 0 }
            ?: (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        EmpyrNotificationHelper.showSystemNotification(
            context = applicationContext,
            title = title,
            body = body,
            channelId = channelId,
            notificationId = stableNotificationId,
            route = remoteMessage.data["route"],
            targetId = remoteMessage.data["target_id"]
        )
    }
}
