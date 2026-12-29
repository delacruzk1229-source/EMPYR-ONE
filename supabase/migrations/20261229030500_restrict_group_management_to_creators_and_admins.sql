CREATE OR REPLACE FUNCTION public.manage_empyr_group_members(p_conversation_id text,p_actor_uid text,p_action text,p_target_uids text[])
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE v_payload jsonb; v_is_group boolean; v_created_by_uid text; v_participants jsonb; v_names jsonb; v_initials jsonb; v_photos jsonb; v_unread jsonb; v_deleted jsonb; v_uid text; v_profile jsonb; v_status text; v_role text; v_count integer:=0; v_preview text;
BEGIN
 IF p_conversation_id IS NULL OR length(p_conversation_id)>128 OR p_actor_uid IS NULL OR length(p_actor_uid)>128 THEN RAISE EXCEPTION 'Invalid conversation'; END IF;
 IF p_action NOT IN ('ADD','REMOVE') OR COALESCE(array_length(p_target_uids,1),0)=0 THEN RAISE EXCEPTION 'Invalid group member action'; END IF;
 SELECT payload,is_group,created_by_uid INTO v_payload,v_is_group,v_created_by_uid FROM empyr_app.conversations WHERE id=p_conversation_id FOR UPDATE;
 IF NOT FOUND THEN RAISE EXCEPTION 'Conversation not found'; END IF;
 IF v_created_by_uid IS DISTINCT FROM p_actor_uid AND NOT EXISTS (SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id=p_actor_uid) THEN RAISE EXCEPTION 'Only the group creator or an administrator may manage members'; END IF;
 IF NOT (COALESCE(v_is_group,false) OR p_conversation_id LIKE 'grp_%' OR NULLIF(v_payload->>'groupName','') IS NOT NULL) THEN RAISE EXCEPTION 'Members can only be changed in group conversations'; END IF;
 v_participants:=COALESCE(v_payload->'participantUids','[]'::jsonb);
 IF NOT (v_participants ? p_actor_uid) THEN RAISE EXCEPTION 'You must be a member of this group'; END IF;
 v_names:=COALESCE(v_payload->'participantNames','{}'::jsonb); v_initials:=COALESCE(v_payload->'participantInitials','{}'::jsonb);
 v_photos:=COALESCE(v_payload->'participantPhotos','{}'::jsonb); v_unread:=COALESCE(v_payload->'unreadCounts','{}'::jsonb);
 v_deleted:=COALESCE(v_payload->'deletedFor','[]'::jsonb);
 FOREACH v_uid IN ARRAY p_target_uids LOOP
  IF v_uid IS NULL OR length(v_uid)<1 OR length(v_uid)>128 OR v_uid=p_actor_uid THEN RAISE EXCEPTION 'Invalid group member selection'; END IF;
  IF p_action='ADD' THEN
   IF v_participants ? v_uid THEN CONTINUE; END IF;
   SELECT payload,membership_status,role INTO v_profile,v_status,v_role FROM empyr_app.member_profiles WHERE user_id=v_uid;
   IF NOT FOUND OR NOT (v_status IN ('ACTIVE','HONORARY') OR v_role='ADMIN') THEN RAISE EXCEPTION 'Only approved members can be added to a group'; END IF;
   v_participants:=v_participants||jsonb_build_array(v_uid);
   v_names:=jsonb_set(v_names,ARRAY[v_uid],to_jsonb(COALESCE(NULLIF(v_profile->>'empyrScreenName',''),NULLIF(v_profile->>'fullName',''),v_profile->>'displayName','Member')),true);
   v_initials:=jsonb_set(v_initials,ARRAY[v_uid],to_jsonb(COALESCE(NULLIF(v_profile->>'avatarInitials',''),'EM')),true);
   v_photos:=jsonb_set(v_photos,ARRAY[v_uid],to_jsonb(COALESCE(v_profile->>'photoData','')),true);
   v_unread:=jsonb_set(v_unread,ARRAY[v_uid],'0'::jsonb,true);
   SELECT COALESCE(jsonb_agg(value),'[]'::jsonb) INTO v_deleted FROM jsonb_array_elements_text(v_deleted) AS t(value) WHERE value<>v_uid;
   INSERT INTO empyr_app.conversation_participants(conversation_id,user_id,display_name,initials,photo_data,unread_count,deleted_for,archived,pinned)
   VALUES(p_conversation_id,v_uid,v_names->>v_uid,v_initials->>v_uid,v_photos->>v_uid,0,false,false,false)
   ON CONFLICT(conversation_id,user_id) DO UPDATE SET display_name=EXCLUDED.display_name,initials=EXCLUDED.initials,photo_data=EXCLUDED.photo_data,deleted_for=false;
   v_count:=v_count+1;
  ELSE
   IF NOT (v_participants ? v_uid) THEN RAISE EXCEPTION 'That member is no longer in this group'; END IF;
   SELECT COALESCE(jsonb_agg(value),'[]'::jsonb) INTO v_participants FROM jsonb_array_elements_text(v_participants) AS t(value) WHERE value<>v_uid;
   v_names:=v_names-v_uid; v_initials:=v_initials-v_uid; v_photos:=v_photos-v_uid; v_unread:=v_unread-v_uid;
   DELETE FROM empyr_app.conversation_participants WHERE conversation_id=p_conversation_id AND user_id=v_uid;
   v_count:=v_count+1;
  END IF;
 END LOOP;
 IF v_count=0 THEN RAISE EXCEPTION 'No group membership changes were made'; END IF;
 v_preview:=CASE WHEN p_action='ADD' THEN v_count::text||' member'||CASE WHEN v_count=1 THEN '' ELSE 's' END||' added' ELSE 'A member was removed from the group' END;
 UPDATE empyr_app.conversations SET payload=v_payload||jsonb_build_object('participantUids',v_participants,'participantNames',v_names,
  'participantInitials',v_initials,'participantPhotos',v_photos,'unreadCounts',v_unread,'deletedFor',v_deleted,
  'lastMessage',v_preview,'lastSenderUid',p_actor_uid),last_message_at=now(),updated_at=now() WHERE id=p_conversation_id;
 RETURN jsonb_build_object('ok',true,'changed',v_count);
