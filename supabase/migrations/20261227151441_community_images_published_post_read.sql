-- Allow authenticated Firebase users to read images attached to published community posts.
-- The existing owner/admin ALL policy remains in place for mutations.
CREATE POLICY community_images_read_published_posts
ON empyr_app.community_images
FOR SELECT
TO anon
USING (
  empyr_private.is_firebase_user()
  AND (
    owner_uid = ((SELECT auth.jwt()) ->> 'sub')
    OR (SELECT empyr_private.is_firebase_admin())
    OR EXISTS (
      SELECT 1
      FROM empyr_app.community_posts AS p
      WHERE p.status = 'PUBLISHED'
        AND (p.payload -> 'imageIds') ? community_images.id
    )
  )
);
