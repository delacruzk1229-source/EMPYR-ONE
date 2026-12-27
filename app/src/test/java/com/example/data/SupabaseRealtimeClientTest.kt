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
                    RealtimeSubscription("conversations", "id=eq.conv_test"),
                    RealtimeSubscription("user_preferences", "user_id=eq.user_test"),
                    RealtimeSubscription("birthdays"),
                    RealtimeSubscription("birthday_greetings", "recipient_uid=eq.user_test"),
                    RealtimeSubscription("community_posts", "status=eq.PUBLISHED"),
                    RealtimeSubscription("community_post_comments", "post_id=eq.post_test"),
                    RealtimeSubscription("user_notifications", "user_id=eq.user_test"),
                    RealtimeSubscription("admins", "user_id=eq.user_test"),
                    RealtimeSubscription("member_profiles", "user_id=eq.user_test"),
                    RealtimeSubscription("directory_members", "directory_status=eq.PUBLISHED"),
                    RealtimeSubscription("starships"),
                    RealtimeSubscription("announcements", "status=eq.PUBLISHED"),
                    RealtimeSubscription("events"),
                    RealtimeSubscription("event_registrations", "user_id=eq.user_test"),
                    RealtimeSubscription("recognitions", "status=eq.PUBLISHED"),
                    RealtimeSubscription("resources", "status=eq.PUBLISHED"),
                    RealtimeSubscription("name_change_requests", "requester_uid=eq.user_test"),
                    RealtimeSubscription("conversation_participants", "user_id=eq.user_test"),
                    RealtimeSubscription("app_config", "id=eq.downloadPortal")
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
        assertEquals(20, changes.length())
        assertEquals("empyr_app", changes.getJSONObject(0).getString("schema"))
        assertEquals("chat_messages", changes.getJSONObject(0).getString("table"))
        assertEquals("conversation_id=eq.conv_test", changes.getJSONObject(0).getString("filter"))
        assertEquals("conversations", changes.getJSONObject(1).getString("table"))
        assertEquals("user_preferences", changes.getJSONObject(2).getString("table"))
        assertEquals("birthdays", changes.getJSONObject(3).getString("table"))
        assertEquals("birthday_greetings", changes.getJSONObject(4).getString("table"))
        assertEquals("community_posts", changes.getJSONObject(5).getString("table"))
        assertEquals("community_post_comments", changes.getJSONObject(6).getString("table"))
        assertEquals("user_notifications", changes.getJSONObject(7).getString("table"))
        assertEquals("admins", changes.getJSONObject(8).getString("table"))
        assertEquals("member_profiles", changes.getJSONObject(9).getString("table"))
        assertEquals("directory_members", changes.getJSONObject(10).getString("table"))
        assertEquals("starships", changes.getJSONObject(11).getString("table"))
        assertEquals("announcements", changes.getJSONObject(12).getString("table"))
        assertEquals("events", changes.getJSONObject(13).getString("table"))
        assertEquals("event_registrations", changes.getJSONObject(14).getString("table"))
        assertEquals("recognitions", changes.getJSONObject(15).getString("table"))
        assertEquals("resources", changes.getJSONObject(16).getString("table"))
        assertEquals("name_change_requests", changes.getJSONObject(17).getString("table"))
        assertEquals("conversation_participants", changes.getJSONObject(18).getString("table"))
        assertEquals("app_config", changes.getJSONObject(19).getString("table"))
        assertTrue(message.getString("join_ref").isNotBlank())
    }
}
