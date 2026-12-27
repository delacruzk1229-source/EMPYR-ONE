-- Reproducible snapshot of the live EMPYR app authorization and realtime setup.
-- Recreates the 74 policies exactly as catalogued before this migration.
-- No policy expression, role grant, or row-access rule is intentionally changed.

ALTER TABLE "empyr_app"."admins" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."announcements" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."app_config" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."audit_logs" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."birthday_greetings" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."birthdays" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."chat_messages" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."community_images" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."community_post_comments" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."community_post_likes" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."community_posts" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."conversation_participants" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."conversations" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."directory_members" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."event_registrations" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."events" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."member_profiles" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."recognitions" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."resources" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."starships" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."transform_runs" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."user_fcm_tokens" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."user_moods" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."user_notifications" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."user_preferences" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."usernames" ENABLE ROW LEVEL SECURITY;

ALTER TABLE "empyr_app"."verification_tokens" ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "admins_read_self" ON "empyr_app"."admins";

CREATE POLICY "admins_read_self" ON "empyr_app"."admins" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "announcements_admin_delete" ON "empyr_app"."announcements";

CREATE POLICY "announcements_admin_delete" ON "empyr_app"."announcements" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "announcements_admin_insert" ON "empyr_app"."announcements";

CREATE POLICY "announcements_admin_insert" ON "empyr_app"."announcements" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "announcements_admin_update" ON "empyr_app"."announcements";

CREATE POLICY "announcements_admin_update" ON "empyr_app"."announcements" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "announcements_read_published" ON "empyr_app"."announcements";

