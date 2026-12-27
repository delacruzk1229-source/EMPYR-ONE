package com.example.data

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

internal enum class RealtimeSignal {
    Connected,
    Changed,
    Disconnected
}

internal data class RealtimeSubscription(
    val table: String,
    val filter: String? = null
)

/**
 * Minimal Supabase Realtime v1 protocol transport for Firebase-authenticated EMPYR users.
 * The Firebase ID token is sent in the channel join payload and refreshed in-band.
 * Postgres RLS remains responsible for deciding which rows the member can receive.
 */
internal class SupabaseRealtimeClient(
    private val auth: FirebaseAuth
) {
    private val http = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    fun observeChanges(subscriptions: List<RealtimeSubscription>): Flow<RealtimeSignal> = flow {
        require(subscriptions.isNotEmpty()) { "At least one Realtime table subscription is required." }
        subscriptions.forEach {
            require(it.table.matches(Regex("^[a-z][a-z0-9_]{0,62}$"))) { "Invalid Realtime table name." }
            require(it.filter == null || (it.filter.length <= 512 && !it.filter.contains('\n'))) {
                "Invalid Realtime filter."
            }
        }

        var retryDelayMs = 1_000L
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            try {
                observeOnce(subscriptions).collect { signal ->
                    if (signal == RealtimeSignal.Connected) retryDelayMs = 1_000L
                    emit(signal)
                }
                emit(RealtimeSignal.Disconnected)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emit(RealtimeSignal.Disconnected)
            }
            delay(retryDelayMs)
            retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
        }
    }

    private fun observeOnce(subscriptions: List<RealtimeSubscription>): Flow<RealtimeSignal> = callbackFlow {
        val channel = this
        val token = try {
            auth.currentUser?.getIdToken(false)?.await()?.token
                ?: throw IllegalStateException("Please sign in to receive live updates.")
        } catch (error: Exception) {
            close(error)
            return@callbackFlow
        }

        val topic = "realtime:empyr-chat-${UUID.randomUUID().toString().replace("-", "")}"
        val joinRef = "1"
        val heartbeatJob = AtomicReference<Job?>(null)
        val scope: CoroutineScope = this
        val request = Request.Builder()
            .url("$SUPABASE_URL/realtime/v1/websocket?apikey=$PUBLISHABLE_KEY&vsn=1.0.0")
            .build()

        val socket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (!webSocket.send(buildJoinMessage(topic, joinRef, token, subscriptions))) {
                    channel.close(IOException("Could not join Supabase Realtime channel."))
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val message = runCatching { JSONObject(text) }.getOrNull() ?: return
                when (message.optString("event")) {
                    "phx_reply" -> {
                        val payload = message.optJSONObject("payload") ?: JSONObject()
                        val status = payload.optString("status")
                        if (message.optString("ref") == joinRef && status == "ok") {
                            val confirmed = payload.optJSONObject("response")?.optJSONArray("postgres_changes")
                            if (confirmed == null || confirmed.length() != subscriptions.size) {
                                channel.close(IOException("Supabase Realtime did not confirm every requested table subscription."))
                                return
                            }
                            channel.trySend(RealtimeSignal.Connected)
                            if (heartbeatJob.get() == null) {
                                val job = scope.launch {
                                    var ref = 2L
                                    var activeToken = token
                                    while (isActive) {
                                        delay(20_000L)
                                        if (!webSocket.send(buildHeartbeatMessage(ref++))) {
                                            throw IOException("Supabase Realtime heartbeat could not be sent.")
                                        }
                                        val refreshedToken = auth.currentUser?.getIdToken(false)?.await()?.token
                                            ?: throw IllegalStateException("Firebase session ended.")
                                        if (refreshedToken != activeToken) {
                                            if (!webSocket.send(buildAccessTokenMessage(topic, joinRef, ref++, refreshedToken))) {
                                                throw IOException("Supabase Realtime token refresh could not be sent.")
                                            }
                                            activeToken = refreshedToken
                                        }
                                    }
                                }
                                if (!heartbeatJob.compareAndSet(null, job)) job.cancel()
                            }
                        } else if (status == "error") {
                            channel.close(IOException(
                                payload.optJSONObject("response")?.optString("reason")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: "Supabase Realtime rejected the subscription."
                            ))
                        }
                    }
                    "postgres_changes" -> channel.trySend(RealtimeSignal.Changed)
                    "phx_error", "phx_close" -> channel.close(IOException("Supabase Realtime channel closed."))
                    "system" -> {
                        val payload = message.optJSONObject("payload") ?: JSONObject()
                        if (payload.optString("status") == "error" &&
                            payload.optString("extension") != "postgres_changes"
                        ) {
                            channel.close(IOException("Supabase Realtime reported a channel error."))
                        }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                channel.close(t)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                channel.close()
            }
        })

        awaitClose {
            heartbeatJob.getAndSet(null)?.cancel()
            socket.close(1000, "EMPYR Realtime listener stopped")
        }
    }

    companion object {
        private const val SUPABASE_URL = "https://zdcwyzkkhkhzsykrkwwy.supabase.co"
        private const val PUBLISHABLE_KEY = "sb_publishable_VoZRNB-cmtqN2IsHwT9ctg_r-l0IQRi"

        internal fun buildJoinMessage(
            topic: String,
            joinRef: String,
            accessToken: String,
            subscriptions: List<RealtimeSubscription>
        ): String {
            val postgresChanges = JSONArray()
            subscriptions.forEach { subscription ->
                val change = JSONObject()
                    .put("event", "*")
                    .put("schema", "empyr_app")
                    .put("table", subscription.table)
                subscription.filter?.let { change.put("filter", it) }
                postgresChanges.put(change)
            }
            val config = JSONObject()
                .put("broadcast", JSONObject().put("ack", false).put("self", false))
                .put("presence", JSONObject().put("enabled", false))
                .put("postgres_changes", postgresChanges)
                .put("private", false)
            return JSONObject()
                .put("topic", topic)
                .put("event", "phx_join")
                .put("payload", JSONObject().put("config", config).put("access_token", accessToken))
                .put("ref", joinRef)
                .put("join_ref", joinRef)
                .toString()
        }

        private fun buildHeartbeatMessage(ref: Long): String =
            JSONObject()
                .put("topic", "phoenix")
                .put("event", "heartbeat")
                .put("payload", JSONObject())
                .put("ref", ref.toString())
                .put("join_ref", JSONObject.NULL)
                .toString()

        private fun buildAccessTokenMessage(
            topic: String,
            joinRef: String,
            ref: Long,
            accessToken: String
        ): String =
            JSONObject()
                .put("topic", topic)
                .put("event", "access_token")
                .put("payload", JSONObject().put("access_token", accessToken))
                .put("ref", ref.toString())
                .put("join_ref", joinRef)
                .toString()
    }
}
