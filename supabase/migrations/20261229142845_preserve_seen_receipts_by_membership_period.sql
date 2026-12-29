-- Removed members can still mark the history they were entitled to read.
-- Clamp their read receipt to the removal instant so it never covers messages
-- created while they were absent. The UI also checks each message snapshot.
CREATE OR REPLACE FUNCTION public.mark_empyr_conversation_read(
  p_conversation_id text,
  p_user_id text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_payload jsonb;
  v_participants jsonb;
  v_removed boolean := false;
  v_removed_at timestamptz;
  v_read_at timestamptz := pg_catalog.now();
BEGIN
  IF p_conversation_id IS NULL OR p_conversation_id = ''
     OR p_user_id IS NULL OR p_user_id = '' THEN
    RAISE EXCEPTION 'Conversation and member are required';
  END IF;

  SELECT COALESCE(c.payload, '{}'::jsonb)
    INTO v_payload
    FROM empyr_app.conversations AS c
   WHERE c.id = p_conversation_id
   FOR UPDATE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Conversation not found';
  END IF;

  v_participants := COALESCE(v_payload -> 'participantUids', '[]'::jsonb);
  IF jsonb_typeof(v_participants) <> 'array' THEN
    RAISE EXCEPTION 'Conversation membership is invalid';
  END IF;

  IF NOT (v_participants ? p_user_id) THEN
    SELECT cp.removed_from_group, cp.removed_at
      INTO v_removed, v_removed_at
      FROM empyr_app.conversation_participants AS cp
     WHERE cp.conversation_id = p_conversation_id
       AND cp.user_id = p_user_id;
    IF NOT FOUND OR v_removed IS DISTINCT FROM true OR v_removed_at IS NULL THEN
      RAISE EXCEPTION 'You are not a member of this conversation';
    END IF;
    v_read_at := v_removed_at;
  END IF;

  UPDATE empyr_app.conversations
     SET payload = v_payload
       || jsonb_build_object(
         'readAtByUid',
         COALESCE(v_payload -> 'readAtByUid', '{}'::jsonb)
           || jsonb_build_object(p_user_id, v_read_at),
         'unreadCounts',
         COALESCE(v_payload -> 'unreadCounts', '{}'::jsonb)
           || jsonb_build_object(p_user_id, 0)
       ),
       updated_at = pg_catalog.now()
   WHERE id = p_conversation_id;

  UPDATE empyr_app.conversation_participants
     SET unread_count = 0
   WHERE conversation_id = p_conversation_id
     AND user_id = p_user_id;

  RETURN jsonb_build_object(
    'ok', true,
    'conversationId', p_conversation_id,
    'readAt', v_read_at
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.mark_empyr_conversation_read(text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.mark_empyr_conversation_read(text, text)
  TO service_role;