CREATE POLICY "announcements_read_published" ON "empyr_app"."announcements" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((status = 'PUBLISHED'::text) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "app_config_admin_delete" ON "empyr_app"."app_config";

CREATE POLICY "app_config_admin_delete" ON "empyr_app"."app_config" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "app_config_admin_insert" ON "empyr_app"."app_config";

CREATE POLICY "app_config_admin_insert" ON "empyr_app"."app_config" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "app_config_admin_update" ON "empyr_app"."app_config";

CREATE POLICY "app_config_admin_update" ON "empyr_app"."app_config" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "app_config_read_firebase" ON "empyr_app"."app_config";

CREATE POLICY "app_config_read_firebase" ON "empyr_app"."app_config" AS PERMISSIVE FOR SELECT TO "anon"
USING (( SELECT empyr_private.is_firebase_user() AS is_firebase_user));

DROP POLICY IF EXISTS "audit_logs_admin_read" ON "empyr_app"."audit_logs";

CREATE POLICY "audit_logs_admin_read" ON "empyr_app"."audit_logs" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "birthday_greetings_delete_sender_or_admin" ON "empyr_app"."birthday_greetings";

CREATE POLICY "birthday_greetings_delete_sender_or_admin" ON "empyr_app"."birthday_greetings" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((sender_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "birthday_greetings_insert_sender" ON "empyr_app"."birthday_greetings";

CREATE POLICY "birthday_greetings_insert_sender" ON "empyr_app"."birthday_greetings" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (sender_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "birthday_greetings_read_participants" ON "empyr_app"."birthday_greetings";

CREATE POLICY "birthday_greetings_read_participants" ON "empyr_app"."birthday_greetings" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((sender_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR (recipient_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "birthdays_delete_self_or_admin" ON "empyr_app"."birthdays";

CREATE POLICY "birthdays_delete_self_or_admin" ON "empyr_app"."birthdays" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "birthdays_insert_self" ON "empyr_app"."birthdays";

CREATE POLICY "birthdays_insert_self" ON "empyr_app"."birthdays" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "birthdays_read_visible_or_self" ON "empyr_app"."birthdays";

CREATE POLICY "birthdays_read_visible_or_self" ON "empyr_app"."birthdays" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((NOT hidden) OR (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "birthdays_update_self_or_admin" ON "empyr_app"."birthdays";

CREATE POLICY "birthdays_update_self_or_admin" ON "empyr_app"."birthdays" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "messages_delete_sender_or_admin" ON "empyr_app"."chat_messages";

CREATE POLICY "messages_delete_sender_or_admin" ON "empyr_app"."chat_messages" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((sender_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "messages_insert_sender_participant" ON "empyr_app"."chat_messages";

CREATE POLICY "messages_insert_sender_participant" ON "empyr_app"."chat_messages" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (sender_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) AND (EXISTS ( SELECT 1
   FROM empyr_app.conversations c
  WHERE ((c.id = chat_messages.conversation_id) AND ((c.payload -> 'participantUids'::text) ? (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)))))));

DROP POLICY IF EXISTS "messages_read_participants" ON "empyr_app"."chat_messages";

CREATE POLICY "messages_read_participants" ON "empyr_app"."chat_messages" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (EXISTS ( SELECT 1
   FROM empyr_app.conversations c
  WHERE ((c.id = chat_messages.conversation_id) AND ((c.payload -> 'participantUids'::text) ? (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)))))));

DROP POLICY IF EXISTS "messages_update_sender_or_admin" ON "empyr_app"."chat_messages";

CREATE POLICY "messages_update_sender_or_admin" ON "empyr_app"."chat_messages" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((sender_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((sender_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "community_images_owner_or_admin" ON "empyr_app"."community_images";

CREATE POLICY "community_images_owner_or_admin" ON "empyr_app"."community_images" AS PERMISSIVE FOR ALL TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((owner_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((owner_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "comments_delete_author_or_admin" ON "empyr_app"."community_post_comments";

CREATE POLICY "comments_delete_author_or_admin" ON "empyr_app"."community_post_comments" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "comments_insert_author" ON "empyr_app"."community_post_comments";

CREATE POLICY "comments_insert_author" ON "empyr_app"."community_post_comments" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) AND (EXISTS ( SELECT 1
   FROM empyr_app.community_posts p
  WHERE (p.id = community_post_comments.post_id)))));

DROP POLICY IF EXISTS "comments_read_visible_posts" ON "empyr_app"."community_post_comments";

CREATE POLICY "comments_read_visible_posts" ON "empyr_app"."community_post_comments" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (EXISTS ( SELECT 1
   FROM empyr_app.community_posts p
  WHERE (p.id = community_post_comments.post_id)))));

DROP POLICY IF EXISTS "likes_delete_self_or_admin" ON "empyr_app"."community_post_likes";

CREATE POLICY "likes_delete_self_or_admin" ON "empyr_app"."community_post_likes" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "likes_insert_self" ON "empyr_app"."community_post_likes";

CREATE POLICY "likes_insert_self" ON "empyr_app"."community_post_likes" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) AND (EXISTS ( SELECT 1
   FROM empyr_app.community_posts p
  WHERE ((p.id = community_post_likes.post_id) AND ((p.status = 'PUBLISHED'::text) OR (p.author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))))));

DROP POLICY IF EXISTS "likes_read_visible_posts" ON "empyr_app"."community_post_likes";

CREATE POLICY "likes_read_visible_posts" ON "empyr_app"."community_post_likes" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (EXISTS ( SELECT 1
   FROM empyr_app.community_posts p
  WHERE (p.id = community_post_likes.post_id)))));

DROP POLICY IF EXISTS "posts_delete_author_or_admin" ON "empyr_app"."community_posts";

CREATE POLICY "posts_delete_author_or_admin" ON "empyr_app"."community_posts" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "posts_insert_author" ON "empyr_app"."community_posts";

CREATE POLICY "posts_insert_author" ON "empyr_app"."community_posts" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "posts_read_published_or_author" ON "empyr_app"."community_posts";

CREATE POLICY "posts_read_published_or_author" ON "empyr_app"."community_posts" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((status = 'PUBLISHED'::text) OR (author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "posts_update_author_or_admin" ON "empyr_app"."community_posts";

CREATE POLICY "posts_update_author_or_admin" ON "empyr_app"."community_posts" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((author_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "participants_delete_self_or_creator" ON "empyr_app"."conversation_participants";

CREATE POLICY "participants_delete_self_or_creator" ON "empyr_app"."conversation_participants" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR (EXISTS ( SELECT 1
   FROM empyr_app.conversations c
  WHERE ((c.id = conversation_participants.conversation_id) AND (c.created_by_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "participants_insert_creator_or_admin" ON "empyr_app"."conversation_participants";

CREATE POLICY "participants_insert_creator_or_admin" ON "empyr_app"."conversation_participants" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((EXISTS ( SELECT 1
   FROM empyr_app.conversations c
  WHERE ((c.id = conversation_participants.conversation_id) AND (c.created_by_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "participants_read_own_conversations" ON "empyr_app"."conversation_participants";

CREATE POLICY "participants_read_own_conversations" ON "empyr_app"."conversation_participants" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (EXISTS ( SELECT 1
   FROM empyr_app.conversations c
  WHERE ((c.id = conversation_participants.conversation_id) AND ((c.payload -> 'participantUids'::text) ? (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)))))));

DROP POLICY IF EXISTS "participants_update_self_or_creator" ON "empyr_app"."conversation_participants";

CREATE POLICY "participants_update_self_or_creator" ON "empyr_app"."conversation_participants" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR (EXISTS ( SELECT 1
   FROM empyr_app.conversations c
  WHERE ((c.id = conversation_participants.conversation_id) AND (c.created_by_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR (EXISTS ( SELECT 1
   FROM empyr_app.conversations c
  WHERE ((c.id = conversation_participants.conversation_id) AND (c.created_by_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "conversations_delete_creator_or_admin" ON "empyr_app"."conversations";

CREATE POLICY "conversations_delete_creator_or_admin" ON "empyr_app"."conversations" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((created_by_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "conversations_insert_creator" ON "empyr_app"."conversations";

CREATE POLICY "conversations_insert_creator" ON "empyr_app"."conversations" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (created_by_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) AND ((payload -> 'participantUids'::text) ? (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "conversations_read_participants" ON "empyr_app"."conversations";

CREATE POLICY "conversations_read_participants" ON "empyr_app"."conversations" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((payload -> 'participantUids'::text) ? (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "conversations_update_participants" ON "empyr_app"."conversations";

CREATE POLICY "conversations_update_participants" ON "empyr_app"."conversations" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((payload -> 'participantUids'::text) ? (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((payload -> 'participantUids'::text) ? (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "directory_members_read_published_or_owner" ON "empyr_app"."directory_members";

CREATE POLICY "directory_members_read_published_or_owner" ON "empyr_app"."directory_members" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((directory_status = 'PUBLISHED'::text) OR (owner_uid = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "registrations_delete_self_or_admin" ON "empyr_app"."event_registrations";

CREATE POLICY "registrations_delete_self_or_admin" ON "empyr_app"."event_registrations" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "registrations_insert_self" ON "empyr_app"."event_registrations";

CREATE POLICY "registrations_insert_self" ON "empyr_app"."event_registrations" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "registrations_read_own_or_admin" ON "empyr_app"."event_registrations";

CREATE POLICY "registrations_read_own_or_admin" ON "empyr_app"."event_registrations" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "registrations_update_self_or_admin" ON "empyr_app"."event_registrations";

CREATE POLICY "registrations_update_self_or_admin" ON "empyr_app"."event_registrations" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "events_admin_delete" ON "empyr_app"."events";

CREATE POLICY "events_admin_delete" ON "empyr_app"."events" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "events_admin_insert" ON "empyr_app"."events";

CREATE POLICY "events_admin_insert" ON "empyr_app"."events" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "events_admin_update" ON "empyr_app"."events";

CREATE POLICY "events_admin_update" ON "empyr_app"."events" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "events_read_published" ON "empyr_app"."events";

CREATE POLICY "events_read_published" ON "empyr_app"."events" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((status = ANY (ARRAY['UPCOMING'::text, 'COMPLETED'::text])) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "member_profiles_read_self_or_admin" ON "empyr_app"."member_profiles";

CREATE POLICY "member_profiles_read_self_or_admin" ON "empyr_app"."member_profiles" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text)) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "recognitions_admin_delete" ON "empyr_app"."recognitions";

CREATE POLICY "recognitions_admin_delete" ON "empyr_app"."recognitions" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "recognitions_admin_insert" ON "empyr_app"."recognitions";

CREATE POLICY "recognitions_admin_insert" ON "empyr_app"."recognitions" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "recognitions_admin_update" ON "empyr_app"."recognitions";

CREATE POLICY "recognitions_admin_update" ON "empyr_app"."recognitions" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "recognitions_read_published" ON "empyr_app"."recognitions";

CREATE POLICY "recognitions_read_published" ON "empyr_app"."recognitions" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((status = 'PUBLISHED'::text) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "resources_admin_delete" ON "empyr_app"."resources";

CREATE POLICY "resources_admin_delete" ON "empyr_app"."resources" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "resources_admin_insert" ON "empyr_app"."resources";

CREATE POLICY "resources_admin_insert" ON "empyr_app"."resources" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "resources_admin_update" ON "empyr_app"."resources";

CREATE POLICY "resources_admin_update" ON "empyr_app"."resources" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "resources_read_published" ON "empyr_app"."resources";

CREATE POLICY "resources_read_published" ON "empyr_app"."resources" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((status = 'PUBLISHED'::text) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "starships_admin_delete" ON "empyr_app"."starships";

CREATE POLICY "starships_admin_delete" ON "empyr_app"."starships" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "starships_admin_insert" ON "empyr_app"."starships";

CREATE POLICY "starships_admin_insert" ON "empyr_app"."starships" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "starships_admin_update" ON "empyr_app"."starships";

CREATE POLICY "starships_admin_update" ON "empyr_app"."starships" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin)));

DROP POLICY IF EXISTS "starships_read_active" ON "empyr_app"."starships";

CREATE POLICY "starships_read_active" ON "empyr_app"."starships" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND ((status = ANY (ARRAY['ACTIVE'::text, 'CHARTERING'::text])) OR ( SELECT empyr_private.is_firebase_admin() AS is_firebase_admin))));

DROP POLICY IF EXISTS "transform_runs_deny_client" ON "empyr_app"."transform_runs";

CREATE POLICY "transform_runs_deny_client" ON "empyr_app"."transform_runs" AS PERMISSIVE FOR ALL TO "anon", "authenticated"
USING (false)
WITH CHECK (false);

DROP POLICY IF EXISTS "fcm_tokens_own_rows" ON "empyr_app"."user_fcm_tokens";

CREATE POLICY "fcm_tokens_own_rows" ON "empyr_app"."user_fcm_tokens" AS PERMISSIVE FOR ALL TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "moods_own_rows" ON "empyr_app"."user_moods";

CREATE POLICY "moods_own_rows" ON "empyr_app"."user_moods" AS PERMISSIVE FOR ALL TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "notifications_delete_own" ON "empyr_app"."user_notifications";

CREATE POLICY "notifications_delete_own" ON "empyr_app"."user_notifications" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "notifications_read_own" ON "empyr_app"."user_notifications";

CREATE POLICY "notifications_read_own" ON "empyr_app"."user_notifications" AS PERMISSIVE FOR SELECT TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "notifications_update_own" ON "empyr_app"."user_notifications";

CREATE POLICY "notifications_update_own" ON "empyr_app"."user_notifications" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "preferences_own_rows" ON "empyr_app"."user_preferences";

CREATE POLICY "preferences_own_rows" ON "empyr_app"."user_preferences" AS PERMISSIVE FOR ALL TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "usernames_delete_self" ON "empyr_app"."usernames";

CREATE POLICY "usernames_delete_self" ON "empyr_app"."usernames" AS PERMISSIVE FOR DELETE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "usernames_insert_self" ON "empyr_app"."usernames";

CREATE POLICY "usernames_insert_self" ON "empyr_app"."usernames" AS PERMISSIVE FOR INSERT TO "anon"
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "usernames_read_firebase_users" ON "empyr_app"."usernames";

CREATE POLICY "usernames_read_firebase_users" ON "empyr_app"."usernames" AS PERMISSIVE FOR SELECT TO "anon"
USING (( SELECT empyr_private.is_firebase_user() AS is_firebase_user));

DROP POLICY IF EXISTS "usernames_update_self" ON "empyr_app"."usernames";

CREATE POLICY "usernames_update_self" ON "empyr_app"."usernames" AS PERMISSIVE FOR UPDATE TO "anon"
USING ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))))
WITH CHECK ((( SELECT empyr_private.is_firebase_user() AS is_firebase_user) AND (user_id = (( SELECT auth.jwt() AS jwt) ->> 'sub'::text))));

DROP POLICY IF EXISTS "verification_tokens_deny_client" ON "empyr_app"."verification_tokens";

CREATE POLICY "verification_tokens_deny_client" ON "empyr_app"."verification_tokens" AS PERMISSIVE FOR ALL TO "anon", "authenticated"
USING (false)
WITH CHECK (false);

DO $empyr_realtime$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY['announcements', 'birthdays', 'birthday_greetings', 'chat_messages', 'community_post_comments', 'community_post_likes', 'community_posts', 'conversation_participants', 'conversations', 'directory_members', 'event_registrations', 'events', 'member_profiles', 'recognitions', 'resources', 'starships', 'user_moods', 'user_notifications', 'user_preferences'] LOOP
    IF NOT EXISTS (
      SELECT 1 FROM pg_publication_tables
      WHERE pubname = 'supabase_realtime'
        AND schemaname = 'empyr_app'
        AND tablename = t
    ) THEN
      EXECUTE format('ALTER PUBLICATION supabase_realtime ADD TABLE %I.%I', 'empyr_app', t);
    END IF;
  END LOOP;
END
$empyr_realtime$;



-- Restrict comments and likes on unpublished posts to the post author and admins.
DROP POLICY IF EXISTS comments_read_visible_posts ON empyr_app.community_post_comments;
CREATE POLICY comments_read_visible_posts
ON empyr_app.community_post_comments
FOR SELECT TO anon
USING (
  empyr_private.is_firebase_user()
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = (auth.jwt() ->> 'sub')
        OR empyr_private.is_firebase_admin()
      )
  )
);

DROP POLICY IF EXISTS comments_insert_author ON empyr_app.community_post_comments;
CREATE POLICY comments_insert_author
ON empyr_app.community_post_comments
FOR INSERT TO anon
WITH CHECK (
  empyr_private.is_firebase_user()
  AND author_uid = (auth.jwt() ->> 'sub')
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = (auth.jwt() ->> 'sub')
        OR empyr_private.is_firebase_admin()
      )
  )
);

DROP POLICY IF EXISTS likes_read_visible_posts ON empyr_app.community_post_likes;
CREATE POLICY likes_read_visible_posts
ON empyr_app.community_post_likes
FOR SELECT TO anon
USING (
  empyr_private.is_firebase_user()
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_likes.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = (auth.jwt() ->> 'sub')
        OR empyr_private.is_firebase_admin()
      )
  )
);



DROP POLICY IF EXISTS comments_read_visible_posts ON empyr_app.community_post_comments;
CREATE POLICY comments_read_visible_posts
ON empyr_app.community_post_comments
FOR SELECT TO anon
USING (
  (SELECT empyr_private.is_firebase_user())
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = ((SELECT auth.jwt()) ->> 'sub')
        OR (SELECT empyr_private.is_firebase_admin())
      )
  )
);

DROP POLICY IF EXISTS comments_insert_author ON empyr_app.community_post_comments;
CREATE POLICY comments_insert_author
ON empyr_app.community_post_comments
FOR INSERT TO anon
WITH CHECK (
  (SELECT empyr_private.is_firebase_user())
  AND author_uid = ((SELECT auth.jwt()) ->> 'sub')
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = ((SELECT auth.jwt()) ->> 'sub')
        OR (SELECT empyr_private.is_firebase_admin())
      )
  )
);

DROP POLICY IF EXISTS likes_read_visible_posts ON empyr_app.community_post_likes;
CREATE POLICY likes_read_visible_posts
ON empyr_app.community_post_likes
FOR SELECT TO anon
USING (
  (SELECT empyr_private.is_firebase_user())
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_likes.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = ((SELECT auth.jwt()) ->> 'sub')
        OR (SELECT empyr_private.is_firebase_admin())
      )
  )
);
