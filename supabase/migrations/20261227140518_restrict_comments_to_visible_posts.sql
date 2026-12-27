
-- Limit community comments to published posts, or posts visible to the author/admin.
DROP POLICY IF EXISTS comments_read_visible_posts ON empyr_app.community_post_comments;
CREATE POLICY comments_read_visible_posts
ON empyr_app.community_post_comments
FOR SELECT TO anon
USING (
  empyr_private.is_firebase_user()
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = (auth.jwt() ->> 'sub')
        OR empyr_private.is_firebase_admin()
      )
  )
);
DROP POLICY IF EXISTS comments_insert_author ON empyr_app.community_post_comments;
CREATE POLICY comments_insert_author
ON empyr_app.community_post_comments
FOR INSERT TO anon
WITH CHECK (
  empyr_private.is_firebase_user()
  AND author_uid = (auth.jwt() ->> 'sub')
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = (auth.jwt() ->> 'sub')
        OR empyr_private.is_firebase_admin()
      )
  )
);
