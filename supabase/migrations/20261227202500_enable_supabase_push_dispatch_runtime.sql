CREATE EXTENSION IF NOT EXISTS pg_cron WITH SCHEMA pg_catalog;
CREATE EXTENSION IF NOT EXISTS pg_net WITH SCHEMA extensions;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM vault.secrets WHERE name = 'empyr_push_dispatch_token'
  ) THEN
    PERFORM vault.create_secret(
      encode(extensions.gen_random_bytes(32), 'hex'),
      'empyr_push_dispatch_token',
      'Internal authorization token for the Supabase push dispatcher'
    );
  END IF;
END;
$$;

CREATE OR REPLACE FUNCTION public.verify_empyr_push_dispatch_secret(p_secret text)
RETURNS boolean
LANGUAGE sql
SECURITY INVOKER
SET search_path = ''
AS $function$
  SELECT
    (SELECT auth.role()) = 'service_role'
    AND p_secret IS NOT NULL
    AND EXISTS (
      SELECT 1
        FROM vault.decrypted_secrets
       WHERE name = 'empyr_push_dispatch_token'
         AND decrypted_secret = p_secret
    );
$function$;

REVOKE ALL ON FUNCTION public.verify_empyr_push_dispatch_secret(text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.verify_empyr_push_dispatch_secret(text)
  TO service_role;

CREATE OR REPLACE FUNCTION empyr_private.invoke_empyr_push_dispatcher()
RETURNS bigint
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_secret text;
  v_request_id bigint;
BEGIN
  SELECT decrypted_secret
    INTO v_secret
    FROM vault.decrypted_secrets
   WHERE name = 'empyr_push_dispatch_token';
  IF v_secret IS NULL OR v_secret = '' THEN
    RAISE EXCEPTION 'Push dispatcher token is not configured';
  END IF;

  SELECT net.http_post(
    url := 'https://zdcwyzkkhkhzsykrkwwy.supabase.co/functions/v1/dispatch-push-notifications',
    body := '{}'::jsonb,
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'Authorization', 'Bearer ' || v_secret
    ),
    timeout_milliseconds := 5000
  )
  INTO v_request_id;
  RETURN v_request_id;
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.invoke_empyr_push_dispatcher()
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION empyr_private.invoke_empyr_push_dispatcher()
  TO postgres;
