-- Publish the RLS-protected app configuration row for live portal/config refreshes.
DO $migration$
BEGIN
  IF NOT EXISTS (
    SELECT 1
      FROM pg_publication_tables
     WHERE pubname = 'supabase_realtime'
       AND schemaname = 'empyr_app'
       AND tablename = 'app_config'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE empyr_app.app_config;
  END IF;
END;
$migration$;
