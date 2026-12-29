-- Push dispatch must never roll back a committed message/notification insert.
-- The existing one-minute dispatcher cron remains the retry path if the immediate
-- pg_net enqueue fails for any reason.
CREATE OR REPLACE FUNCTION empyr_private.dispatch_push_on_outbox_insert()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
BEGIN
  BEGIN
    PERFORM empyr_private.invoke_empyr_push_dispatcher();
  EXCEPTION WHEN OTHERS THEN
    RAISE WARNING 'Immediate EMPYR push dispatch could not be queued (SQLSTATE %); scheduled retry remains active.',
      SQLSTATE;
  END;
  RETURN NULL;
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.dispatch_push_on_outbox_insert()
  FROM PUBLIC, anon, authenticated;
