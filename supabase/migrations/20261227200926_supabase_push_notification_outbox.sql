CREATE TABLE IF NOT EXISTS empyr_private.push_notification_outbox (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id text NOT NULL,
  title text NOT NULL,
  body text NOT NULL,
  notification_type text NOT NULL DEFAULT 'general',
  source_table text,
  source_id text,
  status text NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
  attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  created_at timestamptz NOT NULL DEFAULT now(),
  claimed_at timestamptz,
  dispatched_at timestamptz,
  last_error text
);
ALTER TABLE empyr_private.push_notification_outbox ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON empyr_private.push_notification_outbox FROM PUBLIC, anon, authenticated;
GRANT USAGE ON SCHEMA empyr_private TO service_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON empyr_private.push_notification_outbox TO service_role;
GRANT USAGE, SELECT ON SEQUENCE empyr_private.push_notification_outbox_id_seq TO service_role;
CREATE UNIQUE INDEX IF NOT EXISTS push_notification_outbox_dedupe_idx
  ON empyr_private.push_notification_outbox(user_id, source_table, source_id, notification_type)
  WHERE source_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS push_notification_outbox_pending_idx
  ON empyr_private.push_notification_outbox(status, created_at)
  WHERE status IN ('PENDING', 'PROCESSING');

