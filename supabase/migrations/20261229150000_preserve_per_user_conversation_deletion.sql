-- Keep conversation deletion as a per-participant tombstone.
-- Sending a later message must not clear the sender's deleted_for flag or
-- mutate a shared deletedFor list on the conversation payload.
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

  IF v_definition IS NULL THEN
    RAISE EXCEPTION 'send_empyr_message function signature not found';
  END IF;

  IF position('v_deleted_for' IN v_definition) = 0
     OR position('deleted_for = CASE WHEN cp.user_id = v_uid THEN false ELSE cp.deleted_for END' IN v_definition) = 0 THEN
    RAISE EXCEPTION 'send_empyr_message definition differs from the expected source; refusing an unsafe patch';
  END IF;

  v_definition := replace(v_definition, '  v_deleted_for jsonb;' || chr(10), '');
  v_definition := replace(
    v_definition,
    '  SELECT COALESCE(jsonb_agg(to_jsonb(d.value)), ''[]''::jsonb)' || chr(10) ||
    '    INTO v_deleted_for' || chr(10) ||
    '    FROM jsonb_array_elements_text(COALESCE(v_payload -> ''deletedFor'', ''[]''::jsonb)) AS d(value)' || chr(10) ||
    '   WHERE d.value <> v_uid;' || chr(10) || chr(10),
    ''
  );
  v_definition := replace(
    v_definition,
    '       ''unreadCounts'', v_unread,' || chr(10) ||
    '       ''deletedFor'', v_deleted_for',
    '       ''unreadCounts'', v_unread'
  );
  v_definition := replace(
    v_definition,
    'deleted_for = CASE WHEN cp.user_id = v_uid THEN false ELSE cp.deleted_for END',
    'deleted_for = cp.deleted_for'
  );

  IF position('v_deleted_for' IN v_definition) > 0
     OR position('deleted_for = CASE WHEN cp.user_id = v_uid THEN false ELSE cp.deleted_for END' IN v_definition) > 0 THEN
    RAISE EXCEPTION 'Per-user deletion guard replacement was incomplete';
  END IF;

  EXECUTE v_definition;
END
$migration$;
