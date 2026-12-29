CREATE OR REPLACE FUNCTION public.toggle_empyr_message_pin(
  p_conversation_id text,
  p_message_id text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid text := (SELECT auth.jwt() ->> 'sub');
  v_conversation_payload jsonb;
  v_message_payload jsonb;
  v_is_pinned boolean;
  v_now timestamptz := pg_catalog.now();
BEGIN
  IF v_uid IS NULL OR v_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;

  IF p_conversation_id IS NULL OR p_conversation_id = ''
     OR p_message_id IS NULL OR p_message_id = '' THEN
    RAISE EXCEPTION 'Conversation and message IDs are required';
  END IF;

  SELECT c.payload
    INTO v_conversation_payload
    FROM empyr_app.conversations AS c
   WHERE c.id = p_conversation_id;

  IF NOT FOUND
     OR NOT COALESCE((v_conversation_payload -> 'participantUids') ? v_uid, false) THEN
    RAISE EXCEPTION 'You are no longer a member of this conversation';
  END IF;

  SELECT m.payload
    INTO v_message_payload
    FROM empyr_app.chat_messages AS m
   WHERE m.conversation_id = p_conversation_id
     AND m.id = p_message_id
   FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Message not found or unavailable';
  END IF;

  IF COALESCE(v_message_payload ->> 'messageType', '') = 'SYSTEM' THEN
    RAISE EXCEPTION 'System messages cannot be pinned';
  END IF;

  v_is_pinned := COALESCE((v_message_payload ->> 'isPinned')::boolean, false);

  IF v_is_pinned THEN
    UPDATE empyr_app.chat_messages
       SET payload = COALESCE(v_message_payload, '{}'::jsonb)
                     - 'isPinned' - 'pinnedByUid' - 'pinnedAt'
     WHERE conversation_id = p_conversation_id
       AND id = p_message_id;

    RETURN jsonb_build_object('ok', true, 'pinned', false);
  END IF;

  UPDATE empyr_app.chat_messages
     SET payload = COALESCE(v_message_payload, '{}'::jsonb)
                   || jsonb_build_object(
                     'isPinned', true,
                     'pinnedByUid', v_uid,
                     'pinnedAt', v_now
                   )
   WHERE conversation_id = p_conversation_id
     AND id = p_message_id;

  RETURN jsonb_build_object('ok', true, 'pinned', true, 'pinnedAt', v_now);
END;
$function$;

REVOKE ALL ON FUNCTION public.toggle_empyr_message_pin(text, text)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.toggle_empyr_message_pin(text, text)
  TO anon, authenticated;
