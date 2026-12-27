-- EMPYR CONNECT: transform the verified raw Firestore batch into the
-- separate, private empyr_app relational schema.
--
-- REVIEW-ONLY. Apply only after 0002_empyr_app_schema_foundation.sql has
-- been reviewed and applied to a PRIVATE staging database. This script does
-- not touch Firebase, production schemas, Auth, Storage, or app clients.
--
-- Safe to rerun: every destination insert uses its source key and UPSERT.
-- The raw empyr_migration batch is read-only and remains unchanged.
--
-- Important: this transforms the already-imported batch; it does NOT mark the
-- raw batch "verified". The source manifest's 38-vs-41 collection-path
-- discrepancy must be reconciled separately.

begin;

create or replace function empyr_app.try_timestamptz(p_value jsonb)
returns timestamptz
language plpgsql
immutable
as $$
declare
  v_type text;
  v_seconds numeric;
  v_nanos numeric;
  v_text text;
begin
  if p_value is null or p_value = 'null'::jsonb then
    return null;
  end if;

  if jsonb_typeof(p_value) = 'string' then
    v_text := p_value #>> '{}';
    begin return v_text::timestamptz; exception when others then return null; end;
  end if;

  if jsonb_typeof(p_value) <> 'object' then
    return null;
  end if;

  v_type := p_value ->> '$firestoreType';
  if v_type = 'timestamp' then
    begin
      v_seconds := (p_value ->> 'seconds')::numeric;
      v_nanos := coalesce((p_value ->> 'nanoseconds')::numeric, 0);
      return to_timestamp((v_seconds + v_nanos / 1000000000)::double precision);
    exception when others then return null;
    end;
  elsif v_type = 'date' then
    v_text := p_value ->> 'value';
  elsif v_type = 'timestampValue' then
    v_text := p_value ->> 'value';
  else
    return null;
  end if;

  begin return v_text::timestamptz; exception when others then return null; end;
end;
$$;

