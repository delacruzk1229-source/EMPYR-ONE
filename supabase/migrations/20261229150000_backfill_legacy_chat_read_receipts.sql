-- Backfill legacy Firebase conversation read state into timestamp receipts.
-- In the Firebase implementation, unreadCounts[uid] was reset to zero when that
-- member opened the conversation. For those members only, the messages present
-- at migration time can safely be treated as read through the latest imported
-- message. Positive unread counts are intentionally left untouched because the
-- old schema did not preserve the exact per-message read boundary.

WITH legacy_readers AS (
  SELECT
    c.id AS conversation_id,
    reader.key AS user_id,
    max(m.created_at) AS read_through
  FROM empyr_app.conversations AS c
  CROSS JOIN LATERAL jsonb_each_text(
    COALESCE(c.payload -> 'unreadCounts', '{}'::jsonb)
  ) AS reader(key, value)
  JOIN empyr_app.chat_messages AS m
    ON m.conversation_id = c.id
  WHERE reader.value ~ '^-?[0-9]+$'
    AND reader.value::bigint = 0
    AND NOT (
      COALESCE(c.payload -> 'readAtByUid', '{}'::jsonb) ? reader.key
    )
  GROUP BY c.id, reader.key
),
receipts_by_conversation AS (
  SELECT
    conversation_id,
    jsonb_object_agg(user_id, to_jsonb(read_through)) AS receipts
  FROM legacy_readers
  WHERE read_through IS NOT NULL
  GROUP BY conversation_id
)
UPDATE empyr_app.conversations AS c
SET payload = jsonb_set(
      COALESCE(c.payload, '{}'::jsonb),
      '{readAtByUid}',
      COALESCE(c.payload -> 'readAtByUid', '{}'::jsonb) || backfill.receipts,
      true
    ),
    updated_at = now()
FROM receipts_by_conversation AS backfill
WHERE c.id = backfill.conversation_id;
