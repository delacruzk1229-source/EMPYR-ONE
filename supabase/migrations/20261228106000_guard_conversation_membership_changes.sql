CREATE OR REPLACE FUNCTION empyr_private.guard_conversation_participant_membership()
RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = ''
AS $$
DECLARE v_uid text;
BEGIN
 IF TG_OP='UPDATE' AND NEW.payload->'participantUids' IS DISTINCT FROM OLD.payload->'participantUids' THEN
  v_uid:=(SELECT auth.jwt())->>'sub';
  IF (SELECT auth.role())<>'service_role' AND OLD.created_by_uid IS DISTINCT FROM v_uid
   AND NOT (SELECT empyr_private.is_firebase_admin()) THEN
   RAISE EXCEPTION 'Only the conversation creator or an administrator may change group membership';
  END IF;
 END IF;
 RETURN NEW;
END;
$$;
REVOKE ALL ON FUNCTION empyr_private.guard_conversation_participant_membership() FROM PUBLIC,anon,authenticated;
DROP TRIGGER IF EXISTS conversations_guard_membership_change ON empyr_app.conversations;
CREATE TRIGGER conversations_guard_membership_change BEFORE UPDATE OF payload ON empyr_app.conversations
FOR EACH ROW EXECUTE FUNCTION empyr_private.guard_conversation_participant_membership();