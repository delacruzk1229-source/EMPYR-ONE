CREATE OR REPLACE FUNCTION empyr_private.cleanup_community_post_images()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
  DELETE FROM empyr_app.community_images AS i
  WHERE i.id IN (
    SELECT value
    FROM jsonb_array_elements_text(
      CASE
        WHEN jsonb_typeof(OLD.payload -> 'imageIds') = 'array'
          THEN OLD.payload -> 'imageIds'
        ELSE '[]'::jsonb
      END
    ) AS image_ids(value)
  )
  AND NOT EXISTS (
    SELECT 1
    FROM empyr_app.community_posts AS p
    WHERE (p.payload -> 'imageIds') ? i.id
  );
  RETURN OLD;
END;
$$;
REVOKE ALL ON FUNCTION empyr_private.cleanup_community_post_images() FROM PUBLIC, anon, authenticated;
DROP TRIGGER IF EXISTS community_posts_cleanup_images ON empyr_app.community_posts;
CREATE TRIGGER community_posts_cleanup_images
AFTER DELETE ON empyr_app.community_posts
FOR EACH ROW EXECUTE FUNCTION empyr_private.cleanup_community_post_images();