-- Server-side expiry removes stale pin metadata even when every client is closed.
CREATE OR REPLACE FUNCTION empyr_private.expire_empyr_message_pins()
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_expired integer := 0;
BEGIN
  UPDATE empyr_app.chat_messages
     SET payload = COALESCE(payload, '{}'::jsonb)
                   - 'isPinned' - 'pinnedByUid' - 'pinnedAt'
   WHERE payload ->> 'isPinned' = 'true'
     AND COALESCE(
       NULLIF(payload ->> 'pinnedAt', '')::timestamptz,
       created_at
     ) <= pg_catalog.now() - interval '24 hours';

  GET DIAGNOSTICS v_expired = ROW_COUNT;
  RETURN v_expired;
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.expire_empyr_message_pins()
  FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.toggle_empyr_message_pin(p_conversation_id text, p_message_id text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
DECLARE
  v_uid text := (SELECT auth.jwt() ->> 'sub');
  v_conversation empyr_app.conversations%ROWTYPE;
  v_payload jsonb;
  v_participants jsonb;
  v_names jsonb;
  v_unread jsonb;
  v_last_message_by_uid jsonb;
  v_display_texts jsonb := '{}'::jsonb;
  v_message_payload jsonb;
  v_is_pinned boolean;
  v_actor_name text;
  v_body text;
  v_event_type text;
  v_event_id text;
  v_notification_id text;
  v_participant_uid text;
  v_next_unread integer;
  v_now timestamptz := pg_catalog.now();
BEGIN
  IF v_uid IS NULL OR v_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_conversation_id IS NULL OR p_conversation_id = ''
     OR p_message_id IS NULL OR p_message_id = '' THEN
    RAISE EXCEPTION 'Conversation and message IDs are required';
  END IF;

  SELECT c.*
    INTO v_conversation
    FROM empyr_app.conversations AS c
   WHERE c.id = p_conversation_id
   FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Conversation not found';
  END IF;

  v_payload := COALESCE(v_conversation.payload, '{}'::jsonb);
  v_participants := COALESCE(v_payload -> 'participantUids', '[]'::jsonb);
  IF jsonb_typeof(v_participants) <> 'array'
     OR NOT (v_participants ? v_uid) THEN
    RAISE EXCEPTION 'You are no longer a member of this conversation';
  END IF;

  SELECT m.payload
    INTO v_message_payload
    FROM empyr_app.chat_messages AS m
   WHERE m.conversation_id = p_conversation_id
     AND m.id = p_message_id
   FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Message not found or unavailable';
  END IF;
  IF COALESCE(v_message_payload ->> 'messageType', '') = 'SYSTEM' THEN
    RAISE EXCEPTION 'System messages cannot be pinned';
  END IF;

  -- An expired or legacy pin is treated as unpinned when a member acts on it.
  v_is_pinned :=
    COALESCE((v_message_payload ->> 'isPinned')::boolean, false)
    AND COALESCE(
      NULLIF(v_message_payload ->> 'pinnedAt', '')::timestamptz,
      '-infinity'::timestamptz
    ) > v_now - interval '24 hours';

  IF v_is_pinned THEN
    UPDATE empyr_app.chat_messages
       SET payload = COALESCE(v_message_payload, '{}'::jsonb)
                     - 'isPinned' - 'pinnedByUid' - 'pinnedAt'
     WHERE conversation_id = p_conversation_id
       AND id = p_message_id;
    v_body := COALESCE(NULLIF(v_payload -> 'participantNames' ->> v_uid, ''), 'A member')
              || ' unpinned a message.';
    v_event_type := 'MESSAGE_UNPINNED';
  ELSE
    UPDATE empyr_app.chat_messages
       SET payload = COALESCE(v_message_payload, '{}'::jsonb)
                     || jsonb_build_object(
                       'isPinned', true,
                       'pinnedByUid', v_uid,
                       'pinnedAt', v_now
                     )
     WHERE conversation_id = p_conversation_id
       AND id = p_message_id;
    v_body := COALESCE(NULLIF(v_payload -> 'participantNames' ->> v_uid, ''), 'A member')
              || ' pinned a message.';
    v_event_type := 'MESSAGE_PINNED';
  END IF;

  v_names := COALESCE(v_payload -> 'participantNames', '{}'::jsonb);
  v_actor_name := COALESCE(NULLIF(v_names ->> v_uid, ''), 'A member');
  v_unread := COALESCE(v_payload -> 'unreadCounts', '{}'::jsonb);
  v_last_message_by_uid := COALESCE(v_payload -> 'lastMessageByUid', '{}'::jsonb);
  v_body := v_actor_name || CASE WHEN v_is_pinned
    THEN ' unpinned a message.'
    ELSE ' pinned a message.'
  END;

  FOR v_participant_uid IN
    SELECT jsonb_array_elements_text(v_participants)
  LOOP
    v_display_texts := jsonb_set(v_display_texts, ARRAY[v_participant_uid], to_jsonb(v_body), true);
    v_last_message_by_uid := jsonb_set(v_last_message_by_uid, ARRAY[v_participant_uid], to_jsonb(v_body), true);
    v_next_unread := CASE
      WHEN v_participant_uid = v_uid THEN 0
      ELSE GREATEST(COALESCE((v_unread ->> v_participant_uid)::integer, 0), 0) + 1
    END;
    v_unread := jsonb_set(v_unread, ARRAY[v_participant_uid], to_jsonb(v_next_unread), true);
  END LOOP;

  v_event_id := 'sys_' || md5(
    p_conversation_id || ':' || v_event_type || ':' || p_message_id || ':' || v_now::text
  );

  UPDATE empyr_app.conversations
     SET payload = v_payload || jsonb_build_object(
       'lastMessage', v_body,
       'lastMessageByUid', v_last_message_by_uid,
       'lastSenderUid', v_uid,
       'unreadCounts', v_unread,
       'lastSystemEventId', v_event_id
     ),
     last_message_at = v_now,
     updated_at = v_now
   WHERE id = p_conversation_id;

  UPDATE empyr_app.conversation_participants AS cp
     SET deleted_for = false,
         unread_count = COALESCE((v_unread ->> cp.user_id)::integer, 0)
   WHERE cp.conversation_id = p_conversation_id
     AND cp.user_id IN (SELECT jsonb_array_elements_text(v_participants));

  INSERT INTO empyr_app.chat_messages(id, conversation_id, sender_uid, body, payload, created_at)
  VALUES (
    v_event_id, p_conversation_id, v_uid, v_body,
    jsonb_build_object(
      'participantUids', v_participants,
      'messageType', 'SYSTEM',
      'systemEventType', v_event_type,
      'actorUid', v_uid,
      'senderScreenName', v_actor_name,
      'pinnedMessageId', p_message_id,
      'displayTextByUid', v_display_texts
    ),
    v_now
  );

  FOR v_participant_uid IN
    SELECT jsonb_array_elements_text(v_participants)
  LOOP
    IF v_participant_uid = v_uid THEN CONTINUE; END IF;
    v_notification_id := 'group_event_' || md5(v_event_id || ':' || v_participant_uid);
    INSERT INTO empyr_app.user_notifications(id, user_id, category, read, payload, created_at)
    VALUES (
      v_notification_id,
      v_participant_uid,
      'MESSAGE',
      false,
      jsonb_build_object(
        'title', COALESCE(NULLIF(v_payload ->> 'groupName', ''), v_actor_name),
        'body', v_body,
        'targetRoute', 'chat',
        'targetId', p_conversation_id
      ),
      v_now
    )
    ON CONFLICT (id) DO NOTHING;
  END LOOP;

  RETURN jsonb_build_object(
    'ok', true,
    'pinned', NOT v_is_pinned,
    'pinnedAt', CASE WHEN v_is_pinned THEN NULL ELSE v_now END,
    'systemMessageId', v_event_id
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.toggle_empyr_message_pin(text, text)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.toggle_empyr_message_pin(text, text)
  TO anon, authenticated;

SELECT cron.schedule(
  'expire-empyr-message-pins',
  '* * * * *',
  'SELECT empyr_private.expire_empyr_message_pins();'
);
