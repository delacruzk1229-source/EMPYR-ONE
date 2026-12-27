-- Pin the helper functions to an empty search_path.
-- Their bodies use only PostgreSQL built-ins, which resolve from pg_catalog.
-- This prevents caller-controlled schemas from changing unqualified resolution.
ALTER FUNCTION empyr_app.try_boolean(jsonb) SET search_path = '';
ALTER FUNCTION empyr_app.try_integer(jsonb) SET search_path = '';
ALTER FUNCTION empyr_app.try_timestamptz(jsonb) SET search_path = '';