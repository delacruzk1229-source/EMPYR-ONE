CREATE TABLE IF NOT EXISTS empyr_private.push_notification_deliveries (
  outbox_id bigint NOT NULL,
  token_id text NOT NULL,
  status text NOT NULL DEFAULT 'PENDING'
    CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
  attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
  created_at timestamptz NOT NULL DEFAULT now(),
  claimed_at timestamptz,
  sent_at timestamptz,
  last_error text,
  PRIMARY KEY (outbox_id, token_id)
);

ALTER TABLE empyr_private.push_notification_deliveries ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON empyr_private.push_notification_deliveries FROM PUBLIC, anon, authenticated;
GRANT USAGE ON SCHEMA empyr_private TO service_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON empyr_private.push_notification_deliveries TO service_role;

CREATE INDEX IF NOT EXISTS push_notification_deliveries_status_idx
  ON empyr_private.push_notification_deliveries(status, claimed_at)
  WHERE status IN ('PENDING', 'PROCESSING', 'FAILED');

CREATE OR REPLACE FUNCTION public.claim_empyr_push_device_delivery(
  p_outbox_id bigint,
  p_token_id text
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $function$
DECLARE
  v_claimed boolean := false;
BEGIN
  IF (SELECT auth.role()) <> 'service_role' THEN
    RAISE EXCEPTION 'Trusted service role required';
  END IF;
  IF p_outbox_id IS NULL OR p_token_id IS NULL OR p_token_id = '' THEN
    RETURN false;
  END IF;

  INSERT INTO empyr_private.push_notification_deliveries(outbox_id, token_id)
  VALUES (p_outbox_id, p_token_id)
  ON CONFLICT (outbox_id, token_id) DO NOTHING;

  UPDATE empyr_private.push_notification_deliveries
     SET status = 'PROCESSING',
         claimed_at = now(),
         attempts = attempts + 1,
         last_error = NULL
   WHERE outbox_id = p_outbox_id
     AND token_id = p_token_id
     AND attempts < 5
     AND (
       status IN ('PENDING', 'FAILED')
       OR (status = 'PROCESSING' AND claimed_at < now() - interval '5 minutes')
     )
  RETURNING true INTO v_claimed;

  RETURN COALESCE(v_claimed, false);
END;
$function$;

CREATE OR REPLACE FUNCTION public.complete_empyr_push_device_delivery(
  p_outbox_id bigint,
  p_token_id text,
  p_success boolean,
  p_error text DEFAULT NULL
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $function$
DECLARE
  v_updated boolean := false;
BEGIN
  IF (SELECT auth.role()) <> 'service_role' THEN
    RAISE EXCEPTION 'Trusted service role required';
  END IF;

  UPDATE empyr_private.push_notification_deliveries
     SET status = CASE WHEN p_success THEN 'SENT' ELSE 'FAILED' END,
         sent_at = CASE WHEN p_success THEN now() ELSE sent_at END,
         claimed_at = NULL,
         last_error = CASE WHEN p_success THEN NULL
                           ELSE left(COALESCE(p_error, 'Push delivery failed'), 500) END
   WHERE outbox_id = p_outbox_id
     AND token_id = p_token_id
     AND status = 'PROCESSING'
  RETURNING true INTO v_updated;

  RETURN jsonb_build_object('ok', COALESCE(v_updated, false));
END;
$function$;

REVOKE ALL ON FUNCTION public.claim_empyr_push_device_delivery(bigint, text)
  FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.complete_empyr_push_device_delivery(bigint, text, boolean, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.claim_empyr_push_device_delivery(bigint, text)
  TO service_role;
GRANT EXECUTE ON FUNCTION public.complete_empyr_push_device_delivery(bigint, text, boolean, text)
  TO service_role;