-- Mentioned members receive the dedicated mention notification instead of a duplicate
-- generic message push. The send-empyr-message edge function validates recipients
-- against conversation membership and inserts the in-app notification.
CREATE OR REPLACE FUNCTION empyr_private.enqueue_chat_message_push()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_conversation jsonb;
  v_participant text;
  v_sender_name text;
  v_body text;
  v_title text;
  v_is_group boolean;
  v_mentioned_names jsonb;
BEGIN
  SELECT payload, is_group
    INTO v_conversation, v_is_group
    FROM empyr_app.conversations
   WHERE id = NEW.conversation_id;
  IF NOT FOUND THEN RETURN NEW; END IF;

  v_sender_name := left(COALESCE(NULLIF(NEW.payload->>'senderScreenName', ''), 'EMPYR Member'), 100);
  v_body := COALESCE(NEW.body, NEW.payload->>'body', '');
  v_mentioned_names := COALESCE(NEW.payload->'mentionedNames', '{}'::jsonb);

  IF COALESCE(v_is_group, false) THEN
    v_title := COALESCE(NULLIF(v_conversation->>'groupName', ''), 'Group Chat');
    v_body := v_sender_name || ': ' || v_body;
  ELSE
    v_title := v_sender_name;
  END IF;

  FOR v_participant IN
    SELECT jsonb_array_elements_text(COALESCE(v_conversation->'participantUids', '[]'::jsonb))
  LOOP
    IF v_participant <> NEW.sender_uid
       AND NOT (COALESCE(v_conversation->'deletedFor', '[]'::jsonb) ? v_participant)
       AND NOT (v_mentioned_names ? v_participant) THEN
      PERFORM empyr_private.enqueue_user_push(
        v_participant, v_title, v_body, 'message', 'chat_messages', NEW.id
      );
    END IF;
  END LOOP;
  RETURN NEW;
END;
$function$;
