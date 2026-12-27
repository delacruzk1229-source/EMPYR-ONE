-- Require approved EMPYR membership for conversation and message access.
-- Firebase Authentication remains the identity provider; member_profiles controls
-- application access. Existing conversation history is preserved.

CREATE OR REPLACE FUNCTION empyr_private.is_firebase_approved_member()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $function$
  SELECT empyr_private.is_firebase_user()
     AND (
       empyr_private.is_firebase_admin()
       OR EXISTS (
         SELECT 1
         FROM empyr_app.member_profiles AS mp
         WHERE mp.user_id = (SELECT auth.jwt()) ->> 'sub'
           AND mp.membership_status IN ('ACTIVE', 'HONORARY')
       )
     );
$function$;

REVOKE ALL ON FUNCTION empyr_private.is_firebase_approved_member()
  FROM PUBLIC, authenticated;
GRANT EXECUTE ON FUNCTION empyr_private.is_firebase_approved_member()
  TO anon;

ALTER POLICY conversations_read_participants ON empyr_app.conversations
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND ((payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
);

ALTER POLICY conversations_insert_creator ON empyr_app.conversations
WITH CHECK (
  (SELECT empyr_private.is_firebase_approved_member())
  AND created_by_uid = ((SELECT auth.jwt()) ->> 'sub')
  AND ((payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
);

ALTER POLICY conversations_update_participants ON empyr_app.conversations
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND ((payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
)
WITH CHECK (
  (SELECT empyr_private.is_firebase_approved_member())
  AND ((payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
);

ALTER POLICY conversations_delete_creator_or_admin ON empyr_app.conversations
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    created_by_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

ALTER POLICY participants_read_own_conversations ON empyr_app.conversation_participants
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND EXISTS (
    SELECT 1 FROM empyr_app.conversations AS c
    WHERE c.id = conversation_participants.conversation_id
      AND ((c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
  )
);

ALTER POLICY participants_insert_creator_or_admin ON empyr_app.conversation_participants
WITH CHECK (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    EXISTS (
      SELECT 1 FROM empyr_app.conversations AS c
      WHERE c.id = conversation_participants.conversation_id
        AND c.created_by_uid = ((SELECT auth.jwt()) ->> 'sub')
    )
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

ALTER POLICY participants_update_self_or_creator ON empyr_app.conversation_participants
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    user_id = ((SELECT auth.jwt()) ->> 'sub')
    OR EXISTS (
      SELECT 1 FROM empyr_app.conversations AS c
      WHERE c.id = conversation_participants.conversation_id
        AND c.created_by_uid = ((SELECT auth.jwt()) ->> 'sub')
    )
    OR (SELECT empyr_private.is_firebase_admin())
  )
)
WITH CHECK (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    user_id = ((SELECT auth.jwt()) ->> 'sub')
    OR EXISTS (
      SELECT 1 FROM empyr_app.conversations AS c
      WHERE c.id = conversation_participants.conversation_id
        AND c.created_by_uid = ((SELECT auth.jwt()) ->> 'sub')
    )
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

ALTER POLICY participants_delete_self_or_creator ON empyr_app.conversation_participants
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    user_id = ((SELECT auth.jwt()) ->> 'sub')
    OR EXISTS (
      SELECT 1 FROM empyr_app.conversations AS c
      WHERE c.id = conversation_participants.conversation_id
        AND c.created_by_uid = ((SELECT auth.jwt()) ->> 'sub')
    )
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

ALTER POLICY messages_read_participants ON empyr_app.chat_messages
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND ((payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
  AND EXISTS (
    SELECT 1 FROM empyr_app.conversations AS c
    WHERE c.id = chat_messages.conversation_id
      AND ((c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
  )
);

ALTER POLICY messages_insert_sender_participant ON empyr_app.chat_messages
WITH CHECK (
  (SELECT empyr_private.is_firebase_approved_member())
  AND sender_uid = ((SELECT auth.jwt()) ->> 'sub')
  AND EXISTS (
    SELECT 1 FROM empyr_app.conversations AS c
    WHERE c.id = chat_messages.conversation_id
      AND ((c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub'))
  )
);

ALTER POLICY messages_update_sender_or_admin ON empyr_app.chat_messages
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    sender_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
)
WITH CHECK (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    sender_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

ALTER POLICY messages_delete_sender_or_admin ON empyr_app.chat_messages
USING (
  (SELECT empyr_private.is_firebase_approved_member())
  AND (
    sender_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
);

-- This trigger also protects service-role RPC inserts, not just direct REST writes.
CREATE OR REPLACE FUNCTION empyr_private.guard_approved_message_sender()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM empyr_app.member_profiles AS mp
    WHERE mp.user_id = NEW.sender_uid
      AND mp.membership_status IN ('ACTIVE', 'HONORARY')
  )
  AND NOT EXISTS (
    SELECT 1 FROM empyr_app.admins AS a
    WHERE a.user_id = NEW.sender_uid
  )
  THEN
    RAISE EXCEPTION 'Only approved EMPYR members can send messages';
  END IF;
  RETURN NEW;
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.guard_approved_message_sender()
  FROM PUBLIC, anon, authenticated;
DROP TRIGGER IF EXISTS chat_messages_require_approved_sender ON empyr_app.chat_messages;
CREATE TRIGGER chat_messages_require_approved_sender
BEFORE INSERT ON empyr_app.chat_messages
FOR EACH ROW EXECUTE FUNCTION empyr_private.guard_approved_message_sender();

-- The service-role Edge Function supplies p_actor_uid from a verified Firebase token.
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
  v_payload jsonb;
  v_created_by text;
  v_is_group boolean;
  v_participants jsonb;
  v_names jsonb;
  v_initials jsonb;
  v_photos jsonb;
  v_unread jsonb;
  v_deleted jsonb;
  v_uid text;
  v_profile jsonb;
  v_status text;
  v_role text;
  v_count integer := 0;
  v_preview text;
BEGIN
  IF p_conversation_id IS NULL OR length(p_conversation_id)>128 OR p_actor_uid IS NULL OR length(p_actor_uid)>128 THEN
    RAISE EXCEPTION 'Invalid conversation';
  END IF;
  IF p_action NOT IN ('ADD','REMOVE') OR COALESCE(array_length(p_target_uids,1),0)=0 THEN
    RAISE EXCEPTION 'Invalid group member action';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM empyr_app.member_profiles
    WHERE user_id=p_actor_uid AND membership_status IN ('ACTIVE','HONORARY')
  )
  AND NOT EXISTS (SELECT 1 FROM empyr_app.admins WHERE user_id=p_actor_uid)
  THEN
    RAISE EXCEPTION 'Only approved EMPYR members can manage group membership';
  END IF;

  SELECT payload,created_by_uid,is_group INTO v_payload,v_created_by,v_is_group
  FROM empyr_app.conversations WHERE id=p_conversation_id FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'Conversation not found'; END IF;
  IF NOT (COALESCE(v_is_group,false) OR p_conversation_id LIKE 'grp_%' OR NULLIF(v_payload->>'groupName','') IS NOT NULL) THEN
    RAISE EXCEPTION 'Members can only be changed in group conversations';
  END IF;
  v_participants:=COALESCE(v_payload->'participantUids','[]'::jsonb);
  IF NOT (v_participants ? p_actor_uid) THEN RAISE EXCEPTION 'You must be a member of this group'; END IF;
  v_names:=COALESCE(v_payload->'participantNames','{}'::jsonb);
  v_initials:=COALESCE(v_payload->'participantInitials','{}'::jsonb);
  v_photos:=COALESCE(v_payload->'participantPhotos','{}'::jsonb);
  v_unread:=COALESCE(v_payload->'unreadCounts','{}'::jsonb);
  v_deleted:=COALESCE(v_payload->'deletedFor','[]'::jsonb);

  FOREACH v_uid IN ARRAY p_target_uids LOOP
    IF v_uid IS NULL OR length(v_uid)<1 OR length(v_uid)>128 OR v_uid=p_actor_uid THEN
      RAISE EXCEPTION 'Invalid group member selection';
    END IF;
    IF p_action='ADD' THEN
      IF v_participants ? v_uid THEN CONTINUE; END IF;
      SELECT payload,membership_status,role INTO v_profile,v_status,v_role
      FROM empyr_app.member_profiles WHERE user_id=v_uid;
      IF NOT FOUND OR NOT (v_status IN ('ACTIVE','HONORARY') OR v_role='ADMIN') THEN
        RAISE EXCEPTION 'Only approved members can be added to a group';
      END IF;
      v_participants:=v_participants || jsonb_build_array(v_uid);
      v_names:=jsonb_set(v_names,ARRAY[v_uid],to_jsonb(COALESCE(NULLIF(v_profile->>'empyrScreenName',''),NULLIF(v_profile->>'fullName',''),v_profile->>'displayName','Member')),true);
      v_initials:=jsonb_set(v_initials,ARRAY[v_uid],to_jsonb(COALESCE(NULLIF(v_profile->>'avatarInitials',''),'EM')),true);
      v_photos:=jsonb_set(v_photos,ARRAY[v_uid],to_jsonb(COALESCE(v_profile->>'photoData','')),true);
      v_unread:=jsonb_set(v_unread,ARRAY[v_uid],'0'::jsonb,true);
      SELECT COALESCE(jsonb_agg(x),'[]'::jsonb) INTO v_deleted
      FROM jsonb_array_elements_text(v_deleted) AS x WHERE x<>v_uid;
      INSERT INTO empyr_app.conversation_participants(conversation_id,user_id,display_name,initials,photo_data,unread_count,deleted_for,archived,pinned)
      VALUES(p_conversation_id,v_uid,v_names->>v_uid,v_initials->>v_uid,v_photos->>v_uid,0,false,false,false)
      ON CONFLICT(conversation_id,user_id) DO UPDATE SET
        display_name=EXCLUDED.display_name,initials=EXCLUDED.initials,photo_data=EXCLUDED.photo_data,deleted_for=false;
      v_count:=v_count+1;
    ELSE
      IF NOT (v_participants ? v_uid) THEN RAISE EXCEPTION 'That member is no longer in this group'; END IF;
      SELECT COALESCE(jsonb_agg(x),'[]'::jsonb) INTO v_participants
      FROM jsonb_array_elements_text(v_participants) AS x WHERE x<>v_uid;
      v_names:=v_names-v_uid; v_initials:=v_initials-v_uid; v_photos:=v_photos-v_uid; v_unread:=v_unread-v_uid;
      DELETE FROM empyr_app.conversation_participants WHERE conversation_id=p_conversation_id AND user_id=v_uid;
      v_count:=v_count+1;
    END IF;
  END LOOP;
  IF v_count=0 THEN RAISE EXCEPTION 'No group membership changes were made'; END IF;
  v_preview:=CASE WHEN p_action='ADD' THEN v_count::text||' member'||CASE WHEN v_count=1 THEN '' ELSE 's' END||' added'
    ELSE 'A member was removed from the group' END;
  UPDATE empyr_app.conversations SET payload=v_payload||jsonb_build_object(
    'participantUids',v_participants,'participantNames',v_names,'participantInitials',v_initials,
    'participantPhotos',v_photos,'unreadCounts',v_unread,'deletedFor',v_deleted,
    'lastMessage',v_preview,'lastSenderUid',p_actor_uid),
    last_message_at=now(),updated_at=now()
  WHERE id=p_conversation_id;
  RETURN jsonb_build_object('ok',true,'changed',v_count);
END;
$function$;

REVOKE ALL ON FUNCTION public.manage_empyr_group_members(text,text,text,text[])
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.manage_empyr_group_members(text,text,text,text[])
  TO service_role;
