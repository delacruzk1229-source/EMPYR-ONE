-- Reassign a device's globally unique FCM token to the currently authenticated
-- account. This repairs stale ownership after an offline sign-out.
CREATE OR REPLACE FUNCTION public.sync_empyr_fcm_token(
  p_token_id text,
  p_token text,
  p_platform text DEFAULT 'ANDROID',
  p_payload jsonb DEFAULT '{}'::jsonb
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_actor_uid text := (SELECT auth.jwt() ->> 'sub');
  v_expected_id text;
  v_platform text := upper(COALESCE(NULLIF(p_platform, ''), 'ANDROID'));
BEGIN
  IF v_actor_uid IS NULL OR v_actor_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_token IS NULL OR length(p_token) < 40 OR length(p_token) > 4096 THEN
    RAISE EXCEPTION 'Invalid FCM token';
  END IF;
  IF v_platform NOT IN ('ANDROID', 'IOS', 'WEB') THEN
    RAISE EXCEPTION 'Invalid FCM platform';
  END IF;

  v_expected_id := 'tok_' || substr(
    encode(extensions.digest(p_token, 'sha256'), 'hex'), 1, 24
  );
  IF p_token_id IS DISTINCT FROM v_expected_id THEN
    RAISE EXCEPTION 'FCM token identifier does not match token';
  END IF;

  -- The token is globally unique. Remove any stale owner before inserting the
  -- current authenticated owner, all within the same database transaction.
  DELETE FROM empyr_app.user_fcm_tokens
   WHERE token = p_token
     AND user_id <> v_actor_uid;

  INSERT INTO empyr_app.user_fcm_tokens(
    id, user_id, platform, token, payload, updated_at
  )
  VALUES (
    v_expected_id, v_actor_uid, v_platform, p_token,
    COALESCE(p_payload, '{}'::jsonb), pg_catalog.now()
  )
  ON CONFLICT (user_id, id) DO UPDATE
    SET platform = EXCLUDED.platform,
        token = EXCLUDED.token,
        payload = EXCLUDED.payload,
        updated_at = pg_catalog.now();

  RETURN jsonb_build_object('ok', true, 'tokenId', v_expected_id);
END;
$function$;

REVOKE ALL ON FUNCTION public.sync_empyr_fcm_token(text, text, text, jsonb)
  FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.sync_empyr_fcm_token(text, text, text, jsonb)
  TO anon, authenticated;

-- Registration and updates must go through the authenticated reassignment RPC.
-- Keep the existing own-token DELETE path for best-effort sign-out cleanup.
REVOKE INSERT, UPDATE ON TABLE empyr_app.user_fcm_tokens
  FROM PUBLIC, anon, authenticated;
