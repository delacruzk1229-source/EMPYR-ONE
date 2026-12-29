-- Keep the privileged reaction mutations in the non-exposed private schema.
-- Public RPC entry points are SECURITY INVOKER wrappers and only delegate to
-- private functions that validate Firebase identity and approved membership.

CREATE OR REPLACE FUNCTION empyr_private.toggle_empyr_community_post_reaction(
  p_post_id text,
  p_emoji text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid text := (SELECT auth.jwt() ->> 'sub');
  v_payload jsonb;
  v_reactions jsonb;
  v_current_emoji text;
BEGIN
  IF v_uid IS NULL OR v_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_post_id IS NULL OR p_post_id = ''
     OR p_emoji IS NULL OR btrim(p_emoji) = '' OR length(p_emoji) > 64
     OR p_emoji ~ '[[:space:]]' THEN
    RAISE EXCEPTION 'A valid emoji reaction is required';
  END IF;

  SELECT p.payload INTO v_payload
    FROM empyr_app.community_posts AS p
   WHERE p.id = p_post_id
     AND (p.status = 'PUBLISHED' OR p.author_uid = v_uid)
   FOR UPDATE;
  IF NOT FOUND THEN RAISE EXCEPTION 'Post not found or unavailable'; END IF;

  v_reactions := COALESCE(v_payload -> 'reactions', '{}'::jsonb);
  v_current_emoji := v_reactions ->> v_uid;
  IF v_current_emoji = p_emoji THEN
    v_reactions := v_reactions - v_uid;
  ELSE
    v_reactions := jsonb_set(v_reactions, ARRAY[v_uid], to_jsonb(p_emoji), true);
  END IF;

  UPDATE empyr_app.community_posts
     SET payload = jsonb_set(COALESCE(v_payload, '{}'::jsonb), '{reactions}', v_reactions, true),
         updated_at = now()
   WHERE id = p_post_id;
  RETURN jsonb_build_object('emoji', CASE WHEN v_current_emoji = p_emoji THEN NULL ELSE p_emoji END,
                            'removed', v_current_emoji = p_emoji);
END;
$function$;

CREATE OR REPLACE FUNCTION empyr_private.toggle_empyr_community_comment_reaction(
  p_comment_id text,
  p_emoji text
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $function$
DECLARE
  v_uid text := (SELECT auth.jwt() ->> 'sub');
  v_payload jsonb;
  v_reactions jsonb;
  v_current_emoji text;
  v_post_id text;
BEGIN
  IF v_uid IS NULL OR v_uid = ''
     OR NOT (SELECT empyr_private.is_firebase_approved_member()) THEN
    RAISE EXCEPTION 'Approved EMPYR member access required';
  END IF;
  IF p_comment_id IS NULL OR p_comment_id = ''
     OR p_emoji IS NULL OR btrim(p_emoji) = '' OR length(p_emoji) > 64
     OR p_emoji ~ '[[:space:]]' THEN
    RAISE EXCEPTION 'A valid emoji reaction is required';
  END IF;

  SELECT c.payload, c.post_id INTO v_payload, v_post_id
    FROM empyr_app.community_post_comments AS c
    JOIN empyr_app.community_posts AS p ON p.id = c.post_id
   WHERE c.id = p_comment_id
     AND (p.status = 'PUBLISHED' OR p.author_uid = v_uid)
   FOR UPDATE OF c;
  IF NOT FOUND THEN RAISE EXCEPTION 'Comment not found or unavailable'; END IF;

  v_reactions := COALESCE(v_payload -> 'reactions', '{}'::jsonb);
  v_current_emoji := v_reactions ->> v_uid;
  IF v_current_emoji = p_emoji THEN
    v_reactions := v_reactions - v_uid;
  ELSE
    v_reactions := jsonb_set(v_reactions, ARRAY[v_uid], to_jsonb(p_emoji), true);
  END IF;

  UPDATE empyr_app.community_post_comments
     SET payload = jsonb_set(COALESCE(v_payload, '{}'::jsonb), '{reactions}', v_reactions, true)
   WHERE id = p_comment_id AND post_id = v_post_id;
  RETURN jsonb_build_object('emoji', CASE WHEN v_current_emoji = p_emoji THEN NULL ELSE p_emoji END,
                            'removed', v_current_emoji = p_emoji);
END;
$function$;

REVOKE ALL ON FUNCTION empyr_private.toggle_empyr_community_post_reaction(text, text)
  FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION empyr_private.toggle_empyr_community_comment_reaction(text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION empyr_private.toggle_empyr_community_post_reaction(text, text) TO anon;
GRANT EXECUTE ON FUNCTION empyr_private.toggle_empyr_community_comment_reaction(text, text) TO anon;

CREATE OR REPLACE FUNCTION public.toggle_empyr_community_post_reaction(
  p_post_id text,
  p_emoji text
)
RETURNS jsonb
LANGUAGE sql
SECURITY INVOKER
SET search_path = ''
AS $function$
  SELECT empyr_private.toggle_empyr_community_post_reaction(p_post_id, p_emoji);
$function$;

CREATE OR REPLACE FUNCTION public.toggle_empyr_community_comment_reaction(
  p_comment_id text,
  p_emoji text
)
RETURNS jsonb
LANGUAGE sql
SECURITY INVOKER
SET search_path = ''
AS $function$
  SELECT empyr_private.toggle_empyr_community_comment_reaction(p_comment_id, p_emoji);
$function$;

REVOKE ALL ON FUNCTION public.toggle_empyr_community_post_reaction(text, text)
  FROM PUBLIC, anon, authenticated;
REVOKE ALL ON FUNCTION public.toggle_empyr_community_comment_reaction(text, text)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.toggle_empyr_community_post_reaction(text, text) TO anon;
GRANT EXECUTE ON FUNCTION public.toggle_empyr_community_comment_reaction(text, text) TO anon;
