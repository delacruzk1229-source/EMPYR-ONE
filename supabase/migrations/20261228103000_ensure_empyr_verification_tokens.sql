CREATE OR REPLACE FUNCTION public.ensure_empyr_verification_token(p_user_id text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE v_profile jsonb; v_status text; v_role text; v_token text; v_valid boolean; v_screen_name text; v_payload jsonb;
BEGIN
 IF p_user_id IS NULL OR length(p_user_id)<1 OR length(p_user_id)>128 THEN RAISE EXCEPTION 'Invalid member id'; END IF;
 SELECT payload,membership_status,role INTO v_profile,v_status,v_role FROM empyr_app.member_profiles WHERE user_id=p_user_id;
 IF NOT FOUND THEN RAISE EXCEPTION 'Member profile not found'; END IF;
 v_token:=NULLIF(v_profile->>'verificationToken','');
 IF v_token IS NULL OR EXISTS(SELECT 1 FROM empyr_app.verification_tokens WHERE token=v_token AND user_id<>p_user_id) THEN
  v_token:='tok_'||left(regexp_replace(p_user_id,'[^a-zA-Z0-9]','','g'),10)||'_'||left(replace(gen_random_uuid()::text,'-',''),8);
 END IF;
 v_screen_name:=left(COALESCE(NULLIF(v_profile->>'empyrScreenName',''),NULLIF(v_profile->>'fullName',''),NULLIF(v_profile->>'displayName',''),'EMPYR Member'),100);
 v_valid:=v_role='ADMIN' OR v_status IN ('ACTIVE','HONORARY');
 v_payload:=jsonb_build_object('token',v_token,'userId',p_user_id,'empyrScreenName',v_screen_name,
  'memberId',COALESCE(v_profile->>'memberId',''),'membershipStatus',v_status,'starshipName','EMPYR INTERNATIONAL',
  'position',COALESCE(v_profile->>'position','Member'),'avatarInitials',COALESCE(v_profile->>'avatarInitials','EM'),'valid',v_valid);
 INSERT INTO empyr_app.verification_tokens(token,user_id,membership_status,valid,payload)
 VALUES(v_token,p_user_id,v_status,v_valid,v_payload)
 ON CONFLICT(token) DO UPDATE SET membership_status=EXCLUDED.membership_status,valid=EXCLUDED.valid,payload=EXCLUDED.payload,updated_at=now()
 WHERE empyr_app.verification_tokens.user_id=EXCLUDED.user_id;
 UPDATE empyr_app.member_profiles SET payload=jsonb_set(payload,'{verificationToken}',to_jsonb(v_token),true),updated_at=now() WHERE user_id=p_user_id;
 RETURN jsonb_build_object('ok',true,'token',v_token);
END;
$$;
REVOKE ALL ON FUNCTION public.ensure_empyr_verification_token(text) FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.ensure_empyr_verification_token(text) TO service_role;