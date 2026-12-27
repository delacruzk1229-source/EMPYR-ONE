-- Atomically persist a message and update its conversation preview/unread counters.
-- Firebase remains the identity provider; the caller's Firebase JWT is validated
-- before any write. This RPC is intentionally callable by the anon PostgREST role
-- because Firebase third-party tokens are mapped to anon in this project.

CREATE OR REPLACE FUNCTION public.send_empyr_message(
  p_message_id text,
  p_conversation_id text,
  p_sender_screen_name text,
  p_body text,
  p_message_payload jsonb DEFAULT '{}'::jsonb
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid text;
  v_conversation empyr_app.conversations%ROWTYPE;
  v_payload jsonb;
  v_participants jsonb;
  v_unread jsonb;
  v_deleted_for jsonb;
  v_participant_uid text;
  v_next_unread integer;
  v_preview text;
  v_now timestamptz := pg_catalog.now();
  v_is_group boolean;
  v_message_payload jsonb;
BEGIN
  IF NOT (SELECT empyr_private.is_firebase_user()) THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;

  v_uid := (SELECT auth.jwt()) ->> 'sub';
  IF v_uid IS NULL OR v_uid = '' THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;

  IF p_message_id IS NULL OR p_message_id !~ '^msg_[A-Za-z0-9_-]{1,80}$' THEN
    RAISE EXCEPTION 'Invalid message ID';
  END IF;
  IF p_conversation_id IS NULL OR p_conversation_id = '' THEN
    RAISE EXCEPTION 'Conversation ID is required';
  END IF;
  IF p_body IS NULL OR pg_catalog.length(pg_catalog.btrim(p_body)) = 0
     OR pg_catalog.length(pg_catalog.btrim(p_body)) > 2000 THEN
    RAISE EXCEPTION 'Message body must contain 1 to 2000 characters';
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

  v_is_group := COALESCE(v_conversation.is_group, false)
                OR COALESCE(v_payload ->> 'isGroup' = 'true', false);
  v_preview := CASE
    WHEN v_is_group THEN pg_catalog.left(COALESCE(p_sender_screen_name, 'Member'), 24)
                         || ': ' || pg_catalog.left(pg_catalog.btrim(p_body), 150)
    ELSE pg_catalog.left(pg_catalog.btrim(p_body), 180)
  END;

  v_unread := COALESCE(v_payload -> 'unreadCounts', '{}'::jsonb);
  FOR v_participant_uid IN
    SELECT jsonb_array_elements_text(v_participants)
  LOOP
    v_next_unread := CASE
      WHEN v_participant_uid = v_uid THEN 0
      ELSE GREATEST(COALESCE((v_unread ->> v_participant_uid)::integer, 0), 0) + 1
    END;
    v_unread := jsonb_set(
      v_unread,
      ARRAY[v_participant_uid],
      to_jsonb(v_next_unread),
      true
    );
  END LOOP;

  SELECT COALESCE(jsonb_agg(to_jsonb(d.value)), '[]'::jsonb)
    INTO v_deleted_for
    FROM jsonb_array_elements_text(COALESCE(v_payload -> 'deletedFor', '[]'::jsonb)) AS d(value)
   WHERE d.value <> v_uid;

  v_message_payload :=
    COALESCE(p_message_payload, '{}'::jsonb)
    || jsonb_build_object(
      'participantUids', v_participants,
      'senderScreenName', pg_catalog.left(COALESCE(p_sender_screen_name, ''), 100)
    );

  INSERT INTO empyr_app.chat_messages (
    id, conversation_id, sender_uid, body, payload, created_at
  ) VALUES (
    p_message_id, p_conversation_id, v_uid, pg_catalog.btrim(p_body),
    v_message_payload, v_now
  );

  UPDATE empyr_app.conversations
     SET payload = v_payload
       || jsonb_build_object(
         'lastMessage', v_preview,
         'lastSenderUid', v_uid,
         'unreadCounts', v_unread,
         'deletedFor', v_deleted_for
       ),
         last_message_at = v_now,
         updated_at = v_now
   WHERE id = p_conversation_id;

  UPDATE empyr_app.conversation_participants AS cp
     SET unread_count = CASE
           WHEN cp.user_id = v_uid THEN 0
           ELSE cp.unread_count + 1
         END,
         deleted_for = CASE
           WHEN cp.user_id = v_uid THEN false
           ELSE cp.deleted_for
         END
   WHERE cp.conversation_id = p_conversation_id
     AND v_participants ? cp.user_id;

  RETURN jsonb_build_object(
    'messageId', p_message_id,
    'conversationId', p_conversation_id,
    'createdAt', v_now
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.send_empyr_message(text, text, text, text, jsonb)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.send_empyr_message(text, text, text, text, jsonb)
  TO anon;
