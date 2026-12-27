-- EMPYR CONNECT normalized application schema foundation.
-- REVIEW-ONLY DRAFT. DO NOT APPLY TO THE LIVE PROJECT YET.
-- This creates a separate schema scaffold; it does not expose tables through
-- the Supabase Data API, grant client roles, or create RLS policies.
--
-- Firebase UIDs and Firestore document IDs remain TEXT. Each table retains
-- the original Firestore payload in JSONB during the transition so no optional
-- fields or legacy values are lost while typed columns and policies are tested.
-- The raw source batch remains untouched in empyr_migration.

begin;

create schema if not exists empyr_app;
revoke all on schema empyr_app from public, anon, authenticated;
grant usage on schema empyr_app to service_role;

-- Canonical identity/profile records.
create table if not exists empyr_app.member_profiles (
  user_id text primary key,
  membership_status text,
  role text,
  tier text,
  starship_id text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.admins (
  user_id text primary key,
  label text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.usernames (
  username text primary key,
  user_id text not null,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz
);

create table if not exists empyr_app.verification_tokens (
  token text primary key,
  user_id text not null,
  membership_status text,
  valid boolean,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

-- Public/member-facing directory and organization.
create table if not exists empyr_app.directory_members (
  id text primary key,
  owner_uid text not null,
  directory_status text,
  status text,
  starship_id text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.starships (
  id text primary key,
  code text,
  status text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.announcements (
  id text primary key,
  status text,
  author_uid text,
  pinned boolean,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.events (
  id text primary key,
  status text,
  starship_id text,
  capacity integer,
  registered_count integer,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.event_registrations (
  id text primary key,
  user_id text not null,
  event_id text not null,
  attendance_status text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.recognitions (
  id text primary key,
  status text,
  recipient_member_id text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.resources (
  id text primary key,
  status text,
  reference_code text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.audit_logs (
  id text primary key,
  actor_uid text not null,
  action text not null,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz not null
);

-- Birthday, preferences and device-specific private records.
create table if not exists empyr_app.birthdays (
  user_id text primary key,
  hidden boolean not null default false,
  month smallint,
  day smallint,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.birthday_greetings (
  id text primary key,
  sender_uid text not null,
  recipient_uid text not null,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz
);

create table if not exists empyr_app.user_moods (
  id text not null,
  user_id text not null,
  mood text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  primary key (user_id, id)
);

create table if not exists empyr_app.user_preferences (
  user_id text primary key,
  theme_mode text,
  time_zone_id text,
  country text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  updated_at timestamptz
);

create table if not exists empyr_app.user_fcm_tokens (
  id text not null,
  user_id text not null,
  platform text,
  token text not null,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  updated_at timestamptz,
  primary key (user_id, id),
  unique (token)
);

-- Community feed and media metadata. Binary/base64 content is retained in
-- payload for this first transform; moving bytes to Storage is a later phase.
create table if not exists empyr_app.community_posts (
  id text primary key,
  author_uid text not null,
  status text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.community_post_likes (
  post_id text not null,
  user_id text not null,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  primary key (post_id, user_id)
);

create table if not exists empyr_app.community_post_comments (
  id text not null,
  post_id text not null,
  author_uid text not null,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  primary key (post_id, id)
);

create table if not exists empyr_app.community_images (
  id text primary key,
  owner_uid text not null,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz
);

-- Conversation membership is separated from conversation metadata to make
-- participant-scoped RLS expressible. Original maps/lists remain in payload.
create table if not exists empyr_app.conversations (
  id text primary key,
  is_group boolean,
  created_by_uid text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  last_message_at timestamptz,
  created_at timestamptz,
  updated_at timestamptz
);

create table if not exists empyr_app.conversation_participants (
  conversation_id text not null,
  user_id text not null,
  display_name text,
  initials text,
  photo_data text,
  unread_count integer not null default 0,
  deleted_for boolean not null default false,
  archived boolean not null default false,
  pinned boolean not null default false,
  primary key (conversation_id, user_id)
);

create table if not exists empyr_app.chat_messages (
  id text not null,
  conversation_id text not null,
  sender_uid text not null,
  body text,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz,
  edited_at timestamptz,
  primary key (conversation_id, id)
);

create table if not exists empyr_app.user_notifications (
  id text primary key,
  user_id text not null,
  category text,
  read boolean not null default false,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz
);

create table if not exists empyr_app.app_config (
  id text primary key,
  payload jsonb not null check (jsonb_typeof(payload) = 'object'),
  updated_at timestamptz
);

-- Query-supporting indexes. These do not grant access or define authorization.
create index if not exists directory_members_owner_idx on empyr_app.directory_members(owner_uid);
create index if not exists directory_members_visibility_idx on empyr_app.directory_members(directory_status, owner_uid);
create index if not exists announcements_status_created_idx on empyr_app.announcements(status, created_at desc);
create index if not exists events_status_date_idx on empyr_app.events(status, created_at);
create index if not exists registrations_user_idx on empyr_app.event_registrations(user_id, created_at desc);
create index if not exists registrations_event_idx on empyr_app.event_registrations(event_id);
create index if not exists audit_logs_created_idx on empyr_app.audit_logs(created_at desc);
create index if not exists moods_user_created_idx on empyr_app.user_moods(user_id, created_at desc);
create index if not exists fcm_tokens_user_idx on empyr_app.user_fcm_tokens(user_id);
create index if not exists posts_status_created_idx on empyr_app.community_posts(status, created_at desc);
create index if not exists comments_post_created_idx on empyr_app.community_post_comments(post_id, created_at);
create index if not exists conversations_participant_user_idx on empyr_app.conversation_participants(user_id, conversation_id);
create index if not exists messages_conversation_created_idx on empyr_app.chat_messages(conversation_id, created_at);
create index if not exists notifications_user_created_idx on empyr_app.user_notifications(user_id, created_at desc);

-- No client grants, no RLS policies, no Data API exposure in this draft.
-- RLS must be added only after Firebase JWT verification and rule-by-rule tests.
revoke all on all tables in schema empyr_app from public, anon, authenticated;
grant select, insert, update, delete on all tables in schema empyr_app to service_role;
alter default privileges in schema empyr_app
  revoke all on tables from public, anon, authenticated;
alter default privileges in schema empyr_app
  grant select, insert, update, delete on tables to service_role;

commit;
