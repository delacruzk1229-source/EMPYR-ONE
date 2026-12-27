CREATE OR REPLACE FUNCTION empyr_private.sync_event_registration_count()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  old_registered boolean := false;
  new_registered boolean := false;
BEGIN
  IF TG_OP <> 'INSERT' THEN old_registered := OLD.attendance_status = 'REGISTERED'; END IF;
  IF TG_OP <> 'DELETE' THEN new_registered := NEW.attendance_status = 'REGISTERED'; END IF;
  IF TG_OP = 'INSERT' THEN
    IF new_registered THEN
      UPDATE empyr_app.events SET registered_count=COALESCE(registered_count,0)+1,updated_at=now() WHERE id=NEW.event_id;
    END IF;
    RETURN NEW;
  ELSIF TG_OP = 'DELETE' THEN
    IF old_registered THEN
      UPDATE empyr_app.events SET registered_count=GREATEST(0,COALESCE(registered_count,0)-1),updated_at=now() WHERE id=OLD.event_id;
    END IF;
    RETURN OLD;
  ELSE
    IF OLD.event_id=NEW.event_id THEN
      IF old_registered AND NOT new_registered THEN
        UPDATE empyr_app.events SET registered_count=GREATEST(0,COALESCE(registered_count,0)-1),updated_at=now() WHERE id=NEW.event_id;
      ELSIF NOT old_registered AND new_registered THEN
        UPDATE empyr_app.events SET registered_count=COALESCE(registered_count,0)+1,updated_at=now() WHERE id=NEW.event_id;
      END IF;
    ELSE
      IF old_registered THEN
        UPDATE empyr_app.events SET registered_count=GREATEST(0,COALESCE(registered_count,0)-1),updated_at=now() WHERE id=OLD.event_id;
      END IF;
      IF new_registered THEN
        UPDATE empyr_app.events SET registered_count=COALESCE(registered_count,0)+1,updated_at=now() WHERE id=NEW.event_id;
      END IF;
    END IF;
    RETURN NEW;
  END IF;
END;
$$;
REVOKE ALL ON FUNCTION empyr_private.sync_event_registration_count() FROM PUBLIC, anon, authenticated;
DROP TRIGGER IF EXISTS event_registrations_sync_count ON empyr_app.event_registrations;
CREATE TRIGGER event_registrations_sync_count
AFTER INSERT OR UPDATE OF attendance_status,event_id OR DELETE ON empyr_app.event_registrations
FOR EACH ROW EXECUTE FUNCTION empyr_private.sync_event_registration_count();
ALTER TABLE empyr_app.event_registrations DROP CONSTRAINT IF EXISTS event_registrations_event_id_fkey;
ALTER TABLE empyr_app.event_registrations ADD CONSTRAINT event_registrations_event_id_fkey
FOREIGN KEY (event_id) REFERENCES empyr_app.events(id) ON DELETE CASCADE;