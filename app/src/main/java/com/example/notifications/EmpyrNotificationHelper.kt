package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioAttributes
import android.net.Uri
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.notifications.EmpyrNotificationRoute
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.example.data.SupabaseRestClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import com.google.firebase.messaging.FirebaseMessaging
import java.security.MessageDigest

object EmpyrNotificationHelper {
    const val CHANNEL_GENERAL = "empyr_general_v3"
    const val CHANNEL_MESSAGES = "empyr_messages_v3"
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
                setSound(
                    Uri.parse("android.resource://${context.packageName}/${R.raw.notification_two_tone_vibraphone}"),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            val messages = NotificationChannel(
                CHANNEL_MESSAGES,
                "EMPYR Messages & Group Chats",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Direct messages and group chat alerts from approved members."
                setSound(
                    Uri.parse("android.resource://${context.packageName}/${R.raw.notification_two_tone_vibraphone}"),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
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
        notificationId: Int = (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
        route: String? = null,
        targetId: String? = null
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!route.isNullOrBlank() && !targetId.isNullOrBlank()) {
                putExtra(EmpyrNotificationRoute.EXTRA_ROUTE, route)
                putExtra(EmpyrNotificationRoute.EXTRA_TARGET_ID, targetId)
            }
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, notificationId, launchIntent, pendingFlags)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(if (channelId == CHANNEL_MESSAGES) R.drawable.ic_notification_message else R.drawable.ic_notification_event)
            .setColor(Color.rgb(198, 154, 43))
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

    fun syncFcmToken(context: Context, uid: String) {
        if (uid.isBlank()) return
        ensureChannels(context)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            var lastError: Throwable? = null
            repeat(3) { attempt ->
                try {
                    val token = FirebaseMessaging.getInstance().token.await()
                    if (token.isBlank()) throw IllegalStateException("Firebase returned an empty FCM token.")
                    persistTokenNow(uid, token)
                    Log.i(TAG, "FCM token sync completed for signed-in user.")
                    return@launch
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "FCM token sync attempt ${attempt + 1}/3 failed: ${e.message}")
                    if (attempt < 2) kotlinx.coroutines.delay(2_000L * (attempt + 1))
                }
            }
            Log.e(TAG, "FCM token sync failed after 3 attempts.", lastError)
        }
    }

    fun persistToken(uid: String, token: String) {
        if (uid.isBlank() || token.isBlank()) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { persistTokenNow(uid, token) }
                .onFailure { e -> Log.w(TAG, "Failed to persist FCM token to Supabase: ${e.message}") }
        }
    }

    private suspend fun persistTokenNow(uid: String, token: String) {
        val tokenId = hashTokenId(token)
        val rows = SupabaseRestClient(FirebaseAuth.getInstance()).upsert(
            "user_fcm_tokens",
            JSONObject()
                .put("id", tokenId)
                .put("user_id", uid)
                .put("platform", "ANDROID")
                .put("token", token)
                .put("payload", JSONObject().put("platform", "android"))
                .put("updated_at", java.time.Instant.now().toString()),
            onConflict = "user_id,id"
        )
        if (rows.length() == 0) {
            Log.w(TAG, "FCM token upsert returned no rows; verify the signed-in user's RLS access.")
        }
    }

    suspend fun removeFcmTokenForCurrentUser() {
        val auth = FirebaseAuth.getInstance()
        val uid = auth.currentUser?.uid ?: return
        val token = FirebaseMessaging.getInstance().token.await()
        if (token.isBlank()) return
        SupabaseRestClient(auth).delete(
            "user_fcm_tokens",
            mapOf(
                "user_id" to "eq.$uid",
                "id" to "eq.${hashTokenId(token)}"
            )
        )
    }

    fun persistTokenForCurrentUser(context: Context, token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        persistToken(uid, token)
    }

    private fun hashTokenId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return "tok_" + digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