END;
$$;
REVOKE ALL ON FUNCTION public.manage_empyr_group_members(text,text,text,text[]) FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.manage_empyr_group_members(text,text,text,text[]) TO service_role;
CREATE OR REPLACE FUNCTION public.create_empyr_group_conversation(
  p_conversation_id text,
  p_group_name text,
  p_group_photo_data text,
  p_member_uids text[]
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid text;
  v_member_uid text;
  v_profile jsonb;
  v_membership_status text;
  v_role text;
  v_name text;
  v_initials text;
  v_photo text;
  v_names jsonb := '{}'::jsonb;
  v_initials_map jsonb := '{}'::jsonb;
  v_photos jsonb := '{}'::jsonb;
  v_unread jsonb := '{}'::jsonb;
  v_payload jsonb;
  v_clean_name text;
BEGIN
  IF NOT (SELECT empyr_private.is_firebase_user()) THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;
  v_uid := (SELECT auth.jwt()) ->> 'sub';
  IF v_uid IS NULL OR v_uid = '' THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id = v_uid) THEN
    RAISE EXCEPTION 'Only administrators may create group conversations';
  END IF;

  IF p_conversation_id IS NULL
     OR p_conversation_id !~ '^grp_[A-Za-z0-9_-]{1,80}$' THEN
    RAISE EXCEPTION 'Invalid group conversation ID';
  END IF;
  v_clean_name := left(btrim(COALESCE(p_group_name, '')), 60);
  IF v_clean_name = '' THEN
    RAISE EXCEPTION 'Please enter a group chat name';
  END IF;
  IF p_group_photo_data IS NOT NULL AND length(p_group_photo_data) > 600000 THEN
    RAISE EXCEPTION 'Group photo is too large';
  END IF;
  IF p_member_uids IS NULL
     OR cardinality(p_member_uids) < 2
     OR cardinality(p_member_uids) > 50
     OR array_position(p_member_uids, NULL) IS NOT NULL
     OR cardinality(p_member_uids) <> (
       SELECT count(DISTINCT x)::integer FROM unnest(p_member_uids) AS x
     )
     OR NOT (p_member_uids @> ARRAY[v_uid]) THEN
    RAISE EXCEPTION 'Select a valid group member list including yourself';
  END IF;

  FOREACH v_member_uid IN ARRAY p_member_uids LOOP
    IF length(v_member_uid) < 1 OR length(v_member_uid) > 128 THEN
      RAISE EXCEPTION 'Invalid group member account';
    END IF;
    SELECT payload, membership_status, role
      INTO v_profile, v_membership_status, v_role
      FROM empyr_app.member_profiles
     WHERE user_id = v_member_uid
     FOR SHARE;
    IF NOT FOUND
       OR NOT (v_membership_status IN ('ACTIVE', 'HONORARY') OR v_role = 'ADMIN') THEN
      RAISE EXCEPTION 'Only approved members can be added to a group';
    END IF;

    v_name := left(COALESCE(
      NULLIF(v_profile->>'empyrScreenName', ''),
      NULLIF(v_profile->>'fullName', ''),
      NULLIF(v_profile->>'displayName', ''),
      'EMPYR Member'
    ), 100);
    v_initials := left(COALESCE(
      NULLIF(v_profile->>'avatarInitials', ''),
      upper(left(v_name, 2)),
      'EM'
    ), 4);
    v_photo := COALESCE(v_profile->>'photoData', '');

    v_names := v_names || jsonb_build_object(v_member_uid, v_name);
    v_initials_map := v_initials_map || jsonb_build_object(v_member_uid, v_initials);
    v_photos := v_photos || jsonb_build_object(v_member_uid, v_photo);
    v_unread := v_unread || jsonb_build_object(v_member_uid, 0);
  END LOOP;

  v_payload := jsonb_build_object(
    'isGroup', true,
    'groupName', v_clean_name,
    'groupPhotoData', COALESCE(p_group_photo_data, ''),
    'createdByUid', v_uid,
    'participantUids', to_jsonb(p_member_uids),
    'participantNames', v_names,
    'participantInitials', v_initials_map,
    'participantPhotos', v_photos,
    'lastMessage', (v_names->>v_uid) || ' created the group "' || v_clean_name || '"',
    'lastSenderUid', v_uid,
    'unreadCounts', v_unread,
    'deletedFor', '[]'::jsonb,
    'archivedFor', '[]'::jsonb,
    'pinnedFor', '[]'::jsonb
  );

  INSERT INTO empyr_app.conversations(
    id, is_group, created_by_uid, payload, last_message_at, created_at, updated_at
  )
  VALUES (
    p_conversation_id, true, v_uid, v_payload, now(), now(), now()
  );

  INSERT INTO empyr_app.conversation_participants(
    conversation_id, user_id, display_name, initials, photo_data,
    unread_count, deleted_for, archived, pinned
  )
  SELECT
    p_conversation_id,
    u.uid,
    v_names->>u.uid,
    v_initials_map->>u.uid,
    v_photos->>u.uid,
    0,
    false,
    false,
    false
  FROM unnest(p_member_uids) AS u(uid);

  RETURN jsonb_build_object('ok', true, 'conversation_id', p_conversation_id);
