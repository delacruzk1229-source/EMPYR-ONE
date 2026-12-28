-- Allow each commenter to edit or delete only their own comment rows.
DROP POLICY IF EXISTS comments_update_own ON empyr_app.community_post_comments;
CREATE POLICY comments_update_own
ON empyr_app.community_post_comments
FOR UPDATE TO anon
USING (
  empyr_private.is_firebase_user()
  AND author_uid = (auth.jwt() ->> 'sub')
)
WITH CHECK (
  empyr_private.is_firebase_user()
  AND author_uid = (auth.jwt() ->> 'sub')
);

DROP POLICY IF EXISTS comments_delete_own ON empyr_app.community_post_comments;
CREATE POLICY comments_delete_own
ON empyr_app.community_post_comments
FOR DELETE TO anon
USING (
  empyr_private.is_firebase_user()
  AND author_uid = (auth.jwt() ->> 'sub')
);
