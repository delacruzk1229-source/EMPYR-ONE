-- Opening an existing conversation must not restore its deleted inbox row.
-- The tombstone is cleared only when that member sends a new message.
DO $migration$
DECLARE
  v_definition text;
BEGIN
  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc p
    JOIN pg_namespace n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'ensure_empyr_direct_conversation'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_creator_uid text, p_conversation_id text, p_participant_uids text[]';

  IF v_definition IS NULL OR
     position('deleted_for = CASE WHEN EXCLUDED.user_id = v_uid THEN false ELSE cp.deleted_for END' IN v_definition) = 0 THEN
    RAISE EXCEPTION 'ensure_empyr_direct_conversation does not match the expected safe patch source';
  END IF;

  v_definition := replace(
    v_definition,
    'deleted_for = CASE WHEN EXCLUDED.user_id = v_uid THEN false ELSE cp.deleted_for END',
    'deleted_for = cp.deleted_for'
  );

  IF position('deleted_for = CASE WHEN EXCLUDED.user_id = v_uid THEN false ELSE cp.deleted_for END' IN v_definition) > 0 THEN
    RAISE EXCEPTION 'Direct conversation deletion guard replacement was incomplete';
  END IF;
  EXECUTE v_definition;
END
$migration$;

-- A successful new send clears only the sender's own tombstone. The other
-- participant's deletion state and this member's history cutoff are preserved.
DO $migration$
DECLARE
  v_definition text;
BEGIN
  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc p
    JOIN pg_namespace n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'send_empyr_message'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_sender_uid text, p_message_id text, p_conversation_id text, p_sender_screen_name text, p_body text, p_message_payload jsonb';

  IF v_definition IS NULL OR position('deleted_for = cp.deleted_for' IN v_definition) = 0 THEN
    RAISE EXCEPTION 'send_empyr_message does not match the expected per-user deletion source';
  END IF;

  v_definition := replace(
    v_definition,
    'deleted_for = cp.deleted_for',
    'deleted_for = CASE WHEN cp.user_id = v_uid THEN false ELSE cp.deleted_for END'
  );

  IF position('deleted_for = cp.deleted_for' IN v_definition) > 0 OR
     position('deleted_for = CASE WHEN cp.user_id = v_uid THEN false ELSE cp.deleted_for END' IN v_definition) = 0 THEN
    RAISE EXCEPTION 'Message-send deletion restoration replacement was incomplete';
  END IF;
  EXECUTE v_definition;
END
$migration$;
