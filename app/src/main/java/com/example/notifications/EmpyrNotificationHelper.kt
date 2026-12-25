package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import java.security.MessageDigest

object EmpyrNotificationHelper {
    const val CHANNEL_GENERAL = "empyr_general"
    const val CHANNEL_MESSAGES = "empyr_messages"
    private const val TAG = "EmpyrNotifications"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val general = NotificationChannel(
                CHANNEL_GENERAL,
                "EMPYR Updates & Announcements",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Official EMPYR INTERNATIONAL announcements, events, and membership alerts."
            }
            val messages = NotificationChannel(
                CHANNEL_MESSAGES,
                "EMPYR Messages & Group Chats",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Direct messages and group chat alerts from approved members."
            }
            manager.createNotificationChannel(general)
            manager.createNotificationChannel(messages)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showSystemNotification(
        context: Context,
        title: String,
        body: String,
        channelId: String = CHANNEL_GENERAL,
        notificationId: Int = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, notificationId, launchIntent, pendingFlags)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "EMPYR CONNECT" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission not granted: ${e.message}")
        }
    }

    fun syncFcmToken(context: Context, databaseId: String, uid: String) {
        if (uid.isBlank()) return
        ensureChannels(context)
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    persistToken(databaseId, uid, token)
                }
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to retrieve FCM token: ${e.message}")
            }
    }

    fun persistToken(databaseId: String, uid: String, token: String) {
        if (uid.isBlank() || token.isBlank()) return
        try {
            val tokenId = hashTokenId(token)
            val db = FirebaseFirestore.getInstance(databaseId)
            db.collection("users").document(uid)
                .collection("fcmTokens").document(tokenId)
                .set(
                    mapOf(
                        "token" to token,
                        "platform" to "android",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed to persist FCM token: ${e.message}")
                }
        } catch (e: Exception) {
            Log.w(TAG, "Error saving FCM token: ${e.message}")
        }
    }

    fun persistTokenForCurrentUser(context: Context, token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val databaseId = context.getString(R.string.firestore_database_id)
        persistToken(databaseId, uid, token)
    }

    private fun hashTokenId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return "tok_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
