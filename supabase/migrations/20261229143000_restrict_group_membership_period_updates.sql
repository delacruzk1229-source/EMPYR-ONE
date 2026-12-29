-- Clients may update only their own conversation preferences and history cutoff.
-- Membership-period fields are server-managed; allowing clients to update them would
-- let a removed member clear has_been_removed and bypass message-history boundaries.
REVOKE UPDATE ON TABLE empyr_app.conversation_participants
  FROM PUBLIC, anon, authenticated;

GRANT UPDATE (
  unread_count,
  deleted_for,
  archived,
  pinned,
  history_visible_from
) ON TABLE empyr_app.conversation_participants
  TO anon, authenticated;
