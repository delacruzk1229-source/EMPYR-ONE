CREATE TABLE IF NOT EXISTS empyr_app.name_change_requests (
  id text PRIMARY KEY,
  requester_uid text NOT NULL,
  requester_name text NOT NULL DEFAULT '',
  field text NOT NULL CHECK (field IN ('FULL_NAME', 'EMPYR_SCREEN_NAME')),
  current_value text NOT NULL DEFAULT '',
  requested_value text NOT NULL,
  status text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
  reviewer_uid text,
  reviewer_name text,
  payload jsonb NOT NULL DEFAULT '{}'::jsonb,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS name_change_requests_requester_created_idx
  ON empyr_app.name_change_requests (requester_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS name_change_requests_status_created_idx
  ON empyr_app.name_change_requests (status, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS name_change_requests_one_pending_per_field_idx
  ON empyr_app.name_change_requests (requester_uid, field) WHERE status = 'PENDING';

ALTER TABLE empyr_app.name_change_requests ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS name_change_requests_read_owner_or_admin ON empyr_app.name_change_requests;
CREATE POLICY name_change_requests_read_owner_or_admin
  ON empyr_app.name_change_requests FOR SELECT TO anon
  USING (
    (SELECT empyr_private.is_firebase_user())
    AND (
      requester_uid = ((SELECT auth.jwt()) ->> 'sub')
      OR (SELECT empyr_private.is_firebase_admin())
    )
  );

DROP POLICY IF EXISTS name_change_requests_insert_owner ON empyr_app.name_change_requests;
CREATE POLICY name_change_requests_insert_owner
  ON empyr_app.name_change_requests FOR INSERT TO anon
  WITH CHECK (
    (SELECT empyr_private.is_firebase_user())
    AND requester_uid = ((SELECT auth.jwt()) ->> 'sub')
    AND status = 'PENDING'
    AND reviewer_uid IS NULL
  );

DROP POLICY IF EXISTS name_change_requests_update_admin ON empyr_app.name_change_requests;
CREATE POLICY name_change_requests_update_admin
  ON empyr_app.name_change_requests FOR UPDATE TO anon
  USING (
    (SELECT empyr_private.is_firebase_user())
    AND (SELECT empyr_private.is_firebase_admin())
  )
  WITH CHECK (
    (SELECT empyr_private.is_firebase_user())
    AND (SELECT empyr_private.is_firebase_admin())
  );

DROP POLICY IF EXISTS name_change_requests_delete_admin ON empyr_app.name_change_requests;
CREATE POLICY name_change_requests_delete_admin
  ON empyr_app.name_change_requests FOR DELETE TO anon
  USING (
    (SELECT empyr_private.is_firebase_user())
    AND (SELECT empyr_private.is_firebase_admin())
  );

GRANT SELECT, INSERT, UPDATE, DELETE ON empyr_app.name_change_requests TO anon;
