-- Recalculate Inbox previews independently for every historical participant.
-- A removed member's last visible event must not be erased when a current member
-- deletes a later message.
CREATE OR REPLACE FUNCTION public.delete_empyr_message(
  p_conversation_id text,
  p_message_id text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid text := (SELECT auth.jwt() ->> 'sub');
  v_conversation empyr_app.conversations%ROWTYPE;
  v_message empyr_app.chat_messages%ROWTYPE;
  v_latest empyr_app.chat_messages%ROWTYPE;
  v_user_latest empyr_app.chat_messages%ROWTYPE;
  v_payload jsonb;
  v_last_message_by_uid jsonb;
  v_user_payload jsonb;
  v_preview text;
  v_user_preview text;
  v_participant_uid text;
  v_sender_name text;
  v_is_group boolean;
BEGIN
  IF v_uid IS NULL OR v_uid = ''
     OR NOT empyr_private.is_firebase_approved_member() THEN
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
  IF NOT FOUND
     OR NOT COALESCE((v_conversation.payload -> 'participantUids') ? v_uid, false) THEN
    RAISE EXCEPTION 'You are no longer a member of this conversation';
  END IF;

  SELECT m.*
    INTO v_message
    FROM empyr_app.chat_messages AS m
   WHERE m.id = p_message_id
     AND m.conversation_id = p_conversation_id
   FOR UPDATE;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('ok', true, 'deleted', false);
  END IF;
  IF COALESCE(v_message.payload ->> 'messageType', '') = 'SYSTEM' THEN
    RAISE EXCEPTION 'System messages cannot be deleted';
  END IF;
  IF v_message.sender_uid <> v_uid THEN
    RAISE EXCEPTION 'You can only delete your own messages';
  END IF;

  DELETE FROM empyr_app.chat_messages
   WHERE id = p_message_id
     AND conversation_id = p_conversation_id
     AND sender_uid = v_uid;

  SELECT m.*
    INTO v_latest
    FROM empyr_app.chat_messages AS m
   WHERE m.conversation_id = p_conversation_id
   ORDER BY m.created_at DESC, m.id DESC
   LIMIT 1;

  v_payload := COALESCE(v_conversation.payload, '{}'::jsonb);
  v_is_group := COALESCE(v_conversation.is_group, false)
    OR COALESCE(v_payload ->> 'isGroup' = 'true', false);
  IF v_latest.id IS NULL THEN
    v_preview := '';
  ELSIF v_is_group THEN
    v_preview := pg_catalog.left(
      COALESCE(v_latest.payload ->> 'senderScreenName', 'Member'), 24
    ) || ': ' || pg_catalog.left(COALESCE(v_latest.body, ''), 150);
  ELSE
    v_preview := pg_catalog.left(COALESCE(v_latest.body, ''), 180);
  END IF;

  v_last_message_by_uid := COALESCE(v_payload -> 'lastMessageByUid', '{}'::jsonb);
  FOR v_participant_uid IN
    SELECT DISTINCT eligible.user_id
    FROM (
      SELECT jsonb_array_elements_text(
        COALESCE(m.payload -> 'participantUids', '[]'::jsonb)
      ) AS user_id
      FROM empyr_app.chat_messages AS m
      WHERE m.conversation_id = p_conversation_id
      UNION
      SELECT jsonb_array_elements_text(
        COALESCE(v_payload -> 'participantUids', '[]'::jsonb)
      )
      UNION
      SELECT jsonb_object_keys(v_last_message_by_uid)
    ) AS eligible
    WHERE eligible.user_id IS NOT NULL AND eligible.user_id <> ''
  LOOP
    SELECT m.*
      INTO v_user_latest
      FROM empyr_app.chat_messages AS m
     WHERE m.conversation_id = p_conversation_id
       AND COALESCE(m.payload -> 'participantUids', '[]'::jsonb) ? v_participant_uid
     ORDER BY m.created_at DESC, m.id DESC
     LIMIT 1;

    IF FOUND THEN
      v_user_payload := COALESCE(v_user_latest.payload, '{}'::jsonb);
      IF COALESCE(v_user_payload ->> 'messageType', '') = 'SYSTEM' THEN
        v_user_preview := COALESCE(
          NULLIF(v_user_payload -> 'displayTextByUid' ->> v_participant_uid, ''),
          v_user_latest.body,
          ''
        );
      ELSIF v_is_group THEN
        v_sender_name := COALESCE(
          NULLIF(v_user_payload ->> 'senderScreenName', ''),
          'Member'
        );
        v_user_preview := pg_catalog.left(v_sender_name, 24)
          || ': ' || pg_catalog.left(COALESCE(v_user_latest.body, ''), 150);
      ELSE
        v_user_preview := pg_catalog.left(COALESCE(v_user_latest.body, ''), 180);
      END IF;
      v_last_message_by_uid := jsonb_set(
        v_last_message_by_uid,
        ARRAY[v_participant_uid],
        to_jsonb(v_user_preview),
        true
      );
    ELSE
      v_last_message_by_uid := v_last_message_by_uid - v_participant_uid;
    END IF;
  END LOOP;

  UPDATE empyr_app.conversations
     SET payload = v_payload || jsonb_build_object(
       'lastMessage', v_preview,
       'lastMessageByUid', v_last_message_by_uid,
       'lastSenderUid', COALESCE(v_latest.sender_uid, '')
     ),
     last_message_at = v_latest.created_at,
     updated_at = pg_catalog.now()
   WHERE id = p_conversation_id;

  RETURN jsonb_build_object('ok', true, 'deleted', true);
END;
$function$;

REVOKE ALL ON FUNCTION public.delete_empyr_message(text, text)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.delete_empyr_message(text, text)
  TO anon, authenticated;
