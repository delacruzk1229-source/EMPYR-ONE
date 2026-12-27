-- Parity fix: keep birthday/name snapshots, deterministic legacy directory rows,
-- announcement/greeting initials, and creator/last-sender conversation snapshots in sync.
CREATE OR REPLACE FUNCTION public.sync_empyr_profile(p_user_id text, p_profile jsonb)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = 'pg_catalog', 'empyr_app'
AS $function$
DECLARE
  v_profile_count integer := 0;
  v_directory_count integer := 0;
  v_birthday_count integer := 0;
  v_preferences_count integer := 0;
  v_participant_count integer := 0;
  v_registration_count integer := 0;
  v_token_count integer := 0;
  v_post_count integer := 0;
  v_comment_count integer := 0;
  v_message_count integer := 0;
  v_conversation_count integer := 0;
  v_greeting_count integer := 0;
  v_announcement_count integer := 0;
  v_admin_count integer := 0;
  v_name text;
  v_old_name text;
  v_initials text;
BEGIN
  IF p_user_id IS NULL OR length(p_user_id) < 1 OR length(p_user_id) > 128 THEN
    RAISE EXCEPTION 'Invalid user id';
  END IF;
  IF p_profile IS NULL OR jsonb_typeof(p_profile) <> 'object' THEN
    RAISE EXCEPTION 'Invalid profile payload';
  END IF;

  SELECT COALESCE(payload->>'empyrScreenName', payload->>'displayName', payload->>'fullName', '')
    INTO v_old_name
    FROM empyr_app.member_profiles
   WHERE user_id = p_user_id
   FOR UPDATE;

  v_name := COALESCE(p_profile->>'empyrScreenName', p_profile->>'displayName');
  v_initials := p_profile->>'avatarInitials';

  UPDATE empyr_app.member_profiles
     SET payload = payload || p_profile, updated_at = now()
   WHERE user_id = p_user_id;
  GET DIAGNOSTICS v_profile_count = ROW_COUNT;
  IF v_profile_count = 0 THEN
    RETURN jsonb_build_object('ok', false, 'reason', 'profile_not_migrated');
  END IF;

  UPDATE empyr_app.directory_members
     SET payload = payload
       || (p_profile - 'phone' - 'username' - 'birthdayMonth' - 'birthdayDay' - 'birthdayYear'
           - 'hideBirthday' - 'themeMode' - 'timeZoneId' - 'country')
       || CASE WHEN v_name IS NOT NULL THEN
            jsonb_build_object('fullName', v_name, 'empyrScreenName', v_name)
          ELSE '{}'::jsonb END
       || CASE WHEN v_initials IS NOT NULL THEN jsonb_build_object('avatarInitials', v_initials)
          ELSE '{}'::jsonb END,
         updated_at = now()
   WHERE owner_uid = p_user_id
      OR (id = 'dir_' || left(regexp_replace(p_user_id, '[^a-zA-Z0-9_-]', '', 'g'), 24)
          AND (owner_uid IS NULL OR owner_uid = p_user_id));
  GET DIAGNOSTICS v_directory_count = ROW_COUNT;

  IF p_profile ? 'birthdayMonth' AND p_profile ? 'birthdayDay' THEN
    UPDATE empyr_app.birthdays
       SET month = (p_profile->>'birthdayMonth')::smallint,
           day = (p_profile->>'birthdayDay')::smallint,
           hidden = COALESCE((p_profile->>'hideBirthday')::boolean, hidden),
           payload = payload || jsonb_build_object(
             'month', (p_profile->>'birthdayMonth')::integer,
             'day', (p_profile->>'birthdayDay')::integer,
             'hidden', COALESCE((p_profile->>'hideBirthday')::boolean, hidden)
           )
           || CASE WHEN p_profile ? 'birthdayYear' THEN jsonb_build_object('year', (p_profile->>'birthdayYear')::integer) ELSE '{}'::jsonb END
           || CASE WHEN v_name IS NOT NULL THEN jsonb_build_object('empyrScreenName', v_name) ELSE '{}'::jsonb END
           || CASE WHEN v_initials IS NOT NULL THEN jsonb_build_object('avatarInitials', v_initials) ELSE '{}'::jsonb END,
           updated_at = now()
     WHERE user_id = p_user_id;
    GET DIAGNOSTICS v_birthday_count = ROW_COUNT;
  ELSIF p_profile ? 'hideBirthday' THEN
    UPDATE empyr_app.birthdays
       SET hidden = (p_profile->>'hideBirthday')::boolean,
           payload = payload || jsonb_build_object('hidden', (p_profile->>'hideBirthday')::boolean)
             || CASE WHEN v_name IS NOT NULL THEN jsonb_build_object('empyrScreenName', v_name) ELSE '{}'::jsonb END
             || CASE WHEN v_initials IS NOT NULL THEN jsonb_build_object('avatarInitials', v_initials) ELSE '{}'::jsonb END
             || CASE WHEN p_profile ? 'birthdayYear' THEN jsonb_build_object('year', (p_profile->>'birthdayYear')::integer) ELSE '{}'::jsonb END,
           updated_at = now()
     WHERE user_id = p_user_id;
    GET DIAGNOSTICS v_birthday_count = ROW_COUNT;
  ELSIF v_name IS NOT NULL OR v_initials IS NOT NULL OR p_profile ? 'birthdayYear' THEN
    UPDATE empyr_app.birthdays
       SET payload = payload
         || CASE WHEN v_name IS NOT NULL THEN jsonb_build_object('empyrScreenName', v_name) ELSE '{}'::jsonb END
         || CASE WHEN v_initials IS NOT NULL THEN jsonb_build_object('avatarInitials', v_initials) ELSE '{}'::jsonb END
         || CASE WHEN p_profile ? 'birthdayYear' THEN jsonb_build_object('year', (p_profile->>'birthdayYear')::integer) ELSE '{}'::jsonb END,
           updated_at = now()
     WHERE user_id = p_user_id;
    GET DIAGNOSTICS v_birthday_count = ROW_COUNT;
  END IF;

  IF p_profile ? 'themeMode' OR p_profile ? 'timeZoneId' OR p_profile ? 'country' THEN
    INSERT INTO empyr_app.user_preferences(user_id, theme_mode, time_zone_id, country, payload, updated_at)
    VALUES (
      p_user_id,
      COALESCE(p_profile->>'themeMode', 'DARK'),
      COALESCE(p_profile->>'timeZoneId', 'UTC'),
      COALESCE(p_profile->>'country', 'International'),
      jsonb_build_object('userId', p_user_id)
        || (p_profile - 'displayName' - 'empyrScreenName' - 'fullName' - 'username'
            - 'bio' - 'phone' - 'position' - 'avatarInitials' - 'photoData'
            - 'birthdayMonth' - 'birthdayDay' - 'birthdayYear' - 'hideBirthday'),
      now()
    )
    ON CONFLICT (user_id) DO UPDATE SET
      theme_mode = CASE WHEN p_profile ? 'themeMode' THEN EXCLUDED.theme_mode ELSE empyr_app.user_preferences.theme_mode END,
      time_zone_id = CASE WHEN p_profile ? 'timeZoneId' THEN EXCLUDED.time_zone_id ELSE empyr_app.user_preferences.time_zone_id END,
      country = CASE WHEN p_profile ? 'country' THEN EXCLUDED.country ELSE empyr_app.user_preferences.country END,
      payload = empyr_app.user_preferences.payload || EXCLUDED.payload,
      updated_at = now();
    GET DIAGNOSTICS v_preferences_count = ROW_COUNT;
  END IF;

  IF v_name IS NOT NULL OR v_initials IS NOT NULL OR p_profile ? 'photoData' THEN
    UPDATE empyr_app.conversation_participants
       SET display_name = COALESCE(v_name, display_name),
           initials = COALESCE(v_initials, initials),
           photo_data = CASE WHEN p_profile ? 'photoData' THEN p_profile->>'photoData' ELSE photo_data END
     WHERE user_id = p_user_id;
    GET DIAGNOSTICS v_participant_count = ROW_COUNT;
  END IF;

  IF v_name IS NOT NULL THEN
    UPDATE empyr_app.event_registrations
       SET payload = jsonb_set(payload, '{memberName}', to_jsonb(v_name), true),
           updated_at = now()
     WHERE user_id = p_user_id;
    GET DIAGNOSTICS v_registration_count = ROW_COUNT;

    UPDATE empyr_app.verification_tokens
       SET payload = jsonb_set(
         jsonb_set(payload, '{empyrScreenName}', to_jsonb(v_name), true),
         '{avatarInitials}', to_jsonb(COALESCE(v_initials, payload->>'avatarInitials')), true
       ),
       updated_at = now()
     WHERE user_id = p_user_id;
    GET DIAGNOSTICS v_token_count = ROW_COUNT;

    UPDATE empyr_app.community_posts
       SET payload = payload || jsonb_build_object(
         'authorScreenName', v_name,
         'authorInitials', COALESCE(v_initials, payload->>'authorInitials')
       ),
       updated_at = now()
     WHERE author_uid = p_user_id;
    GET DIAGNOSTICS v_post_count = ROW_COUNT;

    UPDATE empyr_app.community_post_comments
       SET payload = payload || jsonb_build_object(
         'authorScreenName', v_name,
         'authorInitials', COALESCE(v_initials, payload->>'authorInitials')
       )
     WHERE author_uid = p_user_id;
    GET DIAGNOSTICS v_comment_count = ROW_COUNT;

    UPDATE empyr_app.chat_messages
       SET payload = payload || jsonb_build_object(
         'senderScreenName', v_name,
         'senderInitials', COALESCE(v_initials, payload->>'senderInitials')
       )
     WHERE sender_uid = p_user_id;
    GET DIAGNOSTICS v_message_count = ROW_COUNT;

    UPDATE empyr_app.birthday_greetings
       SET payload = payload || jsonb_build_object(
         'senderScreenName', v_name,
         'senderInitials', COALESCE(v_initials, payload->>'senderInitials')
       )
     WHERE sender_uid = p_user_id;
    GET DIAGNOSTICS v_greeting_count = ROW_COUNT;

    UPDATE empyr_app.announcements
       SET payload = payload || jsonb_build_object(
         'authorScreenName', v_name,
         'authorInitials', COALESCE(v_initials, payload->>'authorInitials')
       ),
       updated_at = now()
     WHERE author_uid = p_user_id;
    GET DIAGNOSTICS v_announcement_count = ROW_COUNT;

    UPDATE empyr_app.admins
       SET label = v_name,
           payload = payload || jsonb_build_object('label', v_name),
           updated_at = now()
     WHERE user_id = p_user_id;
    GET DIAGNOSTICS v_admin_count = ROW_COUNT;

    UPDATE empyr_app.conversations AS c
       SET payload =
         jsonb_set(
           jsonb_set(
             COALESCE(c.payload, '{}'::jsonb),
             '{participantNames}',
             COALESCE(c.payload->'participantNames', '{}'::jsonb) || jsonb_build_object(p_user_id, v_name),
             true
           ),
           '{participantInitials}',
           COALESCE(c.payload->'participantInitials', '{}'::jsonb)
             || jsonb_build_object(p_user_id, COALESCE(v_initials, 'EM')),
           true
         )
         || CASE
              WHEN COALESCE(c.is_group, false)
               AND c.payload->>'lastSenderUid' = p_user_id
               AND v_old_name <> ''
               AND left(COALESCE(c.payload->>'lastMessage', ''), length(left(v_old_name, 24)) + 2)
                   = left(v_old_name, 24) || ': '
              THEN jsonb_build_object(
                'lastMessage',
                v_name || ': ' || substring(c.payload->>'lastMessage' FROM length(left(v_old_name, 24)) + 3)
              )
              ELSE '{}'::jsonb
            END,
           updated_at = now()
     WHERE (c.payload->'participantUids') ? p_user_id
        OR c.created_by_uid = p_user_id
        OR c.payload->>'lastSenderUid' = p_user_id;
    GET DIAGNOSTICS v_conversation_count = ROW_COUNT;
  END IF;

  RETURN jsonb_build_object(
    'ok', true,
    'updated', jsonb_build_object(
      'member_profiles', v_profile_count,
      'directory_members', v_directory_count,
      'birthdays', v_birthday_count,
      'user_preferences', v_preferences_count,
      'conversation_participants', v_participant_count,
      'event_registrations', v_registration_count,
      'verification_tokens', v_token_count,
      'community_posts', v_post_count,
      'community_post_comments', v_comment_count,
      'chat_messages', v_message_count,
      'conversations', v_conversation_count,
      'birthday_greetings', v_greeting_count,
      'announcements', v_announcement_count,
      'admins', v_admin_count
    )
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.sync_empyr_profile(text, jsonb) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.sync_empyr_profile(text, jsonb) TO service_role;