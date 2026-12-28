-- Grant the Firebase-authenticated anon compatibility role the UPDATE privilege
-- required by the owner-only community comment update policy.
GRANT UPDATE ON TABLE empyr_app.community_post_comments TO anon;
