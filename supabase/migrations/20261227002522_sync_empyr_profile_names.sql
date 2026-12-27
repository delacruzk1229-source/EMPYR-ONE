create or replace function public.sync_empyr_profile_name(
  p_user_id text,
  p_screen_name text,
  p_initials text
) returns jsonb
language plpgsql
security definer
set search_path = pg_catalog, empyr_app
as $$
declare
  v_old_name text;
  v_member_profiles integer := 0;
  v_directory integer := 0;
  v_birthdays integer := 0;
  v_verification_tokens integer := 0;
  v_event_registrations integer := 0;
  v_admins integer := 0;
  v_announcements integer := 0;
  v_birthday_greetings integer := 0;
  v_community_posts integer := 0;
  v_community_comments integer := 0;
  v_conversation_participants integer := 0;
  v_conversations integer := 0;
  v_chat_messages integer := 0;
begin
  if p_user_id is null or length(p_user_id) < 1 or length(p_user_id) > 128 then
    raise exception 'Invalid user id';
  end if;
  if p_screen_name is null or length(btrim(p_screen_name)) < 2 or length(p_screen_name) > 100 then
    raise exception 'Invalid screen name';
  end if;
  if p_initials is null or length(p_initials) > 4 then
    raise exception 'Invalid initials';
  end if;

  select coalesce(payload->>'empyrScreenName', payload->>'displayName', payload->>'fullName')
    into v_old_name
  from empyr_app.member_profiles
  where user_id = p_user_id
  for update;

  if not found then
    return jsonb_build_object('ok', false, 'reason', 'profile_not_migrated');
  end if;

  update empyr_app.member_profiles
  set payload = jsonb_set(
      jsonb_set(
        jsonb_set(payload, '{displayName}', to_jsonb(btrim(p_screen_name)), true),
        '{empyrScreenName}', to_jsonb(btrim(p_screen_name)), true
      ),
      '{avatarInitials}', to_jsonb(p_initials), true
    ),
    updated_at = now()
  where user_id = p_user_id;
  get diagnostics v_member_profiles = row_count;

  update empyr_app.directory_members
  set payload = jsonb_set(
      jsonb_set(
        jsonb_set(payload, '{fullName}', to_jsonb(btrim(p_screen_name)), true),
        '{empyrScreenName}', to_jsonb(btrim(p_screen_name)), true
      ),
      '{avatarInitials}', to_jsonb(p_initials), true
    ),
    updated_at = now()
  where owner_uid = p_user_id;
  get diagnostics v_directory = row_count;

  update empyr_app.birthdays
  set payload = jsonb_set(
      jsonb_set(payload, '{empyrScreenName}', to_jsonb(btrim(p_screen_name)), true),
      '{avatarInitials}', to_jsonb(p_initials), true
    ),
    updated_at = now()
  where user_id = p_user_id;
  get diagnostics v_birthdays = row_count;

  update empyr_app.verification_tokens
  set payload = jsonb_set(
      jsonb_set(payload, '{empyrScreenName}', to_jsonb(btrim(p_screen_name)), true),
      '{avatarInitials}', to_jsonb(p_initials), true
    ),
    updated_at = now()
  where user_id = p_user_id;
  get diagnostics v_verification_tokens = row_count;

  update empyr_app.event_registrations
  set payload = jsonb_set(payload, '{memberName}', to_jsonb(btrim(p_screen_name)), true),
      updated_at = now()
  where user_id = p_user_id;
  get diagnostics v_event_registrations = row_count;

  update empyr_app.admins
  set label = btrim(p_screen_name), updated_at = now()
  where user_id = p_user_id;
  get diagnostics v_admins = row_count;

  update empyr_app.announcements
  set payload = jsonb_set(
      jsonb_set(payload, '{authorScreenName}', to_jsonb(btrim(p_screen_name)), true),
      '{authorInitials}', to_jsonb(p_initials), true
    ),
    updated_at = now()
  where author_uid = p_user_id;
  get diagnostics v_announcements = row_count;

  update empyr_app.birthday_greetings
  set payload = jsonb_set(
      jsonb_set(payload, '{senderScreenName}', to_jsonb(btrim(p_screen_name)), true),
      '{senderInitials}', to_jsonb(p_initials), true
    )
  where sender_uid = p_user_id;
  get diagnostics v_birthday_greetings = row_count;

  update empyr_app.community_posts
  set payload = jsonb_set(
      jsonb_set(payload, '{authorScreenName}', to_jsonb(btrim(p_screen_name)), true),
      '{authorInitials}', to_jsonb(p_initials), true
    ),
    updated_at = now()
  where author_uid = p_user_id;
  get diagnostics v_community_posts = row_count;

  update empyr_app.community_post_comments
  set payload = jsonb_set(
      jsonb_set(payload, '{authorScreenName}', to_jsonb(btrim(p_screen_name)), true),
      '{authorInitials}', to_jsonb(p_initials), true
    )
  where author_uid = p_user_id;
  get diagnostics v_community_comments = row_count;

  update empyr_app.conversation_participants
  set display_name = btrim(p_screen_name),
      initials = p_initials
  where user_id = p_user_id;
  get diagnostics v_conversation_participants = row_count;

  update empyr_app.conversations
  set payload = jsonb_set(
      jsonb_set(
        payload,
        '{participantNames}',
        jsonb_set(coalesce(payload->'participantNames', '{}'::jsonb), array[p_user_id], to_jsonb(btrim(p_screen_name)), true),
        true
      ),
      '{participantInitials}',
      jsonb_set(coalesce(payload->'participantInitials', '{}'::jsonb), array[p_user_id], to_jsonb(p_initials), true),
      true
    ) ||
    case
      when payload->>'lastSenderUid' = p_user_id
        and v_old_name is not null
        and left(coalesce(payload->>'lastMessage', ''), length(v_old_name) + 1) = v_old_name || ':'
      then jsonb_build_object('lastMessage', btrim(p_screen_name) || substring(payload->>'lastMessage' from length(v_old_name) + 1))
      else '{}'::jsonb
    end,
    updated_at = now()
  where payload->'participantUids' ? p_user_id
     or payload->>'createdByUid' = p_user_id
     or payload->>'lastSenderUid' = p_user_id;
  get diagnostics v_conversations = row_count;

  update empyr_app.chat_messages
  set payload = jsonb_set(payload, '{senderScreenName}', to_jsonb(btrim(p_screen_name)), true)
  where sender_uid = p_user_id;
  get diagnostics v_chat_messages = row_count;

  return jsonb_build_object(
    'ok', true,
    'updated', jsonb_build_object(
      'member_profiles', v_member_profiles,
      'directory_members', v_directory,
      'birthdays', v_birthdays,
      'verification_tokens', v_verification_tokens,
      'event_registrations', v_event_registrations,
      'admins', v_admins,
      'announcements', v_announcements,
      'birthday_greetings', v_birthday_greetings,
      'community_posts', v_community_posts,
      'community_post_comments', v_community_comments,
      'conversation_participants', v_conversation_participants,
      'conversations', v_conversations,
      'chat_messages', v_chat_messages
    )
  );
end;
$$;

revoke all on function public.sync_empyr_profile_name(text, text, text) from public;
revoke all on function public.sync_empyr_profile_name(text, text, text) from anon, authenticated;
grant execute on function public.sync_empyr_profile_name(text, text, text) to service_role;
