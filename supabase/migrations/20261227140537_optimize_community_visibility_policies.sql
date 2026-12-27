
-- Restrict likes visibility and optimize row-level policy function evaluation.
DROP POLICY IF EXISTS comments_read_visible_posts ON empyr_app.community_post_comments;
CREATE POLICY comments_read_visible_posts
ON empyr_app.community_post_comments
FOR SELECT TO anon
USING (
  (SELECT empyr_private.is_firebase_user())
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = ((SELECT auth.jwt()) ->> 'sub')
        OR (SELECT empyr_private.is_firebase_admin())
      )
  )
);
DROP POLICY IF EXISTS comments_insert_author ON empyr_app.community_post_comments;
CREATE POLICY comments_insert_author
ON empyr_app.community_post_comments
FOR INSERT TO anon
WITH CHECK (
  (SELECT empyr_private.is_firebase_user())
  AND author_uid = ((SELECT auth.jwt()) ->> 'sub')
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_comments.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = ((SELECT auth.jwt()) ->> 'sub')
        OR (SELECT empyr_private.is_firebase_admin())
      )
  )
);
DROP POLICY IF EXISTS likes_read_visible_posts ON empyr_app.community_post_likes;
CREATE POLICY likes_read_visible_posts
ON empyr_app.community_post_likes
FOR SELECT TO anon
USING (
  (SELECT empyr_private.is_firebase_user())
  AND EXISTS (
    SELECT 1 FROM empyr_app.community_posts p
    WHERE p.id = community_post_likes.post_id
      AND (
        p.status = 'PUBLISHED'
        OR p.author_uid = ((SELECT auth.jwt()) ->> 'sub')
        OR (SELECT empyr_private.is_firebase_admin())
      )
  )
);
