create or replace function empyr_app.sync_announcement_author_name()
returns trigger
language plpgsql
set search_path = pg_catalog, empyr_app
as $$
begin
  if new.payload ? 'authorScreenName' then
    new.payload := jsonb_set(new.payload, '{authorName}', new.payload->'authorScreenName', true);
  end if;
  return new;
end;
$$;

drop trigger if exists sync_announcement_author_name on empyr_app.announcements;
create trigger sync_announcement_author_name
before insert or update of payload on empyr_app.announcements
for each row
execute function empyr_app.sync_announcement_author_name();
