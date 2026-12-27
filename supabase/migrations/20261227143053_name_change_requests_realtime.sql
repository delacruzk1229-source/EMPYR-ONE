-- Enable change notifications for the name-change request queue.
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime'
      AND schemaname = 'empyr_app'
      AND tablename = 'name_change_requests'
  ) THEN
    ALTER PUBLICATION supabase_realtime
      ADD TABLE empyr_app.name_change_requests;
  END IF;
END
$$;
