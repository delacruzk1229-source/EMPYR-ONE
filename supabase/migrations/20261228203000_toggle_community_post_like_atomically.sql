-- Serialize community likes per post so a rapid double-tap cannot race
-- between a client-side SELECT and INSERT/DELETE sequence.
CREATE OR REPLACE FUNCTION public.toggle_empyr_community_post_like(
  p_post_id text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $function$
DECLARE
  v_uid text;
  v_locked_post_id text;
  v_deleted_post_id text;
  v_inserted integer;
BEGIN
  IF NOT (SELECT empyr_private.is_firebase_user()) THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;

  v_uid := (SELECT auth.jwt()) ->> 'sub';
  IF v_uid IS NULL OR v_uid = '' THEN
    RAISE EXCEPTION 'A valid Firebase user is required';
  END IF;

  IF p_post_id IS NULL OR p_post_id = '' THEN
    RAISE EXCEPTION 'Post ID is required';
  END IF;

  -- RLS limits this lock to posts the caller is allowed to see.
  SELECT p.id
    INTO v_locked_post_id
    FROM empyr_app.community_posts AS p
   WHERE p.id = p_post_id
   FOR UPDATE;

  IF NOT FOUND THEN
    RAISE EXCEPTION 'Post not found or unavailable';
  END IF;

  DELETE FROM empyr_app.community_post_likes AS l
   WHERE l.post_id = p_post_id
     AND l.user_id = v_uid
  RETURNING l.post_id INTO v_deleted_post_id;

  IF FOUND THEN
    RETURN jsonb_build_object('liked', false);
  END IF;

  INSERT INTO empyr_app.community_post_likes (post_id, user_id, payload)
  VALUES (p_post_id, v_uid, jsonb_build_object('userId', v_uid))
  ON CONFLICT (post_id, user_id) DO NOTHING;

  GET DIAGNOSTICS v_inserted = ROW_COUNT;
  RETURN jsonb_build_object('liked', v_inserted = 1);
END;
$function$;

REVOKE ALL ON FUNCTION public.toggle_empyr_community_post_like(text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.toggle_empyr_community_post_like(text)
  TO anon;
