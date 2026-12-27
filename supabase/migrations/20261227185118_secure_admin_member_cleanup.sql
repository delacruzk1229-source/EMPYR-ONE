CREATE OR REPLACE FUNCTION public.admin_suspend_and_cleanup_empyr_member(p_target_uid text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE v_profile jsonb; v_email text; v_role text;
BEGIN
 IF p_target_uid IS NULL OR length(p_target_uid)<1 OR length(p_target_uid)>128 THEN RAISE EXCEPTION 'Invalid target member'; END IF;
 SELECT payload,role INTO v_profile,v_role FROM empyr_app.member_profiles WHERE user_id=p_target_uid FOR UPDATE;
 IF NOT FOUND THEN RAISE EXCEPTION 'Member profile not found'; END IF;
 v_email:=lower(COALESCE(v_profile->>'email',''));
 IF v_role='ADMIN' OR EXISTS(SELECT 1 FROM empyr_app.admins WHERE user_id=p_target_uid) THEN RAISE EXCEPTION 'Administrator accounts cannot be removed through member management'; END IF;
 IF v_email='darylaxl28@gmail.com' THEN RAISE EXCEPTION 'The primary administrator account is protected'; END IF;
 UPDATE empyr_app.member_profiles SET membership_status='SUSPENDED',
  payload=jsonb_set(jsonb_set(payload,'{membershipStatus}','"SUSPENDED"'::jsonb,true),'{verificationToken}','null'::jsonb,true),updated_at=now()
 WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.directory_members WHERE owner_uid=p_target_uid;
 DELETE FROM empyr_app.verification_tokens WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.event_registrations WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.user_notifications WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.birthday_greetings WHERE sender_uid=p_target_uid OR recipient_uid=p_target_uid;
 DELETE FROM empyr_app.usernames WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.birthdays WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.user_moods WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.user_preferences WHERE user_id=p_target_uid;
 DELETE FROM empyr_app.user_fcm_tokens WHERE user_id=p_target_uid;
 RETURN jsonb_build_object('ok',true,'membership_status','SUSPENDED');
END;
$$;
REVOKE ALL ON FUNCTION public.admin_suspend_and_cleanup_empyr_member(text) FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.admin_suspend_and_cleanup_empyr_member(text) TO service_role;