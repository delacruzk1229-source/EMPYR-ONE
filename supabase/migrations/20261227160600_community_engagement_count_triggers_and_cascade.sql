CREATE OR REPLACE FUNCTION empyr_private.adjust_community_post_engagement_counts()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
  target_post_id text;
  delta bigint;
  count_key text;
BEGIN
  IF TG_TABLE_NAME = 'community_post_likes' THEN
    target_post_id := CASE WHEN TG_OP = 'DELETE' THEN OLD.post_id ELSE NEW.post_id END;
    count_key := 'likesCount';
  ELSE
    target_post_id := CASE WHEN TG_OP = 'DELETE' THEN OLD.post_id ELSE NEW.post_id END;
    count_key := 'commentsCount';
  END IF;

  delta := CASE WHEN TG_OP = 'DELETE' THEN -1 ELSE 1 END;

  UPDATE empyr_app.community_posts
  SET payload = jsonb_set(
        COALESCE(payload, '{}'::jsonb),
        ARRAY[count_key],
        to_jsonb(GREATEST(0, COALESCE((payload ->> count_key)::bigint, 0) + delta)),
        true
      ),
      updated_at = now()
  WHERE id = target_post_id;

  RETURN CASE WHEN TG_OP = 'DELETE' THEN OLD ELSE NEW END;
END;
$$;

REVOKE ALL ON FUNCTION empyr_private.adjust_community_post_engagement_counts() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS community_post_likes_adjust_count ON empyr_app.community_post_likes;
CREATE TRIGGER community_post_likes_adjust_count
AFTER INSERT OR DELETE ON empyr_app.community_post_likes
FOR EACH ROW EXECUTE FUNCTION empyr_private.adjust_community_post_engagement_counts();

DROP TRIGGER IF EXISTS community_post_comments_adjust_count ON empyr_app.community_post_comments;
CREATE TRIGGER community_post_comments_adjust_count
AFTER INSERT OR DELETE ON empyr_app.community_post_comments
FOR EACH ROW EXECUTE FUNCTION empyr_private.adjust_community_post_engagement_counts();

ALTER TABLE empyr_app.community_post_likes
  DROP CONSTRAINT IF EXISTS community_post_likes_post_id_fkey;
ALTER TABLE empyr_app.community_post_likes
  ADD CONSTRAINT community_post_likes_post_id_fkey
  FOREIGN KEY (post_id) REFERENCES empyr_app.community_posts(id) ON DELETE CASCADE;

ALTER TABLE empyr_app.community_post_comments
  DROP CONSTRAINT IF EXISTS community_post_comments_post_id_fkey;
ALTER TABLE empyr_app.community_post_comments
  ADD CONSTRAINT community_post_comments_post_id_fkey
  FOREIGN KEY (post_id) REFERENCES empyr_app.community_posts(id) ON DELETE CASCADE;
