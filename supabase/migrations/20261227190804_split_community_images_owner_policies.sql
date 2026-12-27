DROP POLICY IF EXISTS community_images_owner_or_admin ON empyr_app.community_images;
CREATE POLICY community_images_insert_owner_or_admin
ON empyr_app.community_images FOR INSERT TO anon
WITH CHECK (
  (SELECT empyr_private.is_firebase_user())
  AND (
    owner_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
);
CREATE POLICY community_images_update_owner_or_admin
ON empyr_app.community_images FOR UPDATE TO anon
USING (
  (SELECT empyr_private.is_firebase_user())
  AND (
    owner_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
)
WITH CHECK (
  (SELECT empyr_private.is_firebase_user())
  AND (
    owner_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
);
CREATE POLICY community_images_delete_owner_or_admin
ON empyr_app.community_images FOR DELETE TO anon
USING (
  (SELECT empyr_private.is_firebase_user())
  AND (
    owner_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
  )
);