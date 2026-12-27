CREATE OR REPLACE FUNCTION public.ensure_empyr_direct_conversation(
  p_conversation_id text,
  p_participant_uids text[]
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
  v_existing_uids jsonb;
  v_is_group boolean;
BEGIN
  IF NOT (SELECT empyr_private.is_firebase_user()) THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;
  v_uid := (SELECT auth.jwt()) ->> 'sub';
  IF v_uid IS NULL OR v_uid = '' THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;

  IF p_conversation_id IS NULL
     OR p_conversation_id !~ '^conv_[A-Za-z0-9_-]{1,120}$' THEN
    RAISE EXCEPTION 'Invalid direct conversation ID';
  END IF;
  IF p_participant_uids IS NULL
     OR cardinality(p_participant_uids) <> 2
     OR array_position(p_participant_uids, NULL) IS NOT NULL
     OR cardinality(p_participant_uids) <> (
       SELECT count(DISTINCT x)::integer FROM unnest(p_participant_uids) AS x
     )
     OR NOT (p_participant_uids @> ARRAY[v_uid]) THEN
    RAISE EXCEPTION 'A direct conversation must contain exactly two unique participants including you';
  END IF;

  FOREACH v_member_uid IN ARRAY p_participant_uids LOOP
    IF length(v_member_uid) < 1 OR length(v_member_uid) > 128 THEN
      RAISE EXCEPTION 'Invalid member account';
    END IF;
    SELECT payload, membership_status, role
      INTO v_profile, v_membership_status, v_role
      FROM empyr_app.member_profiles
     WHERE user_id = v_member_uid
     FOR SHARE;
    IF NOT FOUND
       OR NOT (v_membership_status IN ('ACTIVE', 'HONORARY') OR v_role = 'ADMIN') THEN
      RAISE EXCEPTION 'Only approved members can start a conversation';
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
    'isGroup', false,
    'groupName', NULL,
    'groupPhotoData', NULL,
    'createdByUid', v_uid,
    'participantUids', to_jsonb(p_participant_uids),
    'participantNames', v_names,
    'participantInitials', v_initials_map,
    'participantPhotos', v_photos,
    'lastMessage', '',
    'lastSenderUid', '',
    'unreadCounts', v_unread,
    'deletedFor', '[]'::jsonb,
    'archivedFor', '[]'::jsonb,
    'pinnedFor', '[]'::jsonb
  );

  INSERT INTO empyr_app.conversations(
    id, is_group, created_by_uid, payload, last_message_at, created_at, updated_at
  )
  VALUES (
    p_conversation_id, false, v_uid, v_payload, NULL, now(), now()
  )
  ON CONFLICT (id) DO NOTHING;

  SELECT payload, is_group
    INTO v_payload, v_is_group
    FROM empyr_app.conversations
   WHERE id = p_conversation_id
   FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Conversation could not be created';
  END IF;
  IF COALESCE(v_is_group, false) THEN
    RAISE EXCEPTION 'Conversation ID is already used by a group';
  END IF;
  v_existing_uids := COALESCE(v_payload->'participantUids', '[]'::jsonb);
  IF jsonb_array_length(v_existing_uids) <> 2
     OR NOT (v_existing_uids @> to_jsonb(p_participant_uids))
     OR NOT (to_jsonb(p_participant_uids) @> v_existing_uids) THEN
    RAISE EXCEPTION 'Conversation ID is already used by a different conversation';
  END IF;
  IF (COALESCE(v_payload->'deletedFor', '[]'::jsonb)) ? v_uid THEN
    RAISE EXCEPTION 'This conversation is hidden for your account';
  END IF;

  UPDATE empyr_app.conversations
     SET payload = v_payload
       || jsonb_build_object(
         'participantNames', v_names,
         'participantInitials', v_initials_map,
         'participantPhotos', v_photos
       ),
       updated_at = now()
   WHERE id = p_conversation_id;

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
  FROM unnest(p_participant_uids) AS u(uid)
  ON CONFLICT DO NOTHING;

  RETURN jsonb_build_object('ok', true, 'conversation_id', p_conversation_id);
END;
$function$;

REVOKE ALL ON FUNCTION public.ensure_empyr_direct_conversation(text, text[])
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.ensure_empyr_direct_conversation(text, text[])
  TO anon;
