-- Publish the caller's own administrator record so the app can react to
-- membership-role changes without polling. The existing admins_read_self RLS
-- policy remains the row-level boundary.
DO $migration$
BEGIN
  IF NOT EXISTS (
    SELECT 1
      FROM pg_publication_tables
     WHERE pubname = 'supabase_realtime'
       AND schemaname = 'empyr_app'
       AND tablename = 'admins'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE empyr_app.admins;
  END IF;
END;
$migration$;
