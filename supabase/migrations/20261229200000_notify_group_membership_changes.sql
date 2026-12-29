-- Notify only members whose group membership actually changed.
CREATE OR REPLACE FUNCTION public.manage_empyr_group_members(p_conversation_id text,p_actor_uid text,p_action text,p_target_uids text[])
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE v_payload jsonb; v_is_group boolean; v_participants jsonb; v_names jsonb; v_initials jsonb; v_photos jsonb; v_unread jsonb; v_deleted jsonb; v_uid text; v_profile jsonb; v_status text; v_role text; v_count integer:=0; v_preview text; v_notice_body text; v_notice_id text;
BEGIN
 IF p_conversation_id IS NULL OR length(p_conversation_id)>128 OR p_actor_uid IS NULL OR length(p_actor_uid)>128 THEN RAISE EXCEPTION 'Invalid conversation'; END IF;
 IF p_action NOT IN ('ADD','REMOVE') OR COALESCE(array_length(p_target_uids,1),0)=0 THEN RAISE EXCEPTION 'Invalid group member action'; END IF;
 SELECT payload,is_group INTO v_payload,v_is_group FROM empyr_app.conversations WHERE id=p_conversation_id FOR UPDATE;
 IF NOT FOUND THEN RAISE EXCEPTION 'Conversation not found'; END IF;
 IF NOT (COALESCE(v_is_group,false) OR p_conversation_id LIKE 'grp_%' OR NULLIF(v_payload->>'groupName','') IS NOT NULL) THEN RAISE EXCEPTION 'Members can only be changed in group conversations'; END IF;
 v_participants:=COALESCE(v_payload->'participantUids','[]'::jsonb);
 IF NOT (v_participants ? p_actor_uid) THEN RAISE EXCEPTION 'You must be a member of this group'; END IF;
 v_names:=COALESCE(v_payload->'participantNames','{}'::jsonb); v_initials:=COALESCE(v_payload->'participantInitials','{}'::jsonb);
 v_photos:=COALESCE(v_payload->'participantPhotos','{}'::jsonb); v_unread:=COALESCE(v_payload->'unreadCounts','{}'::jsonb);
 v_deleted:=COALESCE(v_payload->'deletedFor','[]'::jsonb);
 FOREACH v_uid IN ARRAY p_target_uids LOOP
  IF v_uid IS NULL OR length(v_uid)<1 OR length(v_uid)>128 OR v_uid=p_actor_uid THEN RAISE EXCEPTION 'Invalid group member selection'; END IF;
  IF p_action='ADD' THEN
   IF v_participants ? v_uid THEN CONTINUE; END IF;
   SELECT payload,membership_status,role INTO v_profile,v_status,v_role FROM empyr_app.member_profiles WHERE user_id=v_uid;
   IF NOT FOUND OR NOT (v_status IN ('ACTIVE','HONORARY') OR v_role='ADMIN') THEN RAISE EXCEPTION 'Only approved members can be added to a group'; END IF;
   v_participants:=v_participants||jsonb_build_array(v_uid);
   v_names:=jsonb_set(v_names,ARRAY[v_uid],to_jsonb(COALESCE(NULLIF(v_profile->>'empyrScreenName',''),NULLIF(v_profile->>'fullName',''),v_profile->>'displayName','Member')),true);
   v_initials:=jsonb_set(v_initials,ARRAY[v_uid],to_jsonb(COALESCE(NULLIF(v_profile->>'avatarInitials',''),'EM')),true);
   v_photos:=jsonb_set(v_photos,ARRAY[v_uid],to_jsonb(COALESCE(v_profile->>'photoData','')),true);
   v_unread:=jsonb_set(v_unread,ARRAY[v_uid],'0'::jsonb,true);
   SELECT COALESCE(jsonb_agg(value),'[]'::jsonb) INTO v_deleted FROM jsonb_array_elements_text(v_deleted) AS t(value) WHERE value<>v_uid;
   INSERT INTO empyr_app.conversation_participants(conversation_id,user_id,display_name,initials,photo_data,unread_count,deleted_for,archived,pinned)
   VALUES(p_conversation_id,v_uid,v_names->>v_uid,v_initials->>v_uid,v_photos->>v_uid,0,false,false,false)
   ON CONFLICT(conversation_id,user_id) DO UPDATE SET display_name=EXCLUDED.display_name,initials=EXCLUDED.initials,photo_data=EXCLUDED.photo_data,deleted_for=false;
   v_count:=v_count+1;
  ELSE
   IF NOT (v_participants ? v_uid) THEN RAISE EXCEPTION 'That member is no longer in this group'; END IF;
   SELECT COALESCE(jsonb_agg(value),'[]'::jsonb) INTO v_participants FROM jsonb_array_elements_text(v_participants) AS t(value) WHERE value<>v_uid;
   v_names:=v_names-v_uid; v_initials:=v_initials-v_uid; v_photos:=v_photos-v_uid; v_unread:=v_unread-v_uid;
   DELETE FROM empyr_app.conversation_participants WHERE conversation_id=p_conversation_id AND user_id=v_uid;
   v_count:=v_count+1;
  END IF;
  v_notice_body:=CASE WHEN p_action='ADD'
   THEN 'You have been added to the group chat, you may now share your first message.'
   ELSE 'You have been removed from the group chat.' END;
  v_notice_id:='group_membership_'||md5(p_conversation_id||':'||p_action||':'||v_uid||':'||clock_timestamp()::text);
  INSERT INTO empyr_app.user_notifications(id,user_id,category,read,payload,created_at)
  VALUES(v_notice_id,v_uid,'MESSAGE',false,jsonb_build_object(
   'title','Group chat update','body',v_notice_body,
   'targetRoute',CASE WHEN p_action='ADD' THEN 'chat' ELSE 'dashboard' END,
   'targetId',CASE WHEN p_action='ADD' THEN p_conversation_id ELSE '' END
  ),now());
  PERFORM empyr_private.enqueue_user_push(
   v_uid,'Group chat update',v_notice_body,'message','group_membership',v_notice_id
  );
 END LOOP;
 IF v_count=0 THEN RAISE EXCEPTION 'No group membership changes were made'; END IF;
 v_preview:=CASE WHEN p_action='ADD' THEN v_count::text||' member'||CASE WHEN v_count=1 THEN '' ELSE 's' END||' added' ELSE 'A member was removed from the group' END;
 UPDATE empyr_app.conversations SET payload=v_payload||jsonb_build_object('participantUids',v_participants,'participantNames',v_names,
  'participantInitials',v_initials,'participantPhotos',v_photos,'unreadCounts',v_unread,'deletedFor',v_deleted,
  'lastMessage',v_preview,'lastSenderUid',p_actor_uid),last_message_at=now(),updated_at=now() WHERE id=p_conversation_id;
 RETURN jsonb_build_object('ok',true,'changed',v_count);
END;
$$;
REVOKE ALL ON FUNCTION public.manage_empyr_group_members(text,text,text,text[]) FROM PUBLIC,anon,authenticated;
GRANT EXECUTE ON FUNCTION public.manage_empyr_group_members(text,text,text,text[]) TO service_role;
