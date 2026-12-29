-- History reset boundaries are security-sensitive and must never be client-editable.
REVOKE UPDATE (history_visible_from)
  ON TABLE empyr_app.conversation_participants
  FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION public.hide_empyr_conversation_for_self(
  p_conversation_id text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_actor_uid text := (SELECT auth.jwt() ->> 'sub');
  v_updated integer;
BEGIN
  IF v_actor_uid IS NULL OR v_actor_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_conversation_id IS NULL OR p_conversation_id = ''
     OR length(p_conversation_id) > 128 THEN
    RAISE EXCEPTION 'Invalid conversation';
  END IF;

  UPDATE empyr_app.conversation_participants AS cp
     SET deleted_for = true,
         history_visible_from = pg_catalog.now(),
         updated_at = pg_catalog.now()
   WHERE cp.conversation_id = p_conversation_id
     AND cp.user_id = v_actor_uid
     AND cp.removed_from_group = false;
  GET DIAGNOSTICS v_updated = ROW_COUNT;

  IF v_updated = 0 THEN
    RAISE EXCEPTION 'Conversation not found or unavailable';
  END IF;

  RETURN jsonb_build_object('ok', true, 'conversationId', p_conversation_id);
END;
$function$;

REVOKE ALL ON FUNCTION public.hide_empyr_conversation_for_self(text)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.hide_empyr_conversation_for_self(text)
  TO anon, authenticated;