CREATE OR REPLACE FUNCTION empyr_private.enqueue_user_push(
  p_user_id text,
  p_title text,
  p_body text,
  p_type text,
  p_source_table text,
  p_source_id text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_preferences jsonb := '{}'::jsonb;
BEGIN
  IF p_user_id IS NULL OR p_user_id = '' THEN RETURN; END IF;
  SELECT payload INTO v_preferences
    FROM empyr_app.user_preferences
   WHERE user_id = p_user_id;
  v_preferences := COALESCE(v_preferences, '{}'::jsonb);

  IF v_preferences->'notificationsEnabled' = 'false'::jsonb THEN RETURN; END IF;
  IF lower(COALESCE(p_type, 'general')) = 'message'
     AND v_preferences->'messageNotifications' = 'false'::jsonb THEN RETURN; END IF;
  IF lower(COALESCE(p_type, 'general')) = 'announcement'
     AND v_preferences->'announcementNotifications' = 'false'::jsonb THEN RETURN; END IF;
  IF lower(COALESCE(p_type, 'general')) = 'birthday'
     AND v_preferences->'birthdayNotifications' = 'false'::jsonb THEN RETURN; END IF;
  IF lower(COALESCE(p_type, 'general')) = 'event'
     AND v_preferences->'eventNotifications' = 'false'::jsonb THEN RETURN; END IF;

  INSERT INTO empyr_private.push_notification_outbox(
    user_id, title, body, notification_type, source_table, source_id
  )
  VALUES (
    p_user_id,
    left(COALESCE(NULLIF(btrim(p_title), ''), 'EMPYR CONNECT'), 120),
    left(COALESCE(p_body, ''), 180),
    lower(COALESCE(NULLIF(p_type, ''), 'general')),
    p_source_table,
    p_source_id
  )
  ON CONFLICT (user_id, source_table, source_id, notification_type)
    WHERE source_id IS NOT NULL
    DO NOTHING;
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.enqueue_user_push(text, text, text, text, text, text)
  FROM PUBLIC, anon, authenticated;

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
BEGIN
  SELECT payload, is_group
    INTO v_conversation, v_is_group
    FROM empyr_app.conversations
   WHERE id = NEW.conversation_id;
  IF NOT FOUND THEN RETURN NEW; END IF;

  v_sender_name := left(COALESCE(NULLIF(NEW.payload->>'senderScreenName', ''), 'EMPYR Member'), 100);
  v_body := COALESCE(NEW.body, NEW.payload->>'body', '');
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
       AND NOT (COALESCE(v_conversation->'deletedFor', '[]'::jsonb) ? v_participant) THEN
      PERFORM empyr_private.enqueue_user_push(
        v_participant, v_title, v_body, 'message', 'chat_messages', NEW.id
      );
    END IF;
  END LOOP;
  RETURN NEW;
END;
$function$;

CREATE OR REPLACE FUNCTION empyr_private.enqueue_user_notification_push()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
  PERFORM empyr_private.enqueue_user_push(
    NEW.user_id,
    COALESCE(NEW.payload->>'title', 'EMPYR CONNECT'),
    COALESCE(NEW.payload->>'body', 'You have a new update.'),
    COALESCE(NULLIF(NEW.category, ''), 'general'),
    'user_notifications',
    NEW.id
  );
  RETURN NEW;
END;
$function$;

CREATE OR REPLACE FUNCTION empyr_private.enqueue_announcement_push()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_member record;
BEGIN
  IF NEW.status <> 'PUBLISHED' THEN RETURN NEW; END IF;
  IF TG_OP = 'UPDATE' AND OLD.status = 'PUBLISHED' THEN RETURN NEW; END IF;

  FOR v_member IN
    SELECT user_id
      FROM empyr_app.member_profiles
     WHERE membership_status IN ('ACTIVE', 'HONORARY')
  LOOP
    PERFORM empyr_private.enqueue_user_push(
      v_member.user_id,
      'EMPYR Announcement: ' || COALESCE(NULLIF(NEW.payload->>'title', ''), 'Update'),
      COALESCE(NEW.payload->>'body', ''),
      'announcement',
      'announcements',
      NEW.id
    );
  END LOOP;
  RETURN NEW;
END;
$function$;

CREATE OR REPLACE FUNCTION empyr_private.enqueue_birthday_greeting_push()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
  PERFORM empyr_private.enqueue_user_push(
    NEW.recipient_uid,
    COALESCE(NULLIF(NEW.payload->>'senderScreenName', ''), 'Birthday greeting'),
    COALESCE(NEW.payload->>'message', 'You received a birthday greeting.'),
    'birthday',
    'birthday_greetings',
    NEW.id
  );
  RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS chat_messages_enqueue_push ON empyr_app.chat_messages;
CREATE TRIGGER chat_messages_enqueue_push
AFTER INSERT ON empyr_app.chat_messages
FOR EACH ROW EXECUTE FUNCTION empyr_private.enqueue_chat_message_push();

DROP TRIGGER IF EXISTS user_notifications_enqueue_push ON empyr_app.user_notifications;
CREATE TRIGGER user_notifications_enqueue_push
AFTER INSERT ON empyr_app.user_notifications
FOR EACH ROW EXECUTE FUNCTION empyr_private.enqueue_user_notification_push();

DROP TRIGGER IF EXISTS announcements_enqueue_push ON empyr_app.announcements;
CREATE TRIGGER announcements_enqueue_push
AFTER INSERT OR UPDATE OF status ON empyr_app.announcements
FOR EACH ROW EXECUTE FUNCTION empyr_private.enqueue_announcement_push();

DROP TRIGGER IF EXISTS birthday_greetings_enqueue_push ON empyr_app.birthday_greetings;
CREATE TRIGGER birthday_greetings_enqueue_push
AFTER INSERT ON empyr_app.birthday_greetings
FOR EACH ROW EXECUTE FUNCTION empyr_private.enqueue_birthday_greeting_push();

CREATE OR REPLACE FUNCTION public.claim_empyr_push_notifications(p_limit integer DEFAULT 100)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $function$
DECLARE
  v_result jsonb;
BEGIN
  IF (SELECT auth.role()) <> 'service_role' THEN
    RAISE EXCEPTION 'Trusted service role required';
  END IF;

  WITH picked AS (
    SELECT id
      FROM empyr_private.push_notification_outbox
     WHERE status = 'PENDING'
        OR (status = 'PROCESSING' AND claimed_at < now() - interval '5 minutes')
     ORDER BY created_at, id
     LIMIT LEAST(GREATEST(COALESCE(p_limit, 100), 1), 100)
     FOR UPDATE SKIP LOCKED
  ),
  claimed AS (
    UPDATE empyr_private.push_notification_outbox AS q
       SET status = 'PROCESSING',
           claimed_at = now(),
           attempts = attempts + 1
      FROM picked
     WHERE q.id = picked.id
    RETURNING q.id, q.user_id, q.title, q.body, q.notification_type, q.attempts
  )
  SELECT COALESCE(
    jsonb_agg(jsonb_build_object(
      'id', id,
      'user_id', user_id,
      'title', title,
      'body', body,
      'notification_type', notification_type,
      'attempts', attempts
    ) ORDER BY id),
    '[]'::jsonb
  )
  INTO v_result
  FROM claimed;

  RETURN v_result;
END;
$function$;

CREATE OR REPLACE FUNCTION public.complete_empyr_push_notification(
  p_id bigint,
  p_success boolean,
  p_error text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $function$
BEGIN
  IF (SELECT auth.role()) <> 'service_role' THEN
    RAISE EXCEPTION 'Trusted service role required';
  END IF;
  UPDATE empyr_private.push_notification_outbox
     SET status = CASE
           WHEN p_success THEN 'SENT'
           WHEN attempts >= 5 THEN 'FAILED'
           ELSE 'PENDING'
         END,
         dispatched_at = CASE WHEN p_success THEN now() ELSE dispatched_at END,
         claimed_at = NULL,
         last_error = CASE WHEN p_success THEN NULL ELSE left(COALESCE(p_error, 'Push delivery failed'), 500) END
   WHERE id = p_id;
  RETURN jsonb_build_object('ok', FOUND);
END;
$function$;

REVOKE ALL ON FUNCTION public.claim_empyr_push_notifications(integer)
  FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.complete_empyr_push_notification(bigint, boolean, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.claim_empyr_push_notifications(integer)
  TO service_role;
GRANT EXECUTE ON FUNCTION public.complete_empyr_push_notification(bigint, boolean, text)
  TO service_role;
