-- A new message is fresh activity for every participant.
-- Restore each participant's own inbox tombstone when a message arrives,
-- while preserving per-user history_visible_from cutoffs.
DO $migration$
DECLARE
  v_definition text;
  v_old text := 'deleted_for = CASE WHEN cp.user_id = v_uid THEN false ELSE cp.deleted_for END';
BEGIN
  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc p
    JOIN pg_namespace n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'send_empyr_message'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_sender_uid text, p_message_id text, p_conversation_id text, p_sender_screen_name text, p_body text, p_message_payload jsonb';

  IF v_definition IS NULL OR position(v_old IN v_definition) = 0 THEN
    RAISE EXCEPTION 'send_empyr_message does not match the expected sender-only restore patch';
  END IF;

  v_definition := replace(v_definition, v_old, 'deleted_for = false');

  IF position(v_old IN v_definition) > 0 OR
     position('deleted_for = false' IN v_definition) = 0 THEN
    RAISE EXCEPTION 'Message-send deletion restoration replacement was incomplete';
  END IF;

  EXECUTE v_definition;
END
$migration$;

-- Repair only participants whose conversation received a message after
-- their personal history reset. Older hidden threads remain hidden.
UPDATE empyr_app.conversation_participants AS cp
   SET deleted_for = false
  FROM empyr_app.conversations AS c
 WHERE c.id = cp.conversation_id
   AND cp.deleted_for = true
   AND cp.history_visible_from IS NOT NULL
   AND c.last_message_at > cp.history_visible_from;
