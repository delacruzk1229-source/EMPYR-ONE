-- Route group name/photo changes through one authorized server operation.
-- Each change creates a participant-scoped system message and Inbox preview.
CREATE OR REPLACE FUNCTION public.update_empyr_group_details(
  p_conversation_id text,
  p_group_name text,
  p_group_photo_data text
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
  v_names jsonb;
  v_display_texts jsonb := '{}'::jsonb;
  v_unread jsonb;
  v_last_message_by_uid jsonb;
  v_clean_name text;
  v_clean_photo text;
  v_name_changed boolean;
  v_photo_changed boolean;
  v_actor_name text;
  v_body text;
  v_message_id text;
  v_uid text;
  v_now timestamptz := pg_catalog.now();
  v_notification_id text;
BEGIN
  IF v_actor_uid IS NULL OR v_actor_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_conversation_id IS NULL OR length(p_conversation_id) > 128 THEN
    RAISE EXCEPTION 'Invalid group conversation';
  END IF;
  v_clean_name := left(btrim(COALESCE(p_group_name, '')), 60);
  v_clean_photo := COALESCE(p_group_photo_data, '');
  IF v_clean_name = '' THEN
    RAISE EXCEPTION 'Group name cannot be empty';
  END IF;
  IF length(v_clean_photo) > 600000 THEN
    RAISE EXCEPTION 'Group photo is too large';
  END IF;

  SELECT c.*
    INTO v_conversation
    FROM empyr_app.conversations AS c
   WHERE c.id = p_conversation_id
   FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Conversation not found';
  END IF;
  IF NOT (COALESCE(v_conversation.is_group, false)
          OR COALESCE(v_conversation.payload ->> 'isGroup' = 'true', false)
          OR NULLIF(v_conversation.payload ->> 'groupName', '') IS NOT NULL) THEN
    RAISE EXCEPTION 'This is not a group conversation';
  END IF;
  IF v_conversation.created_by_uid IS DISTINCT FROM v_actor_uid
     AND NOT EXISTS (
       SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id = v_actor_uid
     ) THEN
    RAISE EXCEPTION 'Only the group creator or an administrator may update group details';
  END IF;

  v_payload := COALESCE(v_conversation.payload, '{}'::jsonb);
  v_participants := COALESCE(v_payload -> 'participantUids', '[]'::jsonb);
  IF jsonb_typeof(v_participants) <> 'array'
     OR NOT (v_participants ? v_actor_uid) THEN
    RAISE EXCEPTION 'You must be a current member of this group';
  END IF;

  v_name_changed := COALESCE(v_payload ->> 'groupName', '') IS DISTINCT FROM v_clean_name;
  v_photo_changed := COALESCE(v_payload ->> 'groupPhotoData', '') IS DISTINCT FROM v_clean_photo;
  IF NOT v_name_changed AND NOT v_photo_changed THEN
    RETURN jsonb_build_object('ok', true, 'changed', false);
  END IF;

  v_names := COALESCE(v_payload -> 'participantNames', '{}'::jsonb);
  v_unread := COALESCE(v_payload -> 'unreadCounts', '{}'::jsonb);
  v_last_message_by_uid := COALESCE(v_payload -> 'lastMessageByUid', '{}'::jsonb);
  v_actor_name := COALESCE(NULLIF(v_names ->> v_actor_uid, ''), 'An admin');

  v_body := CASE
    WHEN v_name_changed AND v_photo_changed
      THEN v_actor_name || ' changed the group name and photo.'
    WHEN v_name_changed
      THEN v_actor_name || ' changed the group name.'
    ELSE v_actor_name || ' changed the group photo.'
  END;

  FOR v_uid IN SELECT jsonb_array_elements_text(v_participants)
  LOOP
    v_display_texts := jsonb_set(v_display_texts, ARRAY[v_uid], to_jsonb(v_body), true);
    v_last_message_by_uid := jsonb_set(v_last_message_by_uid, ARRAY[v_uid], to_jsonb(v_body), true);
    v_unread := jsonb_set(
      v_unread, ARRAY[v_uid],
      to_jsonb(CASE WHEN v_uid = v_actor_uid THEN 0
                    ELSE GREATEST(COALESCE((v_unread ->> v_uid)::integer, 0), 0) + 1 END),
      true
    );
  END LOOP;

  v_message_id := 'sys_' || md5(p_conversation_id || ':GROUP_DETAILS:' || v_now::text);
  UPDATE empyr_app.conversations
     SET payload = v_payload || jsonb_build_object(
       'groupName', v_clean_name,
       'groupPhotoData', v_clean_photo,
       'lastMessage', v_body,
       'lastMessageByUid', v_last_message_by_uid,
       'lastSenderUid', v_actor_uid,
       'unreadCounts', v_unread,
       'lastSystemEventId', v_message_id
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
    v_message_id, p_conversation_id, v_actor_uid, v_body,
    jsonb_build_object(
      'participantUids', v_participants,
      'messageType', 'SYSTEM',
      'systemEventType', CASE
        WHEN v_name_changed AND v_photo_changed THEN 'GROUP_DETAILS_CHANGED'
        WHEN v_name_changed THEN 'GROUP_NAME_CHANGED'
        ELSE 'GROUP_PHOTO_CHANGED'
      END,
      'actorUid', v_actor_uid,
      'senderScreenName', v_actor_name,
      'displayTextByUid', v_display_texts
    ),
    v_now
  );

  FOR v_uid IN SELECT jsonb_array_elements_text(v_participants)
  LOOP
    IF v_uid = v_actor_uid THEN CONTINUE; END IF;
    v_notification_id := 'group_event_' || md5(v_message_id || ':' || v_uid);
    INSERT INTO empyr_app.user_notifications(id, user_id, category, read, payload, created_at)
    VALUES (
      v_notification_id, v_uid, 'MESSAGE', false,
      jsonb_build_object(
        'title', v_clean_name,
        'body', v_body,
        'targetRoute', 'chat',
        'targetId', p_conversation_id
      ),
      v_now
    )
    ON CONFLICT (id) DO NOTHING;
  END LOOP;

  RETURN jsonb_build_object('ok', true, 'changed', true, 'system_message_id', v_message_id);
END;
$function$;

REVOKE ALL ON FUNCTION public.update_empyr_group_details(text, text, text)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.update_empyr_group_details(text, text, text)
  TO anon, authenticated;
