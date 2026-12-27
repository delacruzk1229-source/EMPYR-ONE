DROP POLICY IF EXISTS messages_read_participants ON empyr_app.chat_messages;
CREATE POLICY messages_read_participants
ON empyr_app.chat_messages
FOR SELECT TO anon
USING (
  (SELECT empyr_private.is_firebase_user())
  AND (payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
  AND EXISTS (
    SELECT 1
    FROM empyr_app.conversations AS c
    WHERE c.id = chat_messages.conversation_id
      AND (c.payload -> 'participantUids') ? ((SELECT auth.jwt()) ->> 'sub')
  )
);