CREATE OR REPLACE FUNCTION empyr_private.sync_event_registration_count()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  old_active boolean := false;
  new_active boolean := false;
BEGIN
  IF TG_OP <> 'INSERT' THEN old_active := OLD.attendance_status IN ('REGISTERED','CHECKED_IN'); END IF;
  IF TG_OP <> 'DELETE' THEN new_active := NEW.attendance_status IN ('REGISTERED','CHECKED_IN'); END IF;
  IF TG_OP = 'INSERT' THEN
    IF new_active THEN UPDATE empyr_app.events SET registered_count=COALESCE(registered_count,0)+1,updated_at=now() WHERE id=NEW.event_id; END IF;
    RETURN NEW;
  ELSIF TG_OP = 'DELETE' THEN
    IF old_active THEN UPDATE empyr_app.events SET registered_count=GREATEST(0,COALESCE(registered_count,0)-1),updated_at=now() WHERE id=OLD.event_id; END IF;
    RETURN OLD;
  ELSE
    IF OLD.event_id=NEW.event_id THEN
      IF old_active AND NOT new_active THEN
        UPDATE empyr_app.events SET registered_count=GREATEST(0,COALESCE(registered_count,0)-1),updated_at=now() WHERE id=NEW.event_id;
      ELSIF NOT old_active AND new_active THEN
        UPDATE empyr_app.events SET registered_count=COALESCE(registered_count,0)+1,updated_at=now() WHERE id=NEW.event_id;
      END IF;
    ELSE
      IF old_active THEN UPDATE empyr_app.events SET registered_count=GREATEST(0,COALESCE(registered_count,0)-1),updated_at=now() WHERE id=OLD.event_id; END IF;
      IF new_active THEN UPDATE empyr_app.events SET registered_count=COALESCE(registered_count,0)+1,updated_at=now() WHERE id=NEW.event_id; END IF;
    END IF;
    RETURN NEW;
  END IF;
END;
$$;