-- Allow approved conversation participants to add, switch, and remove one
-- emoji reaction per message. Reactions are stored in the existing message
-- payload so the existing chat_messages realtime subscription refreshes them.
CREATE OR REPLACE FUNCTION public.toggle_empyr_message_reaction(
  p_conversation_id text,
  p_message_id text,
  p_emoji text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid text := (SELECT auth.jwt() ->> 'sub');
  v_payload jsonb;
  v_reactions jsonb;
  v_current_emoji text;
  v_allowed text[] := ARRAY[
    '❤️', '😂', '😮', '😢', '👍', '🔥', '👎', '🎉',
    '🙏', '😍', '👏', '💯', '🥰', '🤔', '😭', '✨'
  ];
BEGIN
  IF v_uid IS NULL OR v_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;

  IF p_conversation_id IS NULL OR p_conversation_id = ''
     OR p_message_id IS NULL OR p_message_id = ''
     OR p_emoji IS NULL OR NOT (p_emoji = ANY(v_allowed)) THEN
    RAISE EXCEPTION 'A valid message and reaction are required';
  END IF;

  IF NOT EXISTS (
    SELECT 1
      FROM empyr_app.conversations AS c
     WHERE c.id = p_conversation_id
       AND COALESCE(c.payload -> 'participantUids', '[]'::jsonb) ? v_uid
  ) THEN
    RAISE EXCEPTION 'You are no longer a member of this conversation';
  END IF;

  SELECT m.payload
    INTO v_payload
    FROM empyr_app.chat_messages AS m
   WHERE m.conversation_id = p_conversation_id
     AND m.id = p_message_id
     AND COALESCE(m.payload -> 'participantUids', '[]'::jsonb) ? v_uid
   FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Message not found or unavailable';
  END IF;

  v_reactions := COALESCE(v_payload -> 'reactions', '{}'::jsonb);
  v_current_emoji := v_reactions ->> v_uid;

  IF v_current_emoji = p_emoji THEN
    v_reactions := v_reactions - v_uid;
  ELSE
    v_reactions := jsonb_set(v_reactions, ARRAY[v_uid], to_jsonb(p_emoji), true);
  END IF;

  UPDATE empyr_app.chat_messages
     SET payload = jsonb_set(COALESCE(v_payload, '{}'::jsonb), '{reactions}', v_reactions, true)
   WHERE conversation_id = p_conversation_id
     AND id = p_message_id;

  RETURN jsonb_build_object(
    'emoji', CASE WHEN v_current_emoji = p_emoji THEN NULL ELSE p_emoji END,
    'removed', v_current_emoji = p_emoji
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.toggle_empyr_message_reaction(text, text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.toggle_empyr_message_reaction(text, text, text)
  TO anon;
