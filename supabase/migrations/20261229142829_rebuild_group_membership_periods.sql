-- Preserve group membership history across removal and re-addition.
-- Message payload participantUids snapshots define each message's membership period.

ALTER TABLE empyr_app.conversation_participants
  ADD COLUMN IF NOT EXISTS removed_from_group boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS has_been_removed boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS removed_at timestamptz,
  ADD COLUMN IF NOT EXISTS readded_at timestamptz;

-- Removed members may read the group shell only while their retained participant
-- row is marked removed and their personal Inbox tombstone is not set.
CREATE OR REPLACE FUNCTION empyr_private.can_read_removed_empyr_group(
  p_conversation_id text,
  p_user_id text
)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
  SELECT
    p_user_id IS NOT NULL
    AND p_user_id = ((SELECT auth.jwt()) ->> 'sub')
    AND (SELECT empyr_private.is_firebase_approved_member())
    AND EXISTS (
      SELECT 1
      FROM empyr_app.conversation_participants AS cp
      WHERE cp.conversation_id = p_conversation_id
        AND cp.user_id = p_user_id
        AND cp.removed_from_group = true
        AND cp.deleted_for = false
    );
$function$;

REVOKE ALL ON FUNCTION empyr_private.can_read_removed_empyr_group(text, text)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION empyr_private.can_read_removed_empyr_group(text, text)
  TO anon, authenticated;

DROP POLICY IF EXISTS conversations_read_participants
  ON empyr_app.conversations;
CREATE POLICY conversations_read_participants
ON empyr_app.conversations
FOR SELECT TO anon, authenticated
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    (payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
    OR empyr_private.can_read_removed_empyr_group(
      id,
      (SELECT auth.jwt()) ->> 'sub'
    )
  )
);

DROP POLICY IF EXISTS participants_read_own_conversations
  ON empyr_app.conversation_participants;
CREATE POLICY participants_read_own_conversations
ON empyr_app.conversation_participants
FOR SELECT TO anon, authenticated
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    user_id = ((SELECT auth.jwt()) ->> 'sub')
    OR EXISTS (
      SELECT 1
      FROM empyr_app.conversations AS c
      WHERE c.id = conversation_participants.conversation_id
        AND (c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
    )
  )
);

-- A reader can see only messages whose immutable participant snapshot includes them.
-- This preserves pre-removal history while excluding messages sent during absence.
DROP POLICY IF EXISTS messages_read_participants
  ON empyr_app.chat_messages;
CREATE POLICY messages_read_participants
ON empyr_app.chat_messages
FOR SELECT TO anon, authenticated
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    (payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
    OR EXISTS (
      SELECT 1
      FROM empyr_app.conversation_participants AS cp
      WHERE cp.conversation_id = chat_messages.conversation_id
        AND cp.user_id = ((SELECT auth.jwt()) ->> 'sub')
        AND cp.has_been_removed = false
    )
  )
);

-- Removed members retain read access to eligible history, but cannot
-- edit or delete messages while they are outside the current membership set.
DROP POLICY IF EXISTS messages_update_sender_or_admin
  ON empyr_app.chat_messages;
