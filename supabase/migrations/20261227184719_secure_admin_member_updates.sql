CREATE OR REPLACE FUNCTION public.admin_update_empyr_member(p_target_uid text,p_status text,p_tier text,p_position text,p_role text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE v_payload jsonb; v_email text; v_screen_name text; v_initials text; v_member_id text; v_joined_year bigint; v_bio text; v_safe_role text; v_position text; v_dir_id text;
BEGIN
 IF p_target_uid IS NULL OR length(p_target_uid)<1 OR length(p_target_uid)>128 THEN RAISE EXCEPTION 'Invalid target member'; END IF;
 IF p_status NOT IN ('PENDING','ACTIVE','HONORARY','SUSPENDED','REJECTED') THEN RAISE EXCEPTION 'Invalid membership status'; END IF;
 IF p_tier IS NULL OR length(p_tier)>40 THEN RAISE EXCEPTION 'Invalid membership tier'; END IF;
 IF p_role NOT IN ('ADMIN','MEMBER') THEN RAISE EXCEPTION 'Invalid member role'; END IF;
 SELECT payload INTO v_payload FROM empyr_app.member_profiles WHERE user_id=p_target_uid FOR UPDATE;
 IF NOT FOUND THEN RAISE EXCEPTION 'Member profile not found'; END IF;
 v_email:=lower(COALESCE(v_payload->>'email',''));
 v_screen_name:=left(COALESCE(NULLIF(v_payload->>'empyrScreenName',''),NULLIF(v_payload->>'fullName',''),NULLIF(v_payload->>'displayName',''),'EMPYR Member'),100);
 v_initials:=COALESCE(NULLIF(v_payload->>'avatarInitials',''),upper(left(v_screen_name,2)));
 v_member_id:=COALESCE(v_payload->>'memberId',''); v_joined_year:=COALESCE((v_payload->>'joinedYear')::bigint,2026); v_bio:=COALESCE(v_payload->>'bio','');
 v_safe_role:=CASE WHEN v_email='darylaxl28@gmail.com' THEN 'ADMIN' ELSE p_role END;
 v_position:=left(COALESCE(NULLIF(btrim(p_position),''),'Member'),100);
 UPDATE empyr_app.member_profiles SET role=v_safe_role,membership_status=p_status,tier=p_tier,starship_id='empyr_international',
 payload=payload||jsonb_build_object('role',v_safe_role,'membershipStatus',p_status,'tier',p_tier,'starshipId','empyr_international','starshipName','EMPYR INTERNATIONAL','position',v_position),
 updated_at=now() WHERE user_id=p_target_uid;
 IF v_safe_role='ADMIN' THEN
  INSERT INTO empyr_app.admins(user_id,label,payload) VALUES(p_target_uid,v_screen_name,jsonb_build_object('userId',p_target_uid,'label',v_screen_name))
  ON CONFLICT(user_id) DO UPDATE SET label=EXCLUDED.label,payload=empyr_app.admins.payload||EXCLUDED.payload,updated_at=now();
 ELSIF v_email<>'darylaxl28@gmail.com' THEN DELETE FROM empyr_app.admins WHERE user_id=p_target_uid; END IF;
 UPDATE empyr_app.verification_tokens SET membership_status=p_status,valid=(p_status IN ('ACTIVE','HONORARY')),
 payload=payload||jsonb_build_object('empyrScreenName',v_screen_name,'membershipStatus',p_status,'starshipName','EMPYR INTERNATIONAL','position',v_position,'valid',(p_status IN ('ACTIVE','HONORARY'))),
 updated_at=now() WHERE user_id=p_target_uid;
 v_dir_id:='dir_'||left(regexp_replace(p_target_uid,'[^a-zA-Z0-9_-]','','g'),24);
 IF p_status IN ('ACTIVE','HONORARY') THEN
  INSERT INTO empyr_app.directory_members(id,owner_uid,directory_status,status,starship_id,payload)
  VALUES(v_dir_id,p_target_uid,'PUBLISHED',p_status,'empyr_international',
   jsonb_build_object('ownerUid',p_target_uid,'fullName',v_screen_name,'empyrScreenName',v_screen_name,'memberId',v_member_id,'position',v_position,
    'starshipId','empyr_international','starshipName','EMPYR INTERNATIONAL','division','Member','tier',p_tier,'status',p_status,
    'directoryStatus','PUBLISHED','joinedYear',v_joined_year,'awardsCount',0,'bio',left(v_bio,500),'avatarInitials',v_initials))
  ON CONFLICT(id) DO UPDATE SET directory_status='PUBLISHED',status=EXCLUDED.status,starship_id='empyr_international',
   payload=empyr_app.directory_members.payload||EXCLUDED.payload,updated_at=now();
 ELSE
  UPDATE empyr_app.directory_members SET directory_status='UNPUBLISHED',status=p_status,
   payload=payload||jsonb_build_object('directoryStatus','UNPUBLISHED','status',p_status),updated_at=now() WHERE owner_uid=p_target_uid;
 END IF;
 RETURN jsonb_build_object('ok',true,'role',v_safe_role,'membership_status',p_status);
END;
$$;
REVOKE ALL ON FUNCTION public.admin_update_empyr_member(text,text,text,text,text) FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.admin_update_empyr_member(text,text,text,text,text) TO service_role;