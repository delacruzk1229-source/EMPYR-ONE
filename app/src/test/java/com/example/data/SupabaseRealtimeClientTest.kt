package com.example.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SupabaseRealtimeClientTest {
    @Test
    fun joinMessageUsesFirebaseTokenAndEmpyrAppSubscriptions() {
        val message = JSONObject(
            SupabaseRealtimeClient.buildJoinMessage(
                topic = "realtime:empyr-test",
                joinRef = "1",
                accessToken = "firebase.jwt.token",
                subscriptions = listOf(
                    RealtimeSubscription("chat_messages", "conversation_id=eq.conv_test"),
                    RealtimeSubscription("conversations", "id=eq.conv_test")
                )
            )
        )

        assertEquals("realtime:empyr-test", message.getString("topic"))
        assertEquals("phx_join", message.getString("event"))
        val payload = message.getJSONObject("payload")
        assertEquals("firebase.jwt.token", payload.getString("access_token"))
        val config = payload.getJSONObject("config")
        assertFalse(config.getBoolean("private"))
        val changes = config.getJSONArray("postgres_changes")
        assertEquals(2, changes.length())
        assertEquals("empyr_app", changes.getJSONObject(0).getString("schema"))
        assertEquals("chat_messages", changes.getJSONObject(0).getString("table"))
        assertEquals("conversation_id=eq.conv_test", changes.getJSONObject(0).getString("filter"))
        assertEquals("conversations", changes.getJSONObject(1).getString("table"))
        assertTrue(message.getString("join_ref").isNotBlank())
    }
}
