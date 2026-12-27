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
      'apikey', 'sb_publishable_VoZRNB-cmtqN2IsHwT9ctg_r-l0IQRi',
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