-- Dispatch newly queued push notifications immediately instead of waiting for
-- the one-minute recovery cron. The cron remains enabled as a retry/recovery path.
CREATE OR REPLACE FUNCTION empyr_private.dispatch_push_on_outbox_insert()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
  PERFORM empyr_private.invoke_empyr_push_dispatcher();
  RETURN NULL;
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.dispatch_push_on_outbox_insert()
  FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_dispatch_push_on_outbox_insert
  ON empyr_private.push_notification_outbox;

CREATE TRIGGER trg_dispatch_push_on_outbox_insert
AFTER INSERT ON empyr_private.push_notification_outbox
FOR EACH STATEMENT
EXECUTE FUNCTION empyr_private.dispatch_push_on_outbox_insert();
