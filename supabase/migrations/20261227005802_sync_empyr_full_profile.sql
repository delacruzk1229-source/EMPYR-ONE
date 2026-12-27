create or replace function public.sync_empyr_profile(
  p_user_id text,
  p_profile jsonb
) returns jsonb
language plpgsql
security definer
set search_path = pg_catalog, empyr_app
as $$
declare
  v_profile_count integer := 0;
  v_directory_count integer := 0;
  v_birthday_count integer := 0;
  v_preferences_count integer := 0;
  v_participant_count integer := 0;
  v_registration_count integer := 0;
  v_token_count integer := 0;
  v_name text;
  v_initials text;
begin
  if p_user_id is null or length(p_user_id) < 1 or length(p_user_id) > 128 then
    raise exception 'Invalid user id';
  end if;
  if p_profile is null or jsonb_typeof(p_profile) <> 'object' then
    raise exception 'Invalid profile payload';
  end if;

  -- This RPC is service-role only. The Edge Function independently enforces
  -- the allowlist and validates the Firebase ID token before calling it.
  v_name := coalesce(p_profile->>'empyrScreenName', p_profile->>'displayName');
  v_initials := p_profile->>'avatarInitials';

  update empyr_app.member_profiles
  set payload = payload || p_profile,
      updated_at = now()
  where user_id = p_user_id;
  get diagnostics v_profile_count = row_count;

  if v_profile_count = 0 then
    return jsonb_build_object('ok', false, 'reason', 'profile_not_migrated');
  end if;

  update empyr_app.directory_members
  set payload = payload || (p_profile - 'phone' - 'birthdayMonth' - 'birthdayDay' - 'hideBirthday'
                                      - 'themeMode' - 'timeZoneId' - 'country'),
      updated_at = now()
  where owner_uid = p_user_id;
  get diagnostics v_directory_count = row_count;

  if p_profile ? 'birthdayMonth' and p_profile ? 'birthdayDay' then
    update empyr_app.birthdays
    set month = (p_profile->>'birthdayMonth')::smallint,
        day = (p_profile->>'birthdayDay')::smallint,
        hidden = coalesce((p_profile->>'hideBirthday')::boolean, hidden),
        payload = payload || jsonb_build_object(
          'month', (p_profile->>'birthdayMonth')::integer,
          'day', (p_profile->>'birthdayDay')::integer,
          'hidden', coalesce((p_profile->>'hideBirthday')::boolean, hidden)
        ) || (p_profile - 'birthdayMonth' - 'birthdayDay' - 'hideBirthday'
                         - 'phone' - 'themeMode' - 'timeZoneId' - 'country'),
        updated_at = now()
    where user_id = p_user_id;
    get diagnostics v_birthday_count = row_count;
  elsif p_profile ? 'hideBirthday' then
    update empyr_app.birthdays
    set hidden = (p_profile->>'hideBirthday')::boolean,
        payload = payload || jsonb_build_object('hidden', (p_profile->>'hideBirthday')::boolean),
        updated_at = now()
    where user_id = p_user_id;
    get diagnostics v_birthday_count = row_count;
  end if;

  if p_profile ? 'themeMode' or p_profile ? 'timeZoneId' or p_profile ? 'country' then
    insert into empyr_app.user_preferences(user_id, theme_mode, time_zone_id, country, payload, updated_at)
    values (
      p_user_id,
      coalesce(p_profile->>'themeMode', 'DARK'),
      coalesce(p_profile->>'timeZoneId', 'UTC'),
      coalesce(p_profile->>'country', 'International'),
      jsonb_build_object('userId', p_user_id) || (p_profile - 'displayName' - 'empyrScreenName'
        - 'fullName' - 'bio' - 'phone' - 'position' - 'avatarInitials' - 'photoData'
        - 'birthdayMonth' - 'birthdayDay' - 'hideBirthday'),
      now()
    )
    on conflict (user_id) do update set
      theme_mode = case when p_profile ? 'themeMode' then excluded.theme_mode else empyr_app.user_preferences.theme_mode end,
      time_zone_id = case when p_profile ? 'timeZoneId' then excluded.time_zone_id else empyr_app.user_preferences.time_zone_id end,
      country = case when p_profile ? 'country' then excluded.country else empyr_app.user_preferences.country end,
      payload = empyr_app.user_preferences.payload || excluded.payload,
      updated_at = now();
    get diagnostics v_preferences_count = row_count;
  end if;

  if v_name is not null or v_initials is not null or p_profile ? 'photoData' then
    update empyr_app.conversation_participants
    set display_name = coalesce(v_name, display_name),
        initials = coalesce(v_initials, initials),
        photo_data = case when p_profile ? 'photoData' then p_profile->>'photoData' else photo_data end
    where user_id = p_user_id;
    get diagnostics v_participant_count = row_count;
  end if;

  if v_name is not null then
    update empyr_app.event_registrations
    set payload = jsonb_set(payload, '{memberName}', to_jsonb(v_name), true),
        updated_at = now()
    where user_id = p_user_id;
    get diagnostics v_registration_count = row_count;

    update empyr_app.verification_tokens
    set payload = jsonb_set(
      jsonb_set(payload, '{empyrScreenName}', to_jsonb(v_name), true),
      '{avatarInitials}', to_jsonb(coalesce(v_initials, payload->>'avatarInitials')), true
    ),
    updated_at = now()
    where user_id = p_user_id;
    get diagnostics v_token_count = row_count;
  end if;

  return jsonb_build_object(
    'ok', true,
    'updated', jsonb_build_object(
      'member_profiles', v_profile_count,
      'directory_members', v_directory_count,
      'birthdays', v_birthday_count,
      'user_preferences', v_preferences_count,
      'conversation_participants', v_participant_count,
      'event_registrations', v_registration_count,
      'verification_tokens', v_token_count
    )
  );
end;
$$;

revoke all on function public.sync_empyr_profile(text, jsonb) from public;
revoke all on function public.sync_empyr_profile(text, jsonb) from anon, authenticated;
grant execute on function public.sync_empyr_profile(text, jsonb) to service_role;
