DO $$
DECLARE r record;
BEGIN
  FOR r IN
    SELECT schemaname, tablename
    FROM pg_tables
    WHERE schemaname = 'empyr_app'
    ORDER BY tablename
  LOOP
    EXECUTE format('ALTER TABLE %I.%I ENABLE ROW LEVEL SECURITY', r.schemaname, r.tablename);
  END LOOP;
END
$$;
REVOKE ALL ON SCHEMA empyr_app FROM anon, authenticated;
REVOKE ALL ON ALL TABLES IN SCHEMA empyr_app FROM anon, authenticated;
