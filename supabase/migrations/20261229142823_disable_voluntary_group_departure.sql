-- EMPYR CONNECT does not support voluntary group departure.
-- Group membership changes must go through the verified creator/admin Edge Function.
-- Per-user Inbox hiding remains available through UPDATE on the participant row.
DROP POLICY IF EXISTS participants_delete_self_or_creator
  ON empyr_app.conversation_participants;
