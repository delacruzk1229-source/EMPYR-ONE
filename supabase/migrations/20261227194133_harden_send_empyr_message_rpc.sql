-- Use invoker privileges for the message RPC.
-- Firebase JWT validation plus the existing participant-scoped RLS policies
-- provide authorization; SECURITY DEFINER is not required for the atomic writes.
ALTER FUNCTION public.send_empyr_message(text, text, text, text, jsonb)
  SECURITY INVOKER;

REVOKE ALL ON FUNCTION public.send_empyr_message(text, text, text, text, jsonb)
  FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION public.send_empyr_message(text, text, text, text, jsonb)
  TO anon;
