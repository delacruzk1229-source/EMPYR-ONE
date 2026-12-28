CREATE OR REPLACE FUNCTION public.delete_empyr_message(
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
  v_conversation empyr_app.conversations%ROWTYPE;
  v_message empyr_app.chat_messages%ROWTYPE;
  v_latest empyr_app.chat_messages%ROWTYPE;
  v_preview text;
  v_is_group boolean;
BEGIN
  IF v_uid IS NULL OR v_uid = '' OR NOT empyr_private.is_firebase_approved_member() THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_conversation_id IS NULL OR p_conversation_id = ''
     OR p_message_id IS NULL OR p_message_id = '' THEN
    RAISE EXCEPTION 'Conversation and message IDs are required';
  END IF;
  SELECT c.* INTO v_conversation
    FROM empyr_app.conversations AS c
   WHERE c.id = p_conversation_id FOR UPDATE;
  IF NOT FOUND
     OR NOT COALESCE((v_conversation.payload -> 'participantUids') ? v_uid, false) THEN
    RAISE EXCEPTION 'You are no longer a member of this conversation';
  END IF;
  SELECT m.* INTO v_message
    FROM empyr_app.chat_messages AS m
   WHERE m.id = p_message_id AND m.conversation_id = p_conversation_id FOR UPDATE;
  IF NOT FOUND THEN
    RETURN jsonb_build_object('ok', true, 'deleted', false);
  END IF;
  IF v_message.sender_uid <> v_uid THEN
    RAISE EXCEPTION 'You can only delete your own messages';
  END IF;
  DELETE FROM empyr_app.chat_messages
   WHERE id = p_message_id AND conversation_id = p_conversation_id AND sender_uid = v_uid;
  SELECT m.* INTO v_latest
    FROM empyr_app.chat_messages AS m
   WHERE m.conversation_id = p_conversation_id
   ORDER BY m.created_at DESC LIMIT 1;
  v_is_group := COALESCE(v_conversation.is_group, false)
    OR COALESCE(v_conversation.payload ->> 'isGroup' = 'true', false);
  IF v_latest.id IS NULL THEN
    v_preview := '';
  ELSIF v_is_group THEN
    v_preview := pg_catalog.left(COALESCE(v_latest.payload ->> 'senderScreenName', 'Member'), 24)
      || ': ' || pg_catalog.left(COALESCE(v_latest.body, ''), 150);
  ELSE
    v_preview := pg_catalog.left(COALESCE(v_latest.body, ''), 180);
  END IF;
  UPDATE empyr_app.conversations
     SET payload = COALESCE(v_conversation.payload, '{}'::jsonb)
           || jsonb_build_object('lastMessage', v_preview, 'lastSenderUid', COALESCE(v_latest.sender_uid, '')),
         last_message_at = v_latest.created_at,
         updated_at = pg_catalog.now()
   WHERE id = p_conversation_id;
  RETURN jsonb_build_object('ok', true, 'deleted', true);
END;
$function$;
REVOKE ALL ON FUNCTION public.delete_empyr_message(text, text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.delete_empyr_message(text, text) TO anon, authenticated;