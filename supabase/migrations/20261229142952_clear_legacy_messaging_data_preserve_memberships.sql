-- Clear only legacy messaging content and delivery records.
-- Preserve conversations, conversation_participants, group membership periods,
-- per-user archive/pin/delete settings, FCM tokens, all profiles, Starships,
-- community content, event photos, and every non-messaging notification.
DO $reset_messaging$
DECLARE
  v_message_notification_ids text[];
  v_messaging_outbox_ids bigint[];
BEGIN
  SELECT COALESCE(array_agg(n.id), ARRAY[]::text[])
    INTO v_message_notification_ids
    FROM empyr_app.user_notifications AS n
   WHERE lower(COALESCE(n.category, '')) = 'message';

  SELECT COALESCE(array_agg(o.id), ARRAY[]::bigint[])
    INTO v_messaging_outbox_ids
    FROM empyr_private.push_notification_outbox AS o
   WHERE o.source_table IN ('chat_messages', 'group_membership')
      OR (
        o.source_table = 'user_notifications'
        AND o.source_id = ANY(v_message_notification_ids)
      );

  DELETE FROM empyr_private.push_notification_deliveries AS d
   WHERE d.outbox_id = ANY(v_messaging_outbox_ids);

  DELETE FROM empyr_private.push_notification_outbox AS o
   WHERE o.id = ANY(v_messaging_outbox_ids);

  DELETE FROM empyr_app.user_notifications AS n
   WHERE n.id = ANY(v_message_notification_ids);

  -- Message bodies, system events, reactions, pins, and base64 photo attachments
  -- are all stored in chat_messages; no separate messaging storage bucket exists.
  DELETE FROM empyr_app.chat_messages;

  -- Keep each conversation and its members, but remove stale message previews,
  -- unread counts, and Seen/read receipts for the new clean messaging start.
  UPDATE empyr_app.conversations AS c
     SET payload = (
       COALESCE(c.payload, '{}'::jsonb)
         - 'lastMessageAt'
         - 'lastSystemEventId'
     ) || jsonb_build_object(
       'lastMessage', '',
       'lastSenderUid', '',
       'lastMessageByUid', '{}'::jsonb,
       'readAtByUid', '{}'::jsonb,
       'unreadCounts', COALESCE((
         SELECT jsonb_object_agg(members.user_id, to_jsonb(0))
         FROM (
           SELECT jsonb_array_elements_text(
             COALESCE(c.payload -> 'participantUids', '[]'::jsonb)
           ) AS user_id
           UNION
           SELECT jsonb_object_keys(
             COALESCE(c.payload -> 'unreadCounts', '{}'::jsonb)
           ) AS user_id
         ) AS members
         WHERE members.user_id IS NOT NULL AND members.user_id <> ''
       ), '{}'::jsonb)
     ),
     last_message_at = NULL,
     updated_at = pg_catalog.now();

  UPDATE empyr_app.conversation_participants
     SET unread_count = 0;
END
$reset_messaging$;