create or replace function empyr_app.try_integer(p_value jsonb)
returns integer
language plpgsql
immutable
as $$
begin
  if p_value is null or jsonb_typeof(p_value) not in ('number', 'string') then return null; end if;
  begin return (p_value #>> '{}')::integer; exception when others then return null; end;
end;
$$;

create or replace function empyr_app.try_boolean(p_value jsonb)
returns boolean
language plpgsql
immutable
as $$
begin
  if p_value is null or jsonb_typeof(p_value) <> 'boolean' then return null; end if;
  return (p_value #>> '{}')::boolean;
end;
$$;

do $$
declare
  v_batch uuid := '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604';
  v_status text;
  v_expected bigint;
  v_actual bigint;
begin
  select status, expected_document_count
    into v_status, v_expected
  from empyr_migration.import_batches
  where batch_id = v_batch
  for share;

  if not found then
    raise exception 'Expected source batch % was not found', v_batch;
  end if;
  if v_status not in ('loaded', 'verified') then
    raise exception 'Source batch must be loaded or verified; current status is %', v_status;
  end if;

  select count(*) into v_actual
  from empyr_migration.firestore_documents
  where batch_id = v_batch;

  if v_expected <> 214 or v_actual <> 214 then
    raise exception 'Source batch count guard failed: expected %, actual %', v_expected, v_actual;
  end if;
end;
$$;

-- Profiles and protected identity records.
insert into empyr_app.member_profiles
  (user_id, membership_status, role, tier, starship_id, payload, created_at, updated_at)
select document_id, payload->>'membershipStatus', payload->>'role', payload->>'tier',
       payload->>'starshipId', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'users'
on conflict (user_id) do update set
  membership_status=excluded.membership_status, role=excluded.role, tier=excluded.tier,
  starship_id=excluded.starship_id, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.admins (user_id, label, payload, created_at, updated_at)
select document_id, payload->>'label', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'admins'
on conflict (user_id) do update set label=excluded.label, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.usernames (username, user_id, payload, created_at)
select document_id, payload->>'userId', payload,
       empyr_app.try_timestamptz(payload->'createdAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'usernames'
on conflict (username) do update set user_id=excluded.user_id,
  payload=excluded.payload, created_at=excluded.created_at;

insert into empyr_app.verification_tokens
  (token, user_id, membership_status, valid, payload, created_at, updated_at)
select document_id, payload->>'userId', payload->>'membershipStatus',
       empyr_app.try_boolean(payload->'valid'), payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'verificationTokens'
on conflict (token) do update set user_id=excluded.user_id,
  membership_status=excluded.membership_status, valid=excluded.valid,
  payload=excluded.payload, created_at=excluded.created_at, updated_at=excluded.updated_at;

-- Organization, events, directory and content.
insert into empyr_app.directory_members
  (id, owner_uid, directory_status, status, starship_id, payload, created_at, updated_at)
select document_id, payload->>'ownerUid', payload->>'directoryStatus', payload->>'status',
       payload->>'starshipId', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'directory'
on conflict (id) do update set owner_uid=excluded.owner_uid,
  directory_status=excluded.directory_status, status=excluded.status,
  starship_id=excluded.starship_id, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.starships (id, code, status, payload, created_at, updated_at)
select document_id, payload->>'code', payload->>'status', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'starships'
on conflict (id) do update set code=excluded.code, status=excluded.status,
  payload=excluded.payload, created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.events
  (id, status, starship_id, capacity, registered_count, payload, created_at, updated_at)
select document_id, payload->>'status', payload->>'starshipId',
       empyr_app.try_integer(payload->'capacity'),
       empyr_app.try_integer(payload->'registeredCount'), payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'events'
on conflict (id) do update set status=excluded.status, starship_id=excluded.starship_id,
  capacity=excluded.capacity, registered_count=excluded.registered_count,
  payload=excluded.payload, created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.event_registrations
  (id, user_id, event_id, attendance_status, payload, created_at, updated_at)
select document_id, payload->>'userId', payload->>'eventId',
       payload->>'attendanceStatus', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'eventRegistrations'
on conflict (id) do update set user_id=excluded.user_id, event_id=excluded.event_id,
  attendance_status=excluded.attendance_status, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.audit_logs (id, actor_uid, action, payload, created_at)
select document_id, coalesce(payload->>'actorUid', 'unknown'),
       coalesce(payload->>'action', 'UNKNOWN'), payload,
       coalesce(empyr_app.try_timestamptz(payload->'createdAt'), now())
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'auditLogs'
on conflict (id) do update set actor_uid=excluded.actor_uid,
  action=excluded.action, payload=excluded.payload, created_at=excluded.created_at;

-- Birthday data, user-owned preferences, moods and device tokens.
insert into empyr_app.birthdays (user_id, hidden, month, day, payload, created_at, updated_at)
select document_id, coalesce(empyr_app.try_boolean(payload->'hidden'), false),
       empyr_app.try_integer(payload->'month')::smallint,
       empyr_app.try_integer(payload->'day')::smallint, payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'birthdays'
on conflict (user_id) do update set hidden=excluded.hidden, month=excluded.month,
  day=excluded.day, payload=excluded.payload, created_at=excluded.created_at,
  updated_at=excluded.updated_at;

insert into empyr_app.user_moods (id, user_id, mood, payload, created_at)
select document_id, split_part(parent_document_path, '/', 2),
       payload->>'mood', payload, empyr_app.try_timestamptz(payload->'createdAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604'
  and collection_id = 'moods' and parent_document_path like 'users/%'
on conflict (user_id, id) do update set mood=excluded.mood,
  payload=excluded.payload, created_at=excluded.created_at;

insert into empyr_app.user_preferences
  (user_id, theme_mode, time_zone_id, country, payload, updated_at)
select split_part(parent_document_path, '/', 2), payload->>'themeMode',
       payload->>'timeZoneId', payload->>'country', payload,
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604'
  and collection_id = 'preferences' and parent_document_path like 'users/%'
on conflict (user_id) do update set theme_mode=excluded.theme_mode,
  time_zone_id=excluded.time_zone_id, country=excluded.country,
  payload=excluded.payload, updated_at=excluded.updated_at;

insert into empyr_app.user_fcm_tokens
  (id, user_id, platform, token, payload, updated_at)
select document_id, split_part(parent_document_path, '/', 2),
       payload->>'platform', payload->>'token', payload,
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604'
  and collection_id = 'fcmTokens' and parent_document_path like 'users/%'
on conflict (user_id, id) do update set platform=excluded.platform,
  token=excluded.token, payload=excluded.payload, updated_at=excluded.updated_at;

-- Community feed. Nested collection paths preserve their parent document IDs.
insert into empyr_app.community_posts
  (id, author_uid, status, payload, created_at, updated_at)
select document_id, coalesce(payload->>'authorUid', 'unknown'),
       payload->>'status', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'communityPosts'
on conflict (id) do update set author_uid=excluded.author_uid,
  status=excluded.status, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.community_post_likes (post_id, user_id, payload, created_at)
select split_part(parent_document_path, '/', 2), document_id, payload,
       empyr_app.try_timestamptz(payload->'createdAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_id = 'likes'
on conflict (post_id, user_id) do update set payload=excluded.payload,
  created_at=excluded.created_at;

insert into empyr_app.community_post_comments (id, post_id, author_uid, payload, created_at)
select document_id, split_part(parent_document_path, '/', 2),
       coalesce(payload->>'authorUid', 'unknown'), payload,
       empyr_app.try_timestamptz(payload->'createdAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_id = 'comments'
on conflict (post_id, id) do update set author_uid=excluded.author_uid,
  payload=excluded.payload, created_at=excluded.created_at;

insert into empyr_app.community_images (id, owner_uid, payload, created_at)
select document_id, coalesce(payload->>'ownerUid', 'unknown'), payload,
       empyr_app.try_timestamptz(payload->'createdAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'communityImages'
on conflict (id) do update set owner_uid=excluded.owner_uid,
  payload=excluded.payload, created_at=excluded.created_at;

-- Conversations, one normalized participant row per Firebase UID.
insert into empyr_app.conversations
  (id, is_group, created_by_uid, payload, last_message_at, created_at, updated_at)
select document_id, empyr_app.try_boolean(payload->'isGroup'),
       payload->>'createdByUid', payload,
       empyr_app.try_timestamptz(payload->'lastMessageAt'),
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'conversations'
on conflict (id) do update set is_group=excluded.is_group,
  created_by_uid=excluded.created_by_uid, payload=excluded.payload,
  last_message_at=excluded.last_message_at, created_at=excluded.created_at,
  updated_at=excluded.updated_at;

insert into empyr_app.conversation_participants
  (conversation_id, user_id, display_name, initials, photo_data,
   unread_count, deleted_for, archived, pinned)
select
  d.document_id,
  p.uid,
  d.payload->'participantNames'->>p.uid,
  d.payload->'participantInitials'->>p.uid,
  d.payload->'participantPhotos'->>p.uid,
  coalesce(empyr_app.try_integer(d.payload->'unreadCounts'->p.uid), 0),
  coalesce(d.payload->'deletedFor' @> to_jsonb(p.uid), false),
  coalesce(d.payload->'archivedFor' @> to_jsonb(p.uid), false),
  coalesce(d.payload->'pinnedFor' @> to_jsonb(p.uid), false)
from empyr_migration.firestore_documents d
cross join lateral jsonb_array_elements_text(
  case when jsonb_typeof(d.payload->'participantUids') = 'array'
       then d.payload->'participantUids' else '[]'::jsonb end
) as p(uid)
where d.batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604'
  and d.collection_path = 'conversations'
on conflict (conversation_id, user_id) do update set
  display_name=excluded.display_name, initials=excluded.initials,
  photo_data=excluded.photo_data, unread_count=excluded.unread_count,
  deleted_for=excluded.deleted_for, archived=excluded.archived, pinned=excluded.pinned;

insert into empyr_app.chat_messages
  (id, conversation_id, sender_uid, body, payload, created_at, edited_at)
select document_id, split_part(parent_document_path, '/', 2),
       coalesce(payload->>'senderUid', 'unknown'), payload->>'body', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'editedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604'
  and collection_id = 'messages' and parent_document_path like 'conversations/%'
on conflict (conversation_id, id) do update set sender_uid=excluded.sender_uid,
  body=excluded.body, payload=excluded.payload,
  created_at=excluded.created_at, edited_at=excluded.edited_at;

-- These collections are empty in the exported batch, but the normalized
-- destination tables are ready for future live records.
insert into empyr_app.user_notifications
  (id, user_id, category, read, payload, created_at)
select document_id, payload->>'userId', payload->>'category',
       coalesce(empyr_app.try_boolean(payload->'read'), false), payload,
       empyr_app.try_timestamptz(payload->'createdAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'notifications'
on conflict (id) do update set user_id=excluded.user_id,
  category=excluded.category, read=excluded.read,
  payload=excluded.payload, created_at=excluded.created_at;

insert into empyr_app.birthday_greetings
  (id, sender_uid, recipient_uid, payload, created_at)
select document_id, coalesce(payload->>'senderUid', 'unknown'),
       coalesce(payload->>'recipientUid', 'unknown'), payload,
       empyr_app.try_timestamptz(payload->'createdAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'birthdayGreetings'
on conflict (id) do update set sender_uid=excluded.sender_uid,
  recipient_uid=excluded.recipient_uid, payload=excluded.payload,
  created_at=excluded.created_at;

insert into empyr_app.app_config (id, payload, updated_at)
select document_id, payload, empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'appConfig'
on conflict (id) do update set payload=excluded.payload, updated_at=excluded.updated_at;

-- The current raw export has no documents in these collections. Keep the
-- future-facing schema tables empty; do not fabricate records.
insert into empyr_app.announcements (id, status, author_uid, pinned, payload, created_at, updated_at)
select document_id, payload->>'status', payload->>'authorUid',
       empyr_app.try_boolean(payload->'pinned'), payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'announcements'
on conflict (id) do update set status=excluded.status, author_uid=excluded.author_uid,
  pinned=excluded.pinned, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.recognitions (id, status, recipient_member_id, payload, created_at, updated_at)
select document_id, payload->>'status', payload->>'recipientMemberId', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'recognitions'
on conflict (id) do update set status=excluded.status,
  recipient_member_id=excluded.recipient_member_id, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

insert into empyr_app.resources (id, status, reference_code, payload, created_at, updated_at)
select document_id, payload->>'status', payload->>'referenceCode', payload,
       empyr_app.try_timestamptz(payload->'createdAt'),
       empyr_app.try_timestamptz(payload->'updatedAt')
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604' and collection_path = 'resources'
on conflict (id) do update set status=excluded.status,
  reference_code=excluded.reference_code, payload=excluded.payload,
  created_at=excluded.created_at, updated_at=excluded.updated_at;

-- Reconciliation result is recorded for inspection, but deliberately does not
-- alter import_batches.status or verified_at.
create table if not exists empyr_app.transform_runs (
  batch_id uuid primary key,
  source_document_count bigint not null,
  source_collection_path_count bigint not null,
  transformed_at timestamptz not null default now(),
  notes text not null
);
revoke all on empyr_app.transform_runs from public, anon, authenticated;
grant select, insert, update, delete on empyr_app.transform_runs to service_role;

insert into empyr_app.transform_runs
  (batch_id, source_document_count, source_collection_path_count, notes)
select '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604',
       count(*), count(distinct collection_path),
       'Raw batch transformed idempotently. Source manifest reports 38 collection paths; imported rows report 41. Reconcile manifest discrepancy before marking raw batch verified.'
from empyr_migration.firestore_documents
where batch_id = '7d4c2a91-6e83-4f15-9b20-3a8c5e71d604'
on conflict (batch_id) do update set
  source_document_count=excluded.source_document_count,
  source_collection_path_count=excluded.source_collection_path_count,
  transformed_at=now(), notes=excluded.notes;

commit;

-- Post-run read-only verification:
-- select 'member_profiles' as table_name, count(*) from empyr_app.member_profiles
-- union all select 'admins', count(*) from empyr_app.admins
-- union all select 'directory_members', count(*) from empyr_app.directory_members
-- union all select 'starships', count(*) from empyr_app.starships
-- union all select 'events', count(*) from empyr_app.events
-- union all select 'event_registrations', count(*) from empyr_app.event_registrations
-- union all select 'audit_logs', count(*) from empyr_app.audit_logs
-- union all select 'birthdays', count(*) from empyr_app.birthdays
-- union all select 'user_moods', count(*) from empyr_app.user_moods
-- union all select 'user_preferences', count(*) from empyr_app.user_preferences
-- union all select 'user_fcm_tokens', count(*) from empyr_app.user_fcm_tokens
-- union all select 'community_posts', count(*) from empyr_app.community_posts
-- union all select 'community_post_likes', count(*) from empyr_app.community_post_likes
-- union all select 'community_post_comments', count(*) from empyr_app.community_post_comments
-- union all select 'community_images', count(*) from empyr_app.community_images
-- union all select 'conversations', count(*) from empyr_app.conversations
-- union all select 'conversation_participants', count(*) from empyr_app.conversation_participants
-- union all select 'chat_messages', count(*) from empyr_app.chat_messages;
