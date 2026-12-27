-- EMPYR CONNECT: private, lossless Firestore import staging.
-- This schema is intentionally not exposed through the Supabase Data API.
begin;
create schema if not exists empyr_migration;
revoke all on schema empyr_migration from public;
revoke all on schema empyr_migration from anon;
revoke all on schema empyr_migration from authenticated;
grant usage on schema empyr_migration to service_role;

create table if not exists empyr_migration.import_batches (
    batch_id uuid primary key,
    source_project text not null check (source_project = 'gen-lang-client-0921431379'),
    source_database text not null check (source_database = 'ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da'),
    source_kind text not null check (source_kind in ('firestore-rest-export', 'verified-path-ndjson')),
    source_manifest jsonb not null check (jsonb_typeof(source_manifest) = 'object'),
    expected_document_count bigint check (expected_document_count is null or expected_document_count >= 0),
    observed_document_count bigint not null default 0 check (observed_document_count >= 0),
    status text not null default 'prepared' check (status in ('prepared', 'loading', 'loaded', 'verified', 'rejected')),
    created_at timestamptz not null default now(),
    verified_at timestamptz,
    notes text
);

create table if not exists empyr_migration.firestore_documents (
    batch_id uuid not null references empyr_migration.import_batches(batch_id) on delete cascade,
    document_path text not null check (
        document_path <> '' and
        document_path !~ '^/' and
        document_path !~ '/$' and
        document_path !~ '//'
    ),
    collection_path text not null,
    collection_id text not null,
    document_id text not null,
    parent_document_path text not null default '',
    payload jsonb not null check (jsonb_typeof(payload) = 'object'),
    source_project text not null default 'gen-lang-client-0921431379'
        check (source_project = 'gen-lang-client-0921431379'),
    source_database text not null default 'ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da'
        check (source_database = 'ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da'),
    imported_at timestamptz not null default now(),
    primary key (batch_id, document_path),
    check (collection_id <> '' and document_id <> ''),
    check (array_length(string_to_array(document_path, '/'), 1) % 2 = 0),
    check (document_id = split_part(document_path, '/', array_length(string_to_array(document_path, '/'), 1))),
    check (collection_id = split_part(document_path, '/', array_length(string_to_array(document_path, '/'), 1) - 1))
);

create index if not exists firestore_documents_collection_idx
    on empyr_migration.firestore_documents (batch_id, collection_path, document_id);
create index if not exists firestore_documents_parent_idx
    on empyr_migration.firestore_documents (batch_id, parent_document_path);
create index if not exists firestore_documents_payload_gin_idx
    on empyr_migration.firestore_documents using gin (payload jsonb_path_ops);

alter table empyr_migration.import_batches enable row level security;
alter table empyr_migration.import_batches force row level security;
alter table empyr_migration.firestore_documents enable row level security;
alter table empyr_migration.firestore_documents force row level security;

revoke all on all tables in schema empyr_migration from public;
revoke all on all tables in schema empyr_migration from anon;
revoke all on all tables in schema empyr_migration from authenticated;
grant select, insert, update, delete on all tables in schema empyr_migration to service_role;

alter default privileges in schema empyr_migration
    revoke all on tables from public;
alter default privileges in schema empyr_migration
    revoke all on tables from anon;
alter default privileges in schema empyr_migration
    revoke all on tables from authenticated;
alter default privileges in schema empyr_migration
    grant select, insert, update, delete on tables to service_role;
commit;