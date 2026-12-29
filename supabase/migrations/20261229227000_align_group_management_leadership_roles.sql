-- Match server-side group permissions to the EMPYR roles already allowed by
-- the Android UI: Admin, Founder, Co-Founder, and Commander, plus the creator.
DO $migration$
DECLARE
  v_definition text;
  v_old text;
  v_new text;
BEGIN
  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc AS p
    JOIN pg_namespace AS n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'manage_empyr_group_members'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_conversation_id text, p_actor_uid text, p_action text, p_target_uids text[]';
  IF v_definition IS NULL THEN
    RAISE EXCEPTION 'manage_empyr_group_members function signature not found';
  END IF;

  IF position('mp.payload ->> ''position''' IN v_definition) = 0 THEN
    v_old :=
      'IF v_conversation.created_by_uid IS DISTINCT FROM p_actor_uid' || chr(10) ||
      '     AND NOT EXISTS (' || chr(10) ||
      '       SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id = p_actor_uid' || chr(10) ||
      '     ) THEN' || chr(10) ||
      '    RAISE EXCEPTION ''Only the group creator or an administrator may manage members'';' || chr(10) ||
      '  END IF;';

    v_new :=
      'IF v_conversation.created_by_uid IS DISTINCT FROM p_actor_uid' || chr(10) ||
      '     AND NOT EXISTS (' || chr(10) ||
      '       SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id = p_actor_uid' || chr(10) ||
      '     )' || chr(10) ||
      '     AND NOT EXISTS (' || chr(10) ||
      '       SELECT 1 FROM empyr_app.member_profiles AS mp' || chr(10) ||
      '       WHERE mp.user_id = p_actor_uid' || chr(10) ||
      '         AND (' || chr(10) ||
      '           upper(COALESCE(mp.role, '''')) = ''ADMIN''' || chr(10) ||
      '           OR upper(COALESCE(mp.tier, '''')) IN (''FOUNDER'', ''CO-FOUNDER'', ''COMMANDER'')' || chr(10) ||
      '           OR upper(COALESCE(mp.payload ->> ''position'', '''')) IN (''FOUNDER'', ''CO-FOUNDER'', ''COMMANDER'')' || chr(10) ||
      '           OR upper(COALESCE(mp.payload ->> ''tier'', '''')) IN (''FOUNDER'', ''CO-FOUNDER'', ''COMMANDER'')' || chr(10) ||
      '         )' || chr(10) ||
      '     ) THEN' || chr(10) ||
      '    RAISE EXCEPTION ''Only the group creator or an authorized admin may manage members'';' || chr(10) ||
      '  END IF;';

    v_definition := replace(v_definition, v_old, v_new);
    IF position('mp.payload ->> ''position''' IN v_definition) = 0 THEN
      RAISE EXCEPTION 'Unable to align group member management permissions';
    END IF;
    EXECUTE v_definition;
  END IF;

  SELECT pg_get_functiondef(p.oid)
    INTO v_definition
    FROM pg_proc AS p
    JOIN pg_namespace AS n ON n.oid = p.pronamespace
   WHERE n.nspname = 'public'
     AND p.proname = 'update_empyr_group_details'
     AND pg_get_function_identity_arguments(p.oid) =
       'p_conversation_id text, p_group_name text, p_group_photo_data text';
  IF v_definition IS NULL THEN
    RAISE EXCEPTION 'update_empyr_group_details function signature not found';
  END IF;

  IF position('mp.payload ->> ''position''' IN v_definition) = 0 THEN
    v_old :=
      'IF v_conversation.created_by_uid IS DISTINCT FROM v_actor_uid' || chr(10) ||
      '     AND NOT EXISTS (' || chr(10) ||
      '       SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id = v_actor_uid' || chr(10) ||
      '     ) THEN' || chr(10) ||
      '    RAISE EXCEPTION ''Only the group creator or an administrator may update group details'';' || chr(10) ||
      '  END IF;';

    v_new :=
      'IF v_conversation.created_by_uid IS DISTINCT FROM v_actor_uid' || chr(10) ||
      '     AND NOT EXISTS (' || chr(10) ||
      '       SELECT 1 FROM empyr_app.admins AS a WHERE a.user_id = v_actor_uid' || chr(10) ||
      '     )' || chr(10) ||
      '     AND NOT EXISTS (' || chr(10) ||
      '       SELECT 1 FROM empyr_app.member_profiles AS mp' || chr(10) ||
      '       WHERE mp.user_id = v_actor_uid' || chr(10) ||
      '         AND (' || chr(10) ||
      '           upper(COALESCE(mp.role, '''')) = ''ADMIN''' || chr(10) ||
      '           OR upper(COALESCE(mp.tier, '''')) IN (''FOUNDER'', ''CO-FOUNDER'', ''COMMANDER'')' || chr(10) ||
      '           OR upper(COALESCE(mp.payload ->> ''position'', '''')) IN (''FOUNDER'', ''CO-FOUNDER'', ''COMMANDER'')' || chr(10) ||
      '           OR upper(COALESCE(mp.payload ->> ''tier'', '''')) IN (''FOUNDER'', ''CO-FOUNDER'', ''COMMANDER'')' || chr(10) ||
      '         )' || chr(10) ||
      '     ) THEN' || chr(10) ||
      '    RAISE EXCEPTION ''Only the group creator or an authorized admin may update group details'';' || chr(10) ||
      '  END IF;';

    v_definition := replace(v_definition, v_old, v_new);
    IF position('mp.payload ->> ''position''' IN v_definition) = 0 THEN
      RAISE EXCEPTION 'Unable to align group detail permissions';
    END IF;
    EXECUTE v_definition;
  END IF;
END
$migration$;
