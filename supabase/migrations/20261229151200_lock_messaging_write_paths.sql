-- All message creation/deletion and conversation/member lifecycle changes must
-- pass through the validated Edge Functions or SECURITY DEFINER RPCs.
-- Keep only the narrow message-edit columns writable by a participant.
REVOKE INSERT, DELETE ON TABLE empyr_app.chat_messages
  FROM PUBLIC, anon, authenticated;
REVOKE UPDATE ON TABLE empyr_app.chat_messages
  FROM PUBLIC, anon, authenticated;
GRANT UPDATE (body, edited_at) ON TABLE empyr_app.chat_messages
  TO anon, authenticated;

-- Do not allow clients to create or globally delete conversations or memberships.
-- Per-user conversation deletion remains the conversation_participants.deleted_for flag.
REVOKE INSERT, DELETE ON TABLE empyr_app.conversations
  FROM PUBLIC, anon, authenticated;
REVOKE INSERT, DELETE ON TABLE empyr_app.conversation_participants
  FROM PUBLIC, anon, authenticated;

-- Group membership-period state is never client-editable. A participant may only
-- update their own safe preference/history columns (granted in the prior migration).
DROP POLICY IF EXISTS participants_update_self_or_creator
  ON empyr_app.conversation_participants;
CREATE POLICY participants_update_own_preferences
  ON empyr_app.conversation_participants
  FOR UPDATE
  TO anon, authenticated
  USING (
    (SELECT empyr_private.is_firebase_approved_member())
    AND user_id = ((SELECT auth.jwt()) ->> 'sub')
  )
  WITH CHECK (
    (SELECT empyr_private.is_firebase_approved_member())
    AND user_id = ((SELECT auth.jwt()) ->> 'sub')
  );

-- A normal message author may edit only body/edited_at. System events are immutable.
DROP POLICY IF EXISTS messages_update_sender_or_admin
  ON empyr_app.chat_messages;
CREATE POLICY messages_update_sender_or_admin
  ON empyr_app.chat_messages
  FOR UPDATE
  TO anon, authenticated
  USING (
    (SELECT empyr_private.is_firebase_approved_member())
    AND COALESCE(payload ->> 'messageType', '') <> 'SYSTEM'
    AND NOT EXISTS (
      SELECT 1
      FROM empyr_app.conversation_participants AS cp
      WHERE cp.conversation_id = chat_messages.conversation_id
        AND cp.user_id = ((SELECT auth.jwt()) ->> 'sub')
        AND cp.removed_from_group = true
    )
    AND (
      (
        sender_uid = ((SELECT auth.jwt()) ->> 'sub')
        AND EXISTS (
          SELECT 1
          FROM empyr_app.conversations AS c
          WHERE c.id = chat_messages.conversation_id
            AND (c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
        )
      )
      OR (SELECT empyr_private.is_firebase_admin())
    )
  )
  WITH CHECK (
    (SELECT empyr_private.is_firebase_approved_member())
    AND COALESCE(payload ->> 'messageType', '') <> 'SYSTEM'
    AND NOT EXISTS (
      SELECT 1
      FROM empyr_app.conversation_participants AS cp
      WHERE cp.conversation_id = chat_messages.conversation_id
        AND cp.user_id = ((SELECT auth.jwt()) ->> 'sub')
        AND cp.removed_from_group = true
    )
    AND (
      (
        sender_uid = ((SELECT auth.jwt()) ->> 'sub')
        AND EXISTS (
          SELECT 1
          FROM empyr_app.conversations AS c
          WHERE c.id = chat_messages.conversation_id
            AND (c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
        )
      )
      OR (SELECT empyr_private.is_firebase_admin())
    )
  );
