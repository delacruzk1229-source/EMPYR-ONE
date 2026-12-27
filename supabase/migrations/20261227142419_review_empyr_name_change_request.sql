CREATE OR REPLACE FUNCTION public.review_empyr_name_change_request(
  p_request_id text,
  p_approve boolean,
  p_reviewer_name text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_request empyr_app.name_change_requests%ROWTYPE;
  v_reviewer_uid text := auth.jwt() ->> 'sub';
  v_reviewer_name text := left(btrim(coalesce(p_reviewer_name, '')), 100);
  v_sync jsonb;
  v_full_name_edit_used boolean;
  v_initials text;
  v_clean_name text;
BEGIN
  IF NOT empyr_private.is_firebase_user()
     OR NOT empyr_private.is_firebase_admin() THEN
    RAISE EXCEPTION 'Firebase administrator access required'
      USING ERRCODE = '42501';
  END IF;

  IF p_request_id IS NULL OR btrim(p_request_id) = ''
     OR p_approve IS NULL
     OR v_reviewer_uid IS NULL OR v_reviewer_uid = ''
     OR v_reviewer_name = '' THEN
    RAISE EXCEPTION 'Invalid name change review request'
      USING ERRCODE = '22023';
  END IF;

  SELECT *
    INTO v_request
    FROM empyr_app.name_change_requests
   WHERE id = p_request_id
   FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Name change request not found'
      USING ERRCODE = 'P0002';
  END IF;

  IF v_request.status <> 'PENDING' THEN
    RAISE EXCEPTION 'This name change request has already been reviewed'
      USING ERRCODE = 'P0001';
  END IF;

  IF p_approve THEN
    IF v_request.field = 'FULL_NAME' THEN
      SELECT coalesce((payload ->> 'fullNameEditUsed')::boolean, false)
        INTO v_full_name_edit_used
        FROM empyr_app.member_profiles
       WHERE user_id = v_request.requester_uid
       FOR UPDATE;

      IF NOT FOUND THEN
        RAISE EXCEPTION 'The member profile has not been migrated'
          USING ERRCODE = 'P0001';
      END IF;

      IF v_full_name_edit_used THEN
        RAISE EXCEPTION 'The member has already used their one-time Full Name edit'
          USING ERRCODE = 'P0001';
      END IF;

      v_sync := public.sync_empyr_profile(
        v_request.requester_uid,
        jsonb_build_object(
          'fullName', v_request.requested_value,
          'fullNameEditUsed', true
        )
      );
    ELSIF v_request.field = 'EMPYR_SCREEN_NAME' THEN
      v_clean_name := btrim(v_request.requested_value);
      IF length(v_clean_name) < 2 OR length(v_clean_name) > 100 THEN
        RAISE EXCEPTION 'Requested screen name is invalid'
          USING ERRCODE = '22023';
      END IF;

      IF position(' ' IN v_clean_name) > 0 THEN
        v_initials := upper(
          left(split_part(v_clean_name, ' ', 1), 1) ||
          left(regexp_replace(v_clean_name, '^.*[[:space:]]+', ''), 1)
        );
      ELSE
        v_initials := upper(left(v_clean_name, 2));
      END IF;

      v_sync := public.sync_empyr_profile_name(
        v_request.requester_uid,
        v_clean_name,
        v_initials
      );
    ELSE
      RAISE EXCEPTION 'Unsupported name change field'
        USING ERRCODE = '22023';
    END IF;

    IF coalesce((v_sync ->> 'ok')::boolean, false) IS NOT TRUE THEN
      RAISE EXCEPTION 'The member profile has not been migrated'
        USING ERRCODE = 'P0001';
    END IF;
  END IF;

  UPDATE empyr_app.name_change_requests
     SET status = CASE WHEN p_approve THEN 'APPROVED' ELSE 'REJECTED' END,
         reviewer_uid = v_reviewer_uid,
         reviewer_name = v_reviewer_name,
         updated_at = now()
   WHERE id = p_request_id;

  RETURN jsonb_build_object(
    'ok', true,
    'status', CASE WHEN p_approve THEN 'APPROVED' ELSE 'REJECTED' END,
    'requestId', p_request_id,
    'profileSync', coalesce(v_sync, '{}'::jsonb)
  );
END;
$function$;

REVOKE ALL ON FUNCTION public.review_empyr_name_change_request(text, boolean, text) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.review_empyr_name_change_request(text, boolean, text) FROM anon;
REVOKE ALL ON FUNCTION public.review_empyr_name_change_request(text, boolean, text) FROM authenticated;
GRANT EXECUTE ON FUNCTION public.review_empyr_name_change_request(text, boolean, text) TO anon;
