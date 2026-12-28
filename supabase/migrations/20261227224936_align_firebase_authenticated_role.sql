-- Align the EMPYR Firebase third-party-auth role with Supabase's recommended
-- authenticated role while preserving the existing anon compatibility path.
-- Every table remains RLS-enabled and every existing policy predicate is unchanged.
GRANT USAGE ON SCHEMA empyr_app, empyr_private TO authenticated;

DO $migration$
DECLARE
  item record;
BEGIN
  -- Mirror only the table privileges already granted to anon.
  FOR item IN
    SELECT table_name, privilege_type
      FROM information_schema.table_privileges
     WHERE table_schema = 'empyr_app'
       AND grantee = 'anon'
  LOOP
    EXECUTE format(
      'GRANT %s ON TABLE empyr_app.%I TO authenticated',
      item.privilege_type,
      item.table_name
    );
  END LOOP;

  -- Keep legacy anon callers working; add authenticated to the exact same RLS policies.
  FOR item IN
    SELECT schemaname, tablename, policyname
      FROM pg_policies
     WHERE schemaname = 'empyr_app'
       AND roles = ARRAY['anon']::name[]
  LOOP
    EXECUTE format(
      'ALTER POLICY %I ON %I.%I TO anon, authenticated',
      item.policyname,
      item.schemaname,
      item.tablename
    );
  END LOOP;
END;
$migration$;

-- RLS policy helper functions are evaluated using the caller's role.
GRANT EXECUTE ON FUNCTION empyr_private.is_firebase_user() TO authenticated;
GRANT EXECUTE ON FUNCTION empyr_private.is_firebase_admin() TO authenticated;
GRANT EXECUTE ON FUNCTION empyr_private.is_firebase_approved_member() TO authenticated;

-- This RPC was already available to anon; expose it to the equivalent authenticated role.
GRANT EXECUTE ON FUNCTION public.toggle_empyr_community_post_like(text) TO authenticated;

-- No sequence privileges are required by the current EMPYR app schema.