END;
$function$;

REVOKE ALL ON FUNCTION public.create_empyr_group_conversation(text, text, text, text[])
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.create_empyr_group_conversation(text, text, text, text[])
  TO anon;

CREATE OR REPLACE FUNCTION empyr_private.guard_conversation_participant_membership()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE
  v_uid text;
  v_group_metadata_changed boolean;
BEGIN
  v_uid := (SELECT auth.jwt())->>'sub';
  v_group_metadata_changed :=
    (NEW.payload->>'groupName') IS DISTINCT FROM (OLD.payload->>'groupName')
    OR (NEW.payload->>'groupPhotoData') IS DISTINCT FROM (OLD.payload->>'groupPhotoData');

  IF TG_OP='UPDATE' AND (
      NEW.payload->'participantUids' IS DISTINCT FROM OLD.payload->'participantUids'
      OR (COALESCE(NEW.is_group,false) AND v_group_metadata_changed)
  ) THEN
    IF (SELECT auth.role()) <> 'service_role'
       AND OLD.created_by_uid IS DISTINCT FROM v_uid
       AND NOT (SELECT empyr_private.is_firebase_admin()) THEN
      RAISE EXCEPTION 'Only the group creator or an administrator may change group membership or details';
    END IF;
  END IF;
  RETURN NEW;
END;
$$;
REVOKE ALL ON FUNCTION empyr_private.guard_conversation_participant_membership() FROM PUBLIC,anon,authenticated;
DROP TRIGGER IF EXISTS conversations_guard_membership_change ON empyr_app.conversations;
CREATE TRIGGER conversations_guard_membership_change
BEFORE UPDATE OF payload ON empyr_app.conversations
FOR EACH ROW EXECUTE FUNCTION empyr_private.guard_conversation_participant_membership();
