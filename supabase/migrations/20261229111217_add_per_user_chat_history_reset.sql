-- Per-member chat reset boundary. Shared messages remain available to other participants.
ALTER TABLE empyr_app.conversation_participants
  ADD COLUMN IF NOT EXISTS history_visible_from timestamptz;

CREATE INDEX IF NOT EXISTS conversation_participants_history_reset_idx
  ON empyr_app.conversation_participants(user_id, conversation_id, history_visible_from);

COMMENT ON COLUMN empyr_app.conversation_participants.history_visible_from IS
  'Messages older than this timestamp are hidden only from this participant after they delete/reset a conversation.';
