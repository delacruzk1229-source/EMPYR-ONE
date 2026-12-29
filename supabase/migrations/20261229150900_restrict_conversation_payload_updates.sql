-- Keep conversation membership and leadership fields server-managed.
-- Clients may request a safe preview recomputation, but cannot write the payload.
CREATE OR REPLACE FUNCTION public.refresh_empyr_conversation_preview(
  p_conversation_id text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_actor_uid text := (SELECT auth.jwt() ->> 'sub');
  v_conversation empyr_app.conversations%ROWTYPE;
  v_payload jsonb;
  v_participants jsonb;
  v_last_message_by_uid jsonb;
  v_member_uid text;
  v_latest record;
  v_global record;
  v_preview text;
  v_preview_body text;
  v_sender_name text;
  v_image_count integer;
  v_is_group boolean;
  v_actor_preview text := '';
BEGIN
  IF v_actor_uid IS NULL OR v_actor_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_conversation_id IS NULL OR p_conversation_id = ''
     OR length(p_conversation_id) > 128 THEN
    RAISE EXCEPTION 'Invalid conversation';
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
     OR NOT (v_participants ? v_actor_uid) THEN
    RAISE EXCEPTION 'You are no longer a member of this conversation';
  END IF;

  v_is_group := COALESCE(v_conversation.is_group, false)
                OR COALESCE(v_payload ->> 'isGroup' = 'true', false);
  v_last_message_by_uid := COALESCE(v_payload -> 'lastMessageByUid', '{}'::jsonb);

  -- Recompute each active member's preview from the newest message whose
  -- immutable participant snapshot includes that member. This preserves
  -- absence-period privacy for members who were later re-added.
  FOR v_member_uid IN
    SELECT jsonb_array_elements_text(v_participants)
  LOOP
    v_preview := '';
    v_preview_body := '';
    SELECT m.id, m.body, m.sender_uid, m.created_at, m.payload
      INTO v_latest
      FROM empyr_app.chat_messages AS m
     WHERE m.conversation_id = p_conversation_id
       AND COALESCE(m.payload -> 'participantUids', '[]'::jsonb) ? v_member_uid
     ORDER BY m.created_at DESC, m.id DESC
     LIMIT 1;

    IF FOUND THEN
      IF COALESCE(v_latest.payload ->> 'messageType', '') = 'SYSTEM' THEN
        v_preview := COALESCE(
          NULLIF(v_latest.payload -> 'displayTextByUid' ->> v_member_uid, ''),
          v_latest.body,
          ''
        );
      ELSE
        v_preview_body := COALESCE(v_latest.body, '');
        IF COALESCE(v_latest.payload ->> 'imageBase64', '') <> ''
           AND COALESCE(v_latest.payload ->> 'imageGroupId', '') <> '' THEN
          SELECT count(*)::integer
            INTO v_image_count
            FROM empyr_app.chat_messages AS photo
           WHERE photo.conversation_id = p_conversation_id
             AND photo.payload ->> 'imageGroupId' = v_latest.payload ->> 'imageGroupId'
             AND COALESCE(photo.payload ->> 'imageBase64', '') <> ''
             AND COALESCE(photo.payload -> 'participantUids', '[]'::jsonb) ? v_member_uid;
          IF v_image_count > 1 THEN
            v_preview_body := 'Photos';
          END IF;
        END IF;

        IF v_is_group THEN
          v_sender_name := COALESCE(
            NULLIF(v_latest.payload ->> 'senderScreenName', ''),
            NULLIF(v_payload -> 'participantNames' ->> v_latest.sender_uid, ''),
            'Member'
          );
          v_preview := left(v_sender_name, 24) || ': ' || left(btrim(v_preview_body), 150);
        ELSE
          v_preview := left(btrim(v_preview_body), 180);
        END IF;
      END IF;
      v_last_message_by_uid := jsonb_set(
        v_last_message_by_uid, ARRAY[v_member_uid], to_jsonb(v_preview), true
      );
    ELSE
      v_last_message_by_uid := jsonb_set(
        v_last_message_by_uid, ARRAY[v_member_uid], '""'::jsonb, true
      );
    END IF;

    IF v_member_uid = v_actor_uid THEN
      v_actor_preview := v_preview;
    END IF;
  END LOOP;

  SELECT m.id, m.body, m.sender_uid, m.created_at, m.payload
    INTO v_global
    FROM empyr_app.chat_messages AS m
   WHERE m.conversation_id = p_conversation_id
   ORDER BY m.created_at DESC, m.id DESC
   LIMIT 1;

  UPDATE empyr_app.conversations
     SET payload = v_payload || jsonb_build_object(
       'lastMessage', CASE
         WHEN COALESCE(v_global.payload ->> 'messageType', '') = 'SYSTEM'
           THEN COALESCE(v_global.body, '')
         ELSE COALESCE(NULLIF(v_actor_preview, ''), COALESCE(v_global.body, ''))
       END,
       'lastMessageByUid', v_last_message_by_uid,
       'lastSenderUid', COALESCE(v_global.sender_uid, ''),
       'lastSystemEventId', CASE
         WHEN COALESCE(v_global.payload ->> 'messageType', '') = 'SYSTEM'
           THEN v_global.id
         ELSE v_payload ->> 'lastSystemEventId'
       END
     ),
     last_message_at = v_global.created_at,
     updated_at = pg_catalog.now()
   WHERE id = p_conversation_id;

  RETURN jsonb_build_object('ok', true, 'conversationId', p_conversation_id);
END;
$function$;

REVOKE ALL ON FUNCTION public.refresh_empyr_conversation_preview(text)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.refresh_empyr_conversation_preview(text)
  TO anon, authenticated;

REVOKE UPDATE ON TABLE empyr_app.conversations
  FROM PUBLIC, anon, authenticated;