CREATE POLICY messages_update_sender_or_admin
ON empyr_app.chat_messages
FOR UPDATE TO anon, authenticated
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND NOT EXISTS (
    SELECT 1
    FROM empyr_app.conversation_participants AS cp
    WHERE cp.conversation_id = chat_messages.conversation_id
      AND cp.user_id = ((SELECT auth.jwt()) ->> 'sub')
      AND cp.removed_from_group = true
  )
  AND (
    (
      sender_uid = ((SELECT auth.jwt()) ->> 'sub')
      AND EXISTS (
        SELECT 1
        FROM empyr_app.conversations AS c
        WHERE c.id = chat_messages.conversation_id
          AND (c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
      )
    )
    OR (SELECT empyr_private.is_firebase_admin())
  )
)
WITH CHECK (
  (SELECT empyr_private.is_firebase_approved_member())
  AND NOT EXISTS (
    SELECT 1
    FROM empyr_app.conversation_participants AS cp
    WHERE cp.conversation_id = chat_messages.conversation_id
      AND cp.user_id = ((SELECT auth.jwt()) ->> 'sub')
      AND cp.removed_from_group = true
  )
  AND (
    (
      sender_uid = ((SELECT auth.jwt()) ->> 'sub')
      AND EXISTS (
        SELECT 1
        FROM empyr_app.conversations AS c
        WHERE c.id = chat_messages.conversation_id
          AND (c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
      )
    )
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

DROP POLICY IF EXISTS messages_delete_sender_or_admin
  ON empyr_app.chat_messages;
CREATE POLICY messages_delete_sender_or_admin
ON empyr_app.chat_messages
FOR DELETE TO anon, authenticated
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND NOT EXISTS (
    SELECT 1
    FROM empyr_app.conversation_participants AS cp
    WHERE cp.conversation_id = chat_messages.conversation_id
      AND cp.user_id = ((SELECT auth.jwt()) ->> 'sub')
      AND cp.removed_from_group = true
  )
  AND (
    (
      sender_uid = ((SELECT auth.jwt()) ->> 'sub')
      AND EXISTS (
        SELECT 1
        FROM empyr_app.conversations AS c
        WHERE c.id = chat_messages.conversation_id
          AND (c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
      )
    )
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

-- Prevent a user from changing the server-owned removal state through their
-- ordinary self-update permission on conversation_participants.
CREATE OR REPLACE FUNCTION empyr_private.guard_group_removal_state()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_actor_uid text := (SELECT auth.jwt() ->> 'sub');
  v_creator_uid text;
BEGIN
  IF NEW.removed_from_group IS DISTINCT FROM OLD.removed_from_group
     OR NEW.has_been_removed IS DISTINCT FROM OLD.has_been_removed
     OR NEW.removed_at IS DISTINCT FROM OLD.removed_at
     OR NEW.readded_at IS DISTINCT FROM OLD.readded_at THEN
    SELECT c.created_by_uid
      INTO v_creator_uid
      FROM empyr_app.conversations AS c
     WHERE c.id = OLD.conversation_id;

    IF (SELECT auth.role()) <> 'service_role'
       AND v_creator_uid IS DISTINCT FROM v_actor_uid
       AND NOT (SELECT empyr_private.is_firebase_admin()) THEN
      RAISE EXCEPTION 'Only the group creator or an administrator may change group membership';
    END IF;
  END IF;
  RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.guard_group_removal_state()
  FROM PUBLIC, anon, authenticated;
DROP TRIGGER IF EXISTS conversation_participants_guard_removal_state
  ON empyr_app.conversation_participants;
CREATE TRIGGER conversation_participants_guard_removal_state
BEFORE UPDATE ON empyr_app.conversation_participants
FOR EACH ROW
EXECUTE FUNCTION empyr_private.guard_group_removal_state();

-- The Edge Function verifies the Firebase actor and calls this RPC with service_role.
-- Keep the creator/admin check here as defense in depth.
CREATE OR REPLACE FUNCTION public.manage_empyr_group_members(
  p_conversation_id text,
  p_actor_uid text,
  p_action text,
  p_target_uids text[]
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_conversation empyr_app.conversations%ROWTYPE;
  v_payload jsonb;
  v_is_group boolean;
  v_participants jsonb;
  v_event_participants jsonb;
  v_names jsonb;
  v_initials jsonb;
  v_photos jsonb;
  v_unread jsonb;
  v_last_message_by_uid jsonb;
  v_target_texts jsonb := '{}'::jsonb;
  v_display_texts jsonb := '{}'::jsonb;
  v_uid text;
  v_event_uid text;
  v_profile jsonb;
  v_status text;
  v_role text;
  v_was_removed boolean;
  v_count integer := 0;
  v_actor_name text;
  v_target_names text;
  v_general_text text;
  v_personal_text text;
  v_system_message_id text;
  v_now timestamptz := pg_catalog.now();
  v_next_unread integer;
  v_notification_id text;
BEGIN
  IF p_conversation_id IS NULL OR length(p_conversation_id) > 128
     OR p_actor_uid IS NULL OR length(p_actor_uid) < 1 OR length(p_actor_uid) > 128 THEN
    RAISE EXCEPTION 'Invalid conversation';
  END IF;
  IF p_action NOT IN ('ADD', 'REMOVE')
     OR COALESCE(array_length(p_target_uids, 1), 0) < 1
     OR COALESCE(array_length(p_target_uids, 1), 0) > 50
     OR array_position(p_target_uids, NULL) IS NOT NULL
     OR cardinality(p_target_uids) <> (
       SELECT count(DISTINCT x)::integer FROM unnest(p_target_uids) AS x
     ) THEN
    RAISE EXCEPTION 'Invalid group member action';
  END IF;
  IF p_actor_uid = ANY(p_target_uids) THEN
    RAISE EXCEPTION 'You cannot remove or re-add yourself through group management';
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
  v_is_group := COALESCE(v_conversation.is_group, false)
                OR COALESCE(v_payload ->> 'isGroup' = 'true', false);
  IF NOT v_is_group THEN
    RAISE EXCEPTION 'Members can only be changed in group conversations';
  END IF;

  IF v_conversation.created_by_uid IS DISTINCT FROM p_actor_uid
     AND NOT EXISTS (
       SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id = p_actor_uid
     ) THEN
    RAISE EXCEPTION 'Only the group creator or an administrator may manage members';
  END IF;

  v_participants := COALESCE(v_payload -> 'participantUids', '[]'::jsonb);
  IF jsonb_typeof(v_participants) <> 'array'
     OR NOT (v_participants ? p_actor_uid) THEN
    RAISE EXCEPTION 'You must be a current member of this group';
  END IF;

  v_names := COALESCE(v_payload -> 'participantNames', '{}'::jsonb);
  v_initials := COALESCE(v_payload -> 'participantInitials', '{}'::jsonb);
  v_photos := COALESCE(v_payload -> 'participantPhotos', '{}'::jsonb);
  v_unread := COALESCE(v_payload -> 'unreadCounts', '{}'::jsonb);
  v_last_message_by_uid := COALESCE(v_payload -> 'lastMessageByUid', '{}'::jsonb);

  IF p_action = 'REMOVE' THEN
    v_event_participants := v_participants;
    FOREACH v_uid IN ARRAY p_target_uids LOOP
      IF NOT (v_participants ? v_uid) THEN
        RAISE EXCEPTION 'That member is no longer in this group';
      END IF;
      v_personal_text := 'You have been removed from the group chat.';
      v_target_texts := v_target_texts || jsonb_build_object(v_uid, v_personal_text);
      UPDATE empyr_app.conversation_participants
         SET removed_from_group = true,
             has_been_removed = true,
             removed_at = v_now,
             deleted_for = false,
             unread_count = 0
       WHERE conversation_id = p_conversation_id
         AND user_id = v_uid;
      IF NOT FOUND THEN
        RAISE EXCEPTION 'Group membership record is missing for a selected member';
      END IF;
      v_participants := (
        SELECT COALESCE(jsonb_agg(to_jsonb(member_uid)), '[]'::jsonb)
        FROM jsonb_array_elements_text(v_participants) AS t(member_uid)
        WHERE member_uid <> v_uid
      );
      v_unread := v_unread - v_uid;
      v_count := v_count + 1;
    END LOOP;
  ELSE
    FOREACH v_uid IN ARRAY p_target_uids LOOP
      IF v_participants ? v_uid THEN
        RAISE EXCEPTION 'That member is already in this group';
      END IF;

      SELECT cp.removed_from_group
        INTO v_was_removed
        FROM empyr_app.conversation_participants AS cp
       WHERE cp.conversation_id = p_conversation_id
         AND cp.user_id = v_uid;

      IF NOT FOUND THEN
        v_was_removed := false;
      END IF;

      SELECT mp.payload, mp.membership_status, mp.role
        INTO v_profile, v_status, v_role
        FROM empyr_app.member_profiles AS mp
       WHERE mp.user_id = v_uid
       FOR SHARE;
      IF NOT FOUND OR NOT (v_status IN ('ACTIVE', 'HONORARY') OR v_role = 'ADMIN') THEN
        RAISE EXCEPTION 'Only approved members can be added to a group';
      END IF;

      v_names := jsonb_set(
        v_names, ARRAY[v_uid],
        to_jsonb(COALESCE(
          NULLIF(v_profile ->> 'empyrScreenName', ''),
          NULLIF(v_profile ->> 'fullName', ''),
          NULLIF(v_profile ->> 'displayName', ''),
          'EMPYR Member'
        )), true
      );
      v_initials := jsonb_set(
        v_initials, ARRAY[v_uid],
        to_jsonb(COALESCE(NULLIF(v_profile ->> 'avatarInitials', ''), 'EM')), true
      );
      v_photos := jsonb_set(
        v_photos, ARRAY[v_uid],
        to_jsonb(COALESCE(v_profile ->> 'photoData', '')), true
      );
      v_participants := v_participants || jsonb_build_array(v_uid);
      v_unread := jsonb_set(v_unread, ARRAY[v_uid], '0'::jsonb, true);

      INSERT INTO empyr_app.conversation_participants(
        conversation_id, user_id, display_name, initials, photo_data,
        unread_count, deleted_for, archived, pinned,
        removed_from_group, removed_at, readded_at
      )
      VALUES (
        p_conversation_id, v_uid, v_names ->> v_uid, v_initials ->> v_uid,
        v_photos ->> v_uid, 0, false, false, false, false, NULL, NULL
      )
      ON CONFLICT (conversation_id, user_id) DO UPDATE
        SET display_name = EXCLUDED.display_name,
            initials = EXCLUDED.initials,
            photo_data = EXCLUDED.photo_data,
            unread_count = 0,
            deleted_for = false,
            removed_from_group = false,
            removed_at = NULL,
            readded_at = CASE
              WHEN empyr_app.conversation_participants.removed_from_group THEN v_now
              ELSE empyr_app.conversation_participants.readded_at
            END;

      v_personal_text := CASE
        WHEN v_was_removed THEN 'You have been added back to the group chat.'
        ELSE 'You have been added to the group chat.'
      END;
      v_target_texts := v_target_texts || jsonb_build_object(v_uid, v_personal_text);
      v_count := v_count + 1;
    END LOOP;
    v_event_participants := v_participants;
  END IF;

  IF v_count = 0 THEN
    RAISE EXCEPTION 'No group membership changes were made';
  END IF;

  v_actor_name := COALESCE(NULLIF(v_names ->> p_actor_uid, ''), 'An admin');
  SELECT string_agg(COALESCE(v_names ->> target_uid, 'Member'), ', ' ORDER BY ord)
    INTO v_target_names
    FROM unnest(p_target_uids) WITH ORDINALITY AS t(target_uid, ord);

  v_general_text := CASE
    WHEN p_action = 'ADD'
      THEN v_actor_name || ' added ' || COALESCE(v_target_names, 'a member') || ' to the group.'
    ELSE v_actor_name || ' removed ' || COALESCE(v_target_names, 'a member') || ' from the group.'
  END;

  FOR v_event_uid IN
    SELECT jsonb_array_elements_text(v_event_participants)
  LOOP
    v_display_texts := jsonb_set(
      v_display_texts,
      ARRAY[v_event_uid],
      to_jsonb(CASE
        WHEN v_target_texts ? v_event_uid THEN v_target_texts ->> v_event_uid
        ELSE v_general_text
      END),
      true
    );
    v_next_unread := CASE
      WHEN v_event_uid = p_actor_uid THEN 0
      ELSE GREATEST(COALESCE((v_unread ->> v_event_uid)::integer, 0), 0) + 1
    END;
    v_unread := jsonb_set(v_unread, ARRAY[v_event_uid], to_jsonb(v_next_unread), true);
    v_last_message_by_uid := jsonb_set(
      v_last_message_by_uid,
      ARRAY[v_event_uid],
      to_jsonb(CASE
        WHEN v_target_texts ? v_event_uid THEN v_target_texts ->> v_event_uid
        ELSE v_general_text
      END),
      true
    );
  END LOOP;

  UPDATE empyr_app.conversation_participants AS cp
     SET deleted_for = false,
         unread_count = COALESCE((v_unread ->> cp.user_id)::integer, 0)
   WHERE cp.conversation_id = p_conversation_id
     AND cp.user_id IN (
       SELECT jsonb_array_elements_text(v_event_participants)
     );

  v_system_message_id := 'sys_' || md5(
    p_conversation_id || ':' || p_action || ':' ||
    array_to_string(p_target_uids, ',') || ':' || v_now::text
  );

  INSERT INTO empyr_app.chat_messages(
    id, conversation_id, sender_uid, body, payload, created_at
  )
  VALUES (
    v_system_message_id,
    p_conversation_id,
    p_actor_uid,
    v_general_text,
    jsonb_build_object(
      'participantUids', v_event_participants,
      'messageType', 'SYSTEM',
      'systemEventType', CASE WHEN p_action = 'ADD' THEN 'GROUP_MEMBER_ADDED' ELSE 'GROUP_MEMBER_REMOVED' END,
      'actorUid', p_actor_uid,
      'targetUids', to_jsonb(p_target_uids),
      'senderScreenName', v_actor_name,
      'displayTextByUid', v_display_texts
    ),
    v_now
  );

  UPDATE empyr_app.conversations
     SET payload = v_payload || jsonb_build_object(
       'participantUids', v_participants,
       'participantNames', v_names,
       'participantInitials', v_initials,
       'participantPhotos', v_photos,
       'unreadCounts', v_unread,
       'lastMessage', v_general_text,
       'lastMessageByUid', v_last_message_by_uid,
       'lastSenderUid', p_actor_uid,
       'lastSystemEventId', v_system_message_id
     ),
     last_message_at = v_now,
     updated_at = v_now
   WHERE id = p_conversation_id;

  FOR v_event_uid IN
    SELECT jsonb_array_elements_text(v_event_participants)
  LOOP
    IF v_event_uid = p_actor_uid THEN
      CONTINUE;
    END IF;
    v_notification_id := 'group_event_' || md5(v_system_message_id || ':' || v_event_uid);
    INSERT INTO empyr_app.user_notifications(
      id, user_id, category, read, payload, created_at
    )
    VALUES (
      v_notification_id,
      v_event_uid,
      'message',
      false,
      jsonb_build_object(
        'title', COALESCE(NULLIF(v_payload ->> 'groupName', ''), 'Group chat update'),
        'body', v_display_texts ->> v_event_uid,
        'targetRoute', 'chat',
        'targetId', p_conversation_id
      ),
      v_now
    )
    ON CONFLICT (id) DO NOTHING;
  END LOOP;

  RETURN jsonb_build_object(
    'ok', true,
    'changed', v_count,
    'system_message_id', v_system_message_id
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.manage_empyr_group_members(text, text, text, text[])
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.manage_empyr_group_members(text, text, text, text[])
  TO service_role;

-- Keep a per-participant preview for membership events. Normal messages overwrite
-- this map with the same message preview for every current participant.
DO $migration$
DECLARE
  v_definition text;
BEGIN
  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc AS p
    JOIN pg_namespace AS n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'send_empyr_message'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_sender_uid text, p_message_id text, p_conversation_id text, p_sender_screen_name text, p_body text, p_message_payload jsonb';

  IF v_definition IS NULL THEN
    RAISE EXCEPTION 'send_empyr_message function signature not found';
  END IF;

  IF position('v_last_message_by_uid' IN v_definition) = 0 THEN
    v_definition := replace(
      v_definition,
      '  v_unread jsonb;' || chr(10),
      '  v_unread jsonb;' || chr(10) ||
      '  v_last_message_by_uid jsonb;' || chr(10)
    );
    v_definition := replace(
      v_definition,
      '  v_unread := COALESCE(v_payload -> ''unreadCounts'', ''{}''::jsonb);' || chr(10),
      '  v_unread := COALESCE(v_payload -> ''unreadCounts'', ''{}''::jsonb);' || chr(10) ||
      '  v_last_message_by_uid := COALESCE(v_payload -> ''lastMessageByUid'', ''{}''::jsonb);' || chr(10)
    );
    v_definition := replace(
      v_definition,
      '    v_unread := jsonb_set(v_unread, ARRAY[v_participant_uid], to_jsonb(v_next_unread), true);' || chr(10),
      '    v_unread := jsonb_set(v_unread, ARRAY[v_participant_uid], to_jsonb(v_next_unread), true);' || chr(10) ||
      '    v_last_message_by_uid := jsonb_set(v_last_message_by_uid, ARRAY[v_participant_uid], to_jsonb(v_preview), true);' || chr(10)
    );
    v_definition := replace(
      v_definition,
      '       ''unreadCounts'', v_unread' || chr(10),
      '       ''unreadCounts'', v_unread,' || chr(10) ||
      '       ''lastMessageByUid'', v_last_message_by_uid' || chr(10)
    );

    IF position('v_last_message_by_uid' IN v_definition) = 0 THEN
      RAISE EXCEPTION 'Unable to safely add per-participant message previews';
    END IF;
    EXECUTE v_definition;
  END IF;
END
$migration$;

-- A system event cannot be edited, deleted, reacted to, or pinned.
DO $migration$
DECLARE
  v_definition text;
BEGIN
  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc AS p
    JOIN pg_namespace AS n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'delete_empyr_message'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_conversation_id text, p_message_id text';
  IF v_definition IS NULL THEN
    RAISE EXCEPTION 'delete_empyr_message function signature not found';
  END IF;
  -- Deleting a regular message returns the Inbox to the shared latest-message preview.
  v_definition := replace(
    v_definition,
    'SET payload = COALESCE(v_conversation.payload, ''{}''::jsonb)' || chr(10) ||
    '           || jsonb_build_object(',
    'SET payload = (COALESCE(v_conversation.payload, ''{}''::jsonb) - ''lastMessageByUid'')' || chr(10) ||
    '           || jsonb_build_object('
  );

  IF position('systemEventType' IN v_definition) = 0 THEN
    v_definition := replace(
      v_definition,
      '  IF v_message.sender_uid <> v_uid THEN',
      '  IF COALESCE(v_message.payload ->> ''messageType'', '''') = ''SYSTEM'' THEN' || chr(10) ||
      '    RAISE EXCEPTION ''System messages cannot be deleted'';' || chr(10) ||
      '  END IF;' || chr(10) || chr(10) ||
      '  IF v_message.sender_uid <> v_uid THEN'
    );
    IF position('System messages cannot be deleted' IN v_definition) = 0 THEN
      RAISE EXCEPTION 'Unable to safely guard system message deletion';
    END IF;
    EXECUTE v_definition;
  END IF;

  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc AS p
    JOIN pg_namespace AS n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'toggle_empyr_message_reaction'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_conversation_id text, p_message_id text, p_emoji text';
  IF v_definition IS NULL THEN
    RAISE EXCEPTION 'toggle_empyr_message_reaction function signature not found';
  END IF;
  IF position('System messages cannot be reacted to' IN v_definition) = 0 THEN
    v_definition := replace(
      v_definition,
      '  v_reactions := COALESCE(v_payload -> ''reactions'', ''{}''::jsonb);',
      '  IF COALESCE(v_payload ->> ''messageType'', '''') = ''SYSTEM'' THEN' || chr(10) ||
      '    RAISE EXCEPTION ''System messages cannot be reacted to'';' || chr(10) ||
      '  END IF;' || chr(10) || chr(10) ||
      '  v_reactions := COALESCE(v_payload -> ''reactions'', ''{}''::jsonb);'
    );
    IF position('System messages cannot be reacted to' IN v_definition) = 0 THEN
      RAISE EXCEPTION 'Unable to safely guard system message reactions';
    END IF;
    EXECUTE v_definition;
  END IF;
END
$migration$;


-- System membership events enqueue notifications through user_notifications only.
-- Do not also enqueue a second push from the chat_messages INSERT trigger.
CREATE OR REPLACE FUNCTION empyr_private.enqueue_chat_message_push()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_conversation jsonb;
  v_participant text;
  v_sender_name text;
  v_body text;
  v_title text;
  v_is_group boolean;
  v_mentioned_names jsonb;
BEGIN
  IF COALESCE(NEW.payload ->> 'messageType', '') = 'SYSTEM' THEN
    RETURN NEW;
  END IF;

  SELECT payload, is_group
    INTO v_conversation, v_is_group
    FROM empyr_app.conversations
   WHERE id = NEW.conversation_id;
  IF NOT FOUND THEN
    RETURN NEW;
  END IF;

  v_sender_name := left(COALESCE(NULLIF(NEW.payload ->> 'senderScreenName', ''), 'EMPYR Member'), 100);
  v_body := COALESCE(NEW.body, NEW.payload ->> 'body', '');
  v_mentioned_names := COALESCE(NEW.payload -> 'mentionedNames', '{}'::jsonb);

  IF COALESCE(v_is_group, false) THEN
    v_title := COALESCE(NULLIF(v_conversation ->> 'groupName', ''), 'Group Chat');
    v_body := v_sender_name || ': ' || v_body;
  ELSE
    v_title := v_sender_name;
  END IF;

  FOR v_participant IN
    SELECT jsonb_array_elements_text(COALESCE(v_conversation -> 'participantUids', '[]'::jsonb))
  LOOP
    IF v_participant <> NEW.sender_uid
       AND NOT (COALESCE(v_conversation -> 'deletedFor', '[]'::jsonb) ? v_participant)
       AND NOT (v_mentioned_names ? v_participant) THEN
      PERFORM empyr_private.enqueue_user_push(
        v_participant, v_title, v_body, 'message', 'chat_messages', NEW.id
      );
    END IF;
  END LOOP;
  RETURN NEW;
END;
$function$;
