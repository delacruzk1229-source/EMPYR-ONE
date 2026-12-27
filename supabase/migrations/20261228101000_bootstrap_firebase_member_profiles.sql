CREATE OR REPLACE FUNCTION public.bootstrap_empyr_member_profile(
  p_user_id text,p_email text,p_display_name text,p_is_bootstrapped_admin boolean,p_verification_token text
)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE v_name text; v_initials text; v_role text; v_status text; v_tier text; v_position text; v_member_id text;
BEGIN
  IF p_user_id IS NULL OR length(p_user_id)<1 OR length(p_user_id)>128 THEN RAISE EXCEPTION 'Invalid Firebase user id'; END IF;
  IF p_verification_token IS NULL OR length(p_verification_token)<12 OR length(p_verification_token)>128 THEN RAISE EXCEPTION 'Invalid verification token'; END IF;
  IF EXISTS (SELECT 1 FROM empyr_app.member_profiles WHERE user_id=p_user_id) THEN RETURN jsonb_build_object('ok',true,'created',false); END IF;
  v_name:=left(COALESCE(NULLIF(btrim(p_display_name),''),NULLIF(split_part(COALESCE(p_email,''),'@',1),''),'EMPYR Member'),100);
  v_initials:=CASE WHEN cardinality(regexp_split_to_array(btrim(v_name),'\s+'))<=1 THEN upper(left(v_name,2))
    ELSE upper(left(split_part(v_name,' ',1),1)||left(split_part(v_name,' ',cardinality(regexp_split_to_array(btrim(v_name),'\s+'))),1)) END;
  v_role:=CASE WHEN p_is_bootstrapped_admin THEN 'ADMIN' ELSE 'MEMBER' END;
  v_status:=CASE WHEN p_is_bootstrapped_admin THEN 'ACTIVE' ELSE 'PENDING' END;
  v_tier:=CASE WHEN p_is_bootstrapped_admin THEN 'FOUNDER' ELSE 'APPLICANT' END;
  v_position:=CASE WHEN p_is_bootstrapped_admin THEN 'Director General' ELSE 'Member Candidate' END;
  v_member_id:=CASE WHEN p_is_bootstrapped_admin THEN 'EMP-2021-0001'
    ELSE 'EMP-2026-'||upper(left(regexp_replace(p_user_id,'[^a-zA-Z0-9]','','g'),4)) END;
  INSERT INTO empyr_app.member_profiles(user_id,membership_status,role,tier,starship_id,payload)
  VALUES(p_user_id,v_status,v_role,v_tier,'empyr_international',jsonb_build_object(
    'userId',p_user_id,'displayName',v_name,'fullName',v_name,'empyrScreenName',v_name,'memberId',v_member_id,
    'role',v_role,'membershipStatus',v_status,'tier',v_tier,'starshipId','empyr_international',
    'starshipName','EMPYR INTERNATIONAL','position',v_position,
    'bio',CASE WHEN p_is_bootstrapped_admin THEN 'Executive administrator of EMPYR INTERNATIONAL.' ELSE 'New member applicant awaiting approval.' END,
    'joinedYear',CASE WHEN p_is_bootstrapped_admin THEN 2021 ELSE 2026 END,'avatarInitials',v_initials,
    'email',p_email,'verificationToken',p_verification_token,'profileCompleted',p_is_bootstrapped_admin));
  INSERT INTO empyr_app.verification_tokens(token,user_id,membership_status,valid,payload)
  VALUES(p_verification_token,p_user_id,v_status,p_is_bootstrapped_admin,jsonb_build_object(
    'token',p_verification_token,'userId',p_user_id,'empyrScreenName',v_name,'memberId',v_member_id,
    'membershipStatus',v_status,'starshipName','EMPYR INTERNATIONAL','position',v_position,
    'avatarInitials',v_initials,'valid',p_is_bootstrapped_admin));
  IF p_is_bootstrapped_admin THEN
    INSERT INTO empyr_app.admins(user_id,label,payload) VALUES(p_user_id,v_name,jsonb_build_object('userId',p_user_id,'label',v_name))
    ON CONFLICT(user_id) DO NOTHING;
  END IF;
  RETURN jsonb_build_object('ok',true,'created',true,'role',v_role,'membership_status',v_status);
END;
$$;
REVOKE ALL ON FUNCTION public.bootstrap_empyr_member_profile(text,text,text,boolean,text) FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.bootstrap_empyr_member_profile(text,text,text,boolean,text) TO service_role;